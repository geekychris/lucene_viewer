package com.hitorro.luceneviewer.standalone.ui;

import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import org.apache.lucene.analysis.CharArraySet;
import org.apache.lucene.analysis.LowerCaseFilter;
import org.apache.lucene.analysis.StopFilter;
import org.apache.lucene.analysis.TokenFilter;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.Tokenizer;
import org.apache.lucene.analysis.charfilter.HTMLStripCharFilter;
import org.apache.lucene.analysis.cjk.CJKBigramFilter;
import org.apache.lucene.analysis.cjk.CJKWidthCharFilter;
import org.apache.lucene.analysis.cjk.CJKWidthFilter;
import org.apache.lucene.analysis.core.*;
import org.apache.lucene.analysis.de.*;
import org.apache.lucene.analysis.el.GreekLowerCaseFilter;
import org.apache.lucene.analysis.en.EnglishAnalyzer;
import org.apache.lucene.analysis.en.EnglishMinimalStemFilter;
import org.apache.lucene.analysis.en.EnglishPossessiveFilter;
import org.apache.lucene.analysis.en.KStemFilter;
import org.apache.lucene.analysis.en.PorterStemFilter;
import org.apache.lucene.analysis.es.SpanishLightStemFilter;
import org.apache.lucene.analysis.eu.BasqueAnalyzer;
import org.apache.lucene.analysis.fr.FrenchAnalyzer;
import org.apache.lucene.analysis.fr.FrenchLightStemFilter;
import org.apache.lucene.analysis.it.ItalianAnalyzer;
import org.apache.lucene.analysis.it.ItalianLightStemFilter;
import org.apache.lucene.analysis.ja.JapaneseTokenizer;
import org.apache.lucene.analysis.ja.JapaneseBaseFormFilter;
import org.apache.lucene.analysis.ja.JapaneseKatakanaStemFilter;
import org.apache.lucene.analysis.ja.JapaneseReadingFormFilter;
import org.apache.lucene.analysis.ja.JapanesePartOfSpeechStopFilter;
import org.apache.lucene.analysis.ko.KoreanTokenizer;
import org.apache.lucene.analysis.ko.KoreanReadingFormFilter;
import org.apache.lucene.analysis.ko.KoreanPartOfSpeechStopFilter;
import org.apache.lucene.analysis.miscellaneous.*;
import org.apache.lucene.analysis.ngram.EdgeNGramTokenFilter;
import org.apache.lucene.analysis.ngram.NGramTokenFilter;
import org.apache.lucene.analysis.nl.DutchAnalyzer;
import org.apache.lucene.analysis.no.NorwegianLightStemFilter;
import org.apache.lucene.analysis.no.NorwegianMinimalStemFilter;
import org.apache.lucene.analysis.pattern.PatternReplaceCharFilter;
import org.apache.lucene.analysis.pt.PortugueseLightStemFilter;
import org.apache.lucene.analysis.reverse.ReverseStringFilter;
import org.apache.lucene.analysis.ro.RomanianAnalyzer;
import org.apache.lucene.analysis.ru.RussianAnalyzer;
import org.apache.lucene.analysis.ru.RussianLightStemFilter;
import org.apache.lucene.analysis.shingle.ShingleFilter;
import org.apache.lucene.analysis.snowball.SnowballFilter;
import org.apache.lucene.analysis.standard.StandardTokenizer;
import org.apache.lucene.analysis.sv.SwedishLightStemFilter;
import org.apache.lucene.analysis.synonym.SynonymGraphFilter;
import org.apache.lucene.analysis.synonym.SynonymMap;
import org.apache.lucene.analysis.th.ThaiTokenizer;
import org.apache.lucene.analysis.tr.TurkishLowerCaseFilter;
import org.apache.lucene.analysis.util.ElisionFilter;
import org.apache.lucene.analysis.tokenattributes.*;
import org.apache.lucene.util.CharsRef;

import java.io.Reader;
import java.io.StringReader;
import java.text.ParseException;
import java.util.*;
import java.util.regex.Pattern;

public class AnalysisTab {

    private final Tab tab;

    // Pipeline components
    private final ObservableList<String> charFilterList = FXCollections.observableArrayList();
    private final ListView<String> charFilterListView = new ListView<>(charFilterList);
    private final ComboBox<String> tokenizerCombo = new ComboBox<>();
    private final ObservableList<String> tokenFilterList = FXCollections.observableArrayList();
    private final ListView<String> tokenFilterListView = new ListView<>(tokenFilterList);

    // Synonym rules
    private final TextArea synonymArea = new TextArea();

    // Input / output
    private final TextArea inputArea = new TextArea();
    private final TableView<TokenRow> outputTable = new TableView<>();
    private final ObservableList<TokenRow> outputRows = FXCollections.observableArrayList();
    private final Label statusLabel = new Label();

    // Preset analyzers
    private final ComboBox<String> presetCombo = new ComboBox<>();

    // Grouped components: group name -> items (LinkedHashMap preserves insertion order)
    private static final List<String> CHAR_FILTERS = List.of(
            "HTMLStrip", "PatternReplace (strip punctuation)", "CJKWidth", "Persian"
    );

