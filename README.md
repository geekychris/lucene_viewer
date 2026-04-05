<p align="center">
  <img src="viewscene.png" alt="ViewScene" width="1024"/>
</p>

<h1 align="center">ViewScene</h1>

<p align="center">
  A standalone JavaFX desktop application for inspecting and diagnosing Apache Lucene indexes.
</p>

---

Provides Luke-like functionality in a self-contained fat JAR with a native desktop UI — no web server, no browser, no external dependencies beyond a JDK.

Based on the `hitorro-luceneviewer` module from the [Hitorro](https://github.com/hitorro) project, extracted and adapted as a fully independent tool.

## Screenshots

### Fields Browser
![Fields Browser](docs/screenshots/01-fields.png)

### Document Viewer
![Document Viewer](docs/screenshots/02-documents.png)

### Term Dictionary
![Term Dictionary](docs/screenshots/03-terms.png)

### Search
![Search](docs/screenshots/04-search.png)

### Vector Search (KNN)
![Vector Search](docs/screenshots/05-vector-search.png)

### Analysis Pipeline
![Analysis Pipeline](docs/screenshots/06-analysis.png)

### Index Tools
![Index Tools](docs/screenshots/07-tools.png)

---

## Features

### Index Stats
- Displays maxDoc, numDocs, and deletion status immediately on opening an index.
- Stats auto-refresh after mutations (delete, optimize).

### Fields Browser
- Lists all fields in the index sorted alphabetically.
- Shows full FieldInfo metadata per field: index options, doc values type, norms, payloads, term vectors, point dimensions, and vector dimensions/similarity.

### Document Viewer
- **Document List** — paginated browsing of documents by internal docId with configurable start position and page size. Optional inclusion of deleted documents and stored field values.
- **Document Detail** — load any document by docId and view all stored fields. Numeric, string, and binary (base64-encoded) values are all displayed.
- **Doc Field Terms** — enumerate the terms present for a specific document+field combination. Prefers term vectors when available; falls back to analyzing stored field text with StandardAnalyzer. Shows the source (termVectors vs. analyzedStoredField) and supports cursor-based pagination.
- Double-click a doc in the list to load its detail.

### Term Dictionary
- Enumerate the term dictionary for any indexed field.
- Displays term text, docFreq, and totalTermFreq.
- Cursor-based pagination (`after` parameter, exclusive) for walking through large term dictionaries.
- Double-click any term to jump to the Search tab and execute a query for that term.

### Search
- Full-text search using Lucene's classic QueryParser syntax (wildcards, phrases, boolean operators, ranges, etc.).
- Configurable default field and result limit (up to 200 per page).
- Cursor-based deep pagination via page tokens.
- Optional inclusion of stored fields in results.
- Results displayed with docId, score, and stored field contents.

### Vector Search (KNN)
- K-nearest-neighbor search on vector fields using Lucene's `KnnFloatVectorQuery`.
- Auto-detects vector fields in the index and displays their dimension, encoding, and similarity function.
- **Manual vector input** — paste a float array directly (e.g. `[0.1, -0.2, 0.3]` or comma/space separated).
- **Ollama integration** — connect to a local [Ollama](https://ollama.com) instance to generate embeddings from text:
  - Configurable Ollama URL (default `http://localhost:11434`).
  - Model browser that lists available models from `/api/tags`.
  - Enter text, click "Generate Embedding", then search — no need to compute vectors externally.
- Dimension validation before search (rejects mismatched vectors with a clear message).
- Configurable k (1-200) with stored field display in results.

### Analysis Pipeline

Interactive tokenization playground for experimenting with Lucene analysis chains. Does not require an open index — works standalone.

**Pipeline stages:**

1. **Char Filters** — HTMLStrip, PatternReplace (strip punctuation), CJKWidth, Persian

2. **Tokenizers** — organized by language group, with search:

   | Group | Tokenizers |
   |-------|-----------|
   | General | Standard, Whitespace, UnicodeWhitespace, Keyword, Letter, Classic |
   | Japanese | Kuromoji (Normal, Search, Extended modes) |
   | Korean | Nori |
   | Chinese | SmartChinese |
   | Thai | Thai |
   | ICU | ICU (Unicode segmentation) |

3. **Token Filters** — 80+ filters organized into 20 language/category groups, all searchable:

   | Group | Filters |
   |-------|---------|
   | General | LowerCase, UpperCase, ASCIIFolding, Trim, DecimalDigit, WordDelimiterGraph, KeywordRepeat, FlattenGraph, RemoveDuplicates, ReverseString |
   | Length / Truncate | Length (2-50, 3-25), Truncate (10, 20, 50) |
   | NGram / Shingle | EdgeNGram (1-3, 2-5), NGram (1-3, 2-4), Shingle (2, 2-3) |
   | English | EnglishPossessive, PorterStem, KStem, EnglishMinimalStem, Stop, Snowball |
   | German | GermanNormalization, GermanStem, GermanLightStem, GermanMinimalStem, Stop, Snowball |
   | French | Elision, FrenchLightStem, Stop, Snowball |
   | Italian | Elision, ItalianLightStem, Stop, Snowball |
   | Spanish | SpanishLightStem, Stop, Snowball |
   | Portuguese | Elision, PortugueseLightStem, Stop, Snowball |
   | Catalan | Elision, Snowball |
   | Dutch | Stop, Snowball |
   | Scandinavian | ScandinavianFolding, ScandinavianNormalization, SwedishLightStem, NorwegianLightStem, NorwegianMinimalStem, Snowball (Swedish, Norwegian, Danish, Finnish) |
   | Russian | RussianLightStem, Stop, Snowball |
   | Turkish | TurkishLowerCase, Snowball |
   | Greek | GreekLowerCase, Snowball |
   | Other European | Snowball (Romanian, Hungarian, Czech, Irish, Basque, Armenian, Lithuanian, Estonian) |
   | CJK | CJKBigram, CJKWidth |
   | Japanese | JapaneseBaseForm, JapaneseKatakanaStem, JapaneseReadingForm (Katakana/Romaji), JapanesePOSStop |
   | Korean | KoreanReadingForm, KoreanPOSStop |
   | Synonyms | Synonym expansion from user-defined rules |

**Searchable browsing:**
- Both the tokenizer and token filter selectors feature a **search field** that filters in real-time by name or language group.
- Components are displayed in a **TreeView** grouped by language/category — type "german" to see only German filters, "stem" to see all stemmers, "stop" for all stop word filters, etc.
- Double-click a filter to add it to the pipeline, or use the **+ Add Selected** button.

**Synonym expansion:**
- Define rules inline in a collapsible panel. Supports two formats:
  - Equivalent: `big, large, huge`
  - One-way: `laptop => computer`
- Add "Synonyms (from rules)" to the filter chain to apply them.

**Presets** for common configurations: Standard, Simple, Whitespace, Keyword, English, German, French, Italian, Spanish, Portuguese, Russian, Scandinavian, Turkish, Japanese (Kuromoji), Korean (Nori), Chinese (CJK Bigram), SmartChinese, Thai, NGram, EdgeNGram.

**Output** shows each token with: position, term text, type, start/end offsets, position increment, and position length.

### Index Tools
- **Delete Document** — best-effort deletion by internal docId. Opens an IndexWriter, commits, and refreshes the reader. Confirmation dialog before execution.
- **Force Merge (Optimize)** — merge index segments down to a configurable target. Confirmation dialog before execution.
- Operation log for tracking tool actions and results.

## Requirements

- **Java 21** or later (JDK, not JRE — JavaFX requires it)
- **Maven 3.8+** (for building)

## Build

```bash
mvn clean package
```

This produces a fat JAR at:

```
target/lucene-viewer-standalone-1.0.0.jar
```

The JAR includes all dependencies (Lucene, JavaFX platform JARs for your OS) and can be distributed as a single file.

## Usage

### Launch the application

```bash
java -jar target/lucene-viewer-standalone-1.0.0.jar
```

### Open an index directly from the command line

```bash
java -jar target/lucene-viewer-standalone-1.0.0.jar /path/to/lucene/index
```

### Opening an index from within the app

1. Click **Open Index...** to use a native directory chooser, or
2. Type/paste the index path into the text field and press **Go** or Enter.

The header bar shows the current index path and live stats. Use the **Refresh** button to reload stats and field/document listings.

### About

Available from the **ViewScene > About ViewScene** menu. Shows the application icon, version, copyright, and license information.

## Project Structure

```
src/main/java/com/hitorro/luceneviewer/standalone/
├── Launcher.java              # Fat JAR entry point (non-JavaFX, avoids module check)
├── LuceneViewerApp.java       # Main JavaFX Application (header, menu bar, tabs, about)
├── IndexSession.java          # Manages Directory/Reader/Searcher/Writer lifecycle
├── core/                      # Lucene operations (from hitorro-luceneviewer)
│   ├── LuceneViewer.java      # Static facade for all Lucene read/write/KNN operations
│   ├── LuceneIndexStats.java
│   ├── LuceneFieldSummary.java
│   ├── LuceneTermSummary.java
│   ├── LuceneStoredDocument.java
│   ├── LuceneSearchHit.java
│   ├── LuceneSearchPage.java
│   ├── LuceneTermsPage.java
│   ├── LuceneDocFieldTermsPage.java
│   └── OllamaClient.java     # HTTP client for Ollama embed API (zero deps)
└── ui/                        # JavaFX tab components
    ├── FieldsTab.java         # Fields browser with TableView
    ├── DocumentsTab.java      # Doc list + detail + doc field terms (SplitPane)
    ├── TermsTab.java          # Term dictionary enumeration
    ├── SearchTab.java         # QueryParser search with pagination
    ├── VectorSearchTab.java   # KNN vector search with manual + Ollama input
    ├── AnalysisTab.java       # Tokenization pipeline configurator (80+ filters, 20 groups)
    └── ToolsTab.java          # Delete and force merge tools
src/main/resources/
    └── viewscene.png          # Application icon
```

## Tech Stack

| Component | Version |
|-----------|---------|
| Java      | 21      |
| Apache Lucene | 9.12.0 (core, queryparser, analysis-common, backward-codecs, analysis-kuromoji, analysis-nori, analysis-smartcn, analysis-icu) |
| JavaFX    | 21.0.5  |
| Maven Shade Plugin | 3.6.0 (fat JAR with Multi-Release support) |

## License

MIT License

Copyright (c) 2026 Chris Collins

## Contact

chris@hitorro.com

## Notes

- The `Unsupported JavaFX configuration` warning at startup is expected and harmless — it occurs when JavaFX is loaded from a fat JAR (unnamed module) rather than the module path.
- The `lucene-backward-codecs` dependency is included so the viewer can open indexes created with older Lucene versions.
- Index write operations (delete, force merge) open a temporary IndexWriter, commit, and close. The viewer is primarily a read-only diagnostic tool; write operations are best-effort.
- All async operations (field loading, search, term enumeration) run on virtual threads and update the UI on the JavaFX Application Thread.
- The Analysis tab does not require an open index — it works standalone with Lucene's built-in analyzers and filters.
