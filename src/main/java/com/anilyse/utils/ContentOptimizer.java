package com.anilyse.utils;

import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Optimizes content size to fit within target limits for AI consumption.
 * Intelligently reduces file content while preserving structure and readability.
 */
public class ContentOptimizer {
    
    private static final long TARGET_SIZE_BYTES = 1_250_000L; // 1.25 MB
    private static final long ONE_MB = 1_048_576L;
    
    /**
     * Check if content exceeds the target size threshold.
     */
    public static boolean exceedsTargetSize(String content) {
        return getContentSizeBytes(content) > TARGET_SIZE_BYTES;
    }
    
    /**
     * Get content size in bytes (UTF-8 encoding).
     */
    public static long getContentSizeBytes(String content) {
        return content.getBytes(StandardCharsets.UTF_8).length;
    }
    
    /**
     * Get content size in kilobytes.
     */
    public static long getContentSizeKB(String content) {
        return getContentSizeBytes(content) / 1024;
    }
    
    /**
     * Get content size in megabytes (rounded to 2 decimal places).
     */
    public static double getContentSizeMB(String content) {
        double bytes = getContentSizeBytes(content);
        return Math.round((bytes / ONE_MB) * 100.0) / 100.0;
    }
    
    /**
     * Prompt user to decide if optimization should be performed.
     * Always shows prompt and asks for user confirmation.
     */
    public static boolean shouldOptimize(double sizeMB) {
        // Show optimization prompt
        System.out.println();
        System.out.println("  ==========================================================");
        System.out.println("    File Size Optimization Available");
        System.out.println("  ==========================================================");
        System.out.println();
        System.out.printf("  Current file size: %.2f MB%n", sizeMB);
        
        if (sizeMB > 1.25) {
            System.out.println("  ! Size exceeds 1.25 MB threshold");
            System.out.println("  Optimization will reduce content to fit within 1.25 MB");
        } else {
            System.out.println("  Size is within limits, but you can still optimize");
            System.out.println("  Optimization will further reduce file size");
        }
        
        System.out.println("  by intelligently trimming file contents while keeping structure");
        System.out.println();
        System.out.print("  Do you want to optimize the output? (y/n): ");
        System.out.flush();
        
        try {
            java.io.BufferedReader reader = new java.io.BufferedReader(
                new java.io.InputStreamReader(System.in));
            String response = reader.readLine();
            System.out.println();
            
            return response != null &&
                   (response.trim().equalsIgnoreCase("y") ||
                    response.trim().equalsIgnoreCase("yes"));
        } catch (Exception e) {
            System.out.println("  Error reading input, skipping optimization.");
            System.out.println();
            return false;
        }
    }
    
    /**
     * Optimize XML content by reducing CDATA sections.
     */
    public static String optimizeXmlContent(String content) {
        long currentSize = getContentSizeBytes(content);
        if (currentSize <= TARGET_SIZE_BYTES) {
            return content;
        }
        
        double reductionRatio = (double) TARGET_SIZE_BYTES / currentSize;
        
        // Match CDATA sections: <![CDATA[...]]>
        Pattern pattern = Pattern.compile("<!\\[CDATA\\[(.*?)\\]\\]>", Pattern.DOTALL);
        Matcher matcher = pattern.matcher(content);
        StringBuilder result = new StringBuilder();
        int lastEnd = 0;
        
        while (matcher.find()) {
            // Append text before CDATA
            result.append(content, lastEnd, matcher.start());
            
            // Get CDATA content and reduce it
            String cdataContent = matcher.group(1);
            String reducedContent = reduceContent(cdataContent, reductionRatio);
            
            // Append reduced CDATA
            result.append("<![CDATA[");
            result.append(reducedContent);
            result.append("]]>");
            
            lastEnd = matcher.end();
        }
        
        // Append remaining content
        result.append(content.substring(lastEnd));
        return result.toString();
    }
    
    /**
     * Optimize Markdown content by reducing code blocks.
     */
    public static String optimizeMarkdownContent(String content) {
        long currentSize = getContentSizeBytes(content);
        if (currentSize <= TARGET_SIZE_BYTES) {
            return content;
        }
        
        double reductionRatio = (double) TARGET_SIZE_BYTES / currentSize;
        
        // Match fenced code blocks: ```language\n...\n```
        Pattern pattern = Pattern.compile("(```[a-z]*\\n)(.*?)(\\n```)", Pattern.DOTALL);
        Matcher matcher = pattern.matcher(content);
        StringBuilder result = new StringBuilder();
        int lastEnd = 0;
        
        while (matcher.find()) {
            // Append text before code block
            result.append(content, lastEnd, matcher.start());
            
            String openFence = matcher.group(1);
            String codeContent = matcher.group(2);
            String closeFence = matcher.group(3);
            
            // Reduce code content
            String reducedCode = reduceContent(codeContent, reductionRatio);
            
            // Append reduced code block
            result.append(openFence);
            result.append(reducedCode);
            result.append(closeFence);
            
            lastEnd = matcher.end();
        }
        
        // Append remaining content
        result.append(content.substring(lastEnd));
        
        // If still too large, apply more aggressive reduction
        String optimized = result.toString();
        int iterations = 0;
        while (getContentSizeBytes(optimized) > TARGET_SIZE_BYTES && iterations < 5) {
            reductionRatio *= 0.8;
            optimized = optimizeMarkdownContent(content, reductionRatio);
            iterations++;
        }
        
        return optimized;
    }
    
