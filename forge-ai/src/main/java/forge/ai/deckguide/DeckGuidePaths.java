package forge.ai.deckguide;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/**
 * Directories for deck guides and AI logs. Never touches adventure save paths.
 *
 * <p>Guide lookup roots (in order) are built by {@link #guideSearchRoots()}:
 * <ol>
 *   <li>Explicit external directory from {@code -Dforge.deckGuidesDir}, env
 *       {@code FORGE_DECK_GUIDES_DIR}, or a preference-synced value of the same property</li>
 *   <li>Forge's normal decks directory ({@code -Dforge.decksDir} or {@code userDir/decks}),
 *       including standard subfolders, following symlinks / Windows junctions</li>
 *   <li>{@code userDir/deck-guides/} fallback</li>
 * </ol>
 */
public final class DeckGuidePaths {
    /** Explicit markdown guides folder (owner's mtga-field-guide/decks, etc.). */
    public static final String PROP_DECK_GUIDES_DIR = "forge.deckGuidesDir";
    public static final String ENV_DECK_GUIDES_DIR = "FORGE_DECK_GUIDES_DIR";
    /** Forge decks base dir (synced from {@code ForgeConstants.DECK_BASE_DIR} at startup). */
    public static final String PROP_DECKS_DIR = "forge.decksDir";
    /** Root Forge user dir for ai-logs / deck-guides fallback. */
    public static final String PROP_DECKGUIDE_USER_DIR = "forge.deckguide.userDir";
    public static final String PROP_TEST_USER_DIR = "forge.test.userDir";
    public static final String PROP_LLM_DIR = "forge.llm.dir";
    /**
     * Opt-in commander cast / deck-guide diagnostic lines ({@code [DGDiag] ...}).
     * See {@link CommanderCastDiag}. Default off.
     */
    public static final String PROP_DECK_GUIDE_DIAG = CommanderCastDiag.PROP_DIAG;
    /**
     * Deck-agnostic Commander AI tweaks. See {@link forge.ai.GenericCommanderAi}.
     * Default on; set {@code false} to A/B against stock.
     */
    public static final String PROP_GENERIC_COMMANDER_AI = forge.ai.GenericCommanderAi.PROP;
    /**
     * Hard London mulligan floor for Commander-family (never below 5). Default on;
     * independent of {@link #PROP_GENERIC_COMMANDER_AI}.
     */
    public static final String PROP_COMMANDER_MULLIGAN_FLOOR =
            forge.ai.GenericCommanderAi.PROP_MULLIGAN_FLOOR;

    /** Preference key mirrored into {@link #PROP_DECK_GUIDES_DIR} by the GUI at startup. */
    public static final String PREF_DECK_GUIDES_DIR = "DECK_GUIDES_DIR";

    private static final String[] DECK_SUBFOLDERS = {
            "constructed", "commander", "brawl", "oathbreaker", "tiny_leaders",
            "draft", "sealed", "net", "archive"
    };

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

    /**
     * Explicit external guides directory, or {@code null} if unset / unusable.
     * Checks system property {@link #PROP_DECK_GUIDES_DIR} then env {@link #ENV_DECK_GUIDES_DIR}.
     */
    public static File configuredGuidesDir() {
        String d = System.getProperty(PROP_DECK_GUIDES_DIR);
        if (d == null || d.isBlank()) {
            d = System.getenv(ENV_DECK_GUIDES_DIR);
        }
        if (d == null || d.isBlank()) {
            return null;
        }
        return resolveExistingDirectory(new File(d.trim()));
    }

    /**
     * Forge's normal decks directory ({@code DECK_BASE_DIR}), or {@code userDir/decks}.
     */
    public static File decksDir() {
        String d = System.getProperty(PROP_DECKS_DIR);
        if (d != null && !d.isBlank()) {
            File f = resolveExistingDirectory(new File(d.trim()));
            if (f != null) {
                return f;
            }
            // Property set but folder not created yet — still return the intended path for tests.
            return new File(d.trim());
        }
        return new File(userDir(), "decks");
    }

    /** {@code userDir/deck-guides/} — optional fallback (not the preferred location). */
    public static File guidesDir() {
        return new File(userDir(), "deck-guides");
    }

    /** {@code userDir/ai-logs/} — decision / eval logs. */
    public static File logsDir() {
        return new File(userDir(), "ai-logs");
    }

