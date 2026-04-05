package com.hitorro.luceneviewer.standalone.ui;

import com.hitorro.luceneviewer.standalone.IndexSession;
import com.hitorro.luceneviewer.standalone.LuceneViewerApp;
import com.hitorro.luceneviewer.standalone.core.*;
import javafx.application.Platform;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public class DocumentsTab {

    private final Tab tab;
    private final Supplier<IndexSession> sessionSupplier;
    private final Supplier<List<String>> fieldNamesSupplier;
    private final BiConsumer<String, String> searchTrigger;

    // List controls
    private final Spinner<Integer> docIdStartSpinner = new Spinner<>(0, Integer.MAX_VALUE, 0);
    private final Spinner<Integer> limitSpinner = new Spinner<>(1, 200, 20);
    private final CheckBox includeDeletedCb = new CheckBox("Include deleted");
    private final CheckBox includeStoredCb = new CheckBox("Include stored fields");
    private final TableView<DocRow> docTable = new TableView<>();
    private final ObservableList<DocRow> docRows = FXCollections.observableArrayList();
    private final Label listStatus = new Label();

    // Detail controls
    private final Spinner<Integer> detailDocIdSpinner = new Spinner<>(0, Integer.MAX_VALUE, 0);
    private final TextArea detailArea = new TextArea();

    // Doc field terms
    private final ComboBox<String> docTermsFieldCombo = new ComboBox<>();
    private final TextField docTermsAfterField = new TextField();
    private final Spinner<Integer> docTermsLimitSpinner = new Spinner<>(1, 5000, 200);
    private final TableView<TermRow> docTermsTable = new TableView<>();
    private final ObservableList<TermRow> docTermRows = FXCollections.observableArrayList();
    private final Label docTermsStatus = new Label();
    private String docTermsNextAfter;

    public DocumentsTab(Supplier<IndexSession> sessionSupplier,
                         Supplier<List<String>> fieldNamesSupplier,
                         BiConsumer<String, String> searchTrigger) {
        this.sessionSupplier = sessionSupplier;
        this.fieldNamesSupplier = fieldNamesSupplier;
        this.searchTrigger = searchTrigger;

        SplitPane splitPane = new SplitPane();
        splitPane.setDividerPositions(0.5);

        // Left: doc list
        VBox leftPane = buildDocListPane();

        // Right: doc detail + doc field terms
        VBox rightPane = buildDetailPane();

        splitPane.getItems().addAll(leftPane, rightPane);

        tab = new Tab("Documents", splitPane);
    }

    public Tab getTab() {
        return tab;
    }

    public void refresh() {
        loadDocList();
    }

    private VBox buildDocListPane() {
        VBox pane = new VBox(8);
        pane.setPadding(new Insets(10));

        Label title = new Label("Document List");
        title.setStyle("-fx-font-weight: bold;");

        docIdStartSpinner.setEditable(true);
        docIdStartSpinner.setPrefWidth(100);
        limitSpinner.setEditable(true);
        limitSpinner.setPrefWidth(80);

        HBox controls = new HBox(8);
        controls.setAlignment(Pos.CENTER_LEFT);
        controls.getChildren().addAll(
                new Label("Start:"), docIdStartSpinner,
                new Label("Limit:"), limitSpinner,
                includeDeletedCb, includeStoredCb
        );

        HBox buttons = new HBox(8);
        Button loadBtn = new Button("Load");
        loadBtn.setOnAction(e -> loadDocList());
        Button prevBtn = new Button("Prev");
        prevBtn.setOnAction(e -> {
            int newStart = Math.max(0, docIdStartSpinner.getValue() - limitSpinner.getValue());
            docIdStartSpinner.getValueFactory().setValue(newStart);
            loadDocList();
        });
        Button nextBtn = new Button("Next");
        nextBtn.setOnAction(e -> {
            docIdStartSpinner.getValueFactory().setValue(docIdStartSpinner.getValue() + limitSpinner.getValue());
            loadDocList();
        });
        buttons.getChildren().addAll(loadBtn, prevBtn, nextBtn, listStatus);

        // Table
        docTable.setItems(docRows);
        docTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<DocRow, Integer> idCol = new TableColumn<>("docId");
        idCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().docId()).asObject());
        idCol.setPrefWidth(70);

        TableColumn<DocRow, String> delCol = new TableColumn<>("deleted");
        delCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().deleted() ? "yes" : "no"));
        delCol.setPrefWidth(60);

        TableColumn<DocRow, String> fieldsCol = new TableColumn<>("storedFields");
        fieldsCol.setCellValueFactory(c -> {
            Map<String, List<Object>> sf = c.getValue().storedFields();
            if (c.getValue().deleted()) return new SimpleStringProperty("-");
            return new SimpleStringProperty(sf.isEmpty() ? "(not loaded)" : sf.size() + " fields");
        });

        docTable.getColumns().addAll(List.of(idCol, delCol, fieldsCol));

        // Double-click to load detail
        docTable.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                DocRow selected = docTable.getSelectionModel().getSelectedItem();
                if (selected != null) {
                    detailDocIdSpinner.getValueFactory().setValue(selected.docId());
                    loadDocDetail();
                }
            }
        });

        pane.getChildren().addAll(title, controls, buttons, docTable);
        VBox.setVgrow(docTable, Priority.ALWAYS);
        return pane;
    }

    private VBox buildDetailPane() {
        VBox pane = new VBox(8);
        pane.setPadding(new Insets(10));

        Label title = new Label("Document Detail");
        title.setStyle("-fx-font-weight: bold;");

        HBox detailControls = new HBox(8);
        detailControls.setAlignment(Pos.CENTER_LEFT);
        detailDocIdSpinner.setEditable(true);
        detailDocIdSpinner.setPrefWidth(100);
        Button loadDetailBtn = new Button("Load");
        loadDetailBtn.setOnAction(e -> loadDocDetail());
        detailControls.getChildren().addAll(new Label("docId:"), detailDocIdSpinner, loadDetailBtn);

        detailArea.setEditable(false);
        detailArea.setWrapText(true);
        detailArea.setPrefRowCount(12);
        detailArea.setStyle("-fx-font-family: monospace;");

        // Doc field terms section
        Label termsTitle = new Label("Doc Field Terms");
        termsTitle.setStyle("-fx-font-weight: bold;");

        HBox termsControls = new HBox(8);
        termsControls.setAlignment(Pos.CENTER_LEFT);
        docTermsFieldCombo.setPrefWidth(180);
        docTermsFieldCombo.setPromptText("(select field)");
        docTermsAfterField.setPromptText("after (cursor)");
        docTermsAfterField.setPrefWidth(120);
        docTermsLimitSpinner.setEditable(true);
        docTermsLimitSpinner.setPrefWidth(80);

        Button loadTermsBtn = new Button("Load");
        loadTermsBtn.setOnAction(e -> loadDocFieldTerms(null));
        Button nextTermsBtn = new Button("Next");
        nextTermsBtn.setOnAction(e -> {
            if (docTermsNextAfter != null) {
                docTermsAfterField.setText(docTermsNextAfter);
                loadDocFieldTerms(docTermsNextAfter);
            }
        });
        termsControls.getChildren().addAll(
                new Label("Field:"), docTermsFieldCombo,
                new Label("After:"), docTermsAfterField,
                new Label("Limit:"), docTermsLimitSpinner,
                loadTermsBtn, nextTermsBtn
        );

        // Doc terms table
        docTermsTable.setItems(docTermRows);
        docTermsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        docTermsTable.setPrefHeight(200);

        TableColumn<TermRow, String> termCol = new TableColumn<>("term");
        termCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().term()));
        termCol.setPrefWidth(250);

        TableColumn<TermRow, String> freqCol = new TableColumn<>("freq");
        freqCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().freq())));
        freqCol.setPrefWidth(80);

        docTermsTable.getColumns().addAll(List.of(termCol, freqCol));

        // Click term to search
        docTermsTable.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                TermRow selected = docTermsTable.getSelectionModel().getSelectedItem();
                if (selected != null && docTermsFieldCombo.getValue() != null) {
                    String q = LuceneViewer.buildTermQuery(docTermsFieldCombo.getValue(), selected.term());
                    searchTrigger.accept(q, docTermsFieldCombo.getValue());
                }
            }
        });

        pane.getChildren().addAll(title, detailControls, detailArea,
                new Separator(), termsTitle, termsControls, docTermsStatus, docTermsTable);
        VBox.setVgrow(detailArea, Priority.SOMETIMES);
        VBox.setVgrow(docTermsTable, Priority.ALWAYS);
        return pane;
    }

    private void loadDocList() {
        IndexSession session = sessionSupplier.get();
        if (session == null) {
            listStatus.setText("No index open");
            return;
        }
        listStatus.setText("Loading...");
        int start = docIdStartSpinner.getValue();
        int limit = limitSpinner.getValue();
        boolean inclDel = includeDeletedCb.isSelected();
        boolean inclStored = includeStoredCb.isSelected();

        LuceneViewerApp.runAsync(() -> {
            try {
                List<LuceneStoredDocument> docs = session.listDocuments(start, limit, inclStored, inclDel);
                Platform.runLater(() -> {
                    docRows.setAll(docs.stream().map(d -> new DocRow(d.docId(), d.deleted(), d.storedFields())).toList());
                    listStatus.setText(docs.size() + " docs loaded");
                    refreshFieldCombo();
                });
            } catch (Exception e) {
                Platform.runLater(() -> listStatus.setText("Error: " + e.getMessage()));
            }
        });
    }

    private void loadDocDetail() {
        IndexSession session = sessionSupplier.get();
        if (session == null) return;

        int docId = detailDocIdSpinner.getValue();
        LuceneViewerApp.runAsync(() -> {
            try {
                LuceneStoredDocument doc = session.getStoredDocument(docId);
                String text = formatStoredFields(doc);
                Platform.runLater(() -> detailArea.setText(text));
            } catch (Exception e) {
                Platform.runLater(() -> detailArea.setText("Error: " + e.getMessage()));
            }
        });
    }

    private void loadDocFieldTerms(String afterOverride) {
        IndexSession session = sessionSupplier.get();
        if (session == null) return;
        String field = docTermsFieldCombo.getValue();
        if (field == null || field.isEmpty()) {
            docTermsStatus.setText("Select a field");
            return;
        }

        int docId = detailDocIdSpinner.getValue();
        String after = afterOverride != null ? afterOverride :
                (docTermsAfterField.getText().isBlank() ? null : docTermsAfterField.getText());
        int limit = docTermsLimitSpinner.getValue();

        docTermsStatus.setText("Loading...");
        LuceneViewerApp.runAsync(() -> {
            try {
                // Get stored fields for fallback analysis
                LuceneStoredDocument doc = session.getStoredDocument(docId);
                LuceneDocFieldTermsPage page = session.listDocFieldTerms(docId, field, after, limit, doc.storedFields());
                Platform.runLater(() -> {
                    docTermRows.setAll(page.terms().stream().map(t -> new TermRow(t.term(), t.freq())).toList());
                    docTermsNextAfter = page.nextAfter();
                    String msg = "source=" + page.source() + "  " + page.terms().size() + " terms";
                    if (page.message() != null) msg += "  " + page.message();
                    docTermsStatus.setText(msg);
                });
            } catch (Exception e) {
                Platform.runLater(() -> docTermsStatus.setText("Error: " + e.getMessage()));
            }
        });
    }

    private void refreshFieldCombo() {
        List<String> names = fieldNamesSupplier.get();
        if (names != null) {
            docTermsFieldCombo.setItems(FXCollections.observableArrayList(names));
        }
    }

    private String formatStoredFields(LuceneStoredDocument doc) {
        StringBuilder sb = new StringBuilder();
        sb.append("docId: ").append(doc.docId()).append('\n');
        sb.append("deleted: ").append(doc.deleted()).append('\n');
        if (doc.storedFields().isEmpty()) {
            sb.append("(no stored fields)");
        } else {
            sb.append("storedFields:\n");
            for (Map.Entry<String, List<Object>> entry : doc.storedFields().entrySet()) {
                sb.append("  ").append(entry.getKey()).append(": ");
                if (entry.getValue().size() == 1) {
                    sb.append(formatValue(entry.getValue().get(0)));
                } else {
                    sb.append(entry.getValue().stream()
                            .map(DocumentsTab::formatValue)
                            .collect(Collectors.joining(", ", "[", "]")));
                }
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    private static String formatValue(Object v) {
        if (v == null) return "null";
        if (v instanceof String s && s.length() > 500) {
            return s.substring(0, 500) + "... (" + s.length() + " chars)";
        }
        return v.toString();
    }

    record DocRow(int docId, boolean deleted, Map<String, List<Object>> storedFields) {}
    record TermRow(String term, long freq) {}
}