    /**
     * Helper method for iterative markdown optimization.
     */
    private static String optimizeMarkdownContent(String content, double reductionRatio) {
        Pattern pattern = Pattern.compile("(```[a-z]*\\n)(.*?)(\\n```)", Pattern.DOTALL);
        Matcher matcher = pattern.matcher(content);
        StringBuilder result = new StringBuilder();
        int lastEnd = 0;
        
        while (matcher.find()) {
            result.append(content, lastEnd, matcher.start());
            
            String openFence = matcher.group(1);
            String codeContent = matcher.group(2);
            String closeFence = matcher.group(3);
            
            String reducedCode = reduceContent(codeContent, reductionRatio);
            
            result.append(openFence);
            result.append(reducedCode);
            result.append(closeFence);
            
            lastEnd = matcher.end();
        }
        
        result.append(content.substring(lastEnd));
        return result.toString();
    }
    
    /**
     * Optimize plain text content by truncating file sections.
     */
    public static String optimizePlainContent(String content) {
        long currentSize = getContentSizeBytes(content);
        if (currentSize <= TARGET_SIZE_BYTES) {
            return content;
        }
        
        double reductionRatio = (double) TARGET_SIZE_BYTES / currentSize;
        
        // Split by file separators (80 equals signs)
        String[] sections = content.split("(?m)^={80}$");
        
        if (sections.length <= 1) {
            // No sections, just truncate
            return truncateToSize(content, TARGET_SIZE_BYTES);
        }
        
        // Start with header section
        StringBuilder result = new StringBuilder(sections[0]);
        
        // Process each file section
        for (int i = 1; i < sections.length; i++) {
            String section = sections[i];
            String[] lines = section.split("\n");
            
            // Keep at least 20 lines or proportional amount
            int linesToKeep = Math.max(20, (int) (lines.length * reductionRatio));
            
            StringBuilder reducedSection = new StringBuilder();
            for (int j = 0; j < Math.min(linesToKeep, lines.length); j++) {
                reducedSection.append(lines[j]).append("\n");
            }
            
            // Add truncation notice if needed
            if (linesToKeep < lines.length) {
                reducedSection.append("... (content truncated to fit 1.5 MB limit) ...\n");
            }
            
            // Add separator if not last section
            if (i < sections.length - 1) {
                reducedSection.append("=".repeat(80));
            }
            
            // Check if adding this section would exceed limit
            if (getContentSizeBytes(result.toString() + reducedSection.toString()) > TARGET_SIZE_BYTES) {
                break;
            }
            
            result.append(reducedSection);
        }
        
        return result.toString();
    }
    
    /**
     * Reduce content by keeping only a proportion of lines.
     */
    private static String reduceContent(String content, double ratio) {
        String[] lines = content.split("\n", -1);
        int linesToKeep = Math.max(15, (int) (lines.length * ratio));
        
        if (linesToKeep >= lines.length) {
            return content;
        }
        
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < linesToKeep; i++) {
            result.append(lines[i]);
            if (i < linesToKeep - 1) {
                result.append("\n");
            }
        }
        
        result.append("\n... (content truncated to fit 1.25 MB limit - ");
        result.append(lines.length - linesToKeep);
        result.append(" lines omitted) ...");
        
        return result.toString();
    }
    
    /**
     * Truncate content to fit within size limit.
     */
    private static String truncateToSize(String content, long maxBytes) {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        if (bytes.length <= maxBytes) {
            return content;
        }
        
        // Leave room for truncation message
        int truncateAt = (int) maxBytes - 200;
        String truncated = new String(bytes, 0, truncateAt, StandardCharsets.UTF_8);
        
        // Try to truncate at last newline
        int lastNewline = truncated.lastIndexOf('\n');
        if (lastNewline > 0) {
            truncated = truncated.substring(0, lastNewline);
        }
        
        return truncated + "\n\n... (content truncated to fit size limit) ...";
    }
}

// Made with Bob
