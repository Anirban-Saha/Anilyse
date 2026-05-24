package com.anilyse.engine;

import java.nio.file.Path;
import java.util.List;

/**
 * The result of a completed project crawl.
 * Carries every accepted entry, the skip count, and a plain-English
 * description of what kind of project this appears to be.
 */
public class CrawlManifest {

    private final List<Path> entries;
    private final int skipped;
    private final String projectIntent;

    public CrawlManifest(List<Path> entries, int skipped, String projectIntent) {
        this.entries = entries;
        this.skipped = skipped;
        this.projectIntent = projectIntent;
    }

    public List<Path> entries()      { return entries; }
    public int skipped()             { return skipped; }
    public String projectIntent()    { return projectIntent; }
}
