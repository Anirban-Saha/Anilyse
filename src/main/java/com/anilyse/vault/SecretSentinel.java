package com.anilyse.vault;

import com.anilyse.display.Ink;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Passes every project entry through a library of secret-detection patterns.
 *
 * Two modes:
 *  - Silent (default): runs inspection, returns findings, no terminal output per-file
 *  - Verbose (--sentinel flag): streams a live feed to the terminal showing every
 *    file being inspected and immediately flagging any findings in colour.
 *
 * Findings are always returned regardless of mode so the ContextBuilder
 * can redact them from output.
 */
public class SecretSentinel {

    // ── Finding ──────────────────────────────────────────────────────────────

    public static class Finding {
        private final String ruleName;
        private final String fileName;

        public Finding(String ruleName, String fileName) {
            this.ruleName = ruleName;
            this.fileName = fileName;
        }

        public String ruleName() { return ruleName; }
        public String fileName() { return fileName; }
    }

    // ── Rule ─────────────────────────────────────────────────────────────────

    private static class Rule {
        final String  name;
        final Pattern pattern;

        Rule(String name, String regex) {
            this.name    = name;
            this.pattern = Pattern.compile(regex);
        }
    }

    private static final List<Rule> RULES = new ArrayList<>();
    static {
        // Cloud providers
        RULES.add(new Rule("AWS Access Key ID",      "AKIA[0-9A-Z]{16}"));
        RULES.add(new Rule("AWS Secret Access Key",  "(?i)aws_secret_access_key\\s*=\\s*[A-Za-z0-9/+=]{40}"));
        RULES.add(new Rule("AWS Session Token",      "(?i)aws_session_token\\s*=\\s*[A-Za-z0-9/+=]{100,}"));
        RULES.add(new Rule("GCP Service Account",    "\"type\":\\s*\"service_account\""));
        RULES.add(new Rule("Azure Connection String","(?i)DefaultEndpointsProtocol=https;AccountName=[^;]+;AccountKey=[^;]+"));

        // Source control / CI tokens
        RULES.add(new Rule("GitHub PAT (classic)",   "ghp_[A-Za-z0-9]{36}"));
        RULES.add(new Rule("GitHub OAuth Token",     "gho_[A-Za-z0-9]{36}"));
        RULES.add(new Rule("GitHub App Token",       "github_pat_[A-Za-z0-9_]{82}"));
        RULES.add(new Rule("GitLab Token",           "glpat-[A-Za-z0-9\\-_]{20}"));

        // Communication
        RULES.add(new Rule("Slack Bot Token",        "xoxb-[0-9A-Za-z]{10,48}"));
        RULES.add(new Rule("Slack User Token",       "xoxp-[0-9A-Za-z]{10,48}"));
        RULES.add(new Rule("Slack Webhook URL",      "https://hooks\\.slack\\.com/services/[A-Za-z0-9/]+"));
        RULES.add(new Rule("Discord Bot Token",      "[MN][A-Za-z0-9]{23}\\.[A-Za-z0-9_-]{6}\\.[A-Za-z0-9_-]{27}"));

        // Google
        RULES.add(new Rule("Google API Key",         "AIza[0-9A-Za-z_\\-]{35}"));
        RULES.add(new Rule("Google OAuth Token",     "ya29\\.[0-9A-Za-z\\-_]+"));
        RULES.add(new Rule("Firebase Cloud Msg Key", "AAAA[A-Za-z0-9_-]{7}:[A-Za-z0-9_-]{140}"));

        // Payment
        RULES.add(new Rule("Stripe Secret Key",      "sk_live_[0-9a-zA-Z]{24}"));
        RULES.add(new Rule("Stripe Publishable Key", "pk_live_[0-9a-zA-Z]{24}"));
        RULES.add(new Rule("PayPal Client Secret",   "(?i)paypal.*client.secret[^A-Za-z0-9][A-Za-z0-9]{20,}"));

        // Messaging
        RULES.add(new Rule("Twilio Account SID",     "AC[a-zA-Z0-9]{32}"));
        RULES.add(new Rule("Twilio Auth Token",      "(?i)twilio.*[0-9a-f]{32}"));
        RULES.add(new Rule("SendGrid API Key",       "SG\\.[A-Za-z0-9_\\-.]{22}\\.[A-Za-z0-9_\\-.]{43}"));
        RULES.add(new Rule("Mailgun API Key",        "key-[0-9a-zA-Z]{32}"));

        // AI providers
        RULES.add(new Rule("OpenAI API Key",         "sk-[A-Za-z0-9]{48}"));
        RULES.add(new Rule("Anthropic API Key",      "sk-ant-[A-Za-z0-9_\\-]{40,}"));
        RULES.add(new Rule("HuggingFace Token",      "hf_[A-Za-z0-9]{34}"));

        // Crypto keys
        RULES.add(new Rule("RSA Private Key",        "-----BEGIN RSA PRIVATE KEY-----"));
        RULES.add(new Rule("EC Private Key",         "-----BEGIN EC PRIVATE KEY-----"));
        RULES.add(new Rule("PKCS8 Private Key",      "-----BEGIN PRIVATE KEY-----"));
        RULES.add(new Rule("PGP Private Key Block",  "-----BEGIN PGP PRIVATE KEY BLOCK-----"));
        RULES.add(new Rule("OpenSSH Private Key",    "-----BEGIN OPENSSH PRIVATE KEY-----"));

        // Generic high-confidence patterns
        RULES.add(new Rule("Hardcoded Password",
            "(?i)(password|passwd|pwd)\\s*[:=]\\s*['\"][^'\"]{8,}['\"]"));
        RULES.add(new Rule("Hardcoded Secret",
            "(?i)(secret|client.secret)\\s*[:=]\\s*['\"][^'\"]{8,}['\"]"));
        RULES.add(new Rule("Hardcoded API Key",
            "(?i)(api[_-]?key|apikey)\\s*[:=]\\s*['\"][^'\"]{8,}['\"]"));
        RULES.add(new Rule("Hardcoded Auth Token",
            "(?i)(auth.token|access.token)\\s*[:=]\\s*['\"][^'\"]{16,}['\"]"));
        RULES.add(new Rule("Bearer Token in Header",
            "(?i)Authorization:\\s*Bearer\\s+[A-Za-z0-9_\\-.]{20,}"));
        RULES.add(new Rule("Database Connection String",
            "(?i)(mongodb|mysql|postgres|postgresql|redis|amqp)://[^\\s\"']+:[^\\s\"'@]+@"));
        RULES.add(new Rule("JDBC Connection String",
            "jdbc:[a-zA-Z]+://[^\\s\"']+user=[^&\\s]+&password=[^&\\s]+"));
    }

    // ── Inspect ──────────────────────────────────────────────────────────────

    public List<Finding> inspect(List<Path> entries, boolean verbose) {
        List<Finding> findings = new ArrayList<>();

        for (Path file : entries) {
            String name = file.getFileName().toString();

            if (verbose) {
                Ink.sentinelChecking(name);
            }

            String content;
            try {
                content = Files.readString(file);
            } catch (IOException e) {
                continue;
            }

            boolean fileFlagged = false;
            for (Rule rule : RULES) {
                if (rule.pattern.matcher(content).find()) {
                    findings.add(new Finding(rule.name, name));
                    if (verbose && !fileFlagged) {
                        Ink.sentinelHit(name, rule.name);
                        fileFlagged = true;
                    }
                }
            }

            if (verbose && !fileFlagged) {
                Ink.sentinelClear(name);
            }
        }

        return findings;
    }
}
