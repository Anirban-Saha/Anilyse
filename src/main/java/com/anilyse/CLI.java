package com.anilyse;

import com.anilyse.engine.ProjectCrawler;
import com.anilyse.engine.CrawlManifest;
import com.anilyse.engine.ContextBuilder;
import com.anilyse.render.RenderMode;
import com.anilyse.render.Emitter;
import com.anilyse.utils.ContentOptimizer;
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
    version = "anilyse 1.1.1",
    customSynopsis = {
        "",
        "@|bold Usage:|@ anilyse @|yellow <path>|@ [@|cyan options|@]",
        "",
        "@|bold Quick Start:|@",
        "  anilyse .                    @|faint # Compile current directory|@",
        "  anilyse ~/my-project         @|faint # Compile specific project|@",
        "  anilyse . --mode prose       @|faint # Markdown output|@",
        "",
        "@|bold More Help:|@",
        "  anilyse @|cyan --help-examples|@   @|faint # Usage examples|@",
        "  anilyse @|cyan --help-formats|@    @|faint # Output format details|@",
        "  anilyse @|cyan --help-filters|@    @|faint # Filtering options|@",
        "  anilyse @|cyan --help-security|@   @|faint # Security scanning info|@",
        ""
    },
    header = {
        "",
        "@|bold,green  █████╗ ███╗   ██╗██╗██╗  ██╗   ██╗███████╗███████╗|@",
        "@|bold,green ██╔══██╗████╗  ██║██║██║  ╚██╗ ██╔╝██╔════╝██╔════╝|@",
        "@|bold,green ███████║██╔██╗ ██║██║██║   ╚████╔╝ ███████╗█████╗  |@",
        "@|bold,green ██╔══██║██║╚██╗██║██║██║    ╚██╔╝  ╚════██║██╔══╝  |@",
        "@|bold,green ██║  ██║██║ ╚████║██║███████╗██║   ███████║███████╗|@",
        "@|bold,green ╚═╝  ╚═╝╚═╝  ╚═══╝╚═╝╚══════╝╚═╝   ╚══════╝╚══════╝|@",
        "",
        "  @|faint Give your AI a full view of your project.|@  @|yellow v1.1.1|@",
        ""
    },
    mixinStandardHelpOptions = true,
    optionListHeading = "%n@|bold Common Options:|@%n",
    sortOptions = false,
    showDefaultValues = true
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
        
        // Interactive mode selection if not specified
        if (mode.equals("digest")) {
            // Check if user explicitly set mode or it's just the default
            // If it's the default, prompt for selection
            String selectedMode = promptForMode();
            if (selectedMode != null) {
                mode = selectedMode;
            }
        }
        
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

        // -- Phase 3.5: Optimize (user prompt) --
        double sizeMB = ContentOptimizer.getContentSizeMB(compiled);
        if (ContentOptimizer.shouldOptimize(sizeMB)) {
            Ink.startPhase("OPTIMIZE", "Optimizing content...");
            
            String optimized;
            switch (renderMode) {
                case DIGEST:
                    optimized = ContentOptimizer.optimizeXmlContent(compiled);
                    break;
                case PROSE:
                    optimized = ContentOptimizer.optimizeMarkdownContent(compiled);
                    break;
                case RAW:
                    optimized = ContentOptimizer.optimizePlainContent(compiled);
                    break;
                default:
                    throw new IllegalStateException("Unexpected render mode: " + renderMode);
            }
            
            double newSizeMB = ContentOptimizer.getContentSizeMB(optimized);
            long originalBytes = ContentOptimizer.getContentSizeBytes(compiled);
            long optimizedBytes = ContentOptimizer.getContentSizeBytes(optimized);
            double reductionPercent = ((double)(originalBytes - optimizedBytes) / originalBytes) * 100.0;
            
            Ink.endPhase(String.format("Optimized from %.2f MB to %.2f MB (%.1f%% reduction)",
                sizeMB, newSizeMB, reductionPercent));
            compiled = optimized;
            Ink.println("");
        }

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
    // -- Interactive mode selector --
    
    private String promptForMode() {
        System.out.println();
        System.out.println("  Select output format:");
        System.out.println();
        
        String[] modes = {"digest", "prose", "raw"};
        String[] descriptions = {
            "XML format - Best for AI parsing accuracy",
            "Markdown format - Natural document flow",
            "Plain text - Minimal tokens, smallest size"
        };
        
        int selected = 0;
        
        try {
            // Enable raw mode for reading arrow keys
            String[] cmd = {"/bin/sh", "-c", "stty raw </dev/tty"};
            if (System.getProperty("os.name").toLowerCase().contains("win")) {
                // Windows doesn't support stty, use simpler approach
                return promptForModeSimple(modes, descriptions);
            }
            
            Runtime.getRuntime().exec(cmd).waitFor();
            
            while (true) {
                // Clear and redraw menu
                System.out.print("\033[2J\033[H"); // Clear screen
                System.out.println();
                System.out.println("  Select output format (use arrow keys, press Enter to confirm):");
                System.out.println();
                
                for (int i = 0; i < modes.length; i++) {
                    if (i == selected) {
                        System.out.println("  > " + modes[i] + " - " + descriptions[i]);
                    } else {
                        System.out.println("    " + modes[i] + " - " + descriptions[i]);
                    }
                }
                System.out.println();
                
                int c = System.in.read();
                
                if (c == 27) { // ESC sequence
                    System.in.read(); // skip [
                    int arrow = System.in.read();
                    if (arrow == 65) { // Up arrow
                        selected = (selected - 1 + modes.length) % modes.length;
                    } else if (arrow == 66) { // Down arrow
                        selected = (selected + 1) % modes.length;
                    }
                } else if (c == 10 || c == 13) { // Enter
                    break;
                }
            }
            
            // Restore terminal
            cmd = new String[]{"/bin/sh", "-c", "stty cooked </dev/tty"};
            Runtime.getRuntime().exec(cmd).waitFor();
            
            System.out.println("  Selected: " + modes[selected]);
            System.out.println();
            return modes[selected];
            
        } catch (Exception e) {
            // Fallback to simple prompt
            return promptForModeSimple(modes, descriptions);
        }
    }
    
    private String promptForModeSimple(String[] modes, String[] descriptions) {
        System.out.println("  1. " + modes[0] + " - " + descriptions[0]);
        System.out.println("  2. " + modes[1] + " - " + descriptions[1]);
        System.out.println("  3. " + modes[2] + " - " + descriptions[2]);
        System.out.println();
        System.out.print("  Enter choice (1-3) or press Enter for default [1]: ");
        System.out.flush();
        
        try {
            java.io.BufferedReader reader = new java.io.BufferedReader(
                new java.io.InputStreamReader(System.in));
            String input = reader.readLine();
            System.out.println();
            
            if (input == null || input.trim().isEmpty()) {
                return modes[0]; // default
            }
            
            int choice = Integer.parseInt(input.trim());
            if (choice >= 1 && choice <= 3) {
                return modes[choice - 1];
            }
            
            return modes[0]; // default on invalid input
        } catch (Exception e) {
            return modes[0]; // default on error
        }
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
