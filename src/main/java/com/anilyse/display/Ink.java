package com.anilyse.display;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.fusesource.jansi.Ansi.*;
import static org.fusesource.jansi.Ansi.Color.*;

/**
 * Everything that gets printed to the terminal.
 * Central place for all ANSI colour, layout, spinners, and banners.
 */
public class Ink {

    // -- Banner --

    public static void printBanner() {
        println("");
        System.out.println(ansi().fg(GREEN).bold().a(
            "  ========================================================"
        ).reset());
        System.out.println(ansi().fg(GREEN).bold().a(
            "                      ANILYSE v1.0.0"
        ).reset());
        System.out.println(ansi().fg(GREEN).bold().a(
            "  ========================================================"
        ).reset());
        System.out.println(ansi().fgBright(BLACK).a(
            "  Give your AI a full view of your project."
        ).reset());
        println("");
    }

    // -- Phase display --

    public static void startPhase(String phase, String message) {
        System.out.print(
            ansi().fg(BLACK).bg(GREEN).bold()
                  .a("  " + padRight(phase, 8) + "  ")
                  .reset()
                  .a("  ")
                  .fgBright(BLACK).a(message)
                  .reset()
        );
        System.out.flush();
        spin(500);
    }

    public static void endPhase(String result) {
        System.out.println(
            ansi().a("\r")
                  .fg(GREEN).a("  OK  ").reset()
                  .a(result)
                  .reset()
        );
    }

    // -- Crawl file lines --

    public static void skipLine(String path, String reason) {
        System.out.println(
            ansi().fgBright(BLACK)
                  .a("  -  skip  ")
                  .a(truncate(path, 55))
                  .a("  ")
                  .a(reason)
                  .reset()
        );
    }

    // -- Sentinel live feed --

    public static void sentinelChecking(String fileName) {
        System.out.print(
            ansi().a("\r")
                  .fg(YELLOW).a("  *  ")
                  .reset()
                  .fgBright(BLACK).a("checking  ")
                  .reset()
                  .a(truncate(fileName, 55))
                  .a("          ")
        );
        System.out.flush();
    }

    public static void sentinelHit(String fileName, String ruleName) {
        System.out.println(
            ansi().a("\r")
                  .fg(RED).bold().a("  (!)  HIT   ")
                  .reset()
                  .fg(RED).a(truncate(fileName, 40))
                  .reset()
                  .fgBright(BLACK).a("  [" + ruleName + "]")
                  .reset()
        );
    }

    public static void sentinelClear(String fileName) {
        System.out.print(
            ansi().a("\r")
                  .fg(GREEN).a("  OK  ")
                  .reset()
                  .fgBright(BLACK).a("clear     ")
                  .reset()
                  .a(truncate(fileName, 55))
                  .a("          ")
        );
        System.out.flush();
    }

    // -- Heaviest files table --

    public static void printHeaviest(List<Path> entries, int n) {
        println("");
        System.out.println(ansi().bold().a("  HEAVIEST ENTRIES").reset());
        System.out.println(ansi().fgBright(BLACK).a("  " + "-".repeat(50)).reset());

        List<Path> sorted = new ArrayList<>(entries);
        sorted.sort(new Comparator<Path>() {
            public int compare(Path a, Path b) {
                return Long.compare(safeSize(b), safeSize(a));
            }
        });

        int limit = Math.min(n, sorted.size());
        for (int i = 0; i < limit; i++) {
            Path f   = sorted.get(i);
            long kb  = safeSize(f) / 1024;
            long est = safeSize(f) / 4;
            System.out.println(
                ansi().fg(CYAN).a(String.format("  %6d KB  ", kb)).reset()
                      .a(String.format("%-40s", truncate(f.getFileName().toString(), 40)))
                      .fgBright(BLACK).a(String.format("  ~%,d tokens", est)).reset()
            );
        }
        println("");
    }

    // -- Token summary --

    public static void printTokenSummary(long tokens, int files, long sizeKb) {
        println("");
        System.out.println(ansi().bold().a("  CONTEXT SUMMARY").reset());
        System.out.println(ansi().fgBright(BLACK).a("  " + "-".repeat(40)).reset());
        row("Est. tokens", String.format("%,d", tokens) + "  (~4 chars/token, Claude/GPT scale)");
        row("Files",       files + " source files compiled");
        row("Output size", sizeKb + " KB on disk");
        println("");
    }

    // -- Done banner --

