package com.hitorro.luceneviewer.standalone.ui;

import com.hitorro.luceneviewer.standalone.IndexSession;
import com.hitorro.luceneviewer.standalone.LuceneViewerApp;
import com.hitorro.luceneviewer.standalone.core.LuceneFieldSummary;
import javafx.application.Platform;
import javafx.beans.property.*;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

public class FieldsTab {

    private final Tab tab;
    private final Supplier<IndexSession> sessionSupplier;
    private final TableView<FieldRow> table = new TableView<>();
    private final Label statusLabel = new Label();
    private final ObservableList<FieldRow> rows = FXCollections.observableArrayList();
    private List<String> fieldNames = Collections.emptyList();

    public FieldsTab(Supplier<IndexSession> sessionSupplier) {
        this.sessionSupplier = sessionSupplier;

        VBox content = new VBox(8);
        content.setPadding(new Insets(10));

        // Toolbar
        HBox toolbar = new HBox(10);
        Button refreshBtn = new Button("Refresh");
        refreshBtn.setOnAction(e -> refresh());
        toolbar.getChildren().addAll(refreshBtn, statusLabel);

        // Table
        table.setItems(rows);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<FieldRow, String> nameCol = new TableColumn<>("Name");
        nameCol.setCellValueFactory(new PropertyValueFactory<>("name"));
        nameCol.setPrefWidth(200);

        TableColumn<FieldRow, String> indexOptCol = new TableColumn<>("IndexOptions");
        indexOptCol.setCellValueFactory(new PropertyValueFactory<>("indexOptions"));
        indexOptCol.setPrefWidth(220);

        TableColumn<FieldRow, String> dvCol = new TableColumn<>("DocValues");
        dvCol.setCellValueFactory(new PropertyValueFactory<>("docValuesType"));
        dvCol.setPrefWidth(120);

        TableColumn<FieldRow, Boolean> normsCol = new TableColumn<>("Norms");
        normsCol.setCellValueFactory(new PropertyValueFactory<>("hasNorms"));
        normsCol.setPrefWidth(60);

        TableColumn<FieldRow, Boolean> tvCol = new TableColumn<>("TermVectors");
        tvCol.setCellValueFactory(new PropertyValueFactory<>("hasTermVectors"));
        tvCol.setPrefWidth(90);

        TableColumn<FieldRow, String> pointsCol = new TableColumn<>("Points");
        pointsCol.setCellValueFactory(new PropertyValueFactory<>("points"));
        pointsCol.setPrefWidth(120);

        TableColumn<FieldRow, String> vectorsCol = new TableColumn<>("Vectors");
        vectorsCol.setCellValueFactory(new PropertyValueFactory<>("vectors"));
        vectorsCol.setPrefWidth(160);

        table.getColumns().addAll(List.of(nameCol, indexOptCol, dvCol, normsCol, tvCol, pointsCol, vectorsCol));

        content.getChildren().addAll(toolbar, table);
        VBox.setVgrow(table, Priority.ALWAYS);

        tab = new Tab("Fields", content);
    }

    public Tab getTab() {
        return tab;
    }

    public List<String> getFieldNames() {
        return fieldNames;
    }

    public void refresh() {
        IndexSession session = sessionSupplier.get();
        if (session == null) {
            statusLabel.setText("No index open");
            return;
        }
        statusLabel.setText("Loading...");
        LuceneViewerApp.runAsync(() -> {
            try {
                List<LuceneFieldSummary> fields = session.listFields();
                List<FieldRow> newRows = new ArrayList<>(fields.size());
                List<String> names = new ArrayList<>(fields.size());
                for (LuceneFieldSummary f : fields) {
                    newRows.add(new FieldRow(f));
                    names.add(f.name());
                }
                Platform.runLater(() -> {
                    rows.setAll(newRows);
                    fieldNames = names;
                    statusLabel.setText(fields.size() + " fields");
                });
            } catch (Exception e) {
                Platform.runLater(() -> statusLabel.setText("Error: " + e.getMessage()));
            }
        });
    }

    public static class FieldRow {
        private final SimpleStringProperty name;
        private final SimpleStringProperty indexOptions;
        private final SimpleStringProperty docValuesType;
        private final SimpleBooleanProperty hasNorms;
        private final SimpleBooleanProperty hasTermVectors;
        private final SimpleStringProperty points;
        private final SimpleStringProperty vectors;

        public FieldRow(LuceneFieldSummary f) {
            this.name = new SimpleStringProperty(f.name());
            this.indexOptions = new SimpleStringProperty(f.indexOptions() != null ? f.indexOptions() : "-");
            this.docValuesType = new SimpleStringProperty(f.docValuesType() != null ? f.docValuesType() : "-");
            this.hasNorms = new SimpleBooleanProperty(f.hasNorms());
            this.hasTermVectors = new SimpleBooleanProperty(f.hasTermVectors());
            this.points = new SimpleStringProperty(
                    f.pointDimensionCount() > 0 ? f.pointDimensionCount() + " dims (" + f.pointNumBytes() + " bytes)" : "-");
            this.vectors = new SimpleStringProperty(
                    f.vectorDimension() > 0
                            ? f.vectorDimension() + " (" + (f.vectorEncoding() != null ? f.vectorEncoding() : "?")
                            + ", " + (f.vectorSimilarity() != null ? f.vectorSimilarity() : "?") + ")"
                            : "-");
        }

        public String getName() { return name.get(); }
        public StringProperty nameProperty() { return name; }
        public String getIndexOptions() { return indexOptions.get(); }
        public StringProperty indexOptionsProperty() { return indexOptions; }
        public String getDocValuesType() { return docValuesType.get(); }
        public StringProperty docValuesTypeProperty() { return docValuesType; }
        public boolean isHasNorms() { return hasNorms.get(); }
        public BooleanProperty hasNormsProperty() { return hasNorms; }
        public boolean isHasTermVectors() { return hasTermVectors.get(); }
        public BooleanProperty hasTermVectorsProperty() { return hasTermVectors; }
        public String getPoints() { return points.get(); }
        public StringProperty pointsProperty() { return points; }
        public String getVectors() { return vectors.get(); }
        public StringProperty vectorsProperty() { return vectors; }
    }
}