    private static final LinkedHashMap<String, List<String>> TOKENIZER_GROUPS = new LinkedHashMap<>();
    static {
        TOKENIZER_GROUPS.put("General", List.of("Standard", "Whitespace", "UnicodeWhitespace", "Keyword", "Letter", "Classic"));
        TOKENIZER_GROUPS.put("Japanese", List.of("Japanese (Kuromoji - Normal)", "Japanese (Kuromoji - Search)", "Japanese (Kuromoji - Extended)"));
        TOKENIZER_GROUPS.put("Korean", List.of("Korean (Nori)"));
        TOKENIZER_GROUPS.put("Chinese", List.of("SmartChinese"));
        TOKENIZER_GROUPS.put("Thai", List.of("Thai"));
        TOKENIZER_GROUPS.put("ICU (Unicode)", List.of("ICU"));
    }

    private static final LinkedHashMap<String, List<String>> FILTER_GROUPS = new LinkedHashMap<>();
    static {
        FILTER_GROUPS.put("General", List.of("LowerCase", "UpperCase", "ASCIIFolding", "Trim",
                "DecimalDigit", "KeywordRepeat", "FlattenGraph", "RemoveDuplicates", "ReverseString", "WordDelimiterGraph"));
        FILTER_GROUPS.put("Length / Truncate", List.of("Length (2-50)", "Length (3-25)", "Truncate (10)", "Truncate (20)", "Truncate (50)"));
        FILTER_GROUPS.put("NGram / Shingle", List.of("EdgeNGram (1-3)", "EdgeNGram (2-5)", "NGram (1-3)", "NGram (2-4)", "Shingle (2)", "Shingle (2-3)"));
        FILTER_GROUPS.put("English", List.of("EnglishPossessive", "PorterStem", "KStem", "EnglishMinimalStem", "Stop (English)", "Snowball (English)"));
        FILTER_GROUPS.put("German", List.of("GermanNormalization", "GermanStem", "GermanLightStem", "GermanMinimalStem", "Stop (German)", "Snowball (German)"));
        FILTER_GROUPS.put("French", List.of("Elision (French)", "FrenchLightStem", "Stop (French)", "Snowball (French)"));
        FILTER_GROUPS.put("Italian", List.of("Elision (Italian)", "ItalianLightStem", "Stop (Italian)", "Snowball (Italian)"));
        FILTER_GROUPS.put("Spanish", List.of("SpanishLightStem", "Stop (Spanish)", "Snowball (Spanish)"));
        FILTER_GROUPS.put("Portuguese", List.of("Elision (Portuguese)", "PortugueseLightStem", "Stop (Portuguese)", "Snowball (Portuguese)"));
        FILTER_GROUPS.put("Catalan", List.of("Elision (Catalan)", "Snowball (Catalan)"));
        FILTER_GROUPS.put("Dutch", List.of("Stop (Dutch)", "Snowball (Dutch)"));
        FILTER_GROUPS.put("Scandinavian", List.of("ScandinavianFolding", "ScandinavianNormalization",
                "SwedishLightStem", "NorwegianLightStem", "NorwegianMinimalStem",
                "Snowball (Swedish)", "Snowball (Norwegian)", "Snowball (Danish)", "Snowball (Finnish)"));
        FILTER_GROUPS.put("Russian", List.of("RussianLightStem", "Stop (Russian)", "Snowball (Russian)"));
        FILTER_GROUPS.put("Turkish", List.of("TurkishLowerCase", "Snowball (Turkish)"));
        FILTER_GROUPS.put("Greek", List.of("GreekLowerCase", "Snowball (Greek)"));
        FILTER_GROUPS.put("Other European", List.of("Snowball (Romanian)", "Snowball (Hungarian)", "Snowball (Czech)",
                "Snowball (Irish)", "Snowball (Basque)", "Snowball (Armenian)", "Snowball (Lithuanian)", "Snowball (Estonian)"));
        FILTER_GROUPS.put("CJK", List.of("CJKBigram", "CJKWidth"));
        FILTER_GROUPS.put("Japanese", List.of("JapaneseBaseForm", "JapaneseKatakanaStem",
                "JapaneseReadingForm (Katakana)", "JapaneseReadingForm (Romaji)", "JapanesePOSStop"));
        FILTER_GROUPS.put("Korean", List.of("KoreanReadingForm", "KoreanPOSStop"));
        FILTER_GROUPS.put("Synonyms", List.of("Synonyms (from rules)"));
    }

    // Flat list derived from groups (for createTokenFilter switch)
    private static final List<String> ALL_TOKENIZERS = TOKENIZER_GROUPS.values().stream().flatMap(List::stream).toList();
    private static final List<String> ALL_FILTERS = FILTER_GROUPS.values().stream().flatMap(List::stream).toList();

    private static final List<String> PRESETS = List.of(
            "(custom)",
            "Standard",
            "Simple (Letter + LowerCase)",
            "Whitespace",
            "Keyword",
            "English (stem + stop + lowercase)",
            "German (normalization + stem + stop)",
            "French (elision + stem + stop)",
            "Italian (elision + stem + stop)",
            "Spanish (stem + stop)",
            "Portuguese (elision + stem + stop)",
            "Russian (stem + stop)",
            "Scandinavian (folding + Swedish stem)",
            "Turkish (lowercase + stem)",
            "Japanese (Kuromoji)",
            "Korean (Nori)",
            "Chinese (CJK Bigram)",
            "SmartChinese",
            "Thai",
            "NGram (2-4, lowercase)",
            "EdgeNGram (2-5, lowercase)"
    );

