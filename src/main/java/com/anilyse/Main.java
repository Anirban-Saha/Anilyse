package com.anilyse;

import org.fusesource.jansi.AnsiConsole;
import picocli.CommandLine;

public class Main {
    public static void main(String[] args) {
        AnsiConsole.systemInstall();
        int exit = new CommandLine(new CLI()).execute(args);
        AnsiConsole.systemUninstall();
        System.exit(exit);
    }
}
