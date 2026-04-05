package com.hitorro.luceneviewer.standalone;

import com.hitorro.luceneviewer.standalone.core.LuceneFieldSummary;
import com.hitorro.luceneviewer.standalone.core.LuceneIndexStats;
import com.hitorro.luceneviewer.standalone.ui.*;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.*;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;

public class LuceneViewerApp extends Application {

    private static final String APP_NAME = "ViewScene";
    private static final String APP_VERSION = "1.0.0";

    private IndexSession session;
    private final Label statsLabel = new Label("No index open");
    private final Label pathLabel = new Label("—");
    private TextField pathField;
    private Stage stage;
    private TabPane tabPane;
    private Image appIcon;

    // Tabs
    private FieldsTab fieldsTab;
    private DocumentsTab documentsTab;
    private TermsTab termsTab;
    private SearchTab searchTab;
    private VectorSearchTab vectorSearchTab;
    private AnalysisTab analysisTab;
    private ToolsTab toolsTab;

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        appIcon = loadAppIcon();

        BorderPane root = new BorderPane();

        // --- Menu bar ---
        MenuBar menuBar = buildMenuBar();
        root.setTop(new VBox(menuBar, buildHeader(stage)));

        // --- Center: Tab pane ---
        tabPane = new TabPane();
        tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        fieldsTab = new FieldsTab(this::getSession);
        documentsTab = new DocumentsTab(this::getSession, this::getFieldNames, this::triggerSearch);
        termsTab = new TermsTab(this::getSession, this::getFieldNames, this::triggerSearch);
        searchTab = new SearchTab(this::getSession);
        vectorSearchTab = new VectorSearchTab(this::getSession, this::getVectorFields);
        analysisTab = new AnalysisTab();
        toolsTab = new ToolsTab(this::getSession, this::refreshAll);

        tabPane.getTabs().addAll(
                fieldsTab.getTab(),
                documentsTab.getTab(),
                termsTab.getTab(),
                searchTab.getTab(),
                vectorSearchTab.getTab(),
                analysisTab.getTab(),
                toolsTab.getTab()
        );

        root.setCenter(tabPane);

