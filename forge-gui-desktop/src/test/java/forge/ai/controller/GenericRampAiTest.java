package forge.ai.controller;

import forge.ai.GenericRampAi;
import forge.ai.simulation.SimulationTest;
import forge.game.Game;
import forge.game.card.Card;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import org.testng.AssertJUnit;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

public class GenericRampAiTest extends SimulationTest {
    private String prev;

    @BeforeMethod
    public void saveProp() {
        prev = System.getProperty(GenericRampAi.PROP);
        System.clearProperty(GenericRampAi.PROP);
    }

    @AfterMethod
    public void restoreProp() {
        if (prev == null) {
            System.clearProperty(GenericRampAi.PROP);
        } else {
            System.setProperty(GenericRampAi.PROP, prev);
        }
    }

    @Test
    public void flagDefaultsOnAndCanBeDisabled() {
        AssertJUnit.assertEquals("forge.ai.genericRamp", GenericRampAi.PROP);
        AssertJUnit.assertTrue(GenericRampAi.enabled());
        System.setProperty(GenericRampAi.PROP, "false");
        AssertJUnit.assertFalse(GenericRampAi.enabled());
    }

    @Test
    public void removedGuildSignetsAreAllowedButOtherRemovedCardsAreNot() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Card signet = createCard("Azorius Signet", p);
        Card gruul = createCard("Gruul Signet", p);
        Card prism = createCard("Prismatic Lens", p);
        Card cube = createCard("Doubling Cube", p);
        Card drum = createCard("Springleaf Drum", p);
        Card altar = createCard("Krark-Clan Ironworks", p);
        AssertJUnit.assertTrue(GenericRampAi.allowRemovedManaRock(signet));
        AssertJUnit.assertTrue(GenericRampAi.allowRemovedManaRock(gruul));
        AssertJUnit.assertTrue(GenericRampAi.allowRemovedManaRock(prism));
        AssertJUnit.assertFalse(GenericRampAi.allowRemovedManaRock(cube));
        AssertJUnit.assertFalse(GenericRampAi.allowRemovedManaRock(drum));
        AssertJUnit.assertFalse(GenericRampAi.allowRemovedManaRock(altar));

        System.setProperty(GenericRampAi.PROP, "false");
        AssertJUnit.assertFalse(GenericRampAi.allowRemovedManaRock(signet));
    }

    @Test
    public void rampDetection() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        for (String n : new String[] {"Arcane Signet", "Sol Ring", "Azorius Signet", "Llanowar Elves",
                "Rampant Growth", "Cultivate", "Farseek", "Wood Elves", "Sakura-Tribe Elder", "Wayfarer's Bauble"}) {
            Card c = createCard(n, p);
            AssertJUnit.assertTrue(n, GenericRampAi.isRamp(c.getFirstSpellAbility()));
        }
        for (String n : new String[] {"Grizzly Bears", "Divination", "Mind Rot"}) {
            Card c = createCard(n, p);
            AssertJUnit.assertFalse(n, GenericRampAi.isRamp(c.getFirstSpellAbility()));
        }
    }

    @Test
    public void rocksAreCastInMain1WhenFlagOn() {
        AssertJUnit.assertTrue(castInMain1("Arcane Signet"));
        System.setProperty(GenericRampAi.PROP, "false");
        AssertJUnit.assertFalse(castInMain1("Arcane Signet"));
    }

    private boolean castInMain1(String name) {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Card rock = addCardToZone(name, p, ZoneType.Hand);
        game.getPhaseHandler().devModeSet(forge.game.phase.PhaseType.MAIN1, p);
        game.getAction().checkStateEffects(true);
        return forge.ai.ComputerUtil.castPermanentInMain1(p, rock.getFirstSpellAbility());
    }

    @Test
    public void treasuresAreUsableManaAgain() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Card treasure = addToken("c_a_treasure_sac", p);
        boolean found = false;
        for (SpellAbility ma : forge.ai.ComputerUtilMana.getAIPlayableMana(treasure)) {
            found = true;
        }
        AssertJUnit.assertTrue("Treasure mana ability should be playable", found);

        System.setProperty(GenericRampAi.PROP, "false");
        boolean foundOff = false;
        for (SpellAbility ma : forge.ai.ComputerUtilMana.getAIPlayableMana(treasure)) {
            foundOff = true;
        }
        AssertJUnit.assertFalse("flag off keeps stock behavior", foundOff);

        System.clearProperty(GenericRampAi.PROP);
        Card altar = addCard("Ashnod's Altar", p);
        for (SpellAbility ma : forge.ai.ComputerUtilMana.getAIPlayableMana(altar)) {
            AssertJUnit.fail("Ashnod's Altar must stay excluded");
        }
    }

    @Test
    public void drawRocksCountAsManaRocks() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        for (String n : new String[] {"Mind Stone", "Commander's Sphere", "Azorius Locket", "Orazca Relic", "Hedron Archive"}) {
            Card c = createCard(n, p);
            AssertJUnit.assertTrue(n, GenericRampAi.isManaRock(c));
            AssertJUnit.assertTrue(n, GenericRampAi.isRamp(c.getFirstSpellAbility()));
        }
        for (String n : new String[] {"Doubling Cube", "Springleaf Drum", "Krark-Clan Ironworks", "Ashnod's Altar"}) {
            AssertJUnit.assertFalse(n, GenericRampAi.isManaRock(createCard(n, p)));
        }
        System.setProperty(GenericRampAi.PROP, "false");
        AssertJUnit.assertFalse(GenericRampAi.isRampSpellToSpareFromCounter(createCard("Mind Stone", p).getFirstSpellAbility()));
    }

    @Test
    public void drawRocksAreAllowedInMain1() {
        for (String n : new String[] {"Mind Stone", "Commander's Sphere"}) {
            Game game = initAndCreateGame();
            Player p = game.getPlayers().get(1);
            Card rock = addCardToZone(n, p, ZoneType.Hand);
            game.getPhaseHandler().devModeSet(forge.game.phase.PhaseType.MAIN1, p);
            game.getAction().checkStateEffects(true);
            AssertJUnit.assertTrue(n, forge.ai.ComputerUtil.castPermanentInMain1(p, rock.getFirstSpellAbility()));
            System.setProperty(GenericRampAi.PROP, "false");
            AssertJUnit.assertFalse(n, forge.ai.ComputerUtil.castPermanentInMain1(p, rock.getFirstSpellAbility()));
            System.clearProperty(GenericRampAi.PROP);
        }
    }

    @Test
    public void rampSpellsAreSparedFromCounters() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        for (String n : new String[] {"Rampant Growth", "Cultivate", "Farseek", "Mind Stone", "Sol Ring", "Azorius Signet"}) {
            AssertJUnit.assertTrue(n, GenericRampAi.isRampSpellToSpareFromCounter(createCard(n, p).getFirstSpellAbility()));
        }
        for (String n : new String[] {"Grizzly Bears", "Divination", "Shivan Dragon"}) {
            AssertJUnit.assertFalse(n, GenericRampAi.isRampSpellToSpareFromCounter(createCard(n, p).getFirstSpellAbility()));
        }
        System.setProperty(GenericRampAi.PROP, "false");
        AssertJUnit.assertFalse(GenericRampAi.isRampSpellToSpareFromCounter(createCard("Rampant Growth", p).getFirstSpellAbility()));
    }
}
