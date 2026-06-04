# Anilyse

**Pack your entire repository into a single AI-ready file.**

A full-featured CLI tool written in Java that bundles your codebase into a structured format optimized for AI consumption. Drop the output into Claude, ChatGPT, or any LLM and give it full context of your project.

```
 █████╗ ███╗   ██╗██╗██╗  ██╗   ██╗███████╗███████╗
██╔══██╗████╗  ██║██║██║  ╚██╗ ██╔╝██╔════╝██╔════╝
███████║██╔██╗ ██║██║██║   ╚████╔╝ ███████╗█████╗  
██╔══██║██║╚██╗██║██║██║    ╚██╔╝  ╚════██║██╔══╝  
██║  ██║██║ ╚████║██║███████╗██║   ███████║███████╗
╚═╝  ╚═╝╚═╝  ╚═══╝╚═╝╚══════╝╚═╝   ╚══════╝╚══════╝
```

---

## Features

- 🎯 **Smart Filtering** - Respects `.gitignore`, excludes binaries, build artifacts, and lock files automatically
- 🔒 **Secret Detection** - Built-in security scanner detects and redacts 25+ types of secrets (API keys, tokens, private keys)
- 📊 **Multiple Formats** - Output as XML (best for AI), Markdown, or plain text
- 🎨 **File Tree Visualization** - Optional directory structure diagram in output
- 📦 **Token Estimation** - Shows estimated token count for LLM context planning
- 🔍 **Advanced Filtering** - Include/exclude by glob patterns, language, depth, or modification date
- 📋 **Clipboard Support** - Copy output directly to clipboard
- 🚀 **Fast & Lightweight** - Single JAR file, no runtime dependencies

---

## Requirements

