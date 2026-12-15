package forge.app;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import org.testng.annotations.Test;

@Test
public class BattlefieldPhaseSkipTest {

    @Test
    public void emptyUpkeepAndDrawPassWhenStripYields() {
        assertTrue(BattlefieldPhaseSkip.skippableEmptyPhase("UPKEEP"));
        assertTrue(BattlefieldPhaseSkip.skippableEmptyPhase("DRAW"));
        assertTrue(BattlefieldPhaseSkip.skippableEmptyPhase("END_OF_TURN"));
        assertTrue(BattlefieldPhaseSkip.shouldAutoPass(true, true, true, false));
    }

    @Test
    public void mainAndDeclareStayInteractive() {
        assertFalse(BattlefieldPhaseSkip.skippableEmptyPhase("MAIN1"));
        assertFalse(BattlefieldPhaseSkip.skippableEmptyPhase("MAIN2"));
        assertFalse(BattlefieldPhaseSkip.skippableEmptyPhase("COMBAT_DECLARE_ATTACKERS"));
        assertFalse(BattlefieldPhaseSkip.skippableEmptyPhase("COMBAT_DECLARE_BLOCKERS"));
        assertFalse(BattlefieldPhaseSkip.shouldAutoPass(false, true, true, false));
    }

    @Test
    public void greenStripOrStackOrPromptStillStops() {
        assertFalse(BattlefieldPhaseSkip.shouldAutoPass(true, false, true, false));
        assertFalse(BattlefieldPhaseSkip.shouldAutoPass(true, true, false, false));
        assertFalse(BattlefieldPhaseSkip.shouldAutoPass(true, true, true, true));
    }
}
