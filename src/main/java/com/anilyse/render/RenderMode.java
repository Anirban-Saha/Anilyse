package com.anilyse.render;

/**
 * The three output formats Anilyse can produce.
 *
 * DIGEST  — Structured XML.  Highest LLM parsing accuracy.
 * PROSE   — GitHub-flavoured Markdown.  Portable and readable.
 * RAW     — Plain UTF-8 text.  Minimal token overhead.
 */
public enum RenderMode {

    DIGEST  ("digest",   "xml",  "Anilyse Digest (*.xml)",      "Structured XML — best LLM accuracy"),
    PROSE   ("prose",    "md",   "Markdown Document (*.md)",    "GitHub-flavoured Markdown"),
    RAW     ("raw",      "txt",  "Plain Text (*.txt)",          "Plain UTF-8, minimal tokens");

    private final String  id;
    private final String  ext;
    private final String  fileDesc;
    private final String  humanLabel;

    RenderMode(String id, String ext, String fileDesc, String humanLabel) {
        this.id         = id;
        this.ext        = ext;
        this.fileDesc   = fileDesc;
        this.humanLabel = humanLabel;
    }

    public String extension()       { return ext; }
    public String fileDescription() { return fileDesc; }
    public String label()           { return id + " (" + humanLabel + ")"; }

    public static RenderMode from(String value) {
        if (value == null) return DIGEST;
        switch (value.toLowerCase().trim()) {
            case "digest": case "xml":              return DIGEST;
            case "prose":  case "markdown": case "md": return PROSE;
            case "raw":    case "plain": case "txt": case "text": return RAW;
            default:
                throw new IllegalArgumentException(
                    "Unknown mode: '" + value + "'. Choose: digest, prose, raw");
        }
    }
}