    /**
     * Ordered roots to search for {@code *.md} guides. Does not include classpath.
     * Symlinks and Windows directory junctions are followed via {@link #resolveExistingDirectory}.
     */
    public static List<File> guideSearchRoots() {
        LinkedHashSet<File> roots = new LinkedHashSet<>();

        File configured = configuredGuidesDir();
        if (configured != null) {
            roots.add(configured);
        }

        File decks = decksDir();
        File decksResolved = resolveExistingDirectory(decks);
        if (decksResolved != null) {
            roots.add(decksResolved);
            for (String sub : DECK_SUBFOLDERS) {
                File child = resolveExistingDirectory(new File(decksResolved, sub));
                if (child != null) {
                    roots.add(child);
                }
            }
            // One extra level under decks for owner-organized folders / junctions
            File[] kids = decksResolved.listFiles(File::isDirectory);
            if (kids != null) {
                for (File kid : kids) {
                    File resolved = resolveExistingDirectory(kid);
                    if (resolved != null) {
                        roots.add(resolved);
                    }
                }
            }
        }

        File legacy = resolveExistingDirectory(guidesDir());
        if (legacy != null) {
            roots.add(legacy);
        }

        return new ArrayList<>(roots);
    }

    /**
     * Resolve a directory, following symlinks and Windows junctions when possible.
     * Returns {@code null} if the path does not exist or is not a directory.
     */
    public static File resolveExistingDirectory(File dir) {
        if (dir == null) {
            return null;
        }
        try {
            Path p = dir.toPath();
            if (!Files.exists(p)) {
                return null;
            }
            // Follow symlinks / junctions to the real directory when readable.
            Path real;
            try {
                real = p.toRealPath();
            } catch (IOException e) {
                real = p.toAbsolutePath().normalize();
            }
            if (!Files.isDirectory(real)) {
                return null;
            }
            return real.toFile();
        } catch (Exception e) {
            return dir.isDirectory() ? dir : null;
        }
    }

    /**
     * Creates {@link #logsDir()} (and optionally {@link #guidesDir()} only if neither an
     * external dir nor decks dir is configured — avoids pushing owners toward a second copy).
     */
    public static void ensureDirs() {
        logsDir().mkdirs();
        if (configuredGuidesDir() == null) {
            // Keep legacy folder available as a soft fallback, but do not require it.
            guidesDir().mkdirs();
        }
    }

    /**
     * Apply GUI preference / Forge constants into system properties so {@code forge-ai}
     * can resolve paths without a forge-gui dependency.
     *
     * @param preferenceGuidesDir value of {@code FPref.DECK_GUIDES_DIR}, or blank
     * @param decksBaseDir        {@code ForgeConstants.DECK_BASE_DIR}, or null
     * @param userDir             {@code ForgeConstants.USER_DIR}, or null
     */
    public static void applyRuntimeConfig(String preferenceGuidesDir, String decksBaseDir, String userDir) {
        if (userDir != null && !userDir.isBlank()
                && (System.getProperty(PROP_DECKGUIDE_USER_DIR) == null
                || System.getProperty(PROP_DECKGUIDE_USER_DIR).isBlank())) {
            System.setProperty(PROP_DECKGUIDE_USER_DIR, userDir.trim());
        }
        if (decksBaseDir != null && !decksBaseDir.isBlank()) {
            System.setProperty(PROP_DECKS_DIR, decksBaseDir.trim());
        }
        // Preference fills the guides dir only when -D / env did not already set it.
        String existing = System.getProperty(PROP_DECK_GUIDES_DIR);
        if ((existing == null || existing.isBlank())
                && preferenceGuidesDir != null && !preferenceGuidesDir.isBlank()) {
            System.setProperty(PROP_DECK_GUIDES_DIR, preferenceGuidesDir.trim());
        }
        ensureDirs();
    }

    /** True when {@code path} is under a known non-adventure user/guides root (for tests). */
    public static boolean isUnderSearchRoot(File path) {
        if (path == null) {
            return false;
        }
        String abs;
        try {
            abs = path.getCanonicalPath().toLowerCase(Locale.ROOT);
        } catch (IOException e) {
            abs = path.getAbsolutePath().toLowerCase(Locale.ROOT);
        }
        for (File root : guideSearchRoots()) {
            try {
                String r = root.getCanonicalPath().toLowerCase(Locale.ROOT);
                if (abs.startsWith(r)) {
                    return true;
                }
            } catch (IOException ignored) {
                // continue
            }
        }
        return false;
    }
}
