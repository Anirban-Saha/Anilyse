package com.anilyse;

import com.anilyse.engine.ProjectCrawler;
import com.anilyse.engine.CrawlManifest;
import com.anilyse.engine.ContextBuilder;
import com.anilyse.render.RenderMode;
import com.anilyse.render.Emitter;
import com.anilyse.vault.SecretSentinel;
import com.anilyse.display.Ink;
import picocli.CommandLine;
import picocli.CommandLine.*;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;

@Command(
    name = "anilyse",
    version = "anilyse 1.0.0",
    description = {
        "",
        "@|bold,green  █████╗ ███╗   ██╗██╗██╗  ██╗   ██╗███████╗███████╗|@",
        "@|bold,green ██╔══██╗████╗  ██║██║██║  ╚██╗ ██╔╝██╔════╝██╔════╝|@",
        "@|bold,green ███████║██╔██╗ ██║██║██║   ╚████╔╝ ███████╗█████╗  |@",
        "@|bold,green ██╔══██║██║╚██╗██║██║██║    ╚██╔╝  ╚════██║██╔══╝  |@",
        "@|bold,green ██║  ██║██║ ╚████║██║███████╗██║   ███████║███████╗|@",
        "@|bold,green ╚═╝  ╚═╝╚═╝  ╚═══╝╚═╝╚══════╝╚═╝   ╚══════╝╚══════╝|@",
        "",
        "  @|faint Give your AI a full view of your project.|@  @|yellow v1.0.0|@",
        "",
        "  Usage: anilyse [<path>] [options]",
        "  More:  anilyse --help-examples | --help-formats | --help-filters | --help-security",
        ""
    },
    mixinStandardHelpOptions = true,
    optionListHeading = "%n@|bold Options:|@%n",
    sortOptions = false
)
public class CLI implements Callable<Integer> {

    @Parameters(
        index = "0",
        paramLabel = "<path>",
        arity = "0..1",
        description = "Project directory to compile (default: current directory)"
    )
    private String targetPath;

    // -- Output --

    @Option(names = {"-m", "--mode"}, paramLabel = "<mode>", defaultValue = "digest",
        description = "Output mode: digest (default), prose, raw")
    private String mode;

    @Option(names = {"-o", "--output"}, paramLabel = "<file>",
        description = "Save to this path (skips dialog)")
    private String outputFile;

    @Option(names = {"--no-dialog"},
        description = "Write to cwd, skip file-picker")
    private boolean noDialog = false;

    // -- Content shaping --

    @Option(names = {"--map"},
        description = "Embed file tree in output")
    private boolean map = false;

    @Option(names = {"--slim"},
        description = "Strip blank lines (fewer tokens)")
    private boolean slim = false;

    @Option(names = {"--bare"},
        description = "Omit line numbers")
    private boolean bare = false;

    @Option(names = {"--summary"},
        description = "First 10 lines per file only")
    private boolean summary = false;

    // -- Filtering --

    @Option(names = {"--only"}, paramLabel = "<patterns>", split = ",",
        description = "Include only matching files (glob, comma-separated)")
    private String[] only;

    @Option(names = {"--drop"}, paramLabel = "<patterns>", split = ",",
        description = "Exclude matching files")
    private String[] drop;

    @Option(names = {"--lang"}, paramLabel = "<language>",
        description = "Filter by language: java python js ts go rust...")
    private String lang;

    @Option(names = {"--depth"}, paramLabel = "<n>",
        description = "Max directory depth")
    private Integer depth;

    @Option(names = {"--since"}, paramLabel = "<YYYY-MM-DD>",
        description = "Files modified after this date")
    private String since;

    @Option(names = {"--ignore-ignores"},
        description = "Ignore .gitignore rules")
    private boolean ignoreIgnores = false;

    // -- Post-compile --

    @Option(names = {"--sentinel"},
        description = "Live secret-detection feed")
    private boolean sentinel = false;

    @Option(names = {"--clipboard"},
        description = "Copy output to clipboard")
    private boolean clipboard = false;

    @Option(names = {"--heaviest"}, paramLabel = "<n>", defaultValue = "5",
        description = "Show N heaviest files (default: 5)")
    private int heaviest;

    @Option(names = {"--no-tokens"},
        description = "Hide token estimate")
    private boolean noTokens = false;

    // -- Help subcommands --

    @Option(names = {"--help-formats"},
        description = "Output format details")
    private boolean helpFormats = false;

    @Option(names = {"--help-filters"},
        description = "Filtering options explained")
    private boolean helpFilters = false;

    @Option(names = {"--help-security"},
        description = "What secrets get detected")
    private boolean helpSecurity = false;

    @Option(names = {"--help-examples"},
        description = "Usage examples")
    private boolean helpExamples = false;

    // -- Run --