        Scene scene = new Scene(root, 1100, 750);
        stage.setTitle(APP_NAME);
        if (appIcon != null) {
            stage.getIcons().add(appIcon);
        }
        setDockIcon(stage);
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> closeSession());
        stage.show();

        // If a path was passed as argument, open it immediately
        List<String> args = getParameters().getRaw();
        String indexPath = null;
        String screenshotDir = null;
        for (int i = 0; i < args.size(); i++) {
            if ("--screenshots".equals(args.get(i)) && i + 1 < args.size()) {
                screenshotDir = args.get(++i);
            } else if (!args.get(i).startsWith("--")) {
                indexPath = args.get(i);
            }
        }
        if (indexPath != null) {
            openIndex(Path.of(indexPath));
        }
        if (screenshotDir != null) {
            final String dir = screenshotDir;
            // Delay to let the UI fully render
            new java.util.Timer().schedule(new java.util.TimerTask() {
                @Override public void run() {
                    Platform.runLater(() -> autoExportScreenshots(new File(dir)));
                }
            }, 2000);
        }
    }

    private MenuBar buildMenuBar() {
        MenuBar menuBar = new MenuBar();
        menuBar.setUseSystemMenuBar(true);

        Menu appMenu = new Menu(APP_NAME);
        MenuItem aboutItem = new MenuItem("About " + APP_NAME);
        aboutItem.setOnAction(e -> showAbout());
        appMenu.getItems().add(aboutItem);

        Menu fileMenu = new Menu("File");
        MenuItem openItem = new MenuItem("Open Index...");
        openItem.setOnAction(e -> {
            DirectoryChooser dc = new DirectoryChooser();
            dc.setTitle("Select Lucene Index Directory");
            File dir = dc.showDialog(stage);
            if (dir != null) {
                openIndex(dir.toPath());
            }
        });
        MenuItem refreshItem = new MenuItem("Refresh");
        refreshItem.setOnAction(e -> refreshAll());
        MenuItem screenshotsItem = new MenuItem("Export Screenshots...");
        screenshotsItem.setOnAction(e -> exportScreenshots());
        fileMenu.getItems().addAll(openItem, new SeparatorMenuItem(), refreshItem, new SeparatorMenuItem(), screenshotsItem);

        menuBar.getMenus().addAll(appMenu, fileMenu);
        return menuBar;
    }

    private void showAbout() {
        Alert about = new Alert(Alert.AlertType.INFORMATION);
        about.setTitle("About " + APP_NAME);
        about.setHeaderText(null);

        // Custom content with icon
        VBox content = new VBox(12);
        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(10));

        if (appIcon != null) {
            ImageView iconView = new ImageView(appIcon);
            iconView.setFitWidth(128);
            iconView.setFitHeight(128);
            iconView.setPreserveRatio(true);
            content.getChildren().add(iconView);
        }

        Label nameLabel = new Label(APP_NAME);
        nameLabel.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");

        Label versionLabel = new Label("Version " + APP_VERSION);
        versionLabel.setStyle("-fx-text-fill: gray;");

        Label descLabel = new Label("A standalone Lucene index viewer and diagnostics tool.\n"
                + "Inspect fields, documents, terms, search, vector search,\n"
                + "and experiment with analysis pipelines.");
        descLabel.setStyle("-fx-text-alignment: center;");
        descLabel.setWrapText(true);

        Label copyrightLabel = new Label("Copyright \u00A9 2026 Chris Collins");
        copyrightLabel.setStyle("-fx-font-weight: bold;");

        Label licenseLabel = new Label("MIT License");

        Hyperlink emailLink = new Hyperlink("chris@hitorro.com");
        emailLink.setOnAction(e -> {
            try {
                getHostServices().showDocument("mailto:chris@hitorro.com");
            } catch (Exception ignored) {
            }
        });

        Label techLabel = new Label("Built with Apache Lucene 9.12.0, JavaFX 21, Java 21");
        techLabel.setStyle("-fx-text-fill: gray; -fx-font-size: 11px;");

        content.getChildren().addAll(nameLabel, versionLabel, descLabel,
                new Separator(), copyrightLabel, licenseLabel, emailLink, techLabel);

        about.getDialogPane().setContent(content);
        about.getDialogPane().setPrefWidth(400);
        about.showAndWait();
    }

    private VBox buildHeader(Stage stage) {
        VBox header = new VBox(8);
        header.setPadding(new Insets(12));
        header.setStyle("-fx-background-color: -fx-background;");

        HBox row1 = new HBox(10);
        row1.setAlignment(Pos.CENTER_LEFT);

        Label titleLabel = new Label(APP_NAME);
        titleLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        Button openBtn = new Button("Open Index...");
        openBtn.setOnAction(e -> {
            DirectoryChooser dc = new DirectoryChooser();
            dc.setTitle("Select Lucene Index Directory");
            File dir = dc.showDialog(stage);
            if (dir != null) {
                openIndex(dir.toPath());
            }
        });

        pathField = new TextField();
        pathField.setPromptText("/path/to/lucene/index");
        pathField.setPrefWidth(400);
        pathField.setOnAction(e -> {
            String text = pathField.getText().trim();
            if (!text.isEmpty()) {
                openIndex(Path.of(text));
            }
        });

        Button goBtn = new Button("Go");
        goBtn.setOnAction(e -> {
            String text = pathField.getText().trim();
            if (!text.isEmpty()) {
                openIndex(Path.of(text));
            }
        });

        Button refreshBtn = new Button("Refresh");
        refreshBtn.setOnAction(e -> refreshAll());

        row1.getChildren().addAll(titleLabel, new Separator(javafx.geometry.Orientation.VERTICAL),
                openBtn, pathField, goBtn, refreshBtn);

        HBox row2 = new HBox(20);
        row2.setAlignment(Pos.CENTER_LEFT);
        row2.getChildren().addAll(
                new Label("Path:"), pathLabel,
                new Separator(javafx.geometry.Orientation.VERTICAL),
                statsLabel
        );

        header.getChildren().addAll(row1, row2);
        return header;
    }

    private void openIndex(Path path) {
        closeSession();
        try {
            session = new IndexSession(path);
            pathField.setText(path.toString());
            pathLabel.setText(path.toString());
            stage.setTitle(APP_NAME + " — " + path.getFileName());
            refreshStats();
            refreshAll();
        } catch (Throwable e) {
            session = null;
            pathField.setText(path.toString());
            pathLabel.setText("—");
            statsLabel.setText("Error: " + e.getMessage());
            showError("Failed to open index", e);
        }
    }

    private void refreshStats() {
        if (session == null) {
            statsLabel.setText("No index open");
            return;
        }
        try {
            LuceneIndexStats s = session.stats();
            statsLabel.setText("maxDoc=" + s.maxDoc() + "  numDocs=" + s.numDocs()
                    + "  deletions=" + (s.hasDeletions() ? "yes" : "no"));
        } catch (Exception e) {
            statsLabel.setText("Error: " + e.getMessage());
        }
    }

    private void refreshAll() {
        refreshStats();
        fieldsTab.refresh();
        documentsTab.refresh();
    }

    private void closeSession() {
        if (session != null) {
            try {
                session.close();
            } catch (Exception ignored) {
            }
            session = null;
        }
    }

    IndexSession getSession() {
        return session;
    }

    List<String> getFieldNames() {
        return fieldsTab.getFieldNames();
    }

    List<LuceneFieldSummary> getVectorFields() {
        if (session == null) return List.of();
        try {
            return session.getVectorFields();
        } catch (Exception e) {
            return List.of();
        }
    }

    void triggerSearch(String query, String defaultField) {
        searchTab.runSearch(query, defaultField);
        tabPane.getSelectionModel().select(searchTab.getTab());
    }

    private void autoExportScreenshots(File dir) {
        dir.mkdirs();
        doExportScreenshots(dir);
        System.err.println("Screenshots exported to " + dir.getAbsolutePath());
        Platform.exit();
    }

    private void exportScreenshots() {
        javafx.stage.DirectoryChooser dc = new javafx.stage.DirectoryChooser();
        dc.setTitle("Select folder to save screenshots");
        File dir = dc.showDialog(stage);
        if (dir == null) return;

        int count = doExportScreenshots(dir);

        Alert done = new Alert(Alert.AlertType.INFORMATION);
        done.setTitle("Screenshots Exported");
        done.setHeaderText(null);
        done.setContentText(count + " screenshots saved to " + dir.getAbsolutePath());
        done.showAndWait();
    }

    private int doExportScreenshots(File dir) {
        int originalTab = tabPane.getSelectionModel().getSelectedIndex();
        int count = tabPane.getTabs().size();

        for (int i = 0; i < count; i++) {
            Tab t = tabPane.getTabs().get(i);
            tabPane.getSelectionModel().select(i);

            // Force layout update
            tabPane.layout();
            stage.getScene().getRoot().layout();

            // Snapshot the whole scene
            WritableImage snapshot = stage.getScene().snapshot(null);
            String filename = String.format("%02d-%s.png", i + 1,
                    t.getText().toLowerCase().replace(" ", "-").replace("/", "-"));
            File outFile = new File(dir, filename);

            try {
                int w = (int) snapshot.getWidth();
                int h = (int) snapshot.getHeight();
                BufferedImage bImg = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                javafx.scene.image.PixelReader pr = snapshot.getPixelReader();
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        bImg.setRGB(x, y, pr.getArgb(x, y));
                    }
                }
                ImageIO.write(bImg, "png", outFile);
            } catch (Exception ex) {
                showError("Screenshot failed", ex);
                return i;
            }
        }

        tabPane.getSelectionModel().select(originalTab);
        return count;
    }

    public static void showError(String title, Throwable e) {
        Runnable show = () -> {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle(title);
            alert.setHeaderText(title);
            alert.setContentText(e.getMessage());
            alert.showAndWait();
        };
        if (Platform.isFxApplicationThread()) {
            show.run();
        } else {
            Platform.runLater(show);
        }
    }

    public static void runAsync(Runnable task) {
        Thread.ofVirtual().start(task);
    }

    private static Image loadAppIcon() {
        try {
            InputStream is = LuceneViewerApp.class.getResourceAsStream("/viewscene.png");
            if (is != null) {
                return new Image(is);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static void setDockIcon(Stage stage) {
        try {
            if (stage.getIcons().isEmpty()) return;
            if (java.awt.Taskbar.isTaskbarSupported()) {
                java.awt.Taskbar taskbar = java.awt.Taskbar.getTaskbar();
                if (taskbar.isSupported(java.awt.Taskbar.Feature.ICON_IMAGE)) {
                    Image fxIcon = stage.getIcons().get(0);
                    int w = (int) fxIcon.getWidth();
                    int h = (int) fxIcon.getHeight();
                    java.awt.image.BufferedImage bImg = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    javafx.scene.image.PixelReader pr = fxIcon.getPixelReader();
                    for (int y = 0; y < h; y++) {
                        for (int x = 0; x < w; x++) {
                            bImg.setRGB(x, y, pr.getArgb(x, y));
                        }
                    }
                    taskbar.setIconImage(bImg);
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
