package forge.app;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.util.List;

import org.testng.annotations.Test;

import forge.ImageKeys;

@Test
public class BattlefieldTokenArtTest {

    @Test
    public void parseScriptSetCollector() {
        BattlefieldTokenArt.KeyParts parts = BattlefieldTokenArt.parse("t:w_1_1_spirit_flying|MH3|16");
        assertEquals(parts.script(), "w_1_1_spirit_flying");
        assertEquals(parts.set(), "MH3");
        assertEquals(parts.collector(), "16");
        assertFalse(parts.cardCopy());
    }

    @Test
    public void tokenCopyUsesCardArt() {
        assertTrue(BattlefieldTokenArt.usesCardArt("c:Clone|ISD|1"));
        assertFalse(BattlefieldTokenArt.usesCardArt("t:c_treasure|SNC|8"));
        assertFalse(BattlefieldTokenArt.isTokenKey(ImageKeys.getTokenKey(ImageKeys.HIDDEN_CARD)));
        assertTrue(BattlefieldTokenArt.isTokenKey("t:c_treasure|SNC|8"));
    }

    @Test
    public void lookupPrefersForgeFilenamesOverPrintedName() {
        List<String> stems = BattlefieldTokenArt.lookupStems("Spirit", "t:w_1_1_spirit_flying|mh3|16");
        assertEquals(stems.get(0), "w_1_1_spirit_flying");
        assertTrue(stems.contains("16_w_1_1_spirit_flying"));
        assertTrue(stems.contains("w_1_1_spirit_flying_mh3_16"));
        assertTrue(stems.contains("spirit"));
    }

    @Test
    public void destMatchesImageFetcherLayout() {
        assertEquals(BattlefieldTokenArt.destRelative("Spirit", "t:w_1_1_spirit_flying|MH3|16"),
                "mh3/16_w_1_1_spirit_flying.jpg");
        assertTrue(BattlefieldTokenArt.destRelative("Treasure", "t:c_treasure").endsWith(".fullborder.jpg"));
    }

    @Test
    public void scryfallUrlsUseTokenSetThenCardSet() {
        List<String> urls = BattlefieldTokenArt.scryfallDirectUrls("t:c_treasure|SNC|8");
        assertFalse(urls.isEmpty());
        assertTrue(urls.get(0).contains("/cards/tsnc/8/"));
        assertTrue(urls.stream().anyMatch(u -> u.contains("/cards/snc/8/")));
        assertTrue(urls.get(0).contains("format=image"));
    }

    @Test
    public void searchQueryUsesScriptColorsPtAndType() {
        String q = BattlefieldTokenArt.scryfallSearchQuery("Spirit Token",
                "t:w_1_1_spirit_flying", "Token Creature — Spirit");
        assertTrue(q.contains("name:\"Spirit\""));
        assertTrue(q.contains("pow=1"));
        assertTrue(q.contains("tou=1"));
        assertTrue(q.contains("c:w"));
        assertTrue(q.contains("o:flying"));
        assertTrue(q.contains("t:spirit"));
    }

    @Test
    public void treasureClueFoodEmblemQueries() {
        String treasure = BattlefieldTokenArt.scryfallSearchQuery("Treasure", "t:c_treasure", "Token Artifact — Treasure");
        assertTrue(treasure.contains("name:\"Treasure\""));
        assertTrue(treasure.contains("t:treasure"));
        assertFalse(treasure.contains("pow="));

        String emblem = BattlefieldTokenArt.scryfallSearchQuery("Emblem — Elspeth",
                "t:emblem_elspeth_suns_champion", "");
        assertTrue(emblem.contains("type:emblem"));
        assertTrue(emblem.toLowerCase().contains("elspeth"));
    }

    @Test
    public void indexAliasesStripCollectorPrefix() {
        List<String> aliases = BattlefieldTokenArt.indexAliases("16_w_1_1_spirit_flying");
        assertTrue(aliases.contains("16_w_1_1_spirit_flying"));
        assertTrue(aliases.contains("w_1_1_spirit_flying"));
    }
}
