package com.hitorro.luceneviewer.standalone.ui;

import com.hitorro.luceneviewer.standalone.IndexSession;
import com.hitorro.luceneviewer.standalone.LuceneViewerApp;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.function.Supplier;

public class ToolsTab {

    private final Tab tab;
    private final Supplier<IndexSession> sessionSupplier;
    private final Runnable refreshAll;

    private final Spinner<Integer> deleteDocIdSpinner = new Spinner<>(0, Integer.MAX_VALUE, 0);
    private final Spinner<Integer> maxSegmentsSpinner = new Spinner<>(1, 50, 1);
    private final TextArea logArea = new TextArea();

    public ToolsTab(Supplier<IndexSession> sessionSupplier, Runnable refreshAll) {
        this.sessionSupplier = sessionSupplier;
        this.refreshAll = refreshAll;

        VBox content = new VBox(12);
        content.setPadding(new Insets(10));

        Label title = new Label("Index Tools");
        title.setStyle("-fx-font-weight: bold;");

        // Delete section
        TitledPane deletePane = buildDeleteSection();

        // Optimize section
        TitledPane optimizePane = buildOptimizeSection();

        // Log
        Label logLabel = new Label("Log");
        logLabel.setStyle("-fx-font-weight: bold;");
        logArea.setEditable(false);
        logArea.setWrapText(true);
        logArea.setStyle("-fx-font-family: monospace; -fx-font-size: 11px;");

        content.getChildren().addAll(title, deletePane, optimizePane, logLabel, logArea);
        VBox.setVgrow(logArea, Priority.ALWAYS);

        tab = new Tab("Tools", content);
    }

    public Tab getTab() {
        return tab;
    }

    private TitledPane buildDeleteSection() {
        VBox box = new VBox(8);
        box.setPadding(new Insets(8));

        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_LEFT);
        deleteDocIdSpinner.setEditable(true);
        deleteDocIdSpinner.setPrefWidth(100);

        Button deleteBtn = new Button("Delete Document");
        deleteBtn.setStyle("-fx-base: #e74c3c;");
        deleteBtn.setOnAction(e -> deleteDocument());

        row.getChildren().addAll(new Label("docId:"), deleteDocIdSpinner, deleteBtn);

        Label warning = new Label("Best-effort Lucene internal delete. Opens an IndexWriter, commits, and refreshes.");
        warning.setStyle("-fx-text-fill: gray; -fx-font-size: 11px;");
        warning.setWrapText(true);

        box.getChildren().addAll(row, warning);

        TitledPane pane = new TitledPane("Delete Document", box);
        pane.setExpanded(true);
        return pane;
    }

    private TitledPane buildOptimizeSection() {
        VBox box = new VBox(8);
        box.setPadding(new Insets(8));

        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_LEFT);
        maxSegmentsSpinner.setEditable(true);
        maxSegmentsSpinner.setPrefWidth(80);

        Button optimizeBtn = new Button("Force Merge");
        optimizeBtn.setOnAction(e -> forceMerge());

        row.getChildren().addAll(new Label("maxSegments:"), maxSegmentsSpinner, optimizeBtn);

        Label hint = new Label("Merges index segments. This can take a long time on large indexes.");
        hint.setStyle("-fx-text-fill: gray; -fx-font-size: 11px;");
        hint.setWrapText(true);

        box.getChildren().addAll(row, hint);

        TitledPane pane = new TitledPane("Optimize (Force Merge)", box);
        pane.setExpanded(true);
        return pane;
    }

    private void deleteDocument() {
        IndexSession session = sessionSupplier.get();
        if (session == null) {
            log("No index open");
            return;
        }

        int docId = deleteDocIdSpinner.getValue();

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Delete docId " + docId + "? This is best-effort and will commit immediately.",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setTitle("Confirm Delete");
        confirm.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                log("Deleting docId " + docId + "...");
                LuceneViewerApp.runAsync(() -> {
                    try {
                        long seqNo = session.deleteDocument(docId);
                        boolean deleted = seqNo != -1;
                        Platform.runLater(() -> {
                            log("Delete docId=" + docId + " deleted=" + deleted + " seqNo=" + seqNo);
                            refreshAll.run();
                        });
                    } catch (Exception e) {
                        Platform.runLater(() -> log("Delete failed: " + e.getMessage()));
                    }
                });
            }
        });
    }

    private void forceMerge() {
        IndexSession session = sessionSupplier.get();
        if (session == null) {
            log("No index open");
            return;
        }

        int maxSegments = maxSegmentsSpinner.getValue();

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Force merge to " + maxSegments + " segment(s)? This may take a while.",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setTitle("Confirm Optimize");
        confirm.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                log("Force merging to " + maxSegments + " segments...");
                LuceneViewerApp.runAsync(() -> {
                    try {
                        session.forceMerge(maxSegments);
                        Platform.runLater(() -> {
                            log("Force merge complete (maxSegments=" + maxSegments + ")");
                            refreshAll.run();
                        });
                    } catch (Exception e) {
                        Platform.runLater(() -> log("Force merge failed: " + e.getMessage()));
                    }
                });
            }
        });
    }

    private void log(String msg) {
        logArea.appendText(msg + "\n");
    }
}
