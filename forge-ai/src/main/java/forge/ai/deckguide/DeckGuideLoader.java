package forge.ai.deckguide;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import forge.deck.Deck;
import forge.game.player.Player;
import forge.game.player.RegisteredPlayer;

/**
 * Resolves a deck's markdown guide.
 *
 * <p>Identity: {@code AiHints=DeckGuide$&lt;guideName&gt;}, else the deck's name.
 *
 * <p>File search order ({@link DeckGuidePaths#guideSearchRoots()}):
 * <ol>
 *   <li>Explicit external directory ({@code -Dforge.deckGuidesDir} / {@code FORGE_DECK_GUIDES_DIR}
 *       / preference {@code DECK_GUIDES_DIR})</li>
 *   <li>Forge decks directory ({@code DECK_BASE_DIR} / {@code USER_DIR/decks/}) and standard
 *       subfolders ({@code constructed/}, {@code commander/}, {@code brawl/}, …), following
 *       symlinks and Windows junctions</li>
 *   <li>{@code USER_DIR/deck-guides/} fallback</li>
 *   <li>Bundled classpath {@code /deck-guides/}</li>
 * </ol>
 */
public final class DeckGuideLoader {
    public static final String AI_HINT_TYPE = "DeckGuide";
    private static final String CLASSPATH_PREFIX = "/deck-guides/";

    private static final Map<String, CacheEntry> CACHE = new ConcurrentHashMap<>();

    private DeckGuideLoader() {
    }

    public static DeckGuide forPlayer(Player player) {
        if (player == null) {
            return null;
        }
        RegisteredPlayer rp = player.getRegisteredPlayer();
        Deck deck = rp == null ? null : rp.getDeck();
        return forDeck(deck);
    }

    public static DeckGuide forDeck(Deck deck) {
        if (deck == null) {
            return null;
        }
        String hint = deck.getAiHint(AI_HINT_TYPE);
        if (hint != null && !hint.isBlank()) {
            DeckGuide g = loadByGuideName(hint.trim());
            if (g != null) {
                return g;
            }
        }
        String deckName = deck.getName();
        if (deckName != null && !deckName.isBlank()) {
            return loadByGuideName(deckName.trim());
        }
        return null;
    }

    /**
     * Load by guide name (file stem or frontmatter {@code name}).
     * Searches configured external dir → Forge decks → deck-guides → classpath.
     */
    public static DeckGuide loadByGuideName(String guideName) {
        if (guideName == null || guideName.isBlank()) {
            return null;
        }
        DeckGuidePaths.ensureDirs();
        for (File root : DeckGuidePaths.guideSearchRoots()) {
            File found = findInFolder(root, guideName);
            if (found != null) {
                return loadFileCached(found);
            }
            File exact = new File(root, guideName + ".md");
            if (exact.isFile() || Files.isRegularFile(exact.toPath())) {
                File resolved = resolveFile(exact);
                if (resolved != null) {
                    return loadFileCached(resolved);
                }
            }
        }
        return loadClasspath(guideName);
    }

    /** Force-reload a file (tests). */
    public static DeckGuide loadFile(File file) throws IOException {
        DeckGuide g = DeckGuideParser.parseFile(file);
        CACHE.put(cacheKey(file), new CacheEntry(file.lastModified(), file.length(), g));
        return g;
    }

    public static void clearCache() {
        CACHE.clear();
    }

    private static DeckGuide loadFileCached(File file) {
        try {
            String key = cacheKey(file);
            CacheEntry prev = CACHE.get(key);
            long mtime = file.lastModified();
            long size = file.length();
            if (prev != null && prev.mtime == mtime && prev.size == size) {
                return prev.guide;
            }
            DeckGuide g = DeckGuideParser.parseFile(file);
            CACHE.put(key, new CacheEntry(mtime, size, g));
            DeckGuideLogger.logGuideLoaded(g);
            return g;
        } catch (IOException e) {
            DeckGuideLogger.log("Failed to load guide " + file + ": " + e.getMessage());
            return null;
        }
    }

