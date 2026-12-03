package simu.view;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import simu.model.*;

import java.util.Locale;
import java.util.function.Function;

/** Output panel: result tiles, station and storage tables, utilization chart and a live queue chart. */
public class ResultsPanel extends ScrollPane {
	private static final double LIVE_SAMPLE_EVERY_MIN = 4;
	private static final int MAX_LIVE_POINTS = 400;

	private final Label placeholder = new Label("Run a simulation to see the results here.");
	private final FlowPane tiles = new FlowPane(10, 10);
	private final TableView<StationResult> stationTable = new TableView<>();
	private final TableView<StorageResult> storageTable = new TableView<>();
	private final BarChart<String, Number> utilChart;
	private final XYChart.Series<String, Number> utilSeries = new XYChart.Series<>();
	private final LineChart<Number, Number> liveChart;
	private final XYChart.Series<Number, Number> waitingSeries = new XYChart.Series<>();
	private final XYChart.Series<Number, Number> inFacilitySeries = new XYChart.Series<>();
	private double lastSample = -1e9;
	private final Button exportButton = new Button("Export results (CSV)");

	public ResultsPanel() {
		placeholder.getStyleClass().add("hint");

		CategoryAxis cx = new CategoryAxis();
		NumberAxis cy = new NumberAxis(0, 100, 20);
		cy.setLabel("Utilization (%)");
		utilChart = new BarChart<>(cx, cy);
		utilChart.setTitle("Station utilization");
		utilChart.setLegendVisible(false);
		utilChart.setAnimated(false);
		utilChart.setPrefHeight(280);
		utilChart.getData().add(utilSeries);

		NumberAxis lx = new NumberAxis();
		lx.setLabel("Simulated time (min)");
		lx.setForceZeroInRange(true);
		NumberAxis ly = new NumberAxis();
		ly.setLabel("Batches");
		liveChart = new LineChart<>(lx, ly);
		liveChart.setTitle("Batches in the facility over time");
		liveChart.setCreateSymbols(false);
		liveChart.setAnimated(false);
		liveChart.setPrefHeight(280);
		waitingSeries.setName("Waiting in queues");
		inFacilitySeries.setName("In facility (all)");
		liveChart.getData().add(inFacilitySeries);
		liveChart.getData().add(waitingSeries);

		buildStationTable();
		buildStorageTable();
		stationTable.setPrefHeight(300);
		stationTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
		storageTable.setPrefHeight(190);
		storageTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
		stationTable.setRowFactory(tv -> new TableRow<>() {
			@Override protected void updateItem(StationResult item, boolean empty) {
				super.updateItem(item, empty);
				getStyleClass().remove("hot-row");
				if (!empty && item != null && item.getUtilization() >= 0.85) getStyleClass().add("hot-row");
			}
		});

		HBox charts = new HBox(12, liveChart, utilChart);
		HBox.setHgrow(liveChart, Priority.ALWAYS);
		HBox.setHgrow(utilChart, Priority.ALWAYS);

		Label h1 = heading("Service points"), h2 = heading("Storage areas");
		Label note = new Label("Rows in red are working at 85 % or more of their capacity: likely bottlenecks. "
				+ "\"Blocked\" = time lost because the next storage was full. \"Broken\" = time out of order.");
		note.getStyleClass().add("hint");
		note.setWrapText(true);

		exportButton.setDisable(true);
		VBox box = new VBox(12, placeholder, tiles, charts, h1, stationTable, note, h2, storageTable, exportButton);
		box.setPadding(new Insets(12));
		setContent(box);
		setFitToWidth(true);
		tiles.setVisible(false);
		tiles.setManaged(false);
	}

	private static Label heading(String s) {
		Label l = new Label(s);
		l.getStyleClass().add("section-title");
		return l;
	}

	// ---------------------------------------------------------------- tables

	private static <T> TableColumn<T, String> col(String title, Function<T, String> f) {
		TableColumn<T, String> c = new TableColumn<>(title);
		c.setCellValueFactory(cd -> new SimpleStringProperty(f.apply(cd.getValue())));
		c.setStyle("-fx-alignment: CENTER-RIGHT;");
		return c;
	}

	private void buildStationTable() {
		TableColumn<StationResult, String> name = col("Station", StationResult::getName);
		name.setStyle("-fx-alignment: CENTER-LEFT;");
		stationTable.getColumns().add(name);
		stationTable.getColumns().add(col("Capacity", s -> Integer.toString(s.getServers())));
		stationTable.getColumns().add(col("Served", s -> Integer.toString(s.getServed())));
		stationTable.getColumns().add(col("Utilization", s -> pct(s.getUtilization())));
		stationTable.getColumns().add(col("Wait (min)", s -> f1(s.getMeanWait())));
		stationTable.getColumns().add(col("Avg queue", s -> f2(s.getMeanQueueLength())));
		stationTable.getColumns().add(col("Max queue", s -> Integer.toString(s.getMaxQueue())));
		stationTable.getColumns().add(col("Blocked", s -> pct(s.getBlockedShare())));
		stationTable.getColumns().add(col("Broken", s -> pct(s.getDownShare())));
		stationTable.getColumns().add(col("Left at end", s -> Integer.toString(s.getRemaining())));
	}

