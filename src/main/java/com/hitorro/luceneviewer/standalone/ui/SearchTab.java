package com.hitorro.luceneviewer.standalone.ui;

import com.hitorro.luceneviewer.standalone.IndexSession;
import com.hitorro.luceneviewer.standalone.LuceneViewerApp;
import com.hitorro.luceneviewer.standalone.core.LuceneSearchHit;
import com.hitorro.luceneviewer.standalone.core.LuceneSearchPage;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public class SearchTab {

    private final Tab tab;
    private final Supplier<IndexSession> sessionSupplier;

    private final TextField queryField = new TextField("*:*");
    private final TextField defaultFieldField = new TextField("content");
    private final Spinner<Integer> limitSpinner = new Spinner<>(1, 200, 20);
    private final CheckBox includeStoredCb = new CheckBox("Include stored fields");
    private final Label statusLabel = new Label();
    private final VBox resultsBox = new VBox(6);
    private String nextPageToken;

    public SearchTab(Supplier<IndexSession> sessionSupplier) {
        this.sessionSupplier = sessionSupplier;

        VBox content = new VBox(8);
        content.setPadding(new Insets(10));

        Label title = new Label("Search");
        title.setStyle("-fx-font-weight: bold;");

        // Query row
        HBox queryRow = new HBox(8);
        queryRow.setAlignment(Pos.CENTER_LEFT);
        queryField.setPrefWidth(500);
        queryField.setPromptText("Lucene query (e.g. *:* or field:value)");
        queryField.setOnAction(e -> executeSearch(null));
        queryRow.getChildren().addAll(new Label("Query:"), queryField);

        // Options row
        HBox optionsRow = new HBox(8);
        optionsRow.setAlignment(Pos.CENTER_LEFT);
        defaultFieldField.setPrefWidth(150);
        limitSpinner.setEditable(true);
        limitSpinner.setPrefWidth(80);
        optionsRow.getChildren().addAll(
                new Label("Default field:"), defaultFieldField,
                new Label("Limit:"), limitSpinner,
                includeStoredCb
        );

        // Buttons
        HBox buttons = new HBox(8);
        Button searchBtn = new Button("Search");
        searchBtn.setDefaultButton(true);
        searchBtn.setOnAction(e -> executeSearch(null));
        Button nextBtn = new Button("Next Page");
        nextBtn.setOnAction(e -> {
            if (nextPageToken != null) executeSearch(nextPageToken);
        });
        buttons.getChildren().addAll(searchBtn, nextBtn, statusLabel);

        // Results scroll
        ScrollPane scrollPane = new ScrollPane(resultsBox);
        scrollPane.setFitToWidth(true);
        resultsBox.setPadding(new Insets(4));

        content.getChildren().addAll(title, queryRow, optionsRow, buttons, scrollPane);
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        tab = new Tab("Search", content);
    }

    public Tab getTab() {
        return tab;
    }

    public void runSearch(String query, String defaultField) {
        queryField.setText(query);
        if (defaultField != null) defaultFieldField.setText(defaultField);
        nextPageToken = null;
        executeSearch(null);
    }

    private void executeSearch(String pageToken) {
        IndexSession session = sessionSupplier.get();
        if (session == null) {
            statusLabel.setText("No index open");
            return;
        }
        String q = queryField.getText().trim();
        if (q.isEmpty()) {
            statusLabel.setText("Enter a query");
            return;
        }

        String df = defaultFieldField.getText().trim();
        int limit = limitSpinner.getValue();
        boolean inclStored = includeStoredCb.isSelected();
        statusLabel.setText("Searching...");

        LuceneViewerApp.runAsync(() -> {
            try {
                LuceneSearchPage page = session.search(q, df, limit, pageToken, inclStored);
                Platform.runLater(() -> {
                    nextPageToken = page.nextPageToken();
                    statusLabel.setText("totalHits=" + page.totalHits() + "  returned=" + page.hits().size());
                    if (pageToken == null) {
                        resultsBox.getChildren().clear();
                    }
                    for (LuceneSearchHit hit : page.hits()) {
                        resultsBox.getChildren().add(buildHitNode(hit));
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> statusLabel.setText("Error: " + e.getMessage()));
            }
        });
    }

    private VBox buildHitNode(LuceneSearchHit hit) {
        VBox box = new VBox(2);
        box.setPadding(new Insets(6));
        box.setStyle("-fx-background-color: -fx-control-inner-background; -fx-background-radius: 4; -fx-border-color: -fx-box-border; -fx-border-radius: 4;");

        HBox header = new HBox(16);
        Label docIdLabel = new Label("docId=" + hit.docId());
        docIdLabel.setStyle("-fx-font-family: monospace; -fx-font-weight: bold;");
        Label scoreLabel = new Label(String.format("score=%.4f", hit.score()));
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
                            .map(SearchTab::formatValue)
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
