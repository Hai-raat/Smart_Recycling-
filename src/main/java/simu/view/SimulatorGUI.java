package simu.view;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import simu.controller.AppPaths;
import simu.controller.ISimulatorUI;
import simu.controller.RunState;
import simu.controller.SimulationRunner;
import simu.controller.SimulatorController;
import simu.model.FacilitySnapshot;
import simu.model.SimulationConfig;
import simu.model.SimulationResults;
import simu.persistence.CsvRunHistory;
import simu.persistence.FileScenarioRepository;
import simu.persistence.RunRecord;

import java.io.File;
import java.util.List;
import java.util.Locale;

/**
 * The view of the MVC structure (JavaFX). It builds the window, forwards the user's actions to the
 * {@link SimulatorController} and shows whatever the controller sends back through {@link ISimulatorUI}.
 * It contains no simulation logic.
 */
public class SimulatorGUI extends Application implements ISimulatorUI {
	private static final double[] SPEEDS = {0.25, 0.5, 1, 2, 4, 8, 16, SimulationRunner.MAX_SPEED};
	private static final String[] SPEED_LABELS = {"0.25x", "0.5x", "1x", "2x", "4x", "8x", "16x", "Max"};
	private static final int DEFAULT_SPEED_INDEX = 3;

	private SimulatorController controller;
	private final SettingsPanel settings = new SettingsPanel();
	private final FacilityView facility = new FacilityView();
	private final HistoryPanel history = new HistoryPanel();
	private final ResultsPanel results = new ResultsPanel(history);
	private final TabPane tabs = new TabPane();
	private Tab facilityTab, resultsTab;

	private final Button startButton = new Button("Start");
	private final Button pauseButton = new Button("Pause");
	private final Button stepButton = new Button("Step");
	private final Button resetButton = new Button("Reset");
	private final Button helpButton = new Button("Help");
	private final Slider speedSlider = new Slider(0, SPEEDS.length - 1, DEFAULT_SPEED_INDEX);
	private final Label speedLabel = new Label(SPEED_LABELS[DEFAULT_SPEED_INDEX]);
	private final Label clockLabel = new Label("Time --:--");
	private final ProgressBar progress = new ProgressBar(0);
	private final Label statusLabel = new Label("Ready. Choose a scenario or change the settings, then press Start.");
	private RunState state = RunState.IDLE;
	private double lastDuration = 480;

