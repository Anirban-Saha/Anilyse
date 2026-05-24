package com.anilyse.engine;

import com.anilyse.display.Ink;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/**
 * Walks the project directory tree and gathers every file that deserves
 * to be part of the compiled context.
 *
 * Responsibilities:
 *  - Honour .gitignore rules (unless the user asks us not to)
 *  - Skip binaries, build artefacts, lock files, and oversized files
 *  - Apply --only / --drop / --lang / --depth / --since filters
 *  - Detect what kind of project this is (Maven, Node, Go, etc.)
 */
public class ProjectCrawler {

    private final Path root;
    private final String[] only;
    private final String[] drop;
    private final String lang;
    private final boolean respectIgnore;
    private final Integer maxDepth;
    private final LocalDate since;

    // Directories and file patterns we never want in AI context
    private static final List<String> ALWAYS_SKIP = Arrays.asList(
        // Version control
        ".git", ".svn", ".hg",
        // Dependency trees
        "node_modules", "vendor", "venv", ".venv", "env", ".env",
        // Build artefacts
        "dist", "build", "target", "out", "output", "bin", "obj",
        ".gradle", ".next", ".nuxt", "__pycache__", ".pytest_cache",
        // Editor artefacts
        ".idea", ".vscode", ".vs", ".eclipse",
        // Binary file extensions
        "*.class", "*.jar", "*.war", "*.ear", "*.aar",
        "*.exe", "*.dll", "*.so", "*.dylib", "*.o", "*.a",
        "*.png", "*.jpg", "*.jpeg", "*.gif", "*.ico", "*.webp",
        "*.bmp", "*.tiff", "*.psd", "*.ai", "*.sketch",
        "*.mp4", "*.mp3", "*.mov", "*.avi", "*.mkv", "*.wav",
        "*.zip", "*.tar", "*.gz", "*.rar", "*.7z", "*.bz2",
        "*.pdf", "*.doc", "*.docx", "*.xls", "*.xlsx", "*.ppt", "*.pptx",
        "*.woff", "*.woff2", "*.ttf", "*.otf", "*.eot",
        "*.db", "*.sqlite", "*.sqlite3",
        // Lock files (large, low information value for LLMs)
        "package-lock.json", "yarn.lock", "pnpm-lock.yaml",
        "Cargo.lock", "poetry.lock", "Gemfile.lock", "composer.lock",
        "*.lock",
        // Temp / log
        ".DS_Store", "Thumbs.db", "*.log", "*.tmp", "*.cache",
        "*.min.js", "*.min.css", "*.map"
    );

    // Language → file extensions mapping for --lang flag
    private static final Map<String, List<String>> LANG_EXTENSIONS = new HashMap<>();
    static {
        LANG_EXTENSIONS.put("java",    Arrays.asList(".java"));
        LANG_EXTENSIONS.put("python",  Arrays.asList(".py", ".pyw"));
        LANG_EXTENSIONS.put("js",      Arrays.asList(".js", ".mjs", ".cjs"));
        LANG_EXTENSIONS.put("ts",      Arrays.asList(".ts", ".tsx"));
        LANG_EXTENSIONS.put("go",      Arrays.asList(".go"));
        LANG_EXTENSIONS.put("rust",    Arrays.asList(".rs"));
        LANG_EXTENSIONS.put("ruby",    Arrays.asList(".rb", ".rake"));
        LANG_EXTENSIONS.put("php",     Arrays.asList(".php", ".php3", ".php4", ".php5"));
        LANG_EXTENSIONS.put("cpp",     Arrays.asList(".cpp", ".cc", ".cxx", ".h", ".hpp"));
        LANG_EXTENSIONS.put("cs",      Arrays.asList(".cs"));
        LANG_EXTENSIONS.put("kotlin",  Arrays.asList(".kt", ".kts"));
        LANG_EXTENSIONS.put("swift",   Arrays.asList(".swift"));
        LANG_EXTENSIONS.put("scala",   Arrays.asList(".scala", ".sc"));
        LANG_EXTENSIONS.put("bash",    Arrays.asList(".sh", ".bash", ".zsh"));
        LANG_EXTENSIONS.put("sql",     Arrays.asList(".sql"));
        LANG_EXTENSIONS.put("html",    Arrays.asList(".html", ".htm"));
        LANG_EXTENSIONS.put("css",     Arrays.asList(".css", ".scss", ".sass", ".less"));
        LANG_EXTENSIONS.put("vue",     Arrays.asList(".vue"));
        LANG_EXTENSIONS.put("svelte",  Arrays.asList(".svelte"));
    }

