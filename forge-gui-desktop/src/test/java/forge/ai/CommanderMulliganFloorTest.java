package forge.ai;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import forge.ai.deckguide.CommanderCastDiag;

/**
 * London mulligan floor for Commander-family: never take a mulligan that leaves
 * fewer than {@link GenericCommanderAi#MULLIGAN_FLOOR} cards after bottoming.
 */
public class CommanderMulliganFloorTest {
    private String prevFloor;
    private String prevDiag;
    private String prevGeneric;

    @BeforeMethod
    public void setUp() {
        prevFloor = System.getProperty(GenericCommanderAi.PROP_MULLIGAN_FLOOR);
        prevDiag = System.getProperty(CommanderCastDiag.PROP_DIAG);
        prevGeneric = System.getProperty(GenericCommanderAi.PROP);
        System.clearProperty(GenericCommanderAi.PROP_MULLIGAN_FLOOR);
        System.clearProperty(CommanderCastDiag.PROP_DIAG);
        System.clearProperty(GenericCommanderAi.PROP);
    }

    @AfterMethod
    public void tearDown() {
        restore(GenericCommanderAi.PROP_MULLIGAN_FLOOR, prevFloor);
        restore(CommanderCastDiag.PROP_DIAG, prevDiag);
        restore(GenericCommanderAi.PROP, prevGeneric);
    }

    private static void restore(String key, String prev) {
        if (prev == null) {
            System.clearProperty(key);
        } else {
            System.setProperty(key, prev);
        }
    }

    @Test
    public void floorDefaultsEnabledIndependentOfGenericCommander() {
        Assert.assertTrue(GenericCommanderAi.mulliganFloorEnabled());
        System.setProperty(GenericCommanderAi.PROP, "false");
        Assert.assertFalse(GenericCommanderAi.enabled());
        Assert.assertTrue(GenericCommanderAi.mulliganFloorEnabled(),
                "mulligan floor must stay on when genericCommander is off for A/B");
    }

    @Test
    public void estimateLondonHandAfterMulligan() {
        // max 7: next tuck = cardsToReturn+1
        Assert.assertEquals(GenericCommanderAi.estimateHandAfterMulligan(null, 0), 6);
        Assert.assertEquals(GenericCommanderAi.estimateHandAfterMulligan(null, 1), 5);
        Assert.assertEquals(GenericCommanderAi.estimateHandAfterMulligan(null, 2), 4);
        Assert.assertEquals(GenericCommanderAi.estimateHandAfterMulligan(null, 3), 3);
        Assert.assertEquals(GenericCommanderAi.estimateHandAfterMulligan(null, 6), 0);
    }

    @Test
    public void wouldMulliganBelowFloorAtFive() {
        // Next hand of 5 is OK; next of 4 is below floor.
        Assert.assertFalse(GenericCommanderAi.wouldMulliganBelowFloor(null, 0));
        Assert.assertFalse(GenericCommanderAi.wouldMulliganBelowFloor(null, 1));
        Assert.assertTrue(GenericCommanderAi.wouldMulliganBelowFloor(null, 2));
        Assert.assertTrue(GenericCommanderAi.wouldMulliganBelowFloor(null, 3));
        Assert.assertEquals(GenericCommanderAi.MULLIGAN_FLOOR, 5);
    }

    @Test
    public void floorPropertyCanDisable() {
        System.setProperty(GenericCommanderAi.PROP_MULLIGAN_FLOOR, "false");
        Assert.assertFalse(GenericCommanderAi.mulliganFloorEnabled());
        // Without a live Commander game, force-keep is false either way; property still gates.
        Assert.assertFalse(GenericCommanderAi.shouldForceKeepMulliganFloor(null, 2));
    }

    @Test
    public void keepFloorDiagLineFormat() {
        System.setProperty(CommanderCastDiag.PROP_DIAG, "true");
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        PrintStream prevOut = System.out;
        System.setOut(new PrintStream(buf, true, StandardCharsets.UTF_8));
        try {
            CommanderCastDiag.noteGuideDecision("mulligan", null, "keep_floor", true);
        } finally {
            System.setOut(prevOut);
        }
        String out = buf.toString(StandardCharsets.UTF_8);
        Assert.assertTrue(out.contains("[DGDiag] guide kind=mulligan"), out);
        Assert.assertTrue(out.contains("action=keep_floor"), out);
        Assert.assertTrue(out.contains("used=true"), out);
    }
}
