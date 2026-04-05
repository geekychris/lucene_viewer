package com.hitorro.luceneviewer.standalone;

/**
 * Non-JavaFX entry point required for fat JAR launch (avoids module system check).
 */
public final class Launcher {
    public static void main(String[] args) {
        LuceneViewerApp.main(args);
    }
}
