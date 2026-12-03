package simu.view;

import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import simu.model.DistributionSpec;
import simu.model.DistributionSpec.Kind;
import simu.model.SimulationConfig;
import simu.model.StationConfig;
import simu.model.WasteType;

import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Input panel: scenario selection and all parameters the user can change before a run.
 * It only converts between text fields and a {@link SimulationConfig}; it knows nothing about the simulation itself.
 */
public class SettingsPanel extends ScrollPane {

	/** Distribution kind + mean + spread for one value. */
	private static class DistRow {
		final ChoiceBox<Kind> kind = new ChoiceBox<>();
		final TextField mean = field(), spread = field();

		DistRow() {
			kind.getItems().addAll(Kind.values());
			kind.setPrefWidth(118);
			kind.valueProperty().addListener((o, a, k) -> adapt(k));
			kind.setValue(Kind.NORMAL);
		}

		private void adapt(Kind k) {
			if (k == null) return;
			spread.setDisable(k == Kind.EXPONENTIAL);
			spread.setPromptText(k.getSpreadHint());
			spread.setTooltip(new Tooltip("Spread: " + k.getSpreadHint()));
			mean.setTooltip(new Tooltip("Average value in minutes"));
		}

		void set(DistributionSpec d) {
			kind.setValue(d.getKind());
			mean.setText(fmt(d.getMean()));
			spread.setText(fmt(d.getSpread()));
		}

		DistributionSpec read(String what) {
			return new DistributionSpec(kind.getValue(), num(mean, what + " mean"), num(spread, what + " spread"));
		}

		void setDisabled(boolean d) {
			kind.setDisable(d); mean.setDisable(d);
			spread.setDisable(d || kind.getValue() == Kind.EXPONENTIAL);
		}
	}

	private final ComboBox<String> scenarioBox = new ComboBox<>();
	private final Button loadButton = new Button("Load"), saveButton = new Button("Save as..."),
			deleteButton = new Button("Delete");
	private final TextField duration = field(), seed = field();
	private final DistRow arrival = new DistRow();
	private final TextField minQty = field(), maxQty = field();
	private final TextField[] mix = new TextField[WasteType.values().length];
	private final TextField[] storage = new TextField[4];
	private final TextField[] servers = new TextField[SimulationConfig.STATION_NAMES.length];
	private final DistRow[] stationTime = new DistRow[SimulationConfig.STATION_NAMES.length];
	private final TextField mtbf = field(), repair = field();
	private final VBox content = new VBox(10);

	private String currentName = "Normal shift";
	private BiConsumer<String, SimulationConfig> onSave = (n, c) -> { };
	private Consumer<String> onLoad = n -> { }, onDelete = n -> { };

	public SettingsPanel() {
		content.setPadding(new Insets(10));
		content.getChildren().addAll(scenarioPane(), generalPane(), arrivalPane(), mixPane(), stationPane(),
				storagePane(), breakdownPane());
		setContent(content);
		setFitToWidth(true);
		setHbarPolicy(ScrollBarPolicy.NEVER);
		setPrefWidth(430);
		setMinWidth(380);
		getStyleClass().add("settings");
	}

	// ---------------------------------------------------------------- building

	private static TextField field() {
		TextField t = new TextField();
		t.setPrefColumnCount(5);
		t.setMaxWidth(90);
		return t;
	}

	private static TitledPane pane(String title, javafx.scene.Node n, boolean expanded) {
		TitledPane p = new TitledPane(title, n);
		p.setExpanded(expanded);
		p.setAnimated(false);
		return p;
	}

	private static GridPane grid() {
		GridPane g = new GridPane();
		g.setHgap(8);
		g.setVgap(6);
		g.setPadding(new Insets(6));
		return g;
	}

	private static Label hint(String text) {
		Label l = new Label(text);
		l.getStyleClass().add("hint");
		l.setWrapText(true);
		return l;
	}

