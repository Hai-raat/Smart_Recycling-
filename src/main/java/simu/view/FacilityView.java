package simu.view;

import javafx.animation.AnimationTimer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import simu.model.*;

import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Animated "calm flow" picture of the recycling facility.
 *
 * <p>Stations are circles: the number inside is the queue length and the ring colour shows the
 * state (green working, grey idle, orange waiting because storage is full, red broken). Storages are
 * tanks that fill up, and batches are coloured dots gliding along the pipes.</p>
 *
 * <p>The simulation thread hands over {@link FacilitySnapshot}s with {@link #update}; this class never
 * calls back into the model. Drawing happens on the JavaFX thread in an {@link AnimationTimer}.
 * Clicking Sorting or a processing line reports its station number so the user can break it or repair it.</p>
 */
public class FacilityView extends BorderPane {
	private static final int MAX_MARKERS = 250;
	private static final int MAX_INCOMING = 600;
	private static final double DOT_RADIUS = 6;

	/** A batch marker travelling along a pipe. */
	private static class Marker {
		final Move move; final long startNanos;
		Marker(Move m, long s) { move = m; startNanos = s; }
	}

	private final Canvas canvas = new Canvas(900, 500);
	private final Pane holder = new Pane(canvas);
	private final AnimationTimer timer;
	private final Queue<Move> incoming = new ConcurrentLinkedQueue<>();
	private final List<Marker> markers = new ArrayList<>();

	private volatile FacilitySnapshot latest;
	private volatile double travelMs = 800;
	private volatile boolean clearRequested = false;
	private FacilitySnapshot lastReported;
	private FlowLayout layout = new FlowLayout(900, 500);
	private IntConsumer onMachineClicked = i -> { };
	private Consumer<FacilitySnapshot> onSnapshot = s -> { };

	private final Label received = tileValue("0.0 t"), recovered = tileValue("0.0 t"),
			rejected = tileValue("0.0 t"), inFacility = tileValue("0");
	private long lastTileUpdate = 0;
	private long lastDraw = 0;
	private double lastW = -1, lastH = -1;

	public FacilityView() {
		holder.setMinSize(480, 280);
		canvas.widthProperty().bind(holder.widthProperty());
		canvas.heightProperty().bind(holder.heightProperty());
		canvas.setOnMouseClicked(e -> {
			int station = clickableStation(e.getX(), e.getY());
			if (station >= 0) onMachineClicked.accept(station);
		});
		canvas.setOnMouseMoved(e -> canvas.setCursor(clickableStation(e.getX(), e.getY()) >= 0 ? Cursor.HAND : Cursor.DEFAULT));
		setTop(buildLegend());
		setCenter(holder);
		setBottom(buildTiles());

		timer = new AnimationTimer() {
			@Override public void handle(long now) { frame(now); }
		};
	}

	/** Key above the drawing: what the ring colours and the dot colours mean. */
	private static FlowPane buildLegend() {
		FlowPane legend = new FlowPane(14, 6);
		legend.setPadding(new Insets(0, 0, 8, 2));
		legend.setAlignment(Pos.CENTER_LEFT);
		String[] states = {"working", "idle", "waiting (storage full)", "broken"};
		Color[] colours = {Palette.OK, Palette.IDLE, Palette.WARN, Palette.BAD};
		for (int i = 0; i < states.length; i++) {
			javafx.scene.shape.Circle ring = new javafx.scene.shape.Circle(6, Palette.CARD);
			ring.setStroke(colours[i]);
			ring.setStrokeWidth(3);
			legend.getChildren().add(legendItem(ring, states[i]));
		}
		legend.getChildren().add(new javafx.scene.control.Separator(javafx.geometry.Orientation.VERTICAL));
		for (WasteType t : WasteType.values())
			legend.getChildren().add(legendItem(new javafx.scene.shape.Circle(6, Palette.of(t)), t.getLabel()));
		Label hint = new Label("Number in a circle = batches waiting.  Click Sorting or a material line to break it or repair it.");
		hint.getStyleClass().add("hint");
		legend.getChildren().add(hint);
		return legend;
	}

	private static HBox legendItem(javafx.scene.Node symbol, String text) {
		HBox item = new HBox(6, symbol, new Label(text));
		item.setAlignment(Pos.CENTER_LEFT);
		return item;
	}

	/** Station number under the mouse if it can be broken down (Sorting and the four lines), else -1. */
	private int clickableStation(double x, double y) {
		FacilityNode n = layout.hit(x, y);
		if (n == null || FlowLayout.isStorage(n)) return -1;
		int station = n.ordinal() - 1;                 // FacilityNode.ofStation(i) == values()[1 + i]
		return station >= SimulationConfig.SORTING && station <= SimulationConfig.METAL ? station : -1;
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

	/** Visualisation speed: a faster simulation means shorter dot trips. Does not affect the model. */
	public void setSpeed(double factor) {
		travelMs = Double.isInfinite(factor) ? 80 : Math.max(120, Math.min(1100, 800 / Math.sqrt(factor)));
	}

	public void setOnMachineClicked(IntConsumer c) { onMachineClicked = c; }
	/** Called on the JavaFX thread whenever a new snapshot has arrived. */
	public void setOnSnapshot(Consumer<FacilitySnapshot> c) { onSnapshot = c; }

	// ---------------------------------------------------------------- the 4 big numbers

	private static Label tileValue(String text) {
		Label l = new Label(text);
		l.getStyleClass().add("tile-value");
		return l;
	}

	private HBox buildTiles() {
		HBox box = new HBox(10, tile("Received", received), tile("Recovered", recovered),
				tile("Rejected", rejected), tile("In facility (batches)", inFacility));
		box.setPadding(new Insets(10, 0, 0, 0));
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
		received.setText(tonnes(s.arrivedKg()));
		recovered.setText(tonnes(s.recoveredKg()));
		rejected.setText(tonnes(s.rejectedKg()));
		inFacility.setText(Integer.toString(s.batchesInFacility()));
	}

	private static String tonnes(double kg) { return String.format(Locale.US, "%.1f t", kg / 1000); }

	// ---------------------------------------------------------------- frame

	private void frame(long now) {
		if (clearRequested) {
			clearRequested = false;
			markers.clear();
			incoming.clear();
			lastReported = null;
			received.setText("0.0 t"); recovered.setText("0.0 t"); rejected.setText("0.0 t"); inFacility.setText("0");
			lastDraw = 0;
		}
		FacilitySnapshot snap = latest;
		boolean changed = snap != lastReported;
		if (snap != null && changed) {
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
		// Draw only when something moves or changed (at most about 40 times a second);
		// an idle screen is redrawn twice a second. This keeps the processor load low.
		boolean sizeChanged = canvas.getWidth() != lastW || canvas.getHeight() != lastH;
		boolean active = changed || sizeChanged || !markers.isEmpty() || lastDraw == 0;
		if (now - lastDraw < 25_000_000L) return;
		if (!active && now - lastDraw < 500_000_000L) return;
		lastDraw = now;
		lastW = canvas.getWidth();
		lastH = canvas.getHeight();
		draw(now, snap);
	}

	// ---------------------------------------------------------------- drawing

	private void draw(long now, FacilitySnapshot snap) {
		double w = canvas.getWidth(), h = canvas.getHeight();
		if (w < 50 || h < 50) return;
		layout = new FlowLayout(w, h);
		GraphicsContext gc = canvas.getGraphicsContext2D();
		gc.clearRect(0, 0, w, h);
		gc.setFill(Palette.CARD);
		gc.fillRoundRect(0, 0, w, h, 18, 18);

		drawPipes(gc);
		drawMarkers(gc, now);          // under the stations: a dot slides into a station instead of covering its number
		for (FacilityNode n : FacilityNode.values()) {
			if (n == FacilityNode.ARRIVAL || n == FacilityNode.EXIT) continue;
			if (FlowLayout.isStorage(n)) drawTank(gc, n, snap);
			else drawStation(gc, n, snap);
		}
		if (snap == null) {
			gc.setTextAlign(TextAlignment.LEFT);
			gc.setTextBaseline(VPos.CENTER);
			gc.setFill(Palette.MUTED);
			gc.setFont(Font.font("System", FontWeight.BOLD, 16));
			gc.fillText("Press Start to run the simulation", 0.03 * w, Math.max(110, 0.30 * h));
		}
	}

	/** Material colour of a pipe, or null for a plain grey pipe. */
	private static Color pipeColour(FacilityNode from, FacilityNode to) {
		FacilityNode n = from == FacilityNode.SORTING ? to : from;
		switch (n) {
		case PLASTIC: case STORAGE_PLASTIC: return Palette.PLASTIC;
		case PAPER: case STORAGE_PAPER: return Palette.PAPER;
		case GLASS: case STORAGE_GLASS: return Palette.GLASS;
		case METAL: case STORAGE_METAL: return Palette.METAL;
		case REJECT: return Palette.REJECT;
		default: return null;
		}
	}

	private void drawPipes(GraphicsContext gc) {
		gc.setLineCap(StrokeLineCap.ROUND);
		gc.setLineJoin(StrokeLineJoin.ROUND);
		gc.setLineWidth(4);
		for (FacilityNode[] pipe : FlowLayout.PIPES) {          // grey base
			gc.setStroke(Palette.PIPE);
			strokePath(gc, layout.path(pipe[0], pipe[1]));
		}
		gc.setLineWidth(2);
		for (FacilityNode[] pipe : FlowLayout.PIPES) {          // thin material accent on the routes after sorting
			Color c = pipeColour(pipe[0], pipe[1]);
			if (c == null) continue;
			gc.setStroke(c.deriveColor(0, 1, 1, 0.45));
			strokePath(gc, layout.path(pipe[0], pipe[1]));
		}
	}

	private static void strokePath(GraphicsContext gc, double[][] p) {
		gc.beginPath();
		gc.moveTo(p[0][0], p[0][1]);
		for (int i = 1; i < p.length; i++) gc.lineTo(p[i][0], p[i][1]);
		gc.stroke();
	}

	private static String name(FacilityNode n) {
		String s = n.name().toLowerCase(Locale.ROOT);
		return Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	private void drawStation(GraphicsContext gc, FacilityNode n, FacilitySnapshot snap) {
		double[] c = layout.center(n);
		double r = layout.radius();
		StationView st = snap == null ? null : snap.stations()[n.ordinal() - 1];
		Color ring = st == null ? Palette.IDLE : Palette.of(st.state());
		Color accent = pipeColour(FacilityNode.SORTING, n);

		gc.setFill(Color.rgb(0, 0, 0, 0.06));
		gc.fillOval(c[0] - r + 1, c[1] - r + 2, 2 * r, 2 * r);
		gc.setFill(Palette.CARD);
		gc.fillOval(c[0] - r, c[1] - r, 2 * r, 2 * r);
		gc.setStroke(ring);
		gc.setLineWidth(4);
		gc.strokeOval(c[0] - r + 2, c[1] - r + 2, 2 * r - 4, 2 * r - 4);

		gc.setTextAlign(TextAlignment.CENTER);
		gc.setTextBaseline(VPos.CENTER);
		gc.setFill(Palette.INK);
		gc.setFont(Font.font("System", FontWeight.BOLD, Math.max(12, r * 0.75)));
		gc.fillText(st == null ? "0" : Integer.toString(st.queueLength()), c[0], c[1]);

		double labelY = c[1] + r + 11;
		gc.setFont(Font.font("System", FontWeight.BOLD, 13));
		gc.setFill(accent == null ? Palette.INK : accent.darker());
		gc.fillText(name(n), c[0], labelY);
		if (st != null && st.servers() > 1) {
			gc.setFont(Font.font("System", FontWeight.NORMAL, 11));
			gc.setFill(Palette.MUTED);
			gc.fillText(st.busy() + "/" + st.servers() + " busy", c[0], labelY + 14);
		}
	}

	private void drawTank(GraphicsContext gc, FacilityNode n, FacilitySnapshot snap) {
		double[] c = layout.center(n);
		double[] s = layout.tankSize();
		double x = c[0] - s[0] / 2, y = c[1] - s[1] / 2;
		int m = n.ordinal() - FacilityNode.STORAGE_PLASTIC.ordinal();
		double ratio = snap == null ? 0 : Math.max(0, Math.min(1, snap.storages()[m].fillRatio()));

		gc.setFill(Palette.BACKGROUND);
		gc.fillRoundRect(x, y, s[0], s[1], 6, 6);
		if (ratio > 0) {
			double fh = s[1] * ratio;
			gc.setFill(Palette.of(m));
			gc.fillRoundRect(x, y + s[1] - fh, s[0], fh, 6, 6);
		}
		gc.setStroke(ratio >= 0.9 ? Palette.WARN : Palette.MUTED);
		gc.setLineWidth(ratio >= 0.9 ? 2.5 : 1.2);
		gc.strokeRoundRect(x, y, s[0], s[1], 6, 6);

		gc.setTextAlign(TextAlignment.CENTER);
		gc.setTextBaseline(VPos.CENTER);
		gc.setFill(Palette.MUTED);
		gc.setFont(Font.font("System", FontWeight.BOLD, 11));
		gc.fillText(String.format(Locale.US, "%.0f %%", ratio * 100), c[0], y + s[1] + 10);
	}

	private void drawMarkers(GraphicsContext gc, long now) {
		double durNs = travelMs * 1e6;
		Iterator<Marker> it = markers.iterator();
		gc.setLineWidth(1.5);
		gc.setStroke(Color.WHITE);
		while (it.hasNext()) {
			Marker mk = it.next();
			double p = (now - mk.startNanos) / durNs;
			if (p >= 1) { it.remove(); continue; }
			double[] pos = FlowLayout.pointAt(layout.path(mk.move.from(), mk.move.to()), p);
			gc.setFill(Palette.of(mk.move.type()));
			gc.fillOval(pos[0] - DOT_RADIUS, pos[1] - DOT_RADIUS, 2 * DOT_RADIUS, 2 * DOT_RADIUS);
			gc.strokeOval(pos[0] - DOT_RADIUS, pos[1] - DOT_RADIUS, 2 * DOT_RADIUS, 2 * DOT_RADIUS);
		}
	}
}
