package com.anilyse.render;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Writes the compiled context string to a file on disk.
 * Always uses UTF-8 encoding.
 */
public class Emitter {
    public void emit(String content, String outputPath) throws IOException {
        Files.write(Paths.get(outputPath), content.getBytes(StandardCharsets.UTF_8));
    }
}
