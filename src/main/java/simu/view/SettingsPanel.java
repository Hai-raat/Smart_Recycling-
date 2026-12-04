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
		content.setPadding(new Insets(14, 14, 14, 14));
		content.getChildren().addAll(
				scenarioBlock(),
				new Separator(),
				heading("Batch arrives every (min)"), arrivalRow(),
				heading("Batch size (kg)"), batchRow(),
				labelled("Run length (min)", duration, "Simulated time. 480 min = one 8-hour shift."),
				labelled("Random seed", seed, "0 = a new random run each time. Any other number repeats the same run."),
				moreSettings());
		setContent(content);
		setFitToWidth(true);
		setHbarPolicy(ScrollBarPolicy.NEVER);
		setPrefWidth(400);
		setMinWidth(370);
		getStyleClass().add("settings");
	}

	// ---------------------------------------------------------------- building

	private static TextField field() {
		TextField t = new TextField();
		t.setPrefColumnCount(5);
		t.setMaxWidth(90);
		return t;
	}

	private static Label heading(String text) {
		Label l = new Label(text);
		l.getStyleClass().add("field-title");
		return l;
	}

	private static Label hint(String text) {
		Label l = new Label(text);
		l.getStyleClass().add("hint");
		l.setWrapText(true);
		return l;
	}

	private static GridPane grid() {
		GridPane g = new GridPane();
		g.setHgap(8);
		g.setVgap(6);
		return g;
	}

	/** A label on the left and its input on the right, with a tooltip. */
	private static HBox labelled(String label, TextField f, String tip) {
		Label l = heading(label);
		l.setMinWidth(130);
		f.setTooltip(new Tooltip(tip));
		HBox row = new HBox(8, l, f);
		row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
		return row;
	}

	private VBox scenarioBlock() {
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
		loadButton.setTooltip(new Tooltip("Put the chosen scenario's settings into the fields"));
		saveButton.setTooltip(new Tooltip("Save the current settings under a name (data/scenarios)"));
		HBox buttons = new HBox(8, loadButton, saveButton, deleteButton);
		return new VBox(6, heading("Scenario"), scenarioBox, buttons);
	}

	private HBox arrivalRow() {
		HBox row = new HBox(8, arrival.kind, arrival.mean, arrival.spread);
		row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
		return row;
	}

	private HBox batchRow() {
		minQty.setTooltip(new Tooltip("Smallest batch of waste that arrives"));
		maxQty.setTooltip(new Tooltip("Largest batch of waste that arrives"));
		HBox row = new HBox(8, minQty, new Label("to"), maxQty);
		row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
		return row;
	}

	/** Everything else, closed by default: stations, material mix, storage and breakdowns. */
	private TitledPane moreSettings() {
		VBox box = new VBox(12, stationGroup(), mixGroup(), storageGroup(), breakdownGroup());
		box.setPadding(new Insets(8, 2, 8, 2));
		TitledPane p = new TitledPane("More settings", box);
		p.setExpanded(false);
		p.setAnimated(false);
		return p;
	}

	private VBox stationGroup() {
		GridPane g = grid();
		g.add(heading("Station"), 0, 0);
		g.add(heading("Machines"), 1, 0);
		for (javafx.scene.Node n : g.getChildren()) ((Label) n).setMinWidth(Region.USE_PREF_SIZE);
		g.add(heading("Time (min): kind, mean, spread"), 2, 0, 3, 1);
		for (int i = 0; i < servers.length; i++) {
			servers[i] = field();
			servers[i].setPrefColumnCount(2);
			servers[i].setMaxWidth(44);
			servers[i].setTooltip(new Tooltip("How many batches this station can work on at the same time"));
			stationTime[i] = new DistRow();
			stationTime[i].kind.setPrefWidth(100);
			stationTime[i].mean.setMaxWidth(52);
			stationTime[i].spread.setMaxWidth(52);
			Label name = new Label(SimulationConfig.STATION_NAMES[i]);
			name.setMinWidth(Region.USE_PREF_SIZE);
			g.add(name, 0, i + 1);
			g.add(servers[i], 1, i + 1);
			g.add(stationTime[i].kind, 2, i + 1);
			g.add(stationTime[i].mean, 3, i + 1);
			g.add(stationTime[i].spread, 4, i + 1);
		}
		return new VBox(6, sectionTitle("Stations"), g,
				hint("Machines = batches handled at once (Dispatch: trucks). Each time is a random distribution."));
	}

	private VBox mixGroup() {
		GridPane g = grid();
		for (int i = 0; i < mix.length; i++) {
			mix[i] = field();
			mix[i].setTooltip(new Tooltip("Relative share; the numbers do not need to add up to 100"));
			g.add(new Label(WasteType.values()[i].getLabel()), 0, i);
			g.add(mix[i], 1, i);
		}
		return new VBox(6, sectionTitle("Material mix (relative shares)"), g);
	}

	private VBox storageGroup() {
		GridPane g = grid();
		for (int i = 0; i < storage.length; i++) {
			storage[i] = field();
			storage[i].setTooltip(new Tooltip("When full, finished batches wait in their machine"));
			g.add(new Label(WasteType.values()[i].getLabel()), 0, i);
			g.add(storage[i], 1, i);
		}
		return new VBox(6, sectionTitle("Storage size (kg)"), g);
	}

	private VBox breakdownGroup() {
		GridPane g = grid();
		g.add(new Label("Time between breakdowns (min)"), 0, 0);
		g.add(mtbf, 1, 0);
		g.add(new Label("Average repair time (min)"), 0, 1);
		g.add(repair, 1, 1);
		mtbf.setTooltip(new Tooltip("0 = no random breakdowns. Affects Sorting and the four material lines."));
		repair.setTooltip(new Tooltip("How long a broken machine stays out of use"));
		return new VBox(6, sectionTitle("Machine breakdowns"), g,
				hint("You can also click a machine in the animation to break it or repair it."));
	}

	private static Label sectionTitle(String s) {
		Label l = new Label(s);
		l.getStyleClass().add("section-title");
		return l;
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
