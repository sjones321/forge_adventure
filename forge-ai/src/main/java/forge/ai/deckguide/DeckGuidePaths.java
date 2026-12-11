package forge.ai.deckguide;

import java.io.File;

/**
 * Local directories for deck guides and AI logs. Never touches adventure save paths.
 * Resolution order: {@code forge.deckguide.userDir}, {@code forge.test.userDir},
 * {@code forge.llm.dir}, then {@code user.home}/.forge.
 */
public final class DeckGuidePaths {
    public static final String PROP_DECKGUIDE_USER_DIR = "forge.deckguide.userDir";
    public static final String PROP_TEST_USER_DIR = "forge.test.userDir";
    public static final String PROP_LLM_DIR = "forge.llm.dir";

    private DeckGuidePaths() {
    }

    /** Root user directory for deck-guide data (not adventure saves). */
    public static File userDir() {
        String d = System.getProperty(PROP_DECKGUIDE_USER_DIR);
        if (d != null && !d.isBlank()) {
            return new File(d.trim());
        }
        d = System.getProperty(PROP_TEST_USER_DIR);
        if (d != null && !d.isBlank()) {
            return new File(d.trim());
        }
        d = System.getProperty(PROP_LLM_DIR);
        if (d != null && !d.isBlank()) {
            return new File(d.trim());
        }
        return new File(System.getProperty("user.home"), ".forge");
    }

    /** {@code userDir/deck-guides/} — markdown guides live here. */
    public static File guidesDir() {
        return new File(userDir(), "deck-guides");
    }

    /** {@code userDir/ai-logs/} — decision / eval logs. */
    public static File logsDir() {
        return new File(userDir(), "ai-logs");
    }

    /** Creates {@link #guidesDir()} and {@link #logsDir()} if missing. */
    public static void ensureDirs() {
        guidesDir().mkdirs();
        logsDir().mkdirs();
    }
}
