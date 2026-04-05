package com.hitorro.luceneviewer.standalone.core;

import java.util.List;

public record LuceneTermsPage(
        String field,
        String after,
        int limit,
        List<LuceneTermSummary> terms,
        String nextAfter
) {
}