    @Override
    public Integer call() throws Exception {
        // Handle help subcommands
        if (helpFormats) {
            Ink.printHelpFormats();
            return 0;
        }
        if (helpFilters) {
            Ink.printHelpFilters();
            return 0;
        }
        if (helpSecurity) {
            Ink.printHelpSecurity();
            return 0;
        }
        if (helpExamples) {
            Ink.printHelpExamples();
            return 0;
        }

        // If no path provided, show help
        if (targetPath == null || targetPath.isEmpty()) {
            new CommandLine(this).usage(System.out);
            return 0;
        }

        // Print banner when actually running
        Ink.printBanner();

        Path root = Paths.get(targetPath).toAbsolutePath().normalize();
        RenderMode renderMode = RenderMode.from(mode);
        LocalDate sinceDate = since != null ? LocalDate.parse(since) : null;

        Ink.info("Project  : " + root);
        Ink.info("Mode     : " + renderMode.label());
        Ink.println("");

        // -- Phase 1: Crawl --
        Ink.startPhase("CRAWL", "Reading the project structure...");
        ProjectCrawler crawler = new ProjectCrawler(root, only, drop, lang, !ignoreIgnores, depth, sinceDate);
        CrawlManifest manifest = crawler.crawl();
        Ink.endPhase(manifest.entries().size() + " entries found, " + manifest.skipped() + " skipped");

        if (manifest.entries().isEmpty()) {
            Ink.error("No source files found. Try adjusting --only, --drop, or --depth.");
            return 1;
        }

        Ink.info("Project type detected: " + manifest.projectIntent());
        Ink.println("");

        if (heaviest > 0) {
            Ink.printHeaviest(manifest.entries(), heaviest);
        }

        // -- Phase 2: Sentinel --
        Ink.startPhase("SENTINEL", "Inspecting every file for sensitive data...");
        SecretSentinel sec = new SecretSentinel();
        List<SecretSentinel.Finding> findings = sec.inspect(manifest.entries(), sentinel);
        if (findings.isEmpty()) {
            Ink.endPhase("Sentinel found nothing suspicious -- all clear");
        } else {
            Ink.endPhase("Sentinel flagged " + findings.size() + " item(s) -- redacted from output");
            for (SecretSentinel.Finding f : findings) {
                Ink.warn("  [" + f.ruleName() + "]  " + f.fileName());
            }
            Ink.println("");
        }

        // -- Phase 3: Compile --
        Ink.startPhase("COMPILE", "Compiling context for AI consumption...");
        ContextBuilder builder = new ContextBuilder(root, slim, !bare, map, summary, manifest.projectIntent());
        String compiled = builder.compile(manifest.entries(), findings, renderMode);
        Ink.endPhase("Context compiled -- " + manifest.entries().size() + " files, "
            + String.format("%,d", compiled.length() / 4) + " est. tokens");

        // -- Phase 4: Emit --
        String resolvedPath = resolveOutputPath(renderMode);
        Ink.startPhase("EMIT", "Writing context to disk...");
        new Emitter().emit(compiled, resolvedPath);
        long sizeKb = java.nio.file.Files.size(Paths.get(resolvedPath)) / 1024;
        Ink.endPhase("Written -- " + sizeKb + " KB  ->  " + resolvedPath);

        // -- Token summary --
        if (!noTokens) {
            Ink.printTokenSummary(compiled.length() / 4, manifest.entries().size(), sizeKb);
        }

        // -- Clipboard --
        if (clipboard) {
            Ink.startPhase("CLIP", "Copying to clipboard...");
            try {
                java.awt.Toolkit.getDefaultToolkit()
                    .getSystemClipboard()
                    .setContents(new java.awt.datatransfer.StringSelection(compiled), null);
                Ink.endPhase("Copied -- paste directly into your AI chat");
            } catch (Exception e) {
                Ink.warn("Clipboard unavailable in this environment. Use the file instead.");
            }
        }

        // -- Done --
        Ink.printDone(resolvedPath, manifest.entries().size(), sizeKb, manifest.projectIntent());

        // -- Open file location --
        openFileLocation(Paths.get(resolvedPath).toAbsolutePath());

        return 0;
    }

    // -- File picker / path resolution --

    private String resolveOutputPath(RenderMode renderMode) {
        if (outputFile != null) return outputFile;

        String defaultName = "anilyse-context." + renderMode.extension();

        if (noDialog || GraphicsEnvironment.isHeadless()) {
            return defaultName;
        }

        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}

        JFrame frame = new JFrame();
        frame.setAlwaysOnTop(true);
        frame.setVisible(false);

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save Anilyse Context");
        chooser.setSelectedFile(new File(System.getProperty("user.home"), defaultName));
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);

        chooser.addChoosableFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
            renderMode.fileDescription(), renderMode.extension()));
        chooser.setAcceptAllFileFilterUsed(true);

        int result = chooser.showSaveDialog(frame);
        frame.dispose();

        if (result == JFileChooser.APPROVE_OPTION) {
            String chosen = chooser.getSelectedFile().getAbsolutePath();
            if (!chosen.endsWith("." + renderMode.extension())) {
                chosen = chosen + "." + renderMode.extension();
            }
            return chosen;
        }

        Ink.warn("File dialog cancelled -- saving to current directory.");
        return defaultName;
    }

    private void openFileLocation(Path output) {
        try {
            String os = System.getProperty("os.name").toLowerCase();
            if (os.contains("win")) {
                new ProcessBuilder("explorer.exe", "/select,", output.toString()).start();
            } else if (os.contains("mac")) {
                new ProcessBuilder("open", "-R", output.toString()).start();
            } else {
                new ProcessBuilder("xdg-open", output.getParent().toString()).start();
            }
        } catch (Exception ignored) {
        }
    }
}

// Made with Bob
