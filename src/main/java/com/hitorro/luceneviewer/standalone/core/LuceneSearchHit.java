package com.hitorro.luceneviewer.standalone.core;

import java.util.List;
import java.util.Map;

public record LuceneSearchHit(
        int docId,
        float score,
        Map<String, List<Object>> storedFields
) {
}
