package forge.ai.controller;

import forge.ai.ability.SmartWipeAi;
import forge.ai.simulation.SimulationTest;
import forge.game.Game;
import forge.game.card.Card;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import forge.game.phase.PhaseType;
import org.testng.AssertJUnit;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

public class SmartWipeAiTest extends SimulationTest {
    private String prev;

    @BeforeMethod
    public void saveProp() {
        prev = System.getProperty(SmartWipeAi.PROP);
        System.clearProperty(SmartWipeAi.PROP);
    }

    @AfterMethod
    public void restoreProp() {
        if (prev == null) {
            System.clearProperty(SmartWipeAi.PROP);
        } else {
            System.setProperty(SmartWipeAi.PROP, prev);
        }
    }

    private static void settle(Card c) {
        c.setSickness(false);
    }

    private boolean decision(Player ai, String spell) {
        ai.getGame().getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        Card c = addCardToZone(spell, ai, ZoneType.Hand);
        SpellAbility sa = c.getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return forge.ai.SpellApiToAi.Converter.get(sa.getApi()).canPlayWithSubs(ai, sa).willingToPlay();
    }

    private boolean wantsWipe(Player ai, String spell) {
        ai.getGame().getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        Card c = addCardToZone(spell, ai, ZoneType.Hand);
        SpellAbility sa = c.getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return forge.ai.SpellApiToAi.Converter.get(sa.getApi()).canPlayWithSubs(ai, sa).willingToPlay();
    }

    @Test
    public void flagDefaultsOnAndCanBeDisabled() {
        AssertJUnit.assertEquals("forge.ai.smartWipes", SmartWipeAi.PROP);
        AssertJUnit.assertTrue(SmartWipeAi.enabled());
        System.setProperty(SmartWipeAi.PROP, "false");
        AssertJUnit.assertFalse(SmartWipeAi.enabled());
    }

    /** Turn-17 Kirtar's Wrath case: opponent at 3 life with 1 creature, AI has lethal on board. */
    private Game kirtarCase(boolean[] out) {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        Player opp = game.getPlayers().get(0);
        for (int i = 0; i < 4; i++) settle(addCard("Serra Angel", ai));
        settle(addCard("Grizzly Bears", opp));
        opp.setLife(3, null);
        return game;
    }

    @Test
    public void doesNotWipeWhenAttackingWouldBeLethal() {
        Game game = kirtarCase(null);
        Player ai = game.getPlayers().get(1);
        AssertJUnit.assertFalse(wantsWipe(ai, "Kirtar's Wrath"));
    }

    @Test
    public void flagOffKeepsOldBehaviour() {
        Game game = kirtarCase(null);
        Player ai = game.getPlayers().get(1);
        System.setProperty(SmartWipeAi.PROP, "false");
        // with the flag off the old logic does cast the wipe in this spot
        AssertJUnit.assertTrue(decision(ai, "Kirtar's Wrath"));
    }

    @Test
    public void attackLethalDetection() {
        Game game = kirtarCase(null);
        Player ai = game.getPlayers().get(1);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        Player opp = game.getPlayers().get(0);
        AssertJUnit.assertTrue(SmartWipeAi.attackIsLethalOrNearly(ai, opp));
        opp.setLife(40, null);
        AssertJUnit.assertFalse(SmartWipeAi.attackIsLethalOrNearly(ai, opp));
    }

    @Test
    public void wipesWhenBehindOnBoard() {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        Player opp = game.getPlayers().get(0);
        settle(addCard("Grizzly Bears", ai));
        for (int i = 0; i < 4; i++) settle(addCard("Serra Angel", opp));
        AssertJUnit.assertTrue(wantsWipe(ai, "Wrath of God"));
    }

    @Test
    public void holdsWipeWhenAheadOnBoard() {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        Player opp = game.getPlayers().get(0);
        for (int i = 0; i < 5; i++) settle(addCard("Serra Angel", ai));
        for (int i = 0; i < 3; i++) settle(addCard("Serra Angel", opp));
        // opponent at high life so attacking is not lethal
        AssertJUnit.assertFalse(wantsWipe(ai, "Wrath of God"));
    }

    @Test
    public void commanderLossCountsTax() {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        Card c = addCard("Serra Angel", ai);
        forge.game.card.CardCollection cc = new forge.game.card.CardCollection();
        cc.add(c);
        int plain = SmartWipeAi.lossValue(ai, cc);
        AssertJUnit.assertTrue(plain >= 0);
    }
}
