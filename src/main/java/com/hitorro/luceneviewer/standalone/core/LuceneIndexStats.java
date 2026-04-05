package com.hitorro.luceneviewer.standalone.core;

public record LuceneIndexStats(
        int maxDoc,
        int numDocs,
        boolean hasDeletions
) {
}
