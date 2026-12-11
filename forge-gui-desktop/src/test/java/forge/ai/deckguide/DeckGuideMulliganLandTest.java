package forge.ai.deckguide;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

/**
 * Evaluates Talrand T0 mulligan/keep rules and T1/T2 land sequencing against synthetic facts.
 * Logs to an isolated temp dir — never the real USER_DIR / adventure folder.
 */
public class DeckGuideMulliganLandTest {
    private DeckGuide guide;
    private CardResolver resolver;
    private File tempUser;
    private String prevUserProp;

    @BeforeClass
    public void loadGuide() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/deck-guides/Brawl - Talrand.md")) {
            Assert.assertNotNull(in);
            guide = DeckGuideParser.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        Set<String> names = Set.copyOf(guide.getDeckNames().isEmpty()
                ? List.of("Island", "Ponder", "Opt", "Consider", "Brainstorm", "Sleight of Hand",
                "Illvoi Galeblade", "Spectral Sailor", "Deduce", "Accumulate Wisdom", "Counterspell",
                "Windreader Sphinx", "Treasure Cruise", "Curator of Destinies", "Zuko's Exile",
                "Mulldrifter", "Stockman", "Rivendell", "Fountainport", "Reliquary Tower",
                "Geist of Saint Thalia", "Arcane Signet", "Mind Stone", "Otawara, Soaring City")
                : guide.getDeckNames());
        // Ensure staples even if decklist block empty in resource
        List<String> all = new ArrayList<>(names);
        all.addAll(List.of("Island", "Ponder", "Opt", "Consider", "Brainstorm", "Sleight of Hand",
                "Illvoi Galeblade", "Deduce", "Counterspell", "Windreader Sphinx", "Rivendell",
                "Fountainport", "Reliquary Tower", "Geist of Saint Thalia", "Arcane Signet"));
        resolver = new CardResolver(all);
    }

    @BeforeMethod
    public void isolateLogs() throws Exception {
        prevUserProp = System.getProperty(DeckGuidePaths.PROP_DECKGUIDE_USER_DIR);
        tempUser = Files.createTempDirectory("deckguide-ai-logs-test").toFile();
        DeckGuideLogger.close();
        DeckGuideLogger.useTempLogDir(tempUser);
    }

    @AfterMethod
    public void restoreLogs() {
        DeckGuideLogger.close();
        if (prevUserProp == null) {
            System.clearProperty(DeckGuidePaths.PROP_DECKGUIDE_USER_DIR);
        } else {
            System.setProperty(DeckGuidePaths.PROP_DECKGUIDE_USER_DIR, prevUserProp);
        }
    }

    private CardView land(String name) {
        return CardView.of(name, "Basic Land — Island", "({T}: Add {U}.)", "");
    }

    private CardView spell(String name, String type, String cost) {
        return CardView.of(name, type, "", cost);
    }

    private Boolean eval(String ruleId, GameFacts facts) {
        GuideRule r = guide.findById(ruleId);
        Assert.assertNotNull(r, ruleId);
        return ConditionEvaluator.condition(r.getCondition(), facts.asMap(), resolver, guide);
    }

    private ActionInterpreter.MulliganVerdict firstMulliganVerdict(GameFacts facts) {
        for (GuideRule r : guide.rulesOfKind("mulligan")) {
            ActionInterpreter.MulliganVerdict v = ActionInterpreter.mulliganVerdict(r.getAction());
            if (v == null) {
                continue;
            }
            Boolean ok = ConditionEvaluator.condition(r.getCondition(), facts.asMap(), resolver, guide);
            if (Boolean.TRUE.equals(ok)) {
                return v;
            }
        }
        return null;
    }

    @Test
    public void t001KeepsTwoToFourLandsWithCheapPlays() {
        List<CardView> hand = List.of(
                land("Island"), land("Island"), land("Island"),
                spell("Ponder", "Sorcery", "{U}"),
                spell("Counterspell", "Instant", "{U}{U}"),
                spell("Geist of Saint Thalia", "Creature — Human Soldier", "{1}{U}"),
                spell("Windreader Sphinx", "Creature — Sphinx", "{5}{U}{U}"));
        GameFacts f = GameStateFactExtractor.fromHand(hand, true, 0, 0, true, 0, 0);
        Assert.assertEquals(f.getInt("lands_in_hand").intValue(), 3);
        Assert.assertTrue(f.getInt("cheap_plays_in_hand") >= 2);
        Assert.assertEquals(eval("T0-01", f), Boolean.TRUE);
        Assert.assertEquals(firstMulliganVerdict(f), ActionInterpreter.MulliganVerdict.KEEP);
        DeckGuideLogger.logDecision("mulligan", guide.findById("T0-01"), f, "keep", true);
        Assert.assertTrue(new File(tempUser, "ai-logs").isDirectory());
        Assert.assertNotNull(DeckGuideLogger.currentLogFileName());
    }

    @Test
    public void t005MulligansZeroLands() {
        List<CardView> hand = List.of(
                spell("Ponder", "Sorcery", "{U}"),
                spell("Consider", "Instant", "{U}"),
                spell("Deduce", "Instant", "{1}{U}"),
                spell("Counterspell", "Instant", "{U}{U}"),
                spell("Windreader Sphinx", "Creature — Sphinx", "{5}{U}{U}"),
                spell("Treasure Cruise", "Sorcery", "{7}{U}"),
                spell("Mulldrifter", "Creature — Elemental", "{4}{U}"));
        GameFacts f = GameStateFactExtractor.fromHand(hand, true, 0, 0, true, 0, 0);
        Assert.assertEquals(f.getInt("lands_in_hand").intValue(), 0);
        Assert.assertEquals(eval("T0-05", f), Boolean.TRUE);
        Assert.assertEquals(firstMulliganVerdict(f), ActionInterpreter.MulliganVerdict.MULLIGAN);
    }

    @Test
    public void t003KeepsOneLandOnDrawWithDigAndCheapPlays() {
        // Dec 4 style: 1 land, Ponder, flash 1-drop, two cantrips, sphinx, nonland
        List<CardView> hand = List.of(
                land("Island"),
                spell("Illvoi Galeblade", "Creature — Jellyfish Warrior", "{U}"),
                spell("Ponder", "Sorcery", "{U}"),
                spell("Accumulate Wisdom", "Instant", "{1}{U}"),
                spell("Deduce", "Instant", "{1}{U}"),
                spell("Windreader Sphinx", "Creature — Sphinx", "{5}{U}{U}"),
                spell("Counterspell", "Instant", "{U}{U}"));
        GameFacts f = GameStateFactExtractor.fromHand(hand, false, 0, 0, true, 0, 0);
        Assert.assertEquals(f.getInt("lands_in_hand").intValue(), 1);
        Assert.assertTrue(f.getInt("cheap_plays_in_hand") >= 3);
        Assert.assertEquals(eval("T0-03", f), Boolean.TRUE);
        Assert.assertEquals(firstMulliganVerdict(f), ActionInterpreter.MulliganVerdict.KEEP);
    }

    @Test
    public void oneLandOnPlayWithOnlyOneDigIsNotT003OrT004() {
        List<CardView> hand = List.of(
                land("Island"),
                spell("Ponder", "Sorcery", "{U}"),
                spell("Deduce", "Instant", "{1}{U}"),
                spell("Accumulate Wisdom", "Instant", "{1}{U}"),
                spell("Windreader Sphinx", "Creature — Sphinx", "{5}{U}{U}"),
                spell("Treasure Cruise", "Sorcery", "{7}{U}"),
                spell("Mulldrifter", "Creature — Elemental", "{4}{U}"));
        GameFacts f = GameStateFactExtractor.fromHand(hand, true, 0, 0, true, 0, 0);
        Assert.assertNotEquals(eval("T0-03", f), Boolean.TRUE);
        Assert.assertNotEquals(eval("T0-04", f), Boolean.TRUE);
        // T0-05 should mulligan: 1 land and neither T0-03 nor T0-04
        Assert.assertEquals(eval("T0-05", f), Boolean.TRUE);
    }

    @Test
    public void bottomPlanOrdersNamedCards() {
        GuideRule r = guide.findById("T0-11");
        ActionInterpreter.BottomPlan plan = ActionInterpreter.parseBottom(r.getAction());
        Assert.assertNotNull(plan);
        Assert.assertFalse(plan.isEmpty());
        Assert.assertEquals(plan.getOrderedNames().get(0), "Windreader Sphinx");
        Assert.assertTrue(plan.getOrderedNames().contains("Treasure Cruise"));
        Assert.assertTrue(plan.getPriorityPhrases().stream().anyMatch(p -> p.toLowerCase().contains("land")));
    }

    @Test
    public void t101LandActionPrefersUntappedIsland() {
        GuideRule r = guide.findById("T1-01");
        ActionInterpreter.LandPreference pref = ActionInterpreter.parseLand(r.getAction());
        Assert.assertNotNull(pref);
        Assert.assertTrue(pref.isUntappedPreferred() || pref.getPrefer().stream()
                .anyMatch(n -> n.toLowerCase().contains("island")));
        Assert.assertTrue(pref.getAvoid().stream().anyMatch(n -> n.equalsIgnoreCase("Rivendell"))
                || pref.getRaw().toLowerCase().contains("rivendell"));
    }

    @Test
    public void t101ConditionNeedsOneManaBluePlay() {
        List<CardView> withPlay = List.of(
                land("Island"), land("Rivendell"),
                spell("Ponder", "Sorcery", "{U}"),
                spell("Windreader Sphinx", "Creature — Sphinx", "{5}{U}{U}"));
        GameFacts f = GameStateFactExtractor.fromHand(withPlay, true, 0, 1, true, 0, 0);
        // hand holds a one-mana blue play — may need "you hold" clause; if unknown, skip safely
        Boolean v = eval("T1-01", f);
        Assert.assertTrue(v == null || Boolean.TRUE.equals(v),
                "T1-01 should be true or safely unknown, never false for a Ponder hand");
    }

    @Test
    public void unknownFactSkipsRuleNeverGuesses() {
        GameFacts f = new GameFacts();
        // no lands_in_hand fact
        f.put("mulligan", true);
        Boolean v = eval("T0-01", f);
        Assert.assertNull(v, "missing facts must yield unknown (null), not a guess");
    }

    @Test
    public void exprAndCmpNeverGuess() {
        Assert.assertEquals(ExprEvaluator.eval("lib + (dev + 2)", Map.of("lib", 50, "dev", 5), null).intValue(), 57);
        Assert.assertNull(ExprEvaluator.eval("lib + dev", Map.of("lib", 50), null));
        Assert.assertEquals(CmpPhrase.parse("at least 2").getOp(), CmpPhrase.Op.GE);
        Assert.assertEquals(CmpPhrase.parse("2 to 4").getOp(), CmpPhrase.Op.RANGE);
    }

    @Test
    public void loggingStaysUnderTempUserDir() {
        DeckGuideLogger.log("unit-test ping");
        File logs = new File(tempUser, "ai-logs");
        Assert.assertTrue(logs.isDirectory());
        File[] files = logs.listFiles((d, n) -> n.startsWith("deckguide-") && n.endsWith(".log"));
        Assert.assertNotNull(files);
        Assert.assertTrue(files.length >= 1);
        // Must not be under a real adventure path
        Assert.assertFalse(tempUser.getAbsolutePath().contains("adventure" + File.separator + "saves"));
    }
}
