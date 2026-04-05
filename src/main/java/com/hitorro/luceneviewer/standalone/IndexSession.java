package com.hitorro.luceneviewer.standalone;

import com.hitorro.luceneviewer.standalone.core.*;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.store.Directory;

import java.io.Closeable;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Manages the lifecycle of Lucene directory, reader, searcher, and writer for one open index.
 */
public class IndexSession implements Closeable {

    private final Path indexPath;
    private Directory directory;
    private DirectoryReader reader;
    private IndexSearcher searcher;

    public IndexSession(Path indexPath) throws IOException {
        this.indexPath = indexPath;
        this.directory = LuceneViewer.openDirectory(indexPath);
        this.reader = LuceneViewer.openReader(directory);
        this.searcher = new IndexSearcher(reader);
    }

    public Path getIndexPath() {
        return indexPath;
    }

    public void refresh() throws IOException {
        DirectoryReader newReader = DirectoryReader.openIfChanged(reader);
        if (newReader != null) {
            reader.close();
            reader = newReader;
            searcher = new IndexSearcher(reader);
        }
    }

    public LuceneIndexStats stats() {
        return LuceneViewer.stats(reader);
    }

    public List<LuceneFieldSummary> listFields() throws IOException {
        return LuceneViewer.listFields(reader);
    }

    public List<LuceneStoredDocument> listDocuments(int docIdStart, int limit,
                                                     boolean includeStoredFields,
                                                     boolean includeDeleted) throws IOException {
        return LuceneViewer.listDocuments(reader, docIdStart, limit, includeStoredFields, includeDeleted);
    }

    public LuceneStoredDocument getStoredDocument(int docId) throws IOException {
        return LuceneViewer.getStoredDocument(reader, docId);
    }

    public LuceneTermsPage listTerms(String field, String after, int limit) throws IOException {
        return LuceneViewer.listTerms(reader, field, after, limit);
    }

    public LuceneSearchPage search(String queryString, String defaultField, int limit,
                                    String pageToken, boolean includeStoredFields) throws Exception {
        return LuceneViewer.search(searcher, queryString, defaultField, limit, pageToken, includeStoredFields);
    }

    public LuceneSearchPage vectorSearch(String field, float[] queryVector, int k,
                                         boolean includeStoredFields) throws IOException {
        return LuceneViewer.vectorSearch(searcher, field, queryVector, k, includeStoredFields);
    }

    public List<LuceneFieldSummary> getVectorFields() throws IOException {
        return listFields().stream()
                .filter(f -> f.vectorDimension() > 0)
                .toList();
    }

    public LuceneDocFieldTermsPage listDocFieldTerms(int docId, String field, String after, int limit,
                                                      Map<String, List<Object>> storedFieldsFallback) throws IOException {
        return LuceneViewer.listDocFieldTerms(reader, docId, field, after, limit, storedFieldsFallback);
    }

    public long deleteDocument(int docId) throws IOException {
        try (IndexWriter writer = new IndexWriter(directory, new IndexWriterConfig())) {
            long seqNo = LuceneViewer.tryDeleteDocument(writer, reader, docId);
            writer.commit();
            refresh();
            return seqNo;
        }
    }

    public void forceMerge(int maxSegments) throws IOException {
        try (IndexWriter writer = new IndexWriter(directory, new IndexWriterConfig())) {
            LuceneViewer.forceMerge(writer, maxSegments);
            writer.commit();
            refresh();
        }
    }

    @Override
    public void close() throws IOException {
        if (reader != null) {
            reader.close();
        }
        if (directory != null) {
            directory.close();
        }
    }
}
