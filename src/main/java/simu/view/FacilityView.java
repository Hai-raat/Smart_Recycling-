package simu.view;

import javafx.animation.AnimationTimer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.*;
import javafx.scene.control.Label;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import simu.model.*;

import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Animated 2D picture of the recycling facility: stations with their state and queues,
 * storage fill levels, roads and moving batch markers.
 *
 * <p>The simulation thread hands over {@link FacilitySnapshot}s with {@link #update}; this class never
 * calls back into the model. Drawing happens on the JavaFX thread in an {@link AnimationTimer}.
 * Clicking a machine reports its station number so the user can break it down or repair it.</p>
 */
public class FacilityView extends BorderPane {
	private static final int MAX_MARKERS = 250;
	private static final int MAX_INCOMING = 600;

	/** A batch marker travelling along a road. */
	private static class Marker {
		final Move move; final long startNanos;
		Marker(Move m, long s) { move = m; startNanos = s; }
	}

	private final Canvas canvas = new Canvas(900, 500);
	private final Pane holder = new Pane(canvas);
	private final AnimationTimer timer;
	private final Queue<Move> incoming = new ConcurrentLinkedQueue<>();
	private final List<Marker> markers = new ArrayList<>();
	private final Map<FacilityNode, double[]> lastRects = new EnumMap<>(FacilityNode.class);

	private volatile FacilitySnapshot latest;
	private volatile double travelMs = 800;
	private volatile boolean clearRequested = false;
	private FacilitySnapshot lastReported;
	private IntConsumer onMachineClicked = i -> { };
	private Consumer<FacilitySnapshot> onSnapshot = s -> { };

	private final Label arrived = tileValue(), sorted = tileValue(), recovered = tileValue(),
			rejected = tileValue(), inFacility = tileValue();
	private long lastTileUpdate = 0;
	private long lastDraw = 0;
	private double lastW = -1, lastH = -1;

	public FacilityView() {
		holder.setMinSize(640, 380);
		canvas.widthProperty().bind(holder.widthProperty());
		canvas.heightProperty().bind(holder.heightProperty());
		canvas.setOnMouseClicked(e -> {
			for (Map.Entry<FacilityNode, double[]> en : lastRects.entrySet()) {
				double[] r = en.getValue();
				if (e.getX() >= r[0] && e.getX() <= r[0] + r[2] && e.getY() >= r[1] && e.getY() <= r[1] + r[3]) {
					int station = en.getKey().ordinal() - 1;      // FacilityNode.ofStation(i) == values()[1 + i]
					if (station >= SimulationConfig.SORTING && station <= SimulationConfig.METAL)
						onMachineClicked.accept(station);
					return;
				}
			}
		});
		setCenter(holder);
		setBottom(buildTiles());

		timer = new AnimationTimer() {
			@Override public void handle(long now) { frame(now); }
		};
	}

	// ---------------------------------------------------------------- API used by the application

	public void start() { timer.start(); }
	public void stop() { timer.stop(); }

	/** Hand over a new picture of the facility; safe to call from any thread. */
	public void update(FacilitySnapshot s) {
		latest = s;
		for (Move m : s.moves()) {
			if (incoming.size() < MAX_INCOMING) incoming.add(m);
		}
	}

	/** Forget everything drawn so far (new run or reset). */
	public void clear() {
		clearRequested = true;
		latest = null;
	}

	/** Visualisation speed: faster simulation means shorter marker trips. */
	public void setSpeed(double factor) {
		travelMs = Double.isInfinite(factor) ? 80 : Math.max(120, Math.min(1100, 800 / Math.sqrt(factor)));
	}

	public void setOnMachineClicked(IntConsumer c) { onMachineClicked = c; }
	/** Called on the JavaFX thread whenever a new snapshot has arrived. */
	public void setOnSnapshot(Consumer<FacilitySnapshot> c) { onSnapshot = c; }

	// ---------------------------------------------------------------- statistics tiles

	private static Label tileValue() {
		Label l = new Label("0.0 t");
		l.getStyleClass().add("tile-value");
		return l;
	}

	private HBox buildTiles() {
		HBox box = new HBox(10, tile("ARRIVED", arrived), tile("SORTED", sorted),
				tile("RECOVERED", recovered), tile("REJECTED", rejected), tile("IN FACILITY", inFacility));
		box.setPadding(new Insets(8, 0, 0, 0));
		box.setAlignment(Pos.CENTER);
		for (javafx.scene.Node n : box.getChildren()) HBox.setHgrow(n, Priority.ALWAYS);
		return box;
	}

	private static VBox tile(String title, Label value) {
		Label t = new Label(title);
		t.getStyleClass().add("tile-title");
		VBox v = new VBox(2, t, value);
		v.setAlignment(Pos.CENTER);
		v.getStyleClass().add("tile");
		v.setMaxWidth(Double.MAX_VALUE);
		return v;
	}

	private void updateTiles(FacilitySnapshot s) {
		arrived.setText(tonnes(s.arrivedKg()));
		sorted.setText(tonnes(s.sortedKg()));
		recovered.setText(tonnes(s.recoveredKg()));
		rejected.setText(tonnes(s.rejectedKg()));
		inFacility.setText(s.batchesInFacility() + " batches");
	}

	private static String tonnes(double kg) { return String.format(Locale.US, "%.1f t", kg / 1000); }

	// ---------------------------------------------------------------- frame

	private void frame(long now) {
		if (clearRequested) {
			clearRequested = false;
			markers.clear();
			incoming.clear();
			lastReported = null;
			arrived.setText("0.0 t"); sorted.setText("0.0 t"); recovered.setText("0.0 t");
			rejected.setText("0.0 t"); inFacility.setText("0 batches");
		}
		FacilitySnapshot snap = latest;
		boolean changed = snap != lastReported;
		if (snap != null && snap != lastReported) {
			lastReported = snap;
			onSnapshot.accept(snap);
			if (now - lastTileUpdate > 80_000_000L || snap.finished()) {
				updateTiles(snap);
				lastTileUpdate = now;
			}
		}
		Move m;
		while ((m = incoming.poll()) != null) {
			markers.add(new Marker(m, now));
			if (markers.size() > MAX_MARKERS) markers.remove(0);
		}
		// Draw only when something moves or changed (at most about 40 times a second); an idle screen
		// is redrawn twice a second. This keeps processor load, heat and battery use low.
		boolean sizeChanged = canvas.getWidth() != lastW || canvas.getHeight() != lastH;
		boolean active = changed || sizeChanged || !markers.isEmpty() || lastDraw == 0;
		if (now - lastDraw < 25_000_000L) return;
		if (!active && now - lastDraw < 500_000_000L) return;
		lastDraw = now;
		lastW = canvas.getWidth();
		lastH = canvas.getHeight();
		draw(now, snap);
	}

	// ---------------------------------------------------------------- layout

	private static double[] center(FacilityNode n) {   // normalised centre of each node
		switch (n) {
		case ARRIVAL: return new double[] {-0.03, 0.41};
		case RECEPTION: return new double[] {0.09, 0.41};
		case WEIGHING: return new double[] {0.225, 0.41};
		case SORTING: return new double[] {0.36, 0.41};
		case PLASTIC: return new double[] {0.565, 0.11};
		case PAPER: return new double[] {0.565, 0.31};
		case GLASS: return new double[] {0.565, 0.51};
		case METAL: return new double[] {0.565, 0.71};
		case REJECT: return new double[] {0.565, 0.91};
		case STORAGE_PLASTIC: return new double[] {0.745, 0.11};
		case STORAGE_PAPER: return new double[] {0.745, 0.31};
		case STORAGE_GLASS: return new double[] {0.745, 0.51};
		case STORAGE_METAL: return new double[] {0.745, 0.71};
		case DISPATCH: return new double[] {0.895, 0.41};
		default: return new double[] {1.03, 0.41};     // EXIT
		}
	}

	private static double[] rect(FacilityNode n, double w, double h) {
		double cw = 0.12 * w, ch = Math.min(0.16 * h, 92);
		double[] c = center(n);
		return new double[] {c[0] * w - cw / 2, c[1] * h - ch / 2, cw, ch};
	}

	/** Road / travel path in pixels between two nodes. */
	private static double[][] path(FacilityNode from, FacilityNode to, double w, double h) {
		double[] fr = rect(from, w, h), tr = rect(to, w, h);
		double sx = from == FacilityNode.ARRIVAL ? center(from)[0] * w : fr[0] + fr[2];
		double sy = fr[1] + fr[3] / 2;
		double ex = to == FacilityNode.EXIT ? 1.03 * w : tr[0];
		double ey = to == FacilityNode.EXIT ? sy : tr[1] + tr[3] / 2;
		if (Math.abs(sy - ey) < 1) return new double[][] {{sx, sy}, {ex, ey}};
		double jx = from == FacilityNode.SORTING ? 0.465 * w : 0.825 * w;
		return new double[][] {{sx, sy}, {jx, sy}, {jx, ey}, {ex, ey}};
	}

	private static double length(double[][] p) {
		double l = 0;
		for (int i = 1; i < p.length; i++) l += Math.hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]);
		return l;
	}

	private static double[] pointAt(double[][] p, double fraction) {
		double target = length(p) * fraction;
		for (int i = 1; i < p.length; i++) {
			double seg = Math.hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]);
			if (target <= seg || i == p.length - 1) {
				double t = seg == 0 ? 1 : Math.min(1, target / seg);
				return new double[] {p[i - 1][0] + (p[i][0] - p[i - 1][0]) * t, p[i - 1][1] + (p[i][1] - p[i - 1][1]) * t};
			}
			target -= seg;
		}
		return p[p.length - 1];
	}

	private static final FacilityNode[][] ROADS = {
		{FacilityNode.ARRIVAL, FacilityNode.RECEPTION}, {FacilityNode.RECEPTION, FacilityNode.WEIGHING},
		{FacilityNode.WEIGHING, FacilityNode.SORTING},
		{FacilityNode.SORTING, FacilityNode.PLASTIC}, {FacilityNode.SORTING, FacilityNode.PAPER},
		{FacilityNode.SORTING, FacilityNode.GLASS}, {FacilityNode.SORTING, FacilityNode.METAL},
		{FacilityNode.SORTING, FacilityNode.REJECT},
		{FacilityNode.PLASTIC, FacilityNode.STORAGE_PLASTIC}, {FacilityNode.PAPER, FacilityNode.STORAGE_PAPER},
		{FacilityNode.GLASS, FacilityNode.STORAGE_GLASS}, {FacilityNode.METAL, FacilityNode.STORAGE_METAL},
		{FacilityNode.STORAGE_PLASTIC, FacilityNode.DISPATCH}, {FacilityNode.STORAGE_PAPER, FacilityNode.DISPATCH},
		{FacilityNode.STORAGE_GLASS, FacilityNode.DISPATCH}, {FacilityNode.STORAGE_METAL, FacilityNode.DISPATCH},
		{FacilityNode.DISPATCH, FacilityNode.EXIT}, {FacilityNode.REJECT, FacilityNode.EXIT}
	};

	// ---------------------------------------------------------------- drawing

	private void draw(long now, FacilitySnapshot snap) {
		double w = canvas.getWidth(), h = canvas.getHeight();
		if (w < 50 || h < 50) return;
		GraphicsContext gc = canvas.getGraphicsContext2D();
		gc.setFill(Palette.BACKGROUND);
		gc.fillRoundRect(0, 0, w, h, 24, 24);

		drawRoads(gc, w, h);
		lastRects.clear();

		for (FacilityNode n : FacilityNode.values()) {
			if (n == FacilityNode.ARRIVAL || n == FacilityNode.EXIT) continue;
			double[] r = rect(n, w, h);
			lastRects.put(n, r);
			drawNode(gc, n, r, snap);
		}
		drawTruck(gc, 2, center(FacilityNode.RECEPTION)[1] * h - 8, Palette.TEAL);
		drawTruck(gc, 0.962 * w, center(FacilityNode.DISPATCH)[1] * h - 8, Palette.TEAL);
		drawMarkers(gc, now, w, h);
		drawLegend(gc, w, h);
		drawProgress(gc, w, h, snap);
	}

	private void drawRoads(GraphicsContext gc, double w, double h) {
		gc.setLineCap(StrokeLineCap.ROUND);
		gc.setLineJoin(StrokeLineJoin.ROUND);
		gc.setLineDashes((double[]) null);
		for (int pass = 0; pass < 2; pass++) {
			gc.setStroke(pass == 0 ? Palette.ROAD : Palette.ROAD_LINE);
			gc.setLineWidth(pass == 0 ? 10 : 2);
			gc.setLineDashes(pass == 0 ? null : new double[] {2, 9});
			for (FacilityNode[] road : ROADS) {
				double[][] p = path(road[0], road[1], w, h);
				gc.beginPath();
				gc.moveTo(p[0][0], p[0][1]);
				for (int i = 1; i < p.length; i++) gc.lineTo(p[i][0], p[i][1]);
				gc.stroke();
			}
		}
		gc.setLineDashes((double[]) null);
	}

	private static Color accent(FacilityNode n) {
		switch (n) {
		case PLASTIC: case STORAGE_PLASTIC: return Palette.PLASTIC;
		case PAPER: case STORAGE_PAPER: return Palette.PAPER;
		case GLASS: case STORAGE_GLASS: return Palette.GLASS;
		case METAL: case STORAGE_METAL: return Palette.METAL;
		case REJECT: return Palette.REJECT;
		case SORTING: return Palette.SORTING;
		default: return Palette.TEAL;
		}
	}

	private static String title(FacilityNode n) {
		switch (n) {
		case STORAGE_PLASTIC: case STORAGE_PAPER: case STORAGE_GLASS: case STORAGE_METAL: return "STORAGE";
		default: return n.name();
		}
	}

	private static String subtitle(FacilityNode n) {
		switch (n) {
		case RECEPTION: return "Incoming waste";
		case WEIGHING: return "Scale and register";
		case SORTING: return "Separate materials";
		case PLASTIC: case PAPER: case GLASS: case METAL: return "Processing line";
		case REJECT: return "Contaminated";
		case DISPATCH: return "Ready to transport";
		case STORAGE_PLASTIC: return "Plastic bales";
		case STORAGE_PAPER: return "Paper bales";
		case STORAGE_GLASS: return "Glass bales";
		case STORAGE_METAL: return "Metal bales";
		default: return "";
		}
	}

	private void drawNode(GraphicsContext gc, FacilityNode n, double[] r, FacilitySnapshot snap) {
		double x = r[0], y = r[1], w = r[2], h = r[3];
		Color accent = accent(n);
		StationView st = null;
		StorageView sg = null;
		if (snap != null) {
			int idx = n.ordinal() - 1;
			if (n.ordinal() >= FacilityNode.STORAGE_PLASTIC.ordinal())
				sg = snap.storages()[n.ordinal() - FacilityNode.STORAGE_PLASTIC.ordinal()];
			else if (idx >= 0 && idx < snap.stations().length) st = snap.stations()[idx];
		}
		boolean broken = st != null && st.state() == StationState.DOWN;

		// card
		gc.setFill(Color.rgb(0, 0, 0, 0.08));
		gc.fillRoundRect(x + 2, y + 3, w, h, 14, 14);
		gc.setFill(Palette.CARD);
		gc.fillRoundRect(x, y, w, h, 14, 14);
		gc.setStroke(broken ? Palette.BAD : Palette.CARD_BORDER);
		gc.setLineWidth(broken ? 2.5 : 1.2);
		gc.strokeRoundRect(x, y, w, h, 14, 14);
		gc.setFill(broken ? Palette.BAD : accent);
		gc.fillRoundRect(x + 6, y - 1, w - 12, 6, 6, 6);

		gc.setTextAlign(TextAlignment.CENTER);
		gc.setTextBaseline(VPos.CENTER);
		double fs = Math.max(10, Math.min(15, h * 0.17));
		gc.setFill(Palette.INK);
		gc.setFont(Font.font("System", FontWeight.BOLD, fs));
		gc.fillText(title(n), x + w / 2, y + h * 0.26);
		if (h >= 66) {
			gc.setFill(Palette.MUTED);
			gc.setFont(Font.font("System", FontWeight.NORMAL, Math.max(9, fs - 4)));
			gc.fillText(subtitle(n), x + w / 2, y + h * 0.43);
		}


		if (st != null) {
			drawStatus(gc, st, x, y, w, h);
			drawQueue(gc, st, x, y, w, h);
		} else if (sg != null) {
			drawStorage(gc, sg, x, y, w, h);
		}
	}

	private void drawStatus(GraphicsContext gc, StationView st, double x, double y, double w, double h) {
		Color c;
		switch (st.state()) {
		case PROCESSING: c = Palette.OK; break;
		case BLOCKED: c = Palette.WARN; break;
		case DOWN: c = Palette.BAD; break;
		default: c = Palette.MUTED;
		}
		String text = st.state().getLabel() + (st.servers() > 1 ? "  " + st.busy() + "/" + st.servers() : "");
		Font font = Font.font("System", FontWeight.BOLD, Math.max(9, Math.min(12, h * 0.14)));
		Text probe = new Text(text);
		probe.setFont(font);
		double tw = probe.getLayoutBounds().getWidth();
		double cy = y + h * 0.62;
		double startX = x + (w - (tw + 14)) / 2;
		gc.setFill(c);
		gc.fillOval(startX, cy - 4, 8, 8);
		gc.setTextAlign(TextAlignment.LEFT);
		gc.setFont(font);
		gc.fillText(text, startX + 14, cy);
		gc.setTextAlign(TextAlignment.CENTER);
	}

	private void drawQueue(GraphicsContext gc, StationView st, double x, double y, double w, double h) {
		double cy = y + h * 0.84;
		int shown = st.queuedTypes().length;
		double step = Math.min(12, (w - 28) / 10.0);
		double start = x + 10;
		gc.setFill(Palette.MUTED);
		gc.setTextAlign(TextAlignment.LEFT);
		gc.setFont(Font.font("System", FontWeight.NORMAL, 9));
		if (shown == 0) {
			gc.fillText("no queue", start, cy);
		} else {
			for (int i = 0; i < shown; i++) {
				gc.setFill(Palette.of(st.queuedTypes()[i]));
				gc.fillOval(start + i * step, cy - 4.5, 9, 9);
			}
			int extra = st.queueLength() - shown;
			if (extra > 0) {
				gc.setFill(Palette.INK);
				gc.setFont(Font.font("System", FontWeight.BOLD, 10));
				gc.fillText("+" + extra, start + shown * step + 2, cy);
			}
		}
		gc.setTextAlign(TextAlignment.CENTER);
	}

	private void drawStorage(GraphicsContext gc, StorageView sg, double x, double y, double w, double h) {
		double barX = x + 10, barW = w - 20, barH = Math.max(8, h * 0.13), barY = y + h * 0.58;
		double ratio = Math.max(0, Math.min(1, sg.fillRatio()));
		gc.setFill(Color.web("#e3e9ef"));
		gc.fillRoundRect(barX, barY, barW, barH, barH, barH);
		Color fill = ratio > 0.9 ? Palette.BAD : ratio > 0.7 ? Palette.WARN : Palette.OK;
		gc.setFill(fill);
		if (ratio > 0) gc.fillRoundRect(barX, barY, Math.max(barH, barW * ratio), barH, barH, barH);
		gc.setFill(Palette.INK);
		gc.setFont(Font.font("System", FontWeight.BOLD, Math.max(9, Math.min(11, h * 0.13))));
		gc.setTextAlign(TextAlignment.CENTER);
		gc.fillText(String.format(Locale.US, "%.0f%%   %.1f / %.0f t", ratio * 100, sg.level() / 1000, sg.capacity() / 1000),
				x + w / 2, y + h * 0.86);
	}

	private void drawTruck(GraphicsContext gc, double x, double y, Color c) {
		gc.setFill(c);
		gc.fillRoundRect(x, y, 15, 10, 2, 2);          // load box
		gc.fillRoundRect(x + 16, y + 3, 8, 7, 2, 2);   // cab
		gc.setFill(Palette.INK);
		gc.fillOval(x + 3, y + 8, 5, 5);
		gc.fillOval(x + 16, y + 8, 5, 5);
	}

	private void drawMarkers(GraphicsContext gc, long now, double w, double h) {
		double durNs = travelMs * 1e6;
		Iterator<Marker> it = markers.iterator();
		gc.setTextAlign(TextAlignment.CENTER);
		gc.setTextBaseline(VPos.CENTER);
		gc.setFont(Font.font("System", FontWeight.BOLD, 10));
		while (it.hasNext()) {
			Marker mk = it.next();
			double p = (now - mk.startNanos) / durNs;
			if (p >= 1) { it.remove(); continue; }
			double[] pos = pointAt(path(mk.move.from(), mk.move.to(), w, h), Math.max(0, p));
			gc.setFill(Palette.of(mk.move.type()));
			gc.fillOval(pos[0] - 9.5, pos[1] - 9.5, 19, 19);
			gc.setStroke(Color.WHITE);
			gc.setLineWidth(1.5);
			gc.strokeOval(pos[0] - 9.5, pos[1] - 9.5, 19, 19);
			gc.setFill(Color.WHITE);
			gc.fillText(String.valueOf(mk.move.type().getSymbol()), pos[0], pos[1] + 0.5);
		}
	}

	private void drawLegend(GraphicsContext gc, double w, double h) {
		double x = 0.02 * w, y = 0.66 * h;
		gc.setTextBaseline(VPos.CENTER);
		gc.setTextAlign(TextAlignment.LEFT);
		gc.setFont(Font.font("System", FontWeight.NORMAL, 12));
		WasteType[] types = WasteType.values();
		for (int i = 0; i < types.length; i++) {
			double cx = x + (i % 3) * 112, cy = y + (i / 3) * 24;
			gc.setFill(Palette.of(types[i]));
			gc.fillOval(cx, cy - 7, 14, 14);
			gc.setFill(Palette.INK);
			gc.fillText(types[i].getLabel(), cx + 20, cy);
		}
		gc.setFill(Palette.MUTED);
		gc.setFont(Font.font("System", FontWeight.NORMAL, 11));
		gc.fillText("Tip: click Sorting or a processing line to break it down or repair it.", x, y + 62);
	}

	private void drawProgress(GraphicsContext gc, double w, double h, FacilitySnapshot snap) {
		if (snap == null) {
			gc.setTextAlign(TextAlignment.CENTER);
			gc.setTextBaseline(VPos.CENTER);
			gc.setFill(Palette.MUTED);
			gc.setFont(Font.font("System", FontWeight.BOLD, 16));
			gc.fillText("Press Start to run the simulation", 0.215 * w, 0.20 * h);
		}
	}
}