- **Java 21+** — [Download from Adoptium](https://adoptium.net)
- **Maven 3.8+** (for building from source)
  - macOS: `brew install maven`
  - Linux: `sudo apt install maven`
  - Windows: [Download](https://maven.apache.org/download.cgi) or `winget install Apache.Maven`

---

## Installation

### Quick Install (Recommended)

#### macOS / Linux

```bash
git clone https://github.com/Anirban-Saha/Anilyse.git
cd Anilyse
chmod +x install.sh
./install.sh
```

The installer will:
1. Check for Java 21+ and Maven
2. Build the project
3. Install to `~/.local/bin/anilyse`
4. Prompt you to add `~/.local/bin` to your PATH if needed

Add to your shell profile if needed:
```bash
echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.zshrc  # or ~/.bashrc
source ~/.zshrc
```

#### Windows

```powershell
git clone https://github.com/Anirban-Saha/Anilyse.git
cd Anilyse
.\install.bat
```

The installer will:
1. Check for Java 21+ and Maven
2. Build the project
3. Install to `%USERPROFILE%\.anilyse\anilyse.jar`
4. Create wrapper script at `%USERPROFILE%\AppData\Local\Microsoft\WindowsApps\anilyse.bat`

The command will be available immediately in any new terminal.

### Manual Installation

```bash
git clone https://github.com/Anirban-Saha/Anilyse.git
cd Anilyse
mvn clean package
```

The JAR will be at `target/anilyse-1.1.1.jar`. Run it directly:
```bash
java -jar target/anilyse-1.1.1.jar <path>
```

---

## Usage

### Basic Examples

```bash
# Pack the current directory (XML output)
anilyse .

# Pack a specific project
anilyse ~/projects/my-app

# Markdown output
anilyse . --mode prose

# Plain text output
anilyse . --mode raw

# Custom output file
anilyse . -o context.xml

# Show file tree in output
anilyse . --map

# Run security audit (detects API keys, secrets)
anilyse . --sentinel

# Copy output to clipboard
anilyse . --clipboard
```

### Filtering

```bash
# Include only certain files
anilyse . --only "**/*.java,**/*.xml"

# Exclude test files
anilyse . --drop "**/*Test.java,**/*.spec.ts"

# Filter by language
anilyse . --lang java

# Limit directory depth
anilyse . --depth 3

# Only recently modified files
anilyse . --since 2024-01-01

# Ignore .gitignore rules (include everything)
anilyse . --ignore-ignores
```

### Output Control

```bash
# Strip blank lines (fewer tokens)
anilyse . --slim

# Omit line numbers
anilyse . --bare

# Summary mode (first 10 lines per file)
anilyse . --summary

# Show top 10 largest files
anilyse . --heaviest 10

# Hide token estimate
anilyse . --no-tokens

# Skip file-picker dialog
anilyse . --no-dialog
```

### Get Help

```bash
# Show all options
anilyse --help

# Learn about output formats
anilyse --help-formats

# Learn about filtering
anilyse --help-filters

# Learn about security scanning
anilyse --help-security

# See more examples
anilyse --help-examples

# Show version
anilyse --version
```

---

## Output Formats

### XML (digest) - Default

Structured XML with rich metadata. Best for AI parsing accuracy.

```xml
<?xml version="1.0" encoding="UTF-8"?>
<repository>
  <metadata>
    <generated-by>anilyse v1.1.1</generated-by>
    <timestamp>2025-05-24 10:30:00</timestamp>
    <file-count>42</file-count>
  </metadata>
  <files>
    <file path="src/main/java/com/example/App.java">
      <![CDATA[
        1 | package com.example;
        2 |
        3 | public class App { ... }
      ]]>
    </file>
  </files>
</repository>
```

### Markdown (prose)

GitHub-flavored Markdown with fenced code blocks. Great for documentation or markdown-aware LLMs.

### Plain Text (raw)

Simple separator-based format. Smallest file size, best for strict token limits.

---

## What Gets Ignored Automatically

Anilyse never packs:

- `.git/` directory
- `node_modules/`, `dist/`, `build/`, `target/`, `.next/`, `out/`
- Binary files (images, videos, archives, executables, PDFs)
- Files over 5 MB
- Lock files (`package-lock.json`, `yarn.lock`, `Cargo.lock`, `Gemfile.lock`)
- `.DS_Store`, log files, temp files
- Everything in your `.gitignore`

---

## Security Audit

Run with `--sentinel` to scan for sensitive data. Anilyse detects:

- **Cloud Credentials**: AWS keys, Google Cloud, Azure tokens
- **API Keys**: GitHub, GitLab, Slack, Discord, Stripe, OpenAI, Anthropic
- **Private Keys**: RSA, EC, PKCS8, PGP, OpenSSH
- **Database Credentials**: MongoDB, MySQL, PostgreSQL, Redis connection strings
- **Generic Secrets**: Hardcoded passwords, API keys, bearer tokens

All findings are **automatically redacted** in the output with `[REDACTED]` markers.

---

## Building from Source

```bash
# Clone the repository
git clone https://github.com/Anirban-Saha/Anilyse.git
cd Anilyse

# Build fat JAR (includes all dependencies)
mvn clean package

# The JAR is at:
# target/anilyse-1.1.1.jar

# Run it:
java -jar target/anilyse-1.1.1.jar --help
```

---

## Project Structure

```
anilyse/
├── pom.xml                          Maven build file
├── install.sh                       Mac/Linux installer
├── install.bat                      Windows installer
└── src/main/java/com/anilyse/
    ├── Main.java                    Entry point
    ├── CLI.java                     CLI command & flags (picocli)
    ├── engine/
    │   ├── ProjectCrawler.java      File discovery + .gitignore
    │   ├── ContextBuilder.java      XML / Markdown / plain builder
    │   └── CrawlManifest.java       Scan results
    ├── render/
    │   ├── RenderMode.java          Output format enum
    │   └── Emitter.java             Writes final file to disk
    ├── vault/
    │   └── SecretSentinel.java      Secret/key pattern detection
    └── display/
        └── Ink.java                 Terminal output & colors
```

---

## Dependencies

| Library | Purpose |
|---------|---------|
| [picocli](https://picocli.info) | CLI argument parsing |
| [jansi](https://fusesource.github.io/jansi/) | ANSI color output on all platforms |
| [gson](https://github.com/google/gson) | JSON support |

All bundled into a single fat JAR - no runtime classpath setup needed.

---

## Use Cases

### 1. Code Review with AI
```bash
anilyse . --mode prose --slim
# Paste into Claude/ChatGPT: "Review this codebase for security issues"
```

### 2. Documentation Generation
```bash
anilyse . --only "src/**/*.java" --map
# Ask AI: "Generate comprehensive API documentation"
```

### 3. Refactoring Assistance
```bash
anilyse . --lang java --drop "**/*Test*"
# Ask AI: "Suggest refactoring opportunities"
```

### 4. Onboarding New Developers
```bash
anilyse . --summary --map
# Ask AI: "Explain this project's architecture"
```

### 5. Security Audit
```bash
anilyse . --sentinel --mode digest
# Review findings, then ask AI: "Analyze security patterns"
```

---

## Troubleshooting

### Command not found after installation

**macOS/Linux**: Add `~/.local/bin` to your PATH:
```bash
echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.zshrc
source ~/.zshrc
```

**Windows**: The installer places the script in `WindowsApps` which is already in PATH. Try opening a new terminal.

### Java version error

Anilyse requires Java 21+. Check your version:
```bash
java -version
```

Install Java 21 from [Adoptium](https://adoptium.net).

### Maven not found

Install Maven:
- **macOS**: `brew install maven`
- **Linux**: `sudo apt install maven`
- **Windows**: `winget install Apache.Maven` or [download](https://maven.apache.org/download.cgi)

### File picker doesn't open

Use `--no-dialog` to skip the file picker:
```bash
anilyse . --no-dialog
```

Or specify output path directly:
```bash
anilyse . -o ~/Desktop/context.xml
```

---

## Contributing

Contributions are welcome! Please feel free to submit a Pull Request.

1. Fork the repository
2. Create your feature branch (`git checkout -b feature/amazing-feature`)
3. Commit your changes (`git commit -m 'Add amazing feature'`)
4. Push to the branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

---

## License

MIT License - see LICENSE file for details

---

## Acknowledgments

- Inspired by [repomix](https://github.com/yamadashy/repomix)
- Built with [picocli](https://picocli.info) for CLI parsing
- Uses [jansi](https://fusesource.github.io/jansi/) for cross-platform colors

---

## Support

- 🐛 **Issues**: [GitHub Issues](https://github.com/Anirban-Saha/Anilyse/issues)
- 💬 **Discussions**: [GitHub Discussions](https://github.com/Anirban-Saha/Anilyse/discussions)
- 📧 **Email**: anirbansaha0101@gmail.com

---

**Made with ❤️ for developers who love AI-assisted coding**
