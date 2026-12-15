package forge.ai.deckguide;

import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/**
 * Smoke tests for opt-in {@code -Dforge.deckGuideDiag} helpers (no full game required).
 */
public class CommanderCastDiagTest {
    private String prevDiag;

    @BeforeMethod
    public void setUp() {
        prevDiag = System.getProperty(CommanderCastDiag.PROP_DIAG);
        System.clearProperty(CommanderCastDiag.PROP_DIAG);
        CommanderCastDiag.flushAll();
    }

    @AfterMethod
    public void tearDown() {
        CommanderCastDiag.flushAll();
        if (prevDiag == null) {
            System.clearProperty(CommanderCastDiag.PROP_DIAG);
        } else {
            System.setProperty(CommanderCastDiag.PROP_DIAG, prevDiag);
        }
    }

    @Test
    public void enabledDefaultsFalse() {
        Assert.assertFalse(CommanderCastDiag.enabled());
    }

    @Test
    public void enabledWhenPropertyTrue() {
        System.setProperty(CommanderCastDiag.PROP_DIAG, "true");
        Assert.assertTrue(CommanderCastDiag.enabled());
        Assert.assertEquals(DeckGuidePaths.PROP_DECK_GUIDE_DIAG, CommanderCastDiag.PROP_DIAG);
    }

    @Test
    public void sanitizeReplacesSpacesAndSpecials() {
        Assert.assertEquals(CommanderCastDiag.sanitize("Millicent, Restless Revenant"),
                "Millicent,_Restless_Revenant");
        Assert.assertEquals(CommanderCastDiag.sanitize("a=b{c}"), "a~b(c)");
        Assert.assertEquals(CommanderCastDiag.sanitize(null), "-");
        Assert.assertEquals(CommanderCastDiag.sanitize("  "), "-");
    }

    @Test
    public void guideDecisionEmitsWhenEnabled() {
        System.setProperty(CommanderCastDiag.PROP_DIAG, "true");
        // Should not throw; greppable line goes to stdout / DeckGuide log.
        CommanderCastDiag.noteGuideDecision("land", null, "Island", false);
        CommanderCastDiag.noteGuideDecision("mulligan", null, "keep", true);
    }
}