	private TitledPane scenarioPane() {
		scenarioBox.setMaxWidth(Double.MAX_VALUE);
		scenarioBox.setPromptText("Choose a saved scenario");
		loadButton.setOnAction(e -> { if (scenarioBox.getValue() != null) onLoad.accept(scenarioBox.getValue()); });
		deleteButton.setOnAction(e -> {
			String n = scenarioBox.getValue();
			if (n == null) return;
			Alert a = new Alert(Alert.AlertType.CONFIRMATION, "Delete scenario \"" + n + "\"?", ButtonType.OK, ButtonType.CANCEL);
			a.setHeaderText(null);
			a.showAndWait().filter(b -> b == ButtonType.OK).ifPresent(b -> onDelete.accept(n));
		});
		saveButton.setOnAction(e -> {
			TextInputDialog d = new TextInputDialog(currentName);
			d.setTitle("Save scenario");
			d.setHeaderText("Name for this set of settings");
			d.setContentText("Name:");
			d.showAndWait().ifPresent(name -> {
				try {
					onSave.accept(name.trim(), readConfig());
				} catch (IllegalArgumentException ex) {
					new Alert(Alert.AlertType.ERROR, ex.getMessage()).showAndWait();
				}
			});
		});
		HBox buttons = new HBox(8, loadButton, saveButton, deleteButton);
		VBox box = new VBox(8, scenarioBox, buttons,
				hint("A scenario is a saved set of settings. Load one, change it, run it, and compare the runs in the History tab."));
		box.setPadding(new Insets(6));
		return pane("Scenario", box, true);
	}

	private TitledPane generalPane() {
		GridPane g = grid();
		row(g, 0, "Duration (min)", duration, "Simulated time of the run. 480 min = one 8-hour shift.");
		row(g, 1, "Random seed", seed, "0 = different every run. Any other number repeats exactly the same run.");
		return pane("Simulation", g, true);
	}

	private TitledPane arrivalPane() {
		GridPane g = grid();
		g.add(new Label("Time between batches (min)"), 0, 0, 3, 1);
		g.add(arrival.kind, 0, 1);
		g.add(arrival.mean, 1, 1);
		g.add(arrival.spread, 2, 1);
		row(g, 2, "Batch size min (kg)", minQty, "Smallest batch of waste that arrives.");
		row(g, 3, "Batch size max (kg)", maxQty, "Largest batch of waste that arrives.");
		return pane("Arrivals", g, true);
	}

	private TitledPane mixPane() {
		GridPane g = grid();
		for (int i = 0; i < mix.length; i++) {
			mix[i] = field();
			row(g, i, WasteType.values()[i].getLabel() + " share", mix[i], "Relative share. The numbers do not need to add up to 100.");
		}
		g.add(hint("Shares are relative: 30, 30, 15, 15, 10 means 30 % plastic, and so on."), 0, mix.length, 3, 1);
		return pane("Material mix", g, false);
	}

	private TitledPane stationPane() {
		GridPane g = grid();
		g.add(bold("Station"), 0, 0);
		g.add(bold("Capacity"), 1, 0);
		g.add(bold("Processing time (min)"), 2, 0, 3, 1);
		for (int i = 0; i < servers.length; i++) {
			servers[i] = field();
			servers[i].setPrefColumnCount(3);
			servers[i].setMaxWidth(50);
			servers[i].setTooltip(new Tooltip("How many batches this station can process at the same time"));
			stationTime[i] = new DistRow();
			g.add(new Label(SimulationConfig.STATION_NAMES[i]), 0, i + 1);
			g.add(servers[i], 1, i + 1);
			g.add(stationTime[i].kind, 2, i + 1);
			g.add(stationTime[i].mean, 3, i + 1);
			g.add(stationTime[i].spread, 4, i + 1);
			stationTime[i].mean.setMaxWidth(60);
			stationTime[i].spread.setMaxWidth(60);
			stationTime[i].kind.setPrefWidth(105);
		}
		g.add(hint("Capacity = batches handled at once (for Dispatch: trucks). Each time is a distribution: pick the kind, then its mean and spread."),
				0, servers.length + 1, 5, 1);
		return pane("Stations", g, false);
	}

	private TitledPane storagePane() {
		GridPane g = grid();
		for (int i = 0; i < 4; i++) {
			storage[i] = field();
			row(g, i, WasteType.values()[i].getLabel() + " storage (kg)", storage[i], "When full, finished batches wait in their machine.");
		}
		return pane("Storage capacity", g, false);
	}

	private TitledPane breakdownPane() {
		GridPane g = grid();
		row(g, 0, "Time between breakdowns (min)", mtbf, "0 = no random breakdowns. Affects sorting and the four processing lines.");
		row(g, 1, "Average repair time (min)", repair, "How long a broken machine stays out of use.");
		g.add(hint("You can also break a machine yourself during a run by clicking it in the animation."), 0, 2, 3, 1);
		return pane("Machine breakdowns", g, false);
	}

