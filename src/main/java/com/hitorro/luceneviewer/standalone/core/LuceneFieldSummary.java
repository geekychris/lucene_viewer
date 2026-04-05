package com.hitorro.luceneviewer.standalone.core;

public record LuceneFieldSummary(
        String name,
        String indexOptions,
        String docValuesType,
        boolean hasNorms,
        boolean hasPayloads,
        boolean hasTermVectors,
        int pointDimensionCount,
        int pointIndexDimensionCount,
        int pointNumBytes,
        int vectorDimension,
        String vectorEncoding,
        String vectorSimilarity
) {
}
