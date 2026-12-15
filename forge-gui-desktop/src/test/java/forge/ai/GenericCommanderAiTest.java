package forge.ai;

import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/**
 * Smoke tests for the default-on generic Commander AI switch.
 */
public class GenericCommanderAiTest {
    private String prev;

    @BeforeMethod
    public void setUp() {
        prev = System.getProperty(GenericCommanderAi.PROP);
        System.clearProperty(GenericCommanderAi.PROP);
    }

    @AfterMethod
    public void tearDown() {
        if (prev == null) {
            System.clearProperty(GenericCommanderAi.PROP);
        } else {
            System.setProperty(GenericCommanderAi.PROP, prev);
        }
    }

    @Test
    public void defaultsEnabled() {
        Assert.assertTrue(GenericCommanderAi.enabled());
    }

    @Test
    public void canDisableForAB() {
        System.setProperty(GenericCommanderAi.PROP, "false");
        Assert.assertFalse(GenericCommanderAi.enabled());
    }

    @Test
    public void propertyNameStable() {
        Assert.assertEquals(GenericCommanderAi.PROP, "forge.ai.genericCommander");
        Assert.assertEquals(GenericCommanderAi.PROP_MULLIGAN_FLOOR, "forge.ai.commanderMulliganFloor");
    }
}
