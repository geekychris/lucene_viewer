package com.hitorro.luceneviewer.standalone.ui;

import com.hitorro.luceneviewer.standalone.IndexSession;
import com.hitorro.luceneviewer.standalone.LuceneViewerApp;
import com.hitorro.luceneviewer.standalone.core.LuceneFieldSummary;
import com.hitorro.luceneviewer.standalone.core.LuceneSearchHit;
import com.hitorro.luceneviewer.standalone.core.LuceneSearchPage;
import com.hitorro.luceneviewer.standalone.core.OllamaClient;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public class VectorSearchTab {

    private final Tab tab;
    private final Supplier<IndexSession> sessionSupplier;
    private final Supplier<List<LuceneFieldSummary>> vectorFieldsSupplier;

    // Field selection
    private final ComboBox<String> fieldCombo = new ComboBox<>();
    private final Label fieldInfoLabel = new Label();
    private List<LuceneFieldSummary> vectorFields = List.of();

    // Input mode
    private final ToggleGroup modeGroup = new ToggleGroup();
    private final RadioButton manualRadio = new RadioButton("Manual Vector");
    private final RadioButton ollamaRadio = new RadioButton("Ollama Embedding");

    // Manual input
    private final TextArea manualVectorArea = new TextArea();

    // Ollama
    private final TextField ollamaUrlField = new TextField("http://localhost:11434");
    private final ComboBox<String> ollamaModelCombo = new ComboBox<>();
    private final TextArea ollamaTextArea = new TextArea();
    private final Label ollamaStatus = new Label();
    private final VBox ollamaPane = new VBox(6);

    // Search controls
    private final Spinner<Integer> kSpinner = new Spinner<>(1, 200, 10);
    private final CheckBox includeStoredCb = new CheckBox("Include stored fields");
    private final Label searchStatus = new Label();
    private final VBox resultsBox = new VBox(6);

    // Current vector ready for search
    private float[] currentVector;

    public VectorSearchTab(Supplier<IndexSession> sessionSupplier,
                            Supplier<List<LuceneFieldSummary>> vectorFieldsSupplier) {
        this.sessionSupplier = sessionSupplier;
        this.vectorFieldsSupplier = vectorFieldsSupplier;

        VBox content = new VBox(10);
        content.setPadding(new Insets(10));

        Label title = new Label("Vector Search (KNN)");
        title.setStyle("-fx-font-weight: bold;");

        // --- Field selection ---
        HBox fieldRow = new HBox(8);
        fieldRow.setAlignment(Pos.CENTER_LEFT);
        fieldCombo.setPrefWidth(300);
        fieldCombo.setPromptText("(select vector field)");
        fieldCombo.setOnAction(e -> onFieldSelected());
        Button refreshFieldsBtn = new Button("Refresh Fields");
        refreshFieldsBtn.setOnAction(e -> refreshVectorFields());
        fieldRow.getChildren().addAll(new Label("Vector Field:"), fieldCombo, refreshFieldsBtn, fieldInfoLabel);

        // --- Input mode toggle ---
        manualRadio.setToggleGroup(modeGroup);
        ollamaRadio.setToggleGroup(modeGroup);
        manualRadio.setSelected(true);
        HBox modeRow = new HBox(16);
        modeRow.setAlignment(Pos.CENTER_LEFT);
        modeRow.getChildren().addAll(new Label("Input:"), manualRadio, ollamaRadio);

        // --- Manual vector pane ---
        VBox manualPane = new VBox(4);
        Label manualHint = new Label("Paste float values: [0.1, -0.2, 0.3, ...] or space/comma separated");
        manualHint.setStyle("-fx-text-fill: gray; -fx-font-size: 11px;");
        manualVectorArea.setPromptText("0.1, -0.2, 0.3, ...");
        manualVectorArea.setPrefRowCount(3);
        manualVectorArea.setWrapText(true);
        manualVectorArea.setStyle("-fx-font-family: monospace; -fx-font-size: 11px;");
        manualPane.getChildren().addAll(manualHint, manualVectorArea);

        // --- Ollama pane ---
        buildOllamaPane();

        // Stack both panes, toggle visibility
        StackPane inputStack = new StackPane(manualPane, ollamaPane);
        modeGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
            boolean isOllama = newVal == ollamaRadio;
            manualPane.setVisible(!isOllama);
            manualPane.setManaged(!isOllama);
            ollamaPane.setVisible(isOllama);
            ollamaPane.setManaged(isOllama);
        });
        ollamaPane.setVisible(false);
        ollamaPane.setManaged(false);

        // --- Search controls ---
        HBox searchRow = new HBox(8);
        searchRow.setAlignment(Pos.CENTER_LEFT);
        kSpinner.setEditable(true);
        kSpinner.setPrefWidth(80);
        includeStoredCb.setSelected(true);

        Button searchBtn = new Button("Search");
        searchBtn.setOnAction(e -> executeSearch());

        searchRow.getChildren().addAll(
                new Label("k:"), kSpinner,
                includeStoredCb,
                searchBtn,
                searchStatus
        );

        // --- Results ---
        ScrollPane scrollPane = new ScrollPane(resultsBox);
        scrollPane.setFitToWidth(true);
        resultsBox.setPadding(new Insets(4));

        content.getChildren().addAll(title, fieldRow, new Separator(), modeRow, inputStack,
                new Separator(), searchRow, scrollPane);
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        tab = new Tab("Vector Search", content);
        tab.setOnSelectionChanged(e -> {
            if (tab.isSelected()) refreshVectorFields();
        });
    }

    public Tab getTab() {
        return tab;
    }

    private void buildOllamaPane() {
        HBox urlRow = new HBox(8);
        urlRow.setAlignment(Pos.CENTER_LEFT);
        ollamaUrlField.setPrefWidth(250);
        Button checkBtn = new Button("Check");
        checkBtn.setOnAction(e -> checkOllama());
        urlRow.getChildren().addAll(new Label("Ollama URL:"), ollamaUrlField, checkBtn);

        HBox modelRow = new HBox(8);
        modelRow.setAlignment(Pos.CENTER_LEFT);
        ollamaModelCombo.setPrefWidth(250);
        ollamaModelCombo.setEditable(true);
        ollamaModelCombo.setPromptText("e.g. nomic-embed-text");
        Button refreshModelsBtn = new Button("Refresh Models");
        refreshModelsBtn.setOnAction(e -> refreshOllamaModels());
        modelRow.getChildren().addAll(new Label("Model:"), ollamaModelCombo, refreshModelsBtn);

        Label textHint = new Label("Enter text to generate embedding:");
        textHint.setStyle("-fx-text-fill: gray; -fx-font-size: 11px;");
        ollamaTextArea.setPromptText("Text to embed...");
        ollamaTextArea.setPrefRowCount(3);
        ollamaTextArea.setWrapText(true);

        Button embedBtn = new Button("Generate Embedding");
        embedBtn.setOnAction(e -> generateEmbedding());

        ollamaPane.getChildren().addAll(urlRow, modelRow, textHint, ollamaTextArea, embedBtn, ollamaStatus);
    }

    private void refreshVectorFields() {
        List<LuceneFieldSummary> fields = vectorFieldsSupplier.get();
        if (fields == null) fields = List.of();
        vectorFields = fields;

        String current = fieldCombo.getValue();
        fieldCombo.setItems(FXCollections.observableArrayList(
                fields.stream()
                        .map(f -> f.name() + " (dim=" + f.vectorDimension()
                                + ", " + (f.vectorSimilarity() != null ? f.vectorSimilarity() : "?") + ")")
                        .toList()
        ));
        if (fields.isEmpty()) {
            fieldInfoLabel.setText("No vector fields in this index");
            fieldInfoLabel.setStyle("-fx-text-fill: orange;");
        } else {
            fieldInfoLabel.setText("");
            // Restore previous selection if still valid
            if (current != null && fieldCombo.getItems().contains(current)) {
                fieldCombo.setValue(current);
            }
        }
    }

    private void onFieldSelected() {
        int idx = fieldCombo.getSelectionModel().getSelectedIndex();
        if (idx >= 0 && idx < vectorFields.size()) {
            LuceneFieldSummary f = vectorFields.get(idx);
            fieldInfoLabel.setText("dim=" + f.vectorDimension()
                    + " encoding=" + (f.vectorEncoding() != null ? f.vectorEncoding() : "?")
                    + " similarity=" + (f.vectorSimilarity() != null ? f.vectorSimilarity() : "?"));
            fieldInfoLabel.setStyle("-fx-text-fill: gray;");
        }
    }

    private LuceneFieldSummary getSelectedField() {
        int idx = fieldCombo.getSelectionModel().getSelectedIndex();
        if (idx < 0 || idx >= vectorFields.size()) return null;
        return vectorFields.get(idx);
    }

    private void checkOllama() {
        ollamaStatus.setText("Checking...");
        LuceneViewerApp.runAsync(() -> {
            OllamaClient client = new OllamaClient(ollamaUrlField.getText().trim());
            boolean ok = client.isAvailable();
            Platform.runLater(() -> {
                if (ok) {
                    ollamaStatus.setText("Connected");
                    ollamaStatus.setStyle("-fx-text-fill: green;");
                    refreshOllamaModels();
                } else {
                    ollamaStatus.setText("Could not connect to Ollama at " + ollamaUrlField.getText().trim());
                    ollamaStatus.setStyle("-fx-text-fill: red;");
                }
            });
        });
    }

    private void refreshOllamaModels() {
        ollamaStatus.setText("Loading models...");
        LuceneViewerApp.runAsync(() -> {
            try {
                OllamaClient client = new OllamaClient(ollamaUrlField.getText().trim());
                List<String> models = client.listModels();
                Platform.runLater(() -> {
                    String current = ollamaModelCombo.getValue();
                    ollamaModelCombo.setItems(FXCollections.observableArrayList(models));
                    if (current != null && models.contains(current)) {
                        ollamaModelCombo.setValue(current);
                    }
                    ollamaStatus.setText(models.size() + " models available");
                    ollamaStatus.setStyle("-fx-text-fill: gray;");
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    ollamaStatus.setText("Error: " + e.getMessage());
                    ollamaStatus.setStyle("-fx-text-fill: red;");
                });
            }
        });
    }

    private void generateEmbedding() {
        String model = ollamaModelCombo.getValue();
        if (model == null || model.isBlank()) {
            ollamaStatus.setText("Select or type a model name");
            ollamaStatus.setStyle("-fx-text-fill: red;");
            return;
        }
        String text = ollamaTextArea.getText().trim();
        if (text.isEmpty()) {
            ollamaStatus.setText("Enter text to embed");
            ollamaStatus.setStyle("-fx-text-fill: red;");
            return;
        }

        ollamaStatus.setText("Generating embedding...");
        ollamaStatus.setStyle("-fx-text-fill: gray;");

        LuceneViewerApp.runAsync(() -> {
            try {
                OllamaClient client = new OllamaClient(ollamaUrlField.getText().trim());
                float[] vec = client.embed(model, text);
                Platform.runLater(() -> {
                    currentVector = vec;
                    ollamaStatus.setText("Embedding generated: " + vec.length + " dimensions");
                    ollamaStatus.setStyle("-fx-text-fill: green;");
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    ollamaStatus.setText("Embed failed: " + e.getMessage());
                    ollamaStatus.setStyle("-fx-text-fill: red;");
                });
            }
        });
    }

    private void executeSearch() {
        IndexSession session = sessionSupplier.get();
        if (session == null) {
            searchStatus.setText("No index open");
            return;
        }
        LuceneFieldSummary field = getSelectedField();
        if (field == null) {
            searchStatus.setText("Select a vector field");
            return;
        }

        // Resolve the query vector
        float[] queryVector;
        if (manualRadio.isSelected()) {
            String input = manualVectorArea.getText().trim();
            if (input.isEmpty()) {
                searchStatus.setText("Enter a vector");
                return;
            }
            try {
                queryVector = OllamaClient.parseVector(input);
            } catch (Exception e) {
                searchStatus.setText("Invalid vector: " + e.getMessage());
                return;
            }
        } else {
            if (currentVector == null) {
                searchStatus.setText("Generate an embedding first");
                return;
            }
            queryVector = currentVector;
        }

        // Validate dimension
        if (queryVector.length != field.vectorDimension()) {
            searchStatus.setText("Dimension mismatch: vector has " + queryVector.length
                    + " but field expects " + field.vectorDimension());
            return;
        }

        int k = kSpinner.getValue();
        boolean inclStored = includeStoredCb.isSelected();
        searchStatus.setText("Searching...");

        final float[] vec = queryVector;
        LuceneViewerApp.runAsync(() -> {
            try {
                LuceneSearchPage page = session.vectorSearch(field.name(), vec, k, inclStored);
                Platform.runLater(() -> {
                    searchStatus.setText("totalHits=" + page.totalHits() + "  returned=" + page.hits().size());
                    resultsBox.getChildren().clear();
                    for (LuceneSearchHit hit : page.hits()) {
                        resultsBox.getChildren().add(buildHitNode(hit));
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> searchStatus.setText("Error: " + e.getMessage()));
            }
        });
    }

    private VBox buildHitNode(LuceneSearchHit hit) {
        VBox box = new VBox(2);
        box.setPadding(new Insets(6));
        box.setStyle("-fx-background-color: -fx-control-inner-background; -fx-background-radius: 4; "
                + "-fx-border-color: -fx-box-border; -fx-border-radius: 4;");

        HBox header = new HBox(16);
        Label docIdLabel = new Label("docId=" + hit.docId());
        docIdLabel.setStyle("-fx-font-family: monospace; -fx-font-weight: bold;");
        Label scoreLabel = new Label(String.format("score=%.6f", hit.score()));
        scoreLabel.setStyle("-fx-text-fill: gray;");
        header.getChildren().addAll(docIdLabel, scoreLabel);
        box.getChildren().add(header);

        if (!hit.storedFields().isEmpty()) {
            TextArea fieldsArea = new TextArea(formatFields(hit.storedFields()));
            fieldsArea.setEditable(false);
            fieldsArea.setWrapText(true);
            fieldsArea.setStyle("-fx-font-family: monospace; -fx-font-size: 11px;");
            fieldsArea.setPrefRowCount(Math.min(8, hit.storedFields().size() + 1));
            box.getChildren().add(fieldsArea);
        } else {
            box.getChildren().add(new Label("(stored fields not included)"));
        }

        return box;
    }

    private String formatFields(Map<String, List<Object>> fields) {
        return fields.entrySet().stream()
                .map(e -> {
                    if (e.getValue().size() == 1) {
                        return e.getKey() + ": " + formatValue(e.getValue().get(0));
                    }
                    return e.getKey() + ": " + e.getValue().stream()
                            .map(VectorSearchTab::formatValue)
                            .collect(Collectors.joining(", ", "[", "]"));
                })
                .collect(Collectors.joining("\n"));
    }

    private static String formatValue(Object v) {
        if (v == null) return "null";
        String s = v.toString();
        if (s.length() > 500) return s.substring(0, 500) + "... (" + s.length() + " chars)";
        return s;
    }
}
