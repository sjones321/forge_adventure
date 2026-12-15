package forge.ai.deckguide;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Logs deck-guide decisions to the console ({@code [DeckGuide] ...}) and to a timestamped
 * file under {@code USER_DIR/ai-logs/}. Never writes under adventure saves.
 */
public final class DeckGuideLogger {
    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final DateTimeFormatter LINE_TS = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    private static PrintWriter fileOut;
    private static String currentFileName;

    private DeckGuideLogger() {
    }

    public static synchronized void ensureLogFile() {
        if (fileOut != null) {
            return;
        }
        try {
            DeckGuidePaths.ensureDirs();
            currentFileName = "deckguide-" + LocalDateTime.now().format(FILE_TS) + ".log";
            File f = new File(DeckGuidePaths.logsDir(), currentFileName);
            fileOut = new PrintWriter(new FileWriter(f, true), true);
            log("Log file: " + f.getAbsolutePath());
        } catch (IOException e) {
            System.out.println("[DeckGuide] Could not open ai-logs file: " + e.getMessage());
        }
    }

    /** Test hook: redirect logs to an isolated directory (never the real user dir). */
    public static synchronized void useTempLogDir(File dir) {
        close();
        if (dir != null) {
            System.setProperty(DeckGuidePaths.PROP_DECKGUIDE_USER_DIR, dir.getAbsolutePath());
            DeckGuidePaths.ensureDirs();
        }
        ensureLogFile();
    }

    public static synchronized void close() {
        if (fileOut != null) {
            fileOut.close();
            fileOut = null;
        }
        currentFileName = null;
    }

    public static synchronized void log(String message) {
        String line = "[" + LocalDateTime.now().format(LINE_TS) + "] " + message;
        System.out.println("[DeckGuide] " + message);
        ensureLogFile();
        if (fileOut != null) {
            fileOut.println(line);
        }
    }

    public static void logGuideLoaded(DeckGuide guide) {
        if (guide == null) {
            log("No guide loaded.");
            return;
        }
        DeckGuide.ParseStats s = guide.getParseStats();
        String path = guide.getPath() == null ? "(classpath/memory)" : guide.getPath().getName();
        log("Loaded guide \"" + guide.getName() + "\" from " + path
                + ": parsed=" + s.getParsedRules()
                + " skipped=" + s.getSkippedRules().size()
                + " matchedLines=" + s.getTotalRuleLinesMatched());
        if (!s.getSkippedRules().isEmpty()) {
            for (String reason : s.getSkippedRules()) {
                log("  skipped: " + reason);
            }
        }
        int mull = guide.rulesOfKind("mulligan").size();
        long landish = guide.getRules().stream()
                .filter(r -> "turn".equals(r.getKind()) && r.getTurn() != null
                        && (r.getTurn() == 1 || r.getTurn() == 2)
                        || "Mana and sequencing".equalsIgnoreCase(r.getSection())
                        || (r.getSection() != null && r.getSection().toLowerCase().contains("mana and sequencing")))
                .count();
        log("  mulligan rules=" + mull + " turn1/turn2/mana-sequencing rules≈" + landish);
    }

    public static void logDecision(String kind, GuideRule rule, GameFacts facts,
            String actionOrCard, boolean usedGuide) {
        if (usedGuide && rule != null) {
            log(kind + " via " + rule.getId()
                    + " → " + actionOrCard
                    + " | facts: " + (facts == null ? "-" : facts.summary()));
        } else if (usedGuide) {
            log(kind + " via guide → " + actionOrCard);
        } else {
            log(kind + " fallback to stock AI"
                    + (actionOrCard == null || actionOrCard.isBlank() ? "" : " (" + actionOrCard + ")"));
        }
        // Machine-greppable twin line when commander/guide diagnostics are enabled.
        CommanderCastDiag.noteGuideDecision(kind, rule, actionOrCard, usedGuide);
    }

    public static String currentLogFileName() {
        return currentFileName;
    }
}