	private static Label bold(String s) {
		Label l = new Label(s);
		l.setStyle("-fx-font-weight: bold;");
		return l;
	}

	private static void row(GridPane g, int r, String label, TextField f, String tip) {
		g.add(new Label(label), 0, r);
		g.add(f, 1, r);
		f.setTooltip(new Tooltip(tip));
	}

	// ---------------------------------------------------------------- data <-> fields

	/** Show a configuration in the fields (model to view). */
	public void showConfig(SimulationConfig c) {
		currentName = c.getName();
		duration.setText(fmt(c.getDuration()));
		seed.setText(Long.toString(c.getSeed()));
		arrival.set(c.getArrival());
		minQty.setText(fmt(c.getMinQuantity()));
		maxQty.setText(fmt(c.getMaxQuantity()));
		for (int i = 0; i < mix.length; i++) mix[i].setText(fmt(c.getMix()[i]));
		for (int i = 0; i < storage.length; i++) storage[i].setText(fmt(c.getStorageCapacity()[i]));
		for (int i = 0; i < servers.length; i++) {
			StationConfig s = c.getStation(i);
			servers[i].setText(Integer.toString(s.getServers()));
			stationTime[i].set(s.getTime());
		}
		mtbf.setText(fmt(c.getBreakdownMtbf()));
		repair.setText(fmt(c.getRepairMean()));
		scenarioBox.setValue(c.getName());
	}

	/**
	 * Read the fields into a configuration (view to model).
	 *
	 * @throws IllegalArgumentException with a readable message if a field is not a valid number or a value is not allowed
	 */
	public SimulationConfig readConfig() {
		SimulationConfig c = new SimulationConfig();
		c.setName(currentName);
		c.setDuration(num(duration, "Duration"));
		c.setSeed((long) integer(seed, "Random seed"));
		c.setArrival(arrival.read("Arrival interval"));
		c.setMinQuantity(num(minQty, "Batch size min"));
		c.setMaxQuantity(num(maxQty, "Batch size max"));
		for (int i = 0; i < mix.length; i++) c.getMix()[i] = num(mix[i], WasteType.values()[i].getLabel() + " share");
		for (int i = 0; i < storage.length; i++)
			c.getStorageCapacity()[i] = num(storage[i], WasteType.values()[i].getLabel() + " storage");
		for (int i = 0; i < servers.length; i++) {
			String n = SimulationConfig.STATION_NAMES[i];
			c.getStation(i).setServers((int) integer(servers[i], n + " capacity"));
			c.getStation(i).setTime(stationTime[i].read(n + " time"));
		}
		c.setBreakdownMtbf(num(mtbf, "Time between breakdowns"));
		c.setRepairMean(num(repair, "Repair time"));
		return c;
	}

	private static double num(TextField f, String label) {
		try {
			return Double.parseDouble(f.getText().trim().replace(',', '.'));
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException(label + " must be a number");
		}
	}

	private static long integer(TextField f, String label) {
		try {
			return Long.parseLong(f.getText().trim());
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException(label + " must be a whole number");
		}
	}

	private static String fmt(double v) {
		return v == Math.rint(v) && Math.abs(v) < 1e12 ? Long.toString((long) v) : String.format(Locale.US, "%s", v);
	}

	// ---------------------------------------------------------------- scenario list and locking

	public void setScenarioNames(List<String> names) {
		String keep = scenarioBox.getValue();
		scenarioBox.getItems().setAll(names);
		if (keep != null && names.contains(keep)) scenarioBox.setValue(keep);
	}

	/** Lock the input fields while a run is in progress. */
	public void setLocked(boolean locked) {
		for (TextField f : new TextField[] {duration, seed, minQty, maxQty, mtbf, repair}) f.setDisable(locked);
		for (TextField f : mix) f.setDisable(locked);
		for (TextField f : storage) f.setDisable(locked);
		for (TextField f : servers) f.setDisable(locked);
		arrival.setDisabled(locked);
		for (DistRow r : stationTime) r.setDisabled(locked);
		scenarioBox.setDisable(locked);
		loadButton.setDisable(locked);
		saveButton.setDisable(locked);
		deleteButton.setDisable(locked);
	}

	public void setOnSave(BiConsumer<String, SimulationConfig> c) { onSave = c; }
	public void setOnLoad(Consumer<String> c) { onLoad = c; }
	public void setOnDelete(Consumer<String> c) { onDelete = c; }
}