    public AnalysisTab() {
        SplitPane splitPane = new SplitPane();
        splitPane.setDividerPositions(0.45);

        ScrollPane leftScroll = new ScrollPane(buildPipelinePane());
        leftScroll.setFitToWidth(true);
        VBox rightPane = buildOutputPane();

        splitPane.getItems().addAll(leftScroll, rightPane);

        tab = new Tab("Analysis", splitPane);
    }

    public Tab getTab() {
        return tab;
    }

    private VBox buildPipelinePane() {
        VBox pane = new VBox(8);
        pane.setPadding(new Insets(10));

        Label title = new Label("Analysis Pipeline");
        title.setStyle("-fx-font-weight: bold;");

        // Preset row
        HBox presetRow = new HBox(8);
        presetRow.setAlignment(Pos.CENTER_LEFT);
        presetCombo.setItems(FXCollections.observableArrayList(PRESETS));
        presetCombo.setValue("(custom)");
        presetCombo.setOnAction(e -> applyPreset());
        presetRow.getChildren().addAll(new Label("Preset:"), presetCombo);

        // --- Sections ---
        TitledPane charFilterPane = buildCharFilterSection();
        TitledPane tokenizerPane = buildTokenizerSection();
        TitledPane tokenFilterPane = buildTokenFilterSection();
        TitledPane synonymPane = buildSynonymSection();

        // --- Input ---
        Label inputLabel = new Label("Input Text");
        inputLabel.setStyle("-fx-font-weight: bold;");
        inputArea.setPromptText("Enter text to analyze...");
        inputArea.setPrefRowCount(4);
        inputArea.setWrapText(true);
        inputArea.setText("The quick brown foxes jumped over the lazy dogs' fences in New York City.");

        // Analyze button
        Button analyzeBtn = new Button("Analyze");
        analyzeBtn.setStyle("-fx-font-weight: bold;");
        analyzeBtn.setMaxWidth(Double.MAX_VALUE);
        analyzeBtn.setOnAction(e -> analyze());

        pane.getChildren().addAll(title, presetRow, charFilterPane, tokenizerPane, tokenFilterPane,
                synonymPane, new Separator(), inputLabel, inputArea, analyzeBtn);
        return pane;
    }

    private TitledPane buildCharFilterSection() {
        VBox box = new VBox(4);

        HBox addRow = new HBox(6);
        addRow.setAlignment(Pos.CENTER_LEFT);
        ComboBox<String> addCombo = new ComboBox<>(FXCollections.observableArrayList(CHAR_FILTERS));
        addCombo.setPromptText("Add char filter...");
        Button addBtn = new Button("+");
        addBtn.setOnAction(e -> {
            String sel = addCombo.getValue();
            if (sel != null) { charFilterList.add(sel); presetCombo.setValue("(custom)"); }
        });
        Button removeBtn = new Button("-");
        removeBtn.setOnAction(e -> {
            int idx = charFilterListView.getSelectionModel().getSelectedIndex();
            if (idx >= 0) charFilterList.remove(idx);
        });
        addRow.getChildren().addAll(addCombo, addBtn, removeBtn);

        charFilterListView.setPrefHeight(60);
        charFilterListView.setPlaceholder(new Label("(none)"));

        box.getChildren().addAll(addRow, charFilterListView);

        TitledPane pane = new TitledPane("1. Char Filters", box);
        pane.setExpanded(false);
        return pane;
    }

    private TitledPane buildTokenizerSection() {
        VBox box = new VBox(4);

        // Search field
        TextField tokSearch = new TextField();
        tokSearch.setPromptText("Search tokenizers...");

        // Grouped tree
        TreeView<String> tokTree = buildGroupedTree(TOKENIZER_GROUPS);
        tokTree.setPrefHeight(120);

        // Filter on search
        tokSearch.textProperty().addListener((obs, oldVal, newVal) ->
                filterTree(tokTree, TOKENIZER_GROUPS, newVal));

        // Current selection display
        tokenizerCombo.setItems(FXCollections.observableArrayList(ALL_TOKENIZERS));
        tokenizerCombo.setValue("Standard");
        tokenizerCombo.setMaxWidth(Double.MAX_VALUE);
        tokenizerCombo.setOnAction(e -> presetCombo.setValue("(custom)"));

        // Click tree leaf to select tokenizer
        tokTree.setOnMouseClicked(e -> {
            TreeItem<String> sel = tokTree.getSelectionModel().getSelectedItem();
            if (sel != null && sel.isLeaf() && ALL_TOKENIZERS.contains(sel.getValue())) {
                tokenizerCombo.setValue(sel.getValue());
                presetCombo.setValue("(custom)");
            }
        });

        Label hint = new Label("Click an item or use the dropdown. Search narrows by name or group.");
        hint.setStyle("-fx-text-fill: gray; -fx-font-size: 10px;");
        hint.setWrapText(true);

        box.getChildren().addAll(tokSearch, tokTree, new Label("Selected:"), tokenizerCombo, hint);

        TitledPane pane = new TitledPane("2. Tokenizer", box);
        pane.setExpanded(true);
        pane.setCollapsible(false);
        return pane;
    }

