package simu.view;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import simu.persistence.RunRecord;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** "Past runs" section of the results page: every finished run (read from the run-history file), for comparing scenarios. */
public class HistoryPanel extends VBox {
	private final TableView<RunRecord> table = new TableView<>();
	private final Button clearButton = new Button("Clear history");

	public HistoryPanel() {
		table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
		table.setPlaceholder(new Label("No runs yet. Every finished run is added here."));
		add("Time", r -> r.timestamp(), false);
		add("Scenario", r -> r.scenario(), false);
		add("Duration (min)", r -> String.format(Locale.US, "%.0f", r.durationMin()), true);
		add("Batches", r -> Integer.toString(r.batchesReceived()), true);
		add("Received (t)", r -> t(r.receivedKg()), true);
		add("Dispatched (t)", r -> t(r.dispatchedKg()), true);
		add("Rejected (t)", r -> t(r.rejectedKg()), true);
		add("Recovery", r -> String.format(Locale.US, "%.1f %%", r.recoveryRate() * 100), true);
		add("Mean time in system (min)", r -> String.format(Locale.US, "%.1f", r.meanTimeInSystem()), true);
		add("Bottleneck", r -> r.bottleneck() + " (" + Math.round(r.bottleneckUtilization() * 100) + " %)", false);

		Label title = new Label("Past runs");
		title.getStyleClass().add("section-title");
		Label note = new Label("Every finished run is saved in data/run_history.csv, so you can compare scenarios here or in a spreadsheet.");
		note.getStyleClass().add("hint");
		note.setWrapText(true);
		table.setPrefHeight(220);
		setSpacing(8);
		setPadding(new Insets(8, 0, 0, 0));
		getChildren().addAll(title, note, table, clearButton);
	}

	private void add(String title, Function<RunRecord, String> f, boolean right) {
		TableColumn<RunRecord, String> c = new TableColumn<>(title);
		c.setCellValueFactory(cd -> new SimpleStringProperty(f.apply(cd.getValue())));
		if (right) c.setStyle("-fx-alignment: CENTER-RIGHT;");
		table.getColumns().add(c);
	}

	private static String t(double kg) { return String.format(Locale.US, "%.1f", kg / 1000); }

	public void show(List<RunRecord> list) {
		table.getItems().setAll(list);
		if (!list.isEmpty()) table.scrollTo(list.size() - 1);
	}

	public Button getClearButton() { return clearButton; }
}