    public ProjectCrawler(Path root, String[] only, String[] drop, String lang,
                          boolean respectIgnore, Integer maxDepth, LocalDate since) {
        this.root          = root;
        this.only          = only  != null ? only  : new String[0];
        this.drop          = drop  != null ? drop  : new String[0];
        this.lang          = lang;
        this.respectIgnore = respectIgnore;
        this.maxDepth      = maxDepth;
        this.since         = since;
    }

    public CrawlManifest crawl() throws IOException {
        final List<String> ignoreRules = respectIgnore ? loadGitignore() : Collections.emptyList();
        final List<Path>   accepted    = new ArrayList<>();
        final int[]        skipped     = {0};
        final int          depthLimit  = maxDepth != null ? maxDepth : Integer.MAX_VALUE;

        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {

            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                // Never descend beyond the user's depth limit
                int currentDepth = root.relativize(dir).getNameCount();
                if (currentDepth > depthLimit) {
                    skipped[0]++;
                    return FileVisitResult.SKIP_SUBTREE;
                }
                String name = dir.getFileName().toString();
                if (shouldSkipDir(name) || matchesIgnoreRule(dir, ignoreRules)) {
                    skipped[0]++;
                    return FileVisitResult.SKIP_SUBTREE;
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                String name = file.getFileName().toString();

                // Hard size limit: skip files over 5 MB
                if (attrs.size() > 5L * 1024 * 1024) {
                    Ink.skipLine(root.relativize(file).toString(), "exceeds 5 MB limit");
                    skipped[0]++;
                    return FileVisitResult.CONTINUE;
                }

                // Always-skip patterns
                if (shouldSkipFile(name) || matchesIgnoreRule(file, ignoreRules)) {
                    Ink.skipLine(root.relativize(file).toString(), "excluded by default rules");
                    skipped[0]++;
                    return FileVisitResult.CONTINUE;
                }

                // --only filter
                if (!matchesOnly(file)) {
                    Ink.skipLine(root.relativize(file).toString(), "not in --only patterns");
                    skipped[0]++;
                    return FileVisitResult.CONTINUE;
                }

                // --drop filter
                if (matchesDrop(file)) {
                    Ink.skipLine(root.relativize(file).toString(), "matched --drop pattern");
                    skipped[0]++;
                    return FileVisitResult.CONTINUE;
                }

                // --lang filter
                if (!matchesLang(name)) {
                    Ink.skipLine(root.relativize(file).toString(), "excluded by --lang");
                    skipped[0]++;
                    return FileVisitResult.CONTINUE;
                }

                // --since filter
                if (since != null) {
                    try {
                        java.util.Date lastMod = new java.util.Date(attrs.lastModifiedTime().toMillis());
                        LocalDate fileDate = lastMod.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
                        if (fileDate.isBefore(since)) {
                            skipped[0]++;
                            return FileVisitResult.CONTINUE;
                        }
                    } catch (Exception ignored) {}
                }

                // Binary detection
                if (isBinary(file)) {
                    Ink.skipLine(root.relativize(file).toString(), "binary content");
                    skipped[0]++;
                    return FileVisitResult.CONTINUE;
                }

                accepted.add(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException exc) {
                skipped[0]++;
                return FileVisitResult.CONTINUE;
            }
        });

        Collections.sort(accepted, new Comparator<Path>() {
            public int compare(Path a, Path b) {
                return a.toString().compareTo(b.toString());
            }
        });

        String intent = detectProjectIntent();
        return new CrawlManifest(accepted, skipped[0], intent);
    }

    // ── Project intent detection ─────────────────────────────────────────────