    /**
     * Find a guide in {@code folder} by filename stem or frontmatter {@code name:}.
     * Follows symlinked {@code .md} files to their targets.
     */
    static File findInFolder(File folder, String guideName) {
        if (folder == null || !folder.isDirectory()) {
            return null;
        }
        String want = guideName.strip().toLowerCase(Locale.ROOT);
        File[] files = folder.listFiles((dir, name) ->
                name.toLowerCase(Locale.ROOT).endsWith(".md") && !name.startsWith("_"));
        if (files == null) {
            return null;
        }
        for (File f : files) {
            File resolved = resolveFile(f);
            if (resolved == null) {
                continue;
            }
            String stem = resolved.getName();
            int dot = stem.lastIndexOf('.');
            if (dot > 0) {
                stem = stem.substring(0, dot);
            }
            if (stem.equalsIgnoreCase(guideName) || stem.toLowerCase(Locale.ROOT).equals(want)) {
                return resolved;
            }
            try {
                String head = readHead(resolved, 2500);
                String fmName = frontmatterName(head);
                if (fmName != null && fmName.strip().equalsIgnoreCase(guideName.strip())) {
                    return resolved;
                }
            } catch (IOException ignored) {
                // try next
            }
        }
        return null;
    }

    /** Resolve a file through symlinks; return null if missing. */
    static File resolveFile(File f) {
        if (f == null) {
            return null;
        }
        try {
            if (!Files.exists(f.toPath())) {
                return null;
            }
            return f.toPath().toRealPath().toFile();
        } catch (IOException e) {
            return f.isFile() ? f : null;
        }
    }

    private static DeckGuide loadClasspath(String guideName) {
        String[] candidates = {
                CLASSPATH_PREFIX + guideName + ".md",
                CLASSPATH_PREFIX + guideName.strip() + ".md"
        };
        for (String path : candidates) {
            try (InputStream in = DeckGuideLoader.class.getResourceAsStream(path)) {
                if (in == null) {
                    continue;
                }
                String text = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                        .lines().collect(Collectors.joining("\n"));
                DeckGuide g = DeckGuideParser.parse(text);
                DeckGuideLogger.logGuideLoaded(g);
                return g;
            } catch (Exception e) {
                DeckGuideLogger.log("Classpath guide failed for " + path + ": " + e.getMessage());
            }
        }
        String bundled = CLASSPATH_PREFIX + "Brawl - Talrand.md";
        if (guideName.toLowerCase(Locale.ROOT).contains("talrand")) {
            try (InputStream in = DeckGuideLoader.class.getResourceAsStream(bundled)) {
                if (in != null) {
                    String text = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                            .lines().collect(Collectors.joining("\n"));
                    return DeckGuideParser.parse(text);
                }
            } catch (Exception ignored) {
                // fall through
            }
        }
        return null;
    }

    private static String readHead(File f, int maxChars) throws IOException {
        byte[] buf = new byte[maxChars];
        try (InputStream in = Files.newInputStream(f.toPath())) {
            int n = in.read(buf);
            if (n <= 0) {
                return "";
            }
            return new String(buf, 0, n, StandardCharsets.UTF_8);
        }
    }

    private static String frontmatterName(String head) {
        if (head == null || !head.startsWith("---")) {
            return null;
        }
        for (String line : head.split("\\R")) {
            if (line.startsWith("name:")) {
                String v = line.substring(5).trim();
                if (v.startsWith("\"") && v.endsWith("\"") && v.length() >= 2) {
                    v = v.substring(1, v.length() - 1);
                }
                return v;
            }
        }
        return null;
    }

    private static String cacheKey(File f) {
        try {
            return f.getCanonicalPath();
        } catch (IOException e) {
            return f.getAbsolutePath();
        }
    }

    private static final class CacheEntry {
        final long mtime;
        final long size;
        final DeckGuide guide;

        CacheEntry(long mtime, long size, DeckGuide guide) {
            this.mtime = mtime;
            this.size = size;
            this.guide = guide;
        }
    }
}
