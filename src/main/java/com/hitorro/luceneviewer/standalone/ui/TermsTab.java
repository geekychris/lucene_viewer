package com.hitorro.luceneviewer.standalone.ui;

import com.hitorro.luceneviewer.standalone.IndexSession;
import com.hitorro.luceneviewer.standalone.LuceneViewerApp;
import com.hitorro.luceneviewer.standalone.core.LuceneTermSummary;
import com.hitorro.luceneviewer.standalone.core.LuceneTermsPage;
import com.hitorro.luceneviewer.standalone.core.LuceneViewer;
import javafx.application.Platform;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

public class TermsTab {

    private final Tab tab;
    private final Supplier<IndexSession> sessionSupplier;
    private final Supplier<List<String>> fieldNamesSupplier;
    private final BiConsumer<String, String> searchTrigger;

    private final ComboBox<String> fieldCombo = new ComboBox<>();
    private final TextField afterField = new TextField();
    private final Spinner<Integer> limitSpinner = new Spinner<>(1, 5000, 200);
    private final TableView<TermRow> table = new TableView<>();
    private final ObservableList<TermRow> rows = FXCollections.observableArrayList();
    private final Label statusLabel = new Label();
    private String nextAfter;

    public TermsTab(Supplier<IndexSession> sessionSupplier,
                     Supplier<List<String>> fieldNamesSupplier,
                     BiConsumer<String, String> searchTrigger) {
        this.sessionSupplier = sessionSupplier;
        this.fieldNamesSupplier = fieldNamesSupplier;
        this.searchTrigger = searchTrigger;

        VBox content = new VBox(8);
        content.setPadding(new Insets(10));

        Label title = new Label("Term Dictionary");
        title.setStyle("-fx-font-weight: bold;");

        Label hint = new Label("Double-click a term to search for it.");
        hint.setStyle("-fx-text-fill: gray;");

        // Controls
        HBox controls = new HBox(8);
        controls.setAlignment(Pos.CENTER_LEFT);
        fieldCombo.setPrefWidth(200);
        fieldCombo.setPromptText("(select field)");
        afterField.setPromptText("after (exclusive cursor)");
        afterField.setPrefWidth(160);
        limitSpinner.setEditable(true);
        limitSpinner.setPrefWidth(80);

        Button loadBtn = new Button("Load Terms");
        loadBtn.setOnAction(e -> loadTerms());
        Button nextBtn = new Button("Next Page");
        nextBtn.setOnAction(e -> {
            if (nextAfter != null) {
                afterField.setText(nextAfter);
                loadTerms();
            }
        });

        controls.getChildren().addAll(
                new Label("Field:"), fieldCombo,
                new Label("After:"), afterField,
                new Label("Limit:"), limitSpinner,
                loadBtn, nextBtn
        );

        // Table
        table.setItems(rows);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<TermRow, String> termCol = new TableColumn<>("term");
        termCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().term()));
        termCol.setPrefWidth(300);

        TableColumn<TermRow, Integer> dfCol = new TableColumn<>("docFreq");
        dfCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().docFreq()).asObject());
        dfCol.setPrefWidth(100);

        TableColumn<TermRow, Long> ttfCol = new TableColumn<>("totalTermFreq");
        ttfCol.setCellValueFactory(c -> new SimpleLongProperty(c.getValue().totalTermFreq()).asObject());
        ttfCol.setPrefWidth(120);

        table.getColumns().addAll(List.of(termCol, dfCol, ttfCol));

        // Double-click to search
        table.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                TermRow selected = table.getSelectionModel().getSelectedItem();
                if (selected != null && fieldCombo.getValue() != null) {
                    String q = LuceneViewer.buildTermQuery(fieldCombo.getValue(), selected.term());
                    searchTrigger.accept(q, fieldCombo.getValue());
                }
            }
        });

        content.getChildren().addAll(title, hint, controls, statusLabel, table);
        VBox.setVgrow(table, Priority.ALWAYS);

        tab = new Tab("Terms", content);

        // Refresh field list when tab is selected
        tab.setOnSelectionChanged(e -> {
            if (tab.isSelected()) refreshFieldCombo();
        });
    }

    public Tab getTab() {
        return tab;
    }

    private void refreshFieldCombo() {
        List<String> names = fieldNamesSupplier.get();
        if (names != null) {
            String current = fieldCombo.getValue();
            fieldCombo.setItems(FXCollections.observableArrayList(names));
            if (current != null && names.contains(current)) {
                fieldCombo.setValue(current);
            }
        }
    }

    private void loadTerms() {
        IndexSession session = sessionSupplier.get();
        if (session == null) {
            statusLabel.setText("No index open");
            return;
        }
        String field = fieldCombo.getValue();
        if (field == null || field.isEmpty()) {
            statusLabel.setText("Select a field");
            return;
        }

        String after = afterField.getText().isBlank() ? null : afterField.getText();
        int limit = limitSpinner.getValue();
        statusLabel.setText("Loading...");

        LuceneViewerApp.runAsync(() -> {
            try {
                LuceneTermsPage page = session.listTerms(field, after, limit);
                Platform.runLater(() -> {
                    rows.setAll(page.terms().stream()
                            .map(t -> new TermRow(t.term(), t.docFreq(), t.totalTermFreq()))
                            .toList());
                    nextAfter = page.nextAfter();
                    statusLabel.setText(page.terms().size() + " terms; nextAfter="
                            + (page.nextAfter() != null ? page.nextAfter() : "(end)"));
                });
            } catch (Exception e) {
                Platform.runLater(() -> statusLabel.setText("Error: " + e.getMessage()));
            }
        });
    }

    record TermRow(String term, int docFreq, long totalTermFreq) {}
}