    private TitledPane buildTokenFilterSection() {
        VBox box = new VBox(4);

        // Search field
        TextField filterSearch = new TextField();
        filterSearch.setPromptText("Search token filters...");

        // Grouped tree for browsing
        TreeView<String> filterTree = buildGroupedTree(FILTER_GROUPS);
        filterTree.setPrefHeight(180);

        // Filter on search
        filterSearch.textProperty().addListener((obs, oldVal, newVal) ->
                filterTree(filterTree, FILTER_GROUPS, newVal));

        // Add from tree (double-click) or button
        Button addBtn = new Button("+ Add Selected");
        addBtn.setOnAction(e -> {
            TreeItem<String> sel = filterTree.getSelectionModel().getSelectedItem();
            if (sel != null && sel.isLeaf() && ALL_FILTERS.contains(sel.getValue())) {
                tokenFilterList.add(sel.getValue());
                presetCombo.setValue("(custom)");
            }
        });
        filterTree.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                TreeItem<String> sel = filterTree.getSelectionModel().getSelectedItem();
                if (sel != null && sel.isLeaf() && ALL_FILTERS.contains(sel.getValue())) {
                    tokenFilterList.add(sel.getValue());
                    presetCombo.setValue("(custom)");
                }
            }
        });

        // Pipeline list controls
        HBox pipelineControls = new HBox(6);
        pipelineControls.setAlignment(Pos.CENTER_LEFT);
        Button removeBtn = new Button("-");
        removeBtn.setOnAction(e -> {
            int idx = tokenFilterListView.getSelectionModel().getSelectedIndex();
            if (idx >= 0) tokenFilterList.remove(idx);
        });
        Button upBtn = new Button("\u25B2");
        upBtn.setTooltip(new Tooltip("Move up"));
        upBtn.setOnAction(e -> {
            int idx = tokenFilterListView.getSelectionModel().getSelectedIndex();
            if (idx > 0) {
                String item = tokenFilterList.remove(idx);
                tokenFilterList.add(idx - 1, item);
                tokenFilterListView.getSelectionModel().select(idx - 1);
            }
        });
        Button downBtn = new Button("\u25BC");
        downBtn.setTooltip(new Tooltip("Move down"));
        downBtn.setOnAction(e -> {
            int idx = tokenFilterListView.getSelectionModel().getSelectedIndex();
            if (idx >= 0 && idx < tokenFilterList.size() - 1) {
                String item = tokenFilterList.remove(idx);
                tokenFilterList.add(idx + 1, item);
                tokenFilterListView.getSelectionModel().select(idx + 1);
            }
        });
        Button clearBtn = new Button("Clear");
        clearBtn.setOnAction(e -> tokenFilterList.clear());
        pipelineControls.getChildren().addAll(new Label("Pipeline:"), removeBtn, upBtn, downBtn, clearBtn);

        tokenFilterListView.setPrefHeight(120);
        tokenFilterListView.setPlaceholder(new Label("(none — double-click or + Add above)"));

        Label browseHint = new Label("Browse by group, search to filter, double-click to add:");
        browseHint.setStyle("-fx-text-fill: gray; -fx-font-size: 10px;");

        box.getChildren().addAll(filterSearch, browseHint, filterTree, addBtn,
                new Separator(), pipelineControls, tokenFilterListView);

        TitledPane pane = new TitledPane("3. Token Filters (in order)", box);
        pane.setExpanded(true);
        return pane;
    }

    private static TreeView<String> buildGroupedTree(LinkedHashMap<String, List<String>> groups) {
        TreeItem<String> root = new TreeItem<>("All");
        root.setExpanded(true);
        for (var entry : groups.entrySet()) {
            TreeItem<String> group = new TreeItem<>(entry.getKey());
            group.setExpanded(true);
            for (String item : entry.getValue()) {
                group.getChildren().add(new TreeItem<>(item));
            }
            root.getChildren().add(group);
        }
        TreeView<String> tree = new TreeView<>(root);
        tree.setShowRoot(false);
        return tree;
    }

    private static void filterTree(TreeView<String> tree, LinkedHashMap<String, List<String>> groups, String query) {
        String q = (query == null) ? "" : query.strip().toLowerCase();
        TreeItem<String> root = new TreeItem<>("All");
        root.setExpanded(true);

        for (var entry : groups.entrySet()) {
            String groupName = entry.getKey();
            boolean groupMatches = groupName.toLowerCase().contains(q);

            List<TreeItem<String>> matchingItems = new ArrayList<>();
            for (String item : entry.getValue()) {
                if (q.isEmpty() || groupMatches || item.toLowerCase().contains(q)) {
                    matchingItems.add(new TreeItem<>(item));
                }
            }
            if (!matchingItems.isEmpty()) {
                TreeItem<String> group = new TreeItem<>(groupName);
                group.setExpanded(true);
                group.getChildren().addAll(matchingItems);
                root.getChildren().add(group);
            }
        }

        tree.setRoot(root);
        tree.setShowRoot(false);
    }

    private TitledPane buildSynonymSection() {
        VBox box = new VBox(4);

        Label hint = new Label("One rule per line. Formats: \"big, large, huge\" (equivalent) or \"laptop => computer\" (one-way)");
        hint.setStyle("-fx-text-fill: gray; -fx-font-size: 11px;");
        hint.setWrapText(true);

        synonymArea.setPromptText("big, large, huge\nlaptop => computer\nNY, New York");
        synonymArea.setPrefRowCount(4);
        synonymArea.setWrapText(true);
        synonymArea.setStyle("-fx-font-family: monospace; -fx-font-size: 11px;");

        box.getChildren().addAll(hint, synonymArea);

        TitledPane pane = new TitledPane("Synonym Rules (used by 'Synonyms (from rules)' filter)", box);
        pane.setExpanded(false);
        return pane;
    }

    private VBox buildOutputPane() {
        VBox pane = new VBox(8);
        pane.setPadding(new Insets(10));

        Label title = new Label("Analysis Output");
        title.setStyle("-fx-font-weight: bold;");

        outputTable.setItems(outputRows);
        outputTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<TokenRow, Integer> posCol = new TableColumn<>("Pos");
        posCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().position()).asObject());
        posCol.setPrefWidth(50);

        TableColumn<TokenRow, String> termCol = new TableColumn<>("Term");
        termCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().term()));
        termCol.setPrefWidth(200);
        termCol.setStyle("-fx-font-family: monospace;");

        TableColumn<TokenRow, String> typeCol = new TableColumn<>("Type");
        typeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().type()));
        typeCol.setPrefWidth(100);

        TableColumn<TokenRow, Integer> startCol = new TableColumn<>("Start");
        startCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().startOffset()).asObject());
        startCol.setPrefWidth(50);

        TableColumn<TokenRow, Integer> endCol = new TableColumn<>("End");
        endCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().endOffset()).asObject());
        endCol.setPrefWidth(50);

        TableColumn<TokenRow, Integer> posIncCol = new TableColumn<>("PosInc");
        posIncCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().positionIncrement()).asObject());
        posIncCol.setPrefWidth(55);

        TableColumn<TokenRow, Integer> posLenCol = new TableColumn<>("PosLen");
        posLenCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().positionLength()).asObject());
        posLenCol.setPrefWidth(55);

        outputTable.getColumns().addAll(List.of(posCol, termCol, typeCol, startCol, endCol, posIncCol, posLenCol));

        pane.getChildren().addAll(title, statusLabel, outputTable);
        VBox.setVgrow(outputTable, Priority.ALWAYS);
        return pane;
    }

    private void applyPreset() {
        String preset = presetCombo.getValue();
        if (preset == null || preset.equals("(custom)")) return;

        charFilterList.clear();
        tokenFilterList.clear();

        switch (preset) {
            case "Standard" -> {
                tokenizerCombo.setValue("Standard");
                tokenFilterList.add("LowerCase");
            }
            case "Simple (Letter + LowerCase)" -> {
                tokenizerCombo.setValue("Letter");
                tokenFilterList.add("LowerCase");
            }
            case "Whitespace" -> tokenizerCombo.setValue("Whitespace");
            case "Keyword" -> tokenizerCombo.setValue("Keyword");
            case "English (stem + stop + lowercase)" -> {
                tokenizerCombo.setValue("Standard");
                tokenFilterList.addAll(List.of("LowerCase", "EnglishPossessive", "Stop (English)", "PorterStem"));
            }
            case "German (normalization + stem + stop)" -> {
                tokenizerCombo.setValue("Standard");
                tokenFilterList.addAll(List.of("LowerCase", "GermanNormalization", "Stop (German)", "GermanLightStem"));
            }
            case "French (elision + stem + stop)" -> {
                tokenizerCombo.setValue("Standard");
                tokenFilterList.addAll(List.of("Elision (French)", "LowerCase", "Stop (French)", "FrenchLightStem"));
            }
            case "Italian (elision + stem + stop)" -> {
                tokenizerCombo.setValue("Standard");
                tokenFilterList.addAll(List.of("Elision (Italian)", "LowerCase", "Stop (Italian)", "ItalianLightStem"));
            }
            case "Spanish (stem + stop)" -> {
                tokenizerCombo.setValue("Standard");
                tokenFilterList.addAll(List.of("LowerCase", "Stop (Spanish)", "SpanishLightStem"));
            }
            case "Portuguese (elision + stem + stop)" -> {
                tokenizerCombo.setValue("Standard");
                tokenFilterList.addAll(List.of("Elision (Portuguese)", "LowerCase", "Stop (Portuguese)", "PortugueseLightStem"));
            }
            case "Russian (stem + stop)" -> {
                tokenizerCombo.setValue("Standard");
                tokenFilterList.addAll(List.of("LowerCase", "Stop (Russian)", "RussianLightStem"));
            }
            case "Scandinavian (folding + Swedish stem)" -> {
                tokenizerCombo.setValue("Standard");
                tokenFilterList.addAll(List.of("LowerCase", "ScandinavianFolding", "SwedishLightStem"));
            }
            case "Turkish (lowercase + stem)" -> {
                tokenizerCombo.setValue("Standard");
                tokenFilterList.addAll(List.of("TurkishLowerCase", "Snowball (Turkish)"));
            }
            case "Japanese (Kuromoji)" -> {
                tokenizerCombo.setValue("Japanese (Kuromoji - Search)");
                tokenFilterList.addAll(List.of("JapaneseBaseForm", "JapanesePOSStop",
                        "CJKWidth", "JapaneseKatakanaStem", "LowerCase"));
            }
            case "Korean (Nori)" -> {
                tokenizerCombo.setValue("Korean (Nori)");
                tokenFilterList.addAll(List.of("KoreanPOSStop", "KoreanReadingForm", "LowerCase"));
            }
            case "Chinese (CJK Bigram)" -> {
                tokenizerCombo.setValue("Standard");
                tokenFilterList.addAll(List.of("CJKWidth", "CJKBigram", "LowerCase"));
            }
            case "SmartChinese" -> {
                tokenizerCombo.setValue("SmartChinese");
                tokenFilterList.addAll(List.of("LowerCase"));
            }
            case "Thai" -> {
                tokenizerCombo.setValue("Thai");
                tokenFilterList.addAll(List.of("LowerCase"));
            }
            case "NGram (2-4, lowercase)" -> {
                tokenizerCombo.setValue("Standard");
                tokenFilterList.addAll(List.of("LowerCase", "NGram (2-4)"));
            }
            case "EdgeNGram (2-5, lowercase)" -> {
                tokenizerCombo.setValue("Standard");
                tokenFilterList.addAll(List.of("LowerCase", "EdgeNGram (2-5)"));
            }
        }
    }

    private void analyze() {
        String input = inputArea.getText();
        if (input == null || input.isEmpty()) {
            statusLabel.setText("Enter some text to analyze");
            return;
        }

        try {
            List<TokenRow> tokens = runPipeline(input);
            outputRows.setAll(tokens);
            statusLabel.setText(tokens.size() + " tokens produced");
            statusLabel.setStyle("-fx-text-fill: black;");
        } catch (Exception e) {
            outputRows.clear();
            statusLabel.setText("Error: " + e.getMessage());
            statusLabel.setStyle("-fx-text-fill: red;");
        }
    }

    private List<TokenRow> runPipeline(String input) throws Exception {
        Reader reader = new StringReader(input);
        for (String cf : charFilterList) {
            reader = createCharFilter(cf, reader);
        }

        Tokenizer tokenizer = createTokenizer(tokenizerCombo.getValue());
        tokenizer.setReader(reader);

        TokenStream stream = tokenizer;
        for (String tf : tokenFilterList) {
            stream = createTokenFilter(tf, stream);
        }

        List<TokenRow> tokens = new ArrayList<>();
        CharTermAttribute termAttr = stream.addAttribute(CharTermAttribute.class);
        TypeAttribute typeAttr = stream.addAttribute(TypeAttribute.class);
        OffsetAttribute offsetAttr = stream.addAttribute(OffsetAttribute.class);
        PositionIncrementAttribute posIncAttr = stream.addAttribute(PositionIncrementAttribute.class);
        PositionLengthAttribute posLenAttr = stream.addAttribute(PositionLengthAttribute.class);

        stream.reset();
        int position = -1;
        while (stream.incrementToken()) {
            position += posIncAttr.getPositionIncrement();
            tokens.add(new TokenRow(
                    position, termAttr.toString(), typeAttr.type(),
                    offsetAttr.startOffset(), offsetAttr.endOffset(),
                    posIncAttr.getPositionIncrement(), posLenAttr.getPositionLength()
            ));
        }
        stream.end();
        stream.close();

        return tokens;
    }

    private Reader createCharFilter(String name, Reader input) {
        return switch (name) {
            case "HTMLStrip" -> new HTMLStripCharFilter(input);
            case "PatternReplace (strip punctuation)" -> new PatternReplaceCharFilter(
                    Pattern.compile("[^\\p{L}\\p{N}\\s]"), "", input);
            case "CJKWidth" -> new CJKWidthCharFilter(input);
            case "Persian" -> new org.apache.lucene.analysis.fa.PersianCharFilter(input);
            default -> throw new IllegalArgumentException("Unknown char filter: " + name);
        };
    }

    private Tokenizer createTokenizer(String name) {
        return switch (name) {
            case "Standard" -> new StandardTokenizer();
            case "Whitespace" -> new WhitespaceTokenizer();
            case "UnicodeWhitespace" -> new UnicodeWhitespaceTokenizer();
            case "Keyword" -> new KeywordTokenizer();
            case "Letter" -> new LetterTokenizer();
            case "Classic" -> new org.apache.lucene.analysis.classic.ClassicTokenizer();
            case "Japanese (Kuromoji - Normal)" -> new JapaneseTokenizer(null, false, JapaneseTokenizer.Mode.NORMAL);
            case "Japanese (Kuromoji - Search)" -> new JapaneseTokenizer(null, false, JapaneseTokenizer.Mode.SEARCH);
            case "Japanese (Kuromoji - Extended)" -> new JapaneseTokenizer(null, false, JapaneseTokenizer.Mode.EXTENDED);
            case "Korean (Nori)" -> new KoreanTokenizer();
            case "SmartChinese" -> new org.apache.lucene.analysis.cn.smart.HMMChineseTokenizer();
            case "Thai" -> new ThaiTokenizer();
            case "ICU" -> new org.apache.lucene.analysis.icu.segmentation.ICUTokenizer();
            default -> throw new IllegalArgumentException("Unknown tokenizer: " + name);
        };
    }

    private TokenFilter createTokenFilter(String name, TokenStream input) throws Exception {
        return switch (name) {
            // --- General ---
            case "LowerCase" -> new LowerCaseFilter(input);
            case "UpperCase" -> new UpperCaseFilter(input);
            case "ASCIIFolding" -> new ASCIIFoldingFilter(input);
            case "Trim" -> new TrimFilter(input);
            case "DecimalDigit" -> new DecimalDigitFilter(input);
            case "KeywordRepeat" -> new KeywordRepeatFilter(input);
            case "FlattenGraph" -> new FlattenGraphFilter(input);
            case "RemoveDuplicates" -> new RemoveDuplicatesTokenFilter(input);
            case "ReverseString" -> new ReverseStringFilter(input);
            case "WordDelimiterGraph" -> new WordDelimiterGraphFilter(input,
                    WordDelimiterGraphFilter.GENERATE_WORD_PARTS
                            | WordDelimiterGraphFilter.GENERATE_NUMBER_PARTS
                            | WordDelimiterGraphFilter.SPLIT_ON_CASE_CHANGE
                            | WordDelimiterGraphFilter.SPLIT_ON_NUMERICS, null);

            // --- Length / Truncate ---
            case "Length (2-50)" -> new LengthFilter(input, 2, 50);
            case "Length (3-25)" -> new LengthFilter(input, 3, 25);
            case "Truncate (10)" -> new TruncateTokenFilter(input, 10);
            case "Truncate (20)" -> new TruncateTokenFilter(input, 20);
            case "Truncate (50)" -> new TruncateTokenFilter(input, 50);

            // --- NGram / Shingle ---
            case "EdgeNGram (1-3)" -> new EdgeNGramTokenFilter(input, 1, 3, false);
            case "EdgeNGram (2-5)" -> new EdgeNGramTokenFilter(input, 2, 5, false);
            case "NGram (1-3)" -> new NGramTokenFilter(input, 1, 3, false);
            case "NGram (2-4)" -> new NGramTokenFilter(input, 2, 4, false);
            case "Shingle (2)" -> new ShingleFilter(input, 2, 2);
            case "Shingle (2-3)" -> new ShingleFilter(input, 2, 3);

            // --- English ---
            case "EnglishPossessive" -> new EnglishPossessiveFilter(input);
            case "PorterStem" -> new PorterStemFilter(input);
            case "KStem" -> new KStemFilter(input);
            case "EnglishMinimalStem" -> new EnglishMinimalStemFilter(input);
            case "Stop (English)" -> new StopFilter(input, EnglishAnalyzer.ENGLISH_STOP_WORDS_SET);
            case "Snowball (English)" -> new SnowballFilter(input, "English");

            // --- German ---
            case "GermanNormalization" -> new GermanNormalizationFilter(input);
            case "GermanStem" -> new GermanStemFilter(input);
            case "GermanLightStem" -> new GermanLightStemFilter(input);
            case "GermanMinimalStem" -> new GermanMinimalStemFilter(input);
            case "Stop (German)" -> new StopFilter(input, GermanAnalyzer.getDefaultStopSet());
            case "Snowball (German)" -> new SnowballFilter(input, "German");

            // --- French ---
            case "Elision (French)" -> new ElisionFilter(input, FrenchAnalyzer.DEFAULT_ARTICLES);
            case "FrenchLightStem" -> new FrenchLightStemFilter(input);
            case "Stop (French)" -> new StopFilter(input, FrenchAnalyzer.getDefaultStopSet());
            case "Snowball (French)" -> new SnowballFilter(input, "French");

            // --- Italian ---
            case "Elision (Italian)" -> new ElisionFilter(input, charArraySet(
                    "c", "l", "all", "dall", "dell", "nell", "sull", "coll", "pell",
                    "gl", "agl", "dagl", "degl", "negl", "sugl", "un", "m", "t", "s", "v", "d"));
            case "ItalianLightStem" -> new ItalianLightStemFilter(input);
            case "Stop (Italian)" -> new StopFilter(input, ItalianAnalyzer.getDefaultStopSet());
            case "Snowball (Italian)" -> new SnowballFilter(input, "Italian");

            // --- Spanish ---
            case "SpanishLightStem" -> new SpanishLightStemFilter(input);
            case "Stop (Spanish)" -> new StopFilter(input, org.apache.lucene.analysis.es.SpanishAnalyzer.getDefaultStopSet());
            case "Snowball (Spanish)" -> new SnowballFilter(input, "Spanish");

            // --- Portuguese ---
            case "Elision (Portuguese)" -> new ElisionFilter(input, charArraySet("o", "a", "os", "as", "um", "uma", "uns", "umas"));
            case "PortugueseLightStem" -> new PortugueseLightStemFilter(input);
            case "Stop (Portuguese)" -> new StopFilter(input, org.apache.lucene.analysis.pt.PortugueseAnalyzer.getDefaultStopSet());
            case "Snowball (Portuguese)" -> new SnowballFilter(input, "Portuguese");

            // --- Catalan ---
            case "Elision (Catalan)" -> new ElisionFilter(input, charArraySet("d", "l", "m", "n", "s", "t"));
            case "Snowball (Catalan)" -> new SnowballFilter(input, "Catalan");

            // --- Dutch ---
            case "Stop (Dutch)" -> new StopFilter(input, DutchAnalyzer.getDefaultStopSet());
            case "Snowball (Dutch)" -> new SnowballFilter(input, "Dutch");

            // --- Scandinavian ---
            case "ScandinavianFolding" -> new org.apache.lucene.analysis.miscellaneous.ScandinavianFoldingFilter(input);
            case "ScandinavianNormalization" -> new org.apache.lucene.analysis.miscellaneous.ScandinavianNormalizationFilter(input);
            case "SwedishLightStem" -> new SwedishLightStemFilter(input);
            case "NorwegianLightStem" -> new NorwegianLightStemFilter(input);
            case "NorwegianMinimalStem" -> new NorwegianMinimalStemFilter(input);
            case "Snowball (Swedish)" -> new SnowballFilter(input, "Swedish");
            case "Snowball (Norwegian)" -> new SnowballFilter(input, "Norwegian");
            case "Snowball (Danish)" -> new SnowballFilter(input, "Danish");
            case "Snowball (Finnish)" -> new SnowballFilter(input, "Finnish");

            // --- Russian ---
            case "RussianLightStem" -> new RussianLightStemFilter(input);
            case "Stop (Russian)" -> new StopFilter(input, RussianAnalyzer.getDefaultStopSet());
            case "Snowball (Russian)" -> new SnowballFilter(input, "Russian");

            // --- Turkish ---
            case "TurkishLowerCase" -> new TurkishLowerCaseFilter(input);
            case "Snowball (Turkish)" -> new SnowballFilter(input, "Turkish");

            // --- Greek ---
            case "GreekLowerCase" -> new GreekLowerCaseFilter(input);
            case "Snowball (Greek)" -> new SnowballFilter(input, "Greek");

            // --- Other European Snowball ---
            case "Snowball (Romanian)" -> new SnowballFilter(input, "Romanian");
            case "Snowball (Hungarian)" -> new SnowballFilter(input, "Hungarian");
            case "Snowball (Czech)" -> new SnowballFilter(input, "Czech");
            case "Snowball (Irish)" -> new SnowballFilter(input, "Irish");
            case "Snowball (Basque)" -> new SnowballFilter(input, "Basque");
            case "Snowball (Armenian)" -> new SnowballFilter(input, "Armenian");
            case "Snowball (Lithuanian)" -> new SnowballFilter(input, "Lithuanian");
            case "Snowball (Estonian)" -> new SnowballFilter(input, "Estonian");

            // --- CJK ---
            case "CJKBigram" -> new CJKBigramFilter(input);
            case "CJKWidth" -> new CJKWidthFilter(input);

            // --- Japanese ---
            case "JapaneseBaseForm" -> new JapaneseBaseFormFilter(input);
            case "JapaneseKatakanaStem" -> new JapaneseKatakanaStemFilter(input);
            case "JapaneseReadingForm (Katakana)" -> new JapaneseReadingFormFilter(input, false);
            case "JapaneseReadingForm (Romaji)" -> new JapaneseReadingFormFilter(input, true);
            case "JapanesePOSStop" -> new JapanesePartOfSpeechStopFilter(input,
                    new HashSet<>(List.of(
                            "助詞-格助詞-一般", "助詞-終助詞", "助詞-副助詞／並立助詞／終助詞",
                            "助詞-連体化", "助詞-副助詞", "助詞-接続助詞", "助詞-係助詞",
                            "助動詞", "記号-一般", "記号-読点", "記号-句点", "記号-空白")));

            // --- Korean ---
            case "KoreanReadingForm" -> new KoreanReadingFormFilter(input);
            case "KoreanPOSStop" -> new KoreanPartOfSpeechStopFilter(input);

            // --- Synonyms ---
            case "Synonyms (from rules)" -> buildSynonymFilter(input);

            default -> throw new IllegalArgumentException("Unknown token filter: " + name);
        };
    }

    private SynonymGraphFilter buildSynonymFilter(TokenStream input) throws Exception {
        String rules = synonymArea.getText();
        if (rules == null || rules.isBlank()) {
            throw new IllegalArgumentException("No synonym rules defined. Open the 'Synonym Rules' section and add rules.");
        }

        SynonymMap.Builder builder = new SynonymMap.Builder(true);
        for (String line : rules.split("\n")) {
            line = line.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;

            if (line.contains("=>")) {
                // One-way: "laptop => computer"
                String[] parts = line.split("=>", 2);
                String from = parts[0].strip();
                String to = parts[1].strip();
                if (!from.isEmpty() && !to.isEmpty()) {
                    builder.add(new CharsRef(from), new CharsRef(to), false);
                }
            } else if (line.contains(",")) {
                // Equivalent: "big, large, huge"
                String[] terms = line.split(",");
                List<String> cleaned = new ArrayList<>();
                for (String t : terms) {
                    String s = t.strip();
                    if (!s.isEmpty()) cleaned.add(s);
                }
                if (cleaned.size() >= 2) {
                    for (int i = 0; i < cleaned.size(); i++) {
                        for (int j = 0; j < cleaned.size(); j++) {
                            if (i != j) {
                                builder.add(new CharsRef(cleaned.get(i)), new CharsRef(cleaned.get(j)), true);
                            }
                        }
                    }
                }
            }
        }

        SynonymMap map = builder.build();
        return new SynonymGraphFilter(input, map, true);
    }

    private static CharArraySet charArraySet(String... words) {
        CharArraySet set = new CharArraySet(words.length, true);
        set.addAll(List.of(words));
        return set;
    }

    record TokenRow(int position, String term, String type,
                    int startOffset, int endOffset,
                    int positionIncrement, int positionLength) {
    }
}