	private void buildStorageTable() {
		TableColumn<StorageResult, String> name = col("Storage", StorageResult::getName);
		name.setStyle("-fx-alignment: CENTER-LEFT;");
		storageTable.getColumns().add(name);
		storageTable.getColumns().add(col("Capacity (t)", s -> f1(s.getCapacity() / 1000)));
		storageTable.getColumns().add(col("Mean (t)", s -> f1(s.getMeanLevel() / 1000)));
		storageTable.getColumns().add(col("Max (t)", s -> f1(s.getMaxLevel() / 1000)));
		storageTable.getColumns().add(col("At end (t)", s -> f1(s.getEndLevel() / 1000)));
		storageTable.getColumns().add(col("Time nearly full", s -> pct(s.getFullShare())));
	}

	private static String pct(double v) { return String.format(Locale.US, "%.0f %%", v * 100); }
	private static String f1(double v) { return String.format(Locale.US, "%.1f", v); }
	private static String f2(double v) { return String.format(Locale.US, "%.2f", v); }

	// ---------------------------------------------------------------- tiles

	private static VBox tile(String title, String value, String sub) {
		Label t = new Label(title);
		t.getStyleClass().add("tile-title");
		Label v = new Label(value);
		v.getStyleClass().add("tile-value");
		VBox box = new VBox(2, t, v);
		if (sub != null) {
			Label s = new Label(sub);
			s.getStyleClass().add("hint");
			box.getChildren().add(s);
		}
		box.setAlignment(Pos.CENTER);
		box.getStyleClass().add("tile");
		box.setPrefWidth(185);
		return box;
	}

	// ---------------------------------------------------------------- API

	/** Empty the panel. @param running true if a run is starting (live chart will be filled), false for a plain reset */
	public void clear(boolean running) {
		waitingSeries.getData().clear();
		inFacilitySeries.getData().clear();
		utilSeries.getData().clear();
		stationTable.getItems().clear();
		storageTable.getItems().clear();
		tiles.getChildren().clear();
		tiles.setVisible(false);
		tiles.setManaged(false);
		placeholder.setText(running ? "The run is in progress. The final results appear here when it has finished."
				: "Run a simulation to see the results here.");
		placeholder.setVisible(true);
		placeholder.setManaged(true);
		exportButton.setDisable(true);
		lastSample = -1e9;
	}

	/** Add a point to the live chart (called on the JavaFX thread for each new snapshot). */
	public void liveSample(FacilitySnapshot s) {
		if (s.time() < lastSample) lastSample = -1e9;
		if (s.time() - lastSample < LIVE_SAMPLE_EVERY_MIN && !s.finished()) return;
		lastSample = s.time();
		int waiting = 0;
		for (StationView v : s.stations()) waiting += v.queueLength();
		waitingSeries.getData().add(new XYChart.Data<>(s.time(), waiting));
		inFacilitySeries.getData().add(new XYChart.Data<>(s.time(), s.batchesInFacility()));
		if (waitingSeries.getData().size() > MAX_LIVE_POINTS) {
			waitingSeries.getData().remove(0);
			inFacilitySeries.getData().remove(0);
		}
	}

	public void showResults(SimulationResults r) {
		placeholder.setVisible(false);
		placeholder.setManaged(false);
		tiles.getChildren().setAll(
				tile("RECEIVED", f1(r.receivedKg / 1000) + " t", r.batchesReceived + " batches"),
				tile("DISPATCHED", f1(r.dispatchedKg / 1000) + " t", r.batchesDispatched + " batches"),
				tile("REJECTED", f1(r.rejectedKg / 1000) + " t", r.batchesRejected + " batches"),
				tile("STILL IN FACILITY", f1(r.remainingKg / 1000) + " t", r.batchesRemaining + " batches"),
				tile("RECOVERY RATE", pct(r.recoveryRate), "of received waste"),
				tile("TIME IN SYSTEM", f1(r.meanTimeInSystem) + " min", "finished batches"),
				tile("THROUGHPUT", f1(r.throughputKgPerMin) + " kg/min", "dispatched"),
				tile("BOTTLENECK", r.getBottleneck() == null ? "-" : r.getBottleneck().getName(),
						r.getBottleneck() == null ? null : pct(r.getBottleneck().getUtilization()) + " busy"));
		tiles.setVisible(true);
		tiles.setManaged(true);
		waitingSeries.getData().clear();
		inFacilitySeries.getData().clear();
		for (double[] pt : r.timeSeries) {      // full-resolution curve from the model, whatever the animation speed was
			waitingSeries.getData().add(new XYChart.Data<>(pt[0], pt[1]));
			inFacilitySeries.getData().add(new XYChart.Data<>(pt[0], pt[2]));
		}
		stationTable.getItems().setAll(r.stations);
		storageTable.getItems().setAll(r.storages);
		utilSeries.getData().clear();
		for (StationResult s : r.stations) utilSeries.getData().add(new XYChart.Data<>(s.getName(), s.getUtilization() * 100));
		exportButton.setDisable(false);
	}

	public Button getExportButton() { return exportButton; }
}
