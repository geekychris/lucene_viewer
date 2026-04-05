package com.hitorro.luceneviewer.standalone.core;

public record LuceneTermSummary(
        String term,
        int docFreq,
        long totalTermFreq
) {
}