    private String detectProjectIntent() {
        // Detect build system / ecosystem
        String base;
        if (exists("pom.xml"))                   base = "Maven-based Java project";
        else if (exists("build.gradle") || exists("build.gradle.kts"))
                                                 base = "Gradle-based Java/Kotlin project";
        else if (exists("Cargo.toml"))           base = "Rust project";
        else if (exists("go.mod"))               base = "Go module";
        else if (exists("requirements.txt") || exists("pyproject.toml") || exists("setup.py"))
                                                 base = "Python project";
        else if (exists("package.json"))         base = "Node.js project";
        else if (exists("Gemfile"))              base = "Ruby project";
        else if (exists("composer.json"))        base = "PHP project";
        else if (exists("*.csproj") || exists("*.sln"))
                                                 base = ".NET project";
        else if (exists("CMakeLists.txt") || exists("Makefile"))
                                                 base = "C/C++ project";
        else if (exists("pubspec.yaml"))         base = "Flutter/Dart project";
        else                                     base = "Software project";

        // Append framework hint for Node projects
        if (base.startsWith("Node.js")) {
            Path pkg = root.resolve("package.json");
            if (Files.exists(pkg)) {
                try {
                    String content = new String(Files.readAllBytes(pkg));
                    if (content.contains("\"react\""))       base += " · React";
                    else if (content.contains("\"vue\""))    base += " · Vue";
                    else if (content.contains("\"svelte\"")) base += " · Svelte";
                    else if (content.contains("\"next\""))   base += " · Next.js";
                    else if (content.contains("\"nuxt\""))   base += " · Nuxt";
                    else if (content.contains("\"express\""))base += " · Express";
                    else if (content.contains("\"nestjs\"")) base += " · NestJS";
                } catch (IOException ignored) {}
            }
        }

        return base;
    }

    private boolean exists(String name) {
        if (name.contains("*")) {
            // Glob check
            try {
                PathMatcher m = FileSystems.getDefault().getPathMatcher("glob:" + name);
                try (DirectoryStream<Path> ds = Files.newDirectoryStream(root)) {
                    for (Path p : ds) if (m.matches(p.getFileName())) return true;
                }
            } catch (IOException ignored) {}
            return false;
        }
        return Files.exists(root.resolve(name));
    }

    // ── Ignore / filter helpers ──────────────────────────────────────────────

    private List<String> loadGitignore() {
        Path gi = root.resolve(".gitignore");
        if (!Files.exists(gi)) return Collections.emptyList();
        List<String> rules = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(gi.toFile()))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (!line.isEmpty() && !line.startsWith("#")) rules.add(line);
            }
        } catch (IOException ignored) {}
        return rules;
    }

    private boolean matchesIgnoreRule(Path path, List<String> rules) {
        String rel  = root.relativize(path).toString().replace("\\", "/");
        String name = path.getFileName().toString();
        for (String rule : rules) {
            String r = rule.startsWith("/") ? rule.substring(1) : rule;
            if (r.endsWith("/")) r = r.substring(0, r.length() - 1);
            try {
                PathMatcher m = FileSystems.getDefault().getPathMatcher("glob:" + r);
                if (m.matches(Paths.get(name)) || m.matches(Paths.get(rel))) return true;
            } catch (Exception ignored) {}
        }
        return false;
    }

    private boolean shouldSkipDir(String name) {
        return ALWAYS_SKIP.contains(name);
    }

    private boolean shouldSkipFile(String name) {
        for (String pattern : ALWAYS_SKIP) {
            if (pattern.startsWith("*.") && name.endsWith(pattern.substring(1))) return true;
            if (name.equals(pattern)) return true;
        }
        return false;
    }

    private boolean matchesOnly(Path file) {
        if (only.length == 0) return true;
        String rel  = root.relativize(file).toString().replace("\\", "/");
        String name = file.getFileName().toString();
        for (String p : only) {
            try {
                PathMatcher m = FileSystems.getDefault().getPathMatcher("glob:" + p.trim());
                if (m.matches(Paths.get(rel)) || m.matches(Paths.get(name))) return true;
            } catch (Exception ignored) {}
        }
        return false;
    }

    private boolean matchesDrop(Path file) {
        if (drop.length == 0) return false;
        String rel  = root.relativize(file).toString().replace("\\", "/");
        String name = file.getFileName().toString();
        for (String p : drop) {
            try {
                PathMatcher m = FileSystems.getDefault().getPathMatcher("glob:" + p.trim());
                if (m.matches(Paths.get(rel)) || m.matches(Paths.get(name))) return true;
            } catch (Exception ignored) {}
        }
        return false;
    }

    private boolean matchesLang(String name) {
        if (lang == null || lang.isEmpty()) return true;
        List<String> exts = LANG_EXTENSIONS.get(lang.toLowerCase().trim());
        if (exts == null) return true; // unknown lang — don't filter
        for (String ext : exts) if (name.endsWith(ext)) return true;
        return false;
    }

    private boolean isBinary(Path file) {
        try {
            byte[] sample = Files.readAllBytes(file);
            int check = Math.min(sample.length, 8000);
            int nulls = 0;
            for (int i = 0; i < check; i++) if (sample[i] == 0) nulls++;
            return nulls > check * 0.10;
        } catch (IOException e) {
            return true;
        }
    }
}