    public static void printDone(String outputPath, int files, long sizeKb, String intent) {
        println("");
        System.out.println(ansi().fg(GREEN).bold().a(
            "  ========================================================"
        ).reset());
        System.out.println(ansi().fg(GREEN).bold().a(
            "                   ANILYSE COMPLETE"
        ).reset());
        System.out.println(ansi().fg(GREEN).bold().a(
            "  ========================================================"
        ).reset());
        println("");
        row("Context",  outputPath);
        row("Project",  intent);
        row("Files",    files + " compiled");
        row("Size",     sizeKb + " KB");
        println("");
        System.out.println(
            ansi().fgBright(BLACK).a("  Your AI now has full project vision.").reset()
        );
        System.out.println(
            ansi().fgBright(BLACK).a("  Paste the context file into Claude, ChatGPT, or any LLM.").reset()
        );
        println("");
    }

    // -- Generic --

    public static void info(String msg) {
        System.out.println(ansi().fgBright(BLACK).a("  " + msg).reset());
    }

    public static void warn(String msg) {
        System.out.println(ansi().fg(YELLOW).a("  (!)  " + msg).reset());
    }

    public static void error(String msg) {
        System.out.println(ansi().fg(RED).a("  ERR  " + msg).reset());
    }

    public static void println(String msg) {
        System.out.println(msg);
    }

    // -- Private helpers --

    private static void spin(int ms) {
        char[] frames = {'|', '/', '-', '\\'};
        long end = System.currentTimeMillis() + ms;
        int i = 0;
        try {
            while (System.currentTimeMillis() < end) {
                System.out.print(ansi().a("  ").fg(GREEN).a(frames[i % frames.length]).reset().a("\b\b\b"));
                System.out.flush();
                Thread.sleep(80);
                i++;
            }
        } catch (InterruptedException ignored) {}
        System.out.print("   \b\b\b");
    }

    private static void row(String label, String value) {
        System.out.println(
            ansi().fgBright(BLACK).a(String.format("  %-12s : ", label)).reset()
                  .fg(CYAN).a(value).reset()
        );
    }

    private static String padRight(String s, int n) {
        if (s.length() >= n) return s;
        return s + " ".repeat(n - s.length());
    }

    private static String truncate(String s, int max) {
        if (s.length() <= max) return s;
        return s.substring(0, max - 3) + "...";
    }

    private static long safeSize(Path p) {
        try { return java.nio.file.Files.size(p); } catch (Exception e) { return 0; }
    }

    // -- Help screens --

    public static void printHelpFormats() {
        println("");
        System.out.println(ansi().bold().a("OUTPUT FORMATS").reset());
        System.out.println(ansi().fgBright(BLACK).a("------------------------------------------").reset());
        println("");
        System.out.println(ansi().fg(CYAN).bold().a("  digest").reset().a("  (default)"));
        System.out.println("    Structured XML. Highest LLM parsing accuracy.");
        System.out.println("    Tags: <context>, <manifest>, <entries>, <entry>");
        System.out.println("    Each entry carries: path, language, size, line-numbered content.");
        System.out.println("    A <intent> block tells the LLM what kind of project it is upfront.");
        System.out.println(ansi().fgBright(BLACK).a("    Use: anilyse . --mode digest").reset());
        System.out.println(ansi().fgBright(BLACK).a("    File: anilyse-context.xml").reset());
        println("");
        System.out.println(ansi().fg(CYAN).bold().a("  prose").reset());
        System.out.println("    GitHub-flavoured Markdown with fenced code blocks.");
        System.out.println("    Best for LLMs that prefer natural document flow.");
        System.out.println(ansi().fgBright(BLACK).a("    Use: anilyse . --mode prose").reset());
        System.out.println(ansi().fgBright(BLACK).a("    File: anilyse-context.md").reset());
        println("");
        System.out.println(ansi().fg(CYAN).bold().a("  raw").reset());
        System.out.println("    Plain UTF-8 with separator lines. Fewest tokens.");
        System.out.println("    Best for models with strict context window limits.");
        System.out.println(ansi().fgBright(BLACK).a("    Use: anilyse . --mode raw").reset());
        System.out.println(ansi().fgBright(BLACK).a("    File: anilyse-context.txt").reset());
        println("");
    }

