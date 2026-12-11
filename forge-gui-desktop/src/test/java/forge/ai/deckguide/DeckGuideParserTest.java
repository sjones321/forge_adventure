package forge.ai.deckguide;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.stream.Collectors;

import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/**
 * Parses the bundled Talrand guide and reports exact parsed vs skipped counts.
 * Does not touch the real user dir or adventure saves.
 */
public class DeckGuideParserTest {
    private String talrandText;
    private DeckGuide talrand;

    @BeforeClass
    public void loadFixture() throws Exception {
        try (InputStream in = DeckGuideParserTest.class.getResourceAsStream("/deck-guides/Brawl - Talrand.md")) {
            Assert.assertNotNull(in, "test resource /deck-guides/Brawl - Talrand.md must exist");
            talrandText = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        // Also try classpath from forge-ai jar resource via loader
        talrand = DeckGuideParser.parse(talrandText);
    }

    @Test
    public void parsesAllTalrandDecisionRules() {
        Assert.assertEquals(talrand.getName(), "Brawl - Talrand");
        Assert.assertEquals(talrand.getCommander(), "Talrand, Sky Summoner");
        Assert.assertTrue(talrand.getColors().contains("U") || talrand.getColors().stream()
                .anyMatch(c -> "U".equalsIgnoreCase(String.valueOf(c))));

        DeckGuide.ParseStats stats = talrand.getParseStats();
        Assert.assertEquals(stats.getParsedRules(), 163,
                "Talrand guide should parse exactly 163 decision rules");
        Assert.assertEquals(stats.getSkippedRules().size(), 0,
                "No rules should be skipped on parse: " + stats.getSkippedRules());
        Assert.assertEquals(stats.getTotalRuleLinesMatched(), 163);

        List<String> ids = talrand.getRules().stream().map(GuideRule::getId).collect(Collectors.toList());
        Assert.assertEquals(ids.size(), ids.stream().distinct().count(), "rule IDs must be unique");
        Assert.assertEquals(talrand.findById("T0-01").getKind(), "mulligan");
        Assert.assertEquals(talrand.findById("T1-01").getTurn().intValue(), 1);
        Assert.assertEquals(talrand.findById("T2-01").getTurn().intValue(), 2);
        Assert.assertEquals(talrand.findById("T6-01").getKind(), "turn_from");
    }

    @Test
    public void mulliganAndLandRuleCounts() {
        Assert.assertEquals(talrand.rulesOfKind("mulligan").size(), 11);
        long t1 = talrand.getRules().stream()
                .filter(r -> "turn".equals(r.getKind()) && Integer.valueOf(1).equals(r.getTurn())).count();
        long t2 = talrand.getRules().stream()
                .filter(r -> "turn".equals(r.getKind()) && Integer.valueOf(2).equals(r.getTurn())).count();
        long ms = talrand.getRules().stream()
                .filter(r -> r.getSection() != null
                        && r.getSection().toLowerCase().contains("mana and sequencing")).count();
        Assert.assertEquals(t1, 7);
        Assert.assertEquals(t2, 8);
        Assert.assertEquals(ms, 8);
    }

    @Test
    public void missingGuideReturnsNullSafely() {
        Assert.assertNull(DeckGuideLoader.loadByGuideName("Definitely No Such Guide XYZ"));
        Assert.assertNull(DeckGuideLoader.forDeck(null));
        Assert.assertNull(DeckGuideLoader.forPlayer(null));
    }

    @Test
    public void unparseableRuleLineIsSkippedNotThrown() {
        String md = "---\nname: \"Test\"\n---\n\n## Decision rules (play-by-state)\n\n"
                + "### Pregame, mulligan, and bottoming\n\n"
                + "- **T0-01** IF `lands_in_hand` is 2 THEN keep. [H]\n"
                + "- **BAD** IF missing then tag\n"
                + "- **T0-02** IF `lands_in_hand` is 0 THEN mulligan. [H]\n";
        DeckGuide g = DeckGuideParser.parse(md);
        Assert.assertEquals(g.getParseStats().getParsedRules(), 2);
        Assert.assertFalse(g.getParseStats().getSkippedRules().isEmpty());
    }

    @Test
    public void loadsFromIsolatedTempUserDir() throws Exception {
        File temp = Files.createTempDirectory("deckguide-test-user").toFile();
        File guides = new File(temp, "deck-guides");
        Assert.assertTrue(guides.mkdirs());
        File dest = new File(guides, "Brawl - Talrand.md");
        Files.writeString(dest.toPath(), talrandText, StandardCharsets.UTF_8);

        String prev = System.getProperty(DeckGuidePaths.PROP_DECKGUIDE_USER_DIR);
        String prevGuides = System.getProperty(DeckGuidePaths.PROP_DECK_GUIDES_DIR);
        String prevDecks = System.getProperty(DeckGuidePaths.PROP_DECKS_DIR);
        try {
            DeckGuideLoader.clearCache();
            System.setProperty(DeckGuidePaths.PROP_DECKGUIDE_USER_DIR, temp.getAbsolutePath());
            System.clearProperty(DeckGuidePaths.PROP_DECK_GUIDES_DIR);
            System.clearProperty(DeckGuidePaths.PROP_DECKS_DIR);
            DeckGuide g = DeckGuideLoader.loadByGuideName("Brawl - Talrand");
            Assert.assertNotNull(g);
            Assert.assertEquals(g.getParseStats().getParsedRules(), 163);
            Assert.assertTrue(g.getPath().getAbsolutePath().startsWith(temp.getAbsolutePath()));
        } finally {
            DeckGuideLoader.clearCache();
            if (prev == null) {
                System.clearProperty(DeckGuidePaths.PROP_DECKGUIDE_USER_DIR);
            } else {
                System.setProperty(DeckGuidePaths.PROP_DECKGUIDE_USER_DIR, prev);
            }
            if (prevGuides == null) {
                System.clearProperty(DeckGuidePaths.PROP_DECK_GUIDES_DIR);
            } else {
                System.setProperty(DeckGuidePaths.PROP_DECK_GUIDES_DIR, prevGuides);
            }
            if (prevDecks == null) {
                System.clearProperty(DeckGuidePaths.PROP_DECKS_DIR);
            } else {
                System.setProperty(DeckGuidePaths.PROP_DECKS_DIR, prevDecks);
            }
        }
    }
}
