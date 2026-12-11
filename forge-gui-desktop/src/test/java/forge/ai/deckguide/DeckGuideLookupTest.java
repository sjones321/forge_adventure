package forge.ai.deckguide;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/**
 * Guide resolution: configured external dir, Forge {@code decks/}, and symlink follow.
 * All paths are under isolated temp dirs — never the real user / adventure folders.
 */
public class DeckGuideLookupTest {
    private static final String MINI_GUIDE = "---\nname: \"Lookup Test Deck\"\n---\n\n"
            + "# Lookup Test\n\n## Decision rules (play-by-state)\n\n"
            + "### Pregame, mulligan, and bottoming\n\n"
            + "- **T0-01** IF `lands_in_hand` is 2 to 4 THEN keep. [H]\n";

    private String prevGuidesDir;
    private String prevDecksDir;
    private String prevUserDir;
    private String prevEnvNote;

    @BeforeMethod
    public void saveProps() {
        prevGuidesDir = System.getProperty(DeckGuidePaths.PROP_DECK_GUIDES_DIR);
        prevDecksDir = System.getProperty(DeckGuidePaths.PROP_DECKS_DIR);
        prevUserDir = System.getProperty(DeckGuidePaths.PROP_DECKGUIDE_USER_DIR);
        DeckGuideLoader.clearCache();
        clearProp(DeckGuidePaths.PROP_DECK_GUIDES_DIR);
        clearProp(DeckGuidePaths.PROP_DECKS_DIR);
    }

    @AfterMethod
    public void restoreProps() {
        DeckGuideLoader.clearCache();
        restore(DeckGuidePaths.PROP_DECK_GUIDES_DIR, prevGuidesDir);
        restore(DeckGuidePaths.PROP_DECKS_DIR, prevDecksDir);
        restore(DeckGuidePaths.PROP_DECKGUIDE_USER_DIR, prevUserDir);
    }

    private static void clearProp(String key) {
        System.clearProperty(key);
    }

    private static void restore(String key, String prev) {
        if (prev == null) {
            System.clearProperty(key);
        } else {
            System.setProperty(key, prev);
        }
    }

    @Test
    public void loadsFromConfiguredExternalDirectory() throws Exception {
        Path temp = Files.createTempDirectory("deckguide-external");
        Path external = temp.resolve("mtga-field-guide-decks");
        Files.createDirectories(external);
        Path guide = external.resolve("Lookup Test Deck.md");
        Files.writeString(guide, MINI_GUIDE, StandardCharsets.UTF_8);

        // Isolate so decks/ and deck-guides/ cannot interfere
        Path user = Files.createTempDirectory("deckguide-user-empty");
        System.setProperty(DeckGuidePaths.PROP_DECKGUIDE_USER_DIR, user.toAbsolutePath().toString());
        System.setProperty(DeckGuidePaths.PROP_DECK_GUIDES_DIR, external.toAbsolutePath().toString());

        DeckGuide g = DeckGuideLoader.loadByGuideName("Lookup Test Deck");
        Assert.assertNotNull(g, "should find guide in -Dforge.deckGuidesDir");
        Assert.assertEquals(g.getParseStats().getParsedRules(), 1);
        Assert.assertTrue(g.getPath().getCanonicalPath().startsWith(external.toRealPath().toString()));
    }

    @Test
    public void loadsFromForgeDecksDirectoryAndSubfolders() throws Exception {
        Path user = Files.createTempDirectory("deckguide-decks-user");
        Path decks = user.resolve("decks");
        Path brawl = decks.resolve("brawl");
        Files.createDirectories(brawl);
        Path guide = brawl.resolve("Lookup Test Deck.md");
        Files.writeString(guide, MINI_GUIDE, StandardCharsets.UTF_8);

        System.setProperty(DeckGuidePaths.PROP_DECKGUIDE_USER_DIR, user.toAbsolutePath().toString());
        System.setProperty(DeckGuidePaths.PROP_DECKS_DIR, decks.toAbsolutePath().toString());
        // No external dir
        clearProp(DeckGuidePaths.PROP_DECK_GUIDES_DIR);

        DeckGuide g = DeckGuideLoader.loadByGuideName("Lookup Test Deck");
        Assert.assertNotNull(g, "should find guide under USER_DIR/decks/brawl/");
        Assert.assertEquals(g.getName(), "Lookup Test Deck");
        Assert.assertTrue(g.getPath().getCanonicalPath().contains("brawl"));
    }