	@Override
	public void start(Stage stage) {
		controller = new SimulatorController(this,
				new FileScenarioRepository(AppPaths.scenarioFolder()), new CsvRunHistory(AppPaths.historyFile()));

		BorderPane root = new BorderPane();
		root.setTop(buildHeader());
		root.setLeft(settings);
		root.setCenter(buildTabs());
		root.setBottom(buildStatusBar());

		wire(stage);

		Scene scene = new Scene(root, 1280, 800);
		var css = getClass().getResource("/style.css");
		if (css != null) scene.getStylesheets().add(css.toExternalForm());
		scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
			javafx.scene.Node f = scene.getFocusOwner();
			boolean typing = f instanceof TextInputControl || f instanceof ButtonBase || f instanceof ComboBoxBase;
			if (e.getCode() == KeyCode.SPACE && !typing) {
				onPauseOrResume();
				e.consume();
			}
		});

		stage.setTitle("Smart Recycling Facility Simulator");
		stage.setMinWidth(1000);
		stage.setMinHeight(660);
		stage.setScene(scene);
		stage.setOnCloseRequest(e -> { controller.reset(); facility.stop(); });
		stage.show();

		facility.start();
		controller.init();
		setRunState(RunState.IDLE);
	}

	// ---------------------------------------------------------------- building the window

	private HBox buildHeader() {
		Label title = new Label("♻ Smart Recycling");
		title.getStyleClass().add("app-title");
		title.setTooltip(new Tooltip("Smart Recycling Facility Simulator: see how waste flows through a facility and find the bottleneck"));
		title.setMinWidth(Region.USE_PREF_SIZE);

		startButton.getStyleClass().add("primary");
		for (Button b : new Button[] {startButton, pauseButton, stepButton, resetButton, helpButton})
			b.setMinWidth(Region.USE_PREF_SIZE);          // never shorten a button text to "..."
		startButton.setTooltip(new Tooltip("Start a new simulation run with the current settings"));
		pauseButton.setTooltip(new Tooltip("Pause or resume the run (Space bar)"));
		stepButton.setTooltip(new Tooltip("Go forward to the next event, one at a time"));
		resetButton.setTooltip(new Tooltip("Stop the run and clear the animation"));

		speedSlider.setMajorTickUnit(1);
		speedSlider.setMinorTickCount(0);
		speedSlider.setSnapToTicks(true);
		speedSlider.setShowTickMarks(true);
		speedSlider.setPrefWidth(130);
		speedSlider.setTooltip(new Tooltip("How fast the simulation is shown. Max = as fast as possible."));
		Label speedTitle = new Label("Speed");
		speedLabel.setMinWidth(40);
		speedLabel.setStyle("-fx-font-weight: bold;");

		progress.setPrefWidth(130);
		clockLabel.setStyle("-fx-font-weight: bold;");
		clockLabel.setMinWidth(Region.USE_PREF_SIZE);
		speedTitle.setMinWidth(Region.USE_PREF_SIZE);

		Region spacer = new Region();
		HBox.setHgrow(spacer, Priority.ALWAYS);
		HBox bar = new HBox(10, title, new Separator(javafx.geometry.Orientation.VERTICAL),
				startButton, pauseButton, stepButton, resetButton,
				new Separator(javafx.geometry.Orientation.VERTICAL), speedTitle, speedSlider, speedLabel,
				new Separator(javafx.geometry.Orientation.VERTICAL), clockLabel, progress, spacer, helpButton);
		bar.setAlignment(Pos.CENTER_LEFT);
		bar.setPadding(new Insets(10, 14, 10, 14));
		bar.getStyleClass().add("header");
		return bar;
	}

	private TabPane buildTabs() {
		facilityTab = new Tab("Facility", facility);
		resultsTab = new Tab("Results", results);
		for (Tab t : new Tab[] {facilityTab, resultsTab}) t.setClosable(false);
		tabs.getTabs().addAll(facilityTab, resultsTab);
		facility.setPadding(new Insets(10));
		resultsTab.setOnSelectionChanged(e -> { if (resultsTab.isSelected()) resultsTab.setText("Results"); });
		return tabs;
	}

	private HBox buildStatusBar() {
		statusLabel.setWrapText(true);
		HBox bar = new HBox(statusLabel);
		bar.setPadding(new Insets(6, 14, 6, 14));
		bar.getStyleClass().add("statusbar");
		return bar;
	}

	// ---------------------------------------------------------------- user actions (view -> controller)

	private void wire(Stage stage) {
		startButton.setOnAction(e -> onStart());
		pauseButton.setOnAction(e -> onPauseOrResume());
		stepButton.setOnAction(e -> controller.step());
		resetButton.setOnAction(e -> onReset());
		helpButton.setOnAction(e -> showHelp());
		speedSlider.valueProperty().addListener((o, a, b) -> {
			int i = (int) Math.round(b.doubleValue());
			speedLabel.setText(SPEED_LABELS[i]);
			controller.setSpeed(SPEEDS[i]);
			facility.setSpeed(SPEEDS[i]);
		});
		controller.setSpeed(SPEEDS[DEFAULT_SPEED_INDEX]);
		facility.setSpeed(SPEEDS[DEFAULT_SPEED_INDEX]);

		facility.setOnMachineClicked(controller::toggleBreakdown);
		facility.setOnSnapshot(this::onSnapshot);

		settings.setOnSave(controller::saveScenario);
		settings.setOnLoad(controller::loadScenario);
		settings.setOnDelete(controller::deleteScenario);

		history.getClearButton().setOnAction(e -> controller.clearHistory());
		results.getExportButton().setOnAction(e -> {
			FileChooser fc = new FileChooser();
			fc.setTitle("Export results");
			fc.setInitialFileName("simulation_results.csv");
			fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV files", "*.csv"));
			File f = fc.showSaveDialog(stage);
			if (f != null) controller.exportResults(f.toPath());
		});
	}

	private void onStart() {
		SimulationConfig config;
		try {
			config = settings.readConfig();
			config.validate();
		} catch (IllegalArgumentException ex) {
			showError(ex.getMessage());
			return;
		}
		lastDuration = config.getDuration();
		facility.clear();
		results.clear(true);
		progress.setProgress(0);
		tabs.getSelectionModel().select(facilityTab);
		setStatus("Running...", false);
		controller.start(config);
	}

	private void onPauseOrResume() {
		if (state == RunState.RUNNING) controller.pause();
		else if (state == RunState.PAUSED) controller.resume();
	}

	private void onReset() {
		controller.reset();
		facility.clear();
		results.clear(false);
		progress.setProgress(0);
		clockLabel.setText("Time --:--");
		setStatus("Reset. Press Start to run again.", false);
	}

	private void showHelp() {
		Alert a = new Alert(Alert.AlertType.INFORMATION);
		a.setTitle("How to use the simulator");
		a.setHeaderText("Smart Recycling Facility Simulator");
		TextArea t = new TextArea(
				"1. Press Start. The default settings work, or pick a scenario on the left and press Load.\n\n"
				+ "2. Watch the Facility tab. Each circle is a station and the number inside is how many batches are "
				+ "waiting there. The ring shows what it is doing: green working, grey idle, orange waiting because its "
				+ "storage is full, red broken. Coloured dots are batches of waste moving between stations "
				+ "(blue plastic, yellow paper, green glass, grey metal, red contaminated). The small tanks show how full each storage is.\n\n"
				+ "3. While it runs you can pause / resume (Space bar), step one event at a time, change the speed, "
				+ "or click Sorting or a material line to break it down or repair it.\n\n"
				+ "4. When the run ends, open the Results tab: summary, charts, a table per station (red rows are the "
				+ "bottlenecks), all past runs for comparison, and Export to CSV.\n\n"
				+ "5. Change settings on the left. The most used ones are always visible; open \"More settings\" for the "
				+ "stations, material mix, storage sizes and breakdowns. Save as... keeps them as a scenario.\n\n"
				+ "Tip: set the random seed to a number other than 0 to repeat exactly the same run.");
		t.setWrapText(true);
		t.setEditable(false);
		t.setPrefSize(560, 360);
		a.getDialogPane().setContent(t);
		a.showAndWait();
	}

	// ---------------------------------------------------------------- controller -> view (ISimulatorUI)

	/** Called on the JavaFX thread for every new snapshot. */
	private void onSnapshot(FacilitySnapshot s) {
		clockLabel.setText(String.format(Locale.US, "Time %s  (%.0f of %.0f min)", clock(s.time()), s.time(), s.duration()));
		progress.setProgress(s.duration() == 0 ? 0 : Math.min(1, s.time() / s.duration()));
		results.liveSample(s);
	}

	/** Shift starts at 06:00. */
	private static String clock(double minutes) {
		int m = (int) minutes;
		return String.format(Locale.US, "%02d:%02d", (6 + m / 60) % 24, m % 60);
	}

	@Override
	public void showConfig(SimulationConfig config) { runFx(() -> settings.showConfig(config)); }

	@Override
	public void showScenarioNames(List<String> names) { runFx(() -> settings.setScenarioNames(names)); }

	@Override
	public void showSnapshot(FacilitySnapshot snapshot) { facility.update(snapshot); }   // thread-safe hand-over

	@Override
	public void showResults(SimulationResults r) {
		runFx(() -> {
			results.showResults(r);
			if (!resultsTab.isSelected()) resultsTab.setText("Results (new)");
			setStatus(String.format(Locale.US, "Run finished: %.1f t received, %.1f t recovered (%.0f %%). "
					+ "Open the Results tab for details.", r.receivedKg / 1000, r.dispatchedKg / 1000, r.recoveryRate * 100), false);
		});
	}

	@Override
	public void showHistory(List<RunRecord> list) { runFx(() -> history.show(list)); }

	@Override
	public void setRunState(RunState s) {
		runFx(() -> {
			state = s;
			boolean active = s == RunState.RUNNING || s == RunState.PAUSED;
			startButton.setDisable(active);
			startButton.setText(s == RunState.FINISHED ? "Run again" : "Start");
			pauseButton.setDisable(!active);
			pauseButton.setText(s == RunState.PAUSED ? "Resume" : "Pause");
			stepButton.setDisable(!active);
			resetButton.setDisable(s == RunState.IDLE);
			settings.setLocked(active);
			if (s == RunState.PAUSED) setStatus("Paused. Press Resume, or Step to go forward one event.", false);
			else if (s == RunState.RUNNING && statusLabel.getText().startsWith("Paused")) setStatus("Running...", false);
		});
	}

	@Override
	public void showError(String message) { runFx(() -> setStatus(message, true)); }

	@Override
	public void showMessage(String message) { runFx(() -> setStatus(message, false)); }

	private void setStatus(String text, boolean error) {
		statusLabel.setText(text);
		statusLabel.getStyleClass().remove("status-error");
		if (error) statusLabel.getStyleClass().add("status-error");
	}

	private static void runFx(Runnable r) {
		if (Platform.isFxApplicationThread()) r.run(); else Platform.runLater(r);
	}
}