    public static void printHelpFilters() {
        println("");
        System.out.println(ansi().bold().a("FILTERING OPTIONS").reset());
        System.out.println(ansi().fgBright(BLACK).a("------------------------------------------").reset());
        println("");
        System.out.println(ansi().fg(CYAN).a("  --only").reset().a(" <patterns>    Include only files matching these glob patterns"));
        System.out.println("                       Example: --only \"**/*.java\"");
        System.out.println("                       Example: --only \"src/**/*.ts,**/*.json\"");
        println("");
        System.out.println(ansi().fg(CYAN).a("  --drop").reset().a(" <patterns>    Exclude files matching these glob patterns"));
        System.out.println("                       Example: --drop \"**/*Test.java\"");
        println("");
        System.out.println(ansi().fg(CYAN).a("  --lang").reset().a(" <language>    Include only files of a given language"));
        System.out.println("                       Values: java python js ts go rust ruby php cpp cs kotlin swift");
        println("");
        System.out.println(ansi().fg(CYAN).a("  --depth").reset().a(" <n>          Crawl at most n directory levels deep"));
        System.out.println("                       Example: --depth 3  (only top 3 levels)");
        println("");
        System.out.println(ansi().fg(CYAN).a("  --since").reset().a(" <date>       Only files modified on or after YYYY-MM-DD"));
        System.out.println("                       Example: --since 2024-06-01");
        println("");
        System.out.println(ansi().fg(CYAN).a("  --ignore-ignores").reset().a("     Disable .gitignore processing (include everything)"));
        println("");
    }

    public static void printHelpSecurity() {
        println("");
        System.out.println(ansi().bold().a("SENTINEL -- SECRET DETECTION").reset());
        System.out.println(ansi().fgBright(BLACK).a("------------------------------------------").reset());
        println("");
        System.out.println("  Anilyse always runs secret detection on every file before compiling.");
        System.out.println("  Anything flagged is redacted in the output with a [REDACTED] marker.");
        println("");
        System.out.println(ansi().bold().a("  Detected patterns include:").reset());
        System.out.println("    - AWS Access Key / Secret Key / Session Token");
        System.out.println("    - GitHub PAT, OAuth Token, App Token");
        System.out.println("    - GitLab Token");
        System.out.println("    - Slack Bot/User Token, Webhook URL");
        System.out.println("    - Discord Bot Token");
        System.out.println("    - Google API Key, OAuth Token, Firebase Key");
        System.out.println("    - Stripe Secret/Publishable Key");
        System.out.println("    - Twilio, SendGrid, Mailgun credentials");
        System.out.println("    - OpenAI, Anthropic, HuggingFace API Keys");
        System.out.println("    - RSA, EC, PKCS8, PGP, OpenSSH private keys");
        System.out.println("    - Hardcoded passwords, secrets, API keys");
        System.out.println("    - Bearer tokens in headers");
        System.out.println("    - Database connection strings (MongoDB, MySQL, Postgres, Redis)");
        println("");
        System.out.println("  Use " + ansi().fg(CYAN).a("--sentinel").reset() + " to see a live per-file detection feed while compiling.");
        println("");
    }

    public static void printHelpExamples() {
        println("");
        System.out.println(ansi().bold().a("EXAMPLES").reset());
        System.out.println(ansi().fgBright(BLACK).a("------------------------------------------").reset());
        println("");
        System.out.println(ansi().bold().a("  Basic").reset());
        System.out.println("    anilyse .                         Compile current directory");
        System.out.println("    anilyse ~/projects/myapp          Compile a specific project");
        System.out.println("    anilyse . --mode prose            Markdown output");
        System.out.println("    anilyse . --mode raw              Plain text output");
        println("");
        System.out.println(ansi().bold().a("  Filtering").reset());
        System.out.println("    anilyse . --only \"**/*.java\"      Java files only");
        System.out.println("    anilyse . --drop \"**/*Test*\"      Exclude test files");
        System.out.println("    anilyse . --lang go               Go files only");
        System.out.println("    anilyse . --depth 2               Top 2 directory levels only");
        System.out.println("    anilyse . --since 2024-01-01      Recently modified files only");
        println("");
        System.out.println(ansi().bold().a("  Output control").reset());
        System.out.println("    anilyse . --map                   Include file tree in output");
        System.out.println("    anilyse . --slim                  Strip blank lines (fewer tokens)");
        System.out.println("    anilyse . --bare                  No line numbers");
        System.out.println("    anilyse . --summary               First 10 lines per file only");
        System.out.println("    anilyse . --clipboard             Copy to clipboard after compile");
        System.out.println("    anilyse . -o ~/Desktop/ctx.xml    Save to a specific path");
        System.out.println("    anilyse . --no-dialog             Skip file-picker, write to cwd");
        println("");
        System.out.println(ansi().bold().a("  Security").reset());
        System.out.println("    anilyse . --sentinel              Live secret-detection feed");
        println("");
        System.out.println(ansi().bold().a("  Help").reset());
        System.out.println("    anilyse --help-formats            Output format details");
        System.out.println("    anilyse --help-filters            Filtering option details");
        System.out.println("    anilyse --help-security           Sentinel detection details");
        System.out.println("    anilyse --help-examples           This screen");
        println("");
    }
}

// Made with Bob