    @Test
    public void followsSymlinkToExternalGuidesFolder() throws Exception {
        Path temp = Files.createTempDirectory("deckguide-symlink");
        Path realGuides = temp.resolve("real-mtga-decks");
        Files.createDirectories(realGuides);
        Files.writeString(realGuides.resolve("Lookup Test Deck.md"), MINI_GUIDE, StandardCharsets.UTF_8);

        Path user = temp.resolve("forge-user");
        Path link = user.resolve("decks");
        Files.createDirectories(user);
        try {
            Files.createSymbolicLink(link, realGuides);
        } catch (UnsupportedOperationException | IOException e) {
            // Some CI images disallow symlinks — skip rather than fail the suite.
            System.out.println("[DeckGuideLookupTest] symlink unsupported, skipping: " + e);
            return;
        }

        System.setProperty(DeckGuidePaths.PROP_DECKGUIDE_USER_DIR, user.toAbsolutePath().toString());
        System.setProperty(DeckGuidePaths.PROP_DECKS_DIR, link.toAbsolutePath().toString());
        clearProp(DeckGuidePaths.PROP_DECK_GUIDES_DIR);

        File resolved = DeckGuidePaths.resolveExistingDirectory(link.toFile());
        Assert.assertNotNull(resolved);
        Assert.assertEquals(resolved.getCanonicalPath(), realGuides.toRealPath().toString());

        DeckGuide g = DeckGuideLoader.loadByGuideName("Lookup Test Deck");
        Assert.assertNotNull(g, "should follow symlink/junction from decks/ to real guides");
        Assert.assertEquals(g.getParseStats().getParsedRules(), 1);
        Assert.assertTrue(g.getPath().getCanonicalPath().startsWith(realGuides.toRealPath().toString()));
    }

    @Test
    public void followsSymlinkedMarkdownFile() throws Exception {
        Path temp = Files.createTempDirectory("deckguide-md-link");
        Path real = temp.resolve("real");
        Files.createDirectories(real);
        Path realFile = real.resolve("Lookup Test Deck.md");
        Files.writeString(realFile, MINI_GUIDE, StandardCharsets.UTF_8);

        Path decks = temp.resolve("decks");
        Files.createDirectories(decks);
        Path linkFile = decks.resolve("Lookup Test Deck.md");
        try {
            Files.createSymbolicLink(linkFile, realFile);
        } catch (UnsupportedOperationException | IOException e) {
            System.out.println("[DeckGuideLookupTest] file symlink unsupported, skipping: " + e);
            return;
        }

        Path user = temp.resolve("user");
        Files.createDirectories(user);
        System.setProperty(DeckGuidePaths.PROP_DECKGUIDE_USER_DIR, user.toAbsolutePath().toString());
        System.setProperty(DeckGuidePaths.PROP_DECKS_DIR, decks.toAbsolutePath().toString());
        clearProp(DeckGuidePaths.PROP_DECK_GUIDES_DIR);

        DeckGuide g = DeckGuideLoader.loadByGuideName("Lookup Test Deck");
        Assert.assertNotNull(g);
        Assert.assertEquals(g.getPath().getCanonicalPath(), realFile.toRealPath().toString());
    }

    @Test
    public void configuredDirBeatsDecksDir() throws Exception {
        Path temp = Files.createTempDirectory("deckguide-priority");
        Path external = temp.resolve("external");
        Path decks = temp.resolve("decks");
        Files.createDirectories(external);
        Files.createDirectories(decks);
        Files.writeString(external.resolve("Lookup Test Deck.md"),
                MINI_GUIDE.replace("keep", "mulligan"), StandardCharsets.UTF_8);
        Files.writeString(decks.resolve("Lookup Test Deck.md"), MINI_GUIDE, StandardCharsets.UTF_8);

        Path user = temp.resolve("user");
        Files.createDirectories(user);
        System.setProperty(DeckGuidePaths.PROP_DECKGUIDE_USER_DIR, user.toAbsolutePath().toString());
        System.setProperty(DeckGuidePaths.PROP_DECK_GUIDES_DIR, external.toAbsolutePath().toString());
        System.setProperty(DeckGuidePaths.PROP_DECKS_DIR, decks.toAbsolutePath().toString());

        DeckGuide g = DeckGuideLoader.loadByGuideName("Lookup Test Deck");
        Assert.assertNotNull(g);
        Assert.assertTrue(g.getPath().getCanonicalPath().startsWith(external.toRealPath().toString()),
                "external -Dforge.deckGuidesDir must win over decks/");
        Assert.assertTrue(g.findById("T0-01").getAction().toLowerCase().contains("mulligan"));
    }

    @Test
    public void applyRuntimeConfigMirrorsPreference() throws Exception {
        Path temp = Files.createTempDirectory("deckguide-pref");
        Path external = temp.resolve("from-pref");
        Files.createDirectories(external);
        Files.writeString(external.resolve("Lookup Test Deck.md"), MINI_GUIDE, StandardCharsets.UTF_8);
        Path user = temp.resolve("user");
        Path decks = user.resolve("decks");
        Files.createDirectories(decks);

        clearProp(DeckGuidePaths.PROP_DECK_GUIDES_DIR);
        DeckGuidePaths.applyRuntimeConfig(
                external.toAbsolutePath().toString(),
                decks.toAbsolutePath().toString(),
                user.toAbsolutePath().toString());

        Assert.assertEquals(System.getProperty(DeckGuidePaths.PROP_DECK_GUIDES_DIR),
                external.toAbsolutePath().toString());
        Assert.assertEquals(System.getProperty(DeckGuidePaths.PROP_DECKS_DIR),
                decks.toAbsolutePath().toString());

        DeckGuide g = DeckGuideLoader.loadByGuideName("Lookup Test Deck");
        Assert.assertNotNull(g);
    }
}
