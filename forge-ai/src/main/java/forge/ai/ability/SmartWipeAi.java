package forge.ai.ability;

import forge.ai.AiBlockController;
import forge.ai.ComputerUtilCard;
import forge.game.Game;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.combat.Combat;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.trigger.Trigger;
import forge.game.trigger.TriggerType;
import forge.game.zone.ZoneType;

/**
 * Extra checks before the AI casts a board wipe or mass removal.
 * <p>Enabled by default; disable with {@code -Dforge.ai.smartWipes=false}.
 * <ul>
 * <li>Don't wipe on our own turn before combat if attacking now would be lethal or nearly lethal.</li>
 * <li>Count our own losses including commander tax, discounting creatures replaced by death triggers.</li>
 * <li>Don't wipe when we are ahead on board, unless we are facing lethal from the opponent.</li>
 * </ul>
 */
public final class SmartWipeAi {
    public static final String PROP = "forge.ai.smartWipes";

    private SmartWipeAi() {
    }

    public static boolean enabled() {
        String v = System.getProperty(PROP);
        if (v == null || v.isBlank()) {
            return true;
        }
        return Boolean.parseBoolean(v);
    }

    public static boolean isMassRemovalApi(SpellAbility p) {
        if (p == null || p.getApi() == null) return false;
        String a = p.getApi().name();
        return a.equals("DestroyAll") || a.equals("DamageAll") || a.equals("ChangeZoneAll") || a.equals("SacrificeAll");
    }

    /** Branch spells whose branches are mass removal (Kirtar's Wrath etc.). */
    public static boolean isBranchingMassRemoval(SpellAbility sa) {
        try {
            if (sa == null || sa.getApi() == null || !sa.getApi().name().equals("Branch")) return false;
            for (SpellAbility p : new SpellAbility[] {sa.getSubAbility(), sa.getAdditionalAbility("TrueSubAbility"), sa.getAdditionalAbility("FalseSubAbility")}) {
                if (isMassRemovalApi(p)) return true;
                if (p != null && isMassRemovalApi(p.getSubAbility())) return true;
            }
        } catch (Throwable ignored) { }
        return false;
    }

    /** True if the wipe the stock logic wants to cast should be held back. */
    public static boolean shouldHoldWipe(Player ai, SpellAbility sa) {
        try {
            return shouldHoldWipeInner(ai, sa);
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean shouldHoldWipeInner(Player ai, SpellAbility sa) {
        Game game = ai.getGame();
        if (ai.getOpponents().isEmpty() || sa == null) {
            return false;
        }
        // only for effects that remove creatures from the battlefield
        String valid = sa.getParamOrDefault("ValidCards", "");
        boolean affectsCreatures = valid.isEmpty() || valid.contains("Creature") || valid.contains("Permanent") || valid.contains("Card");
        if (!affectsCreatures) {
            return false;
        }
        Player opp = strongestBoardOpponent(ai);

        // If we are about to die to the opponent's attack, wiping is fine.
        boolean facingLethal = opponentThreatLethal(ai, opp);

        boolean myTurn = game.getPhaseHandler().isPlayerTurn(ai);
        boolean beforeCombat = game.getPhaseHandler().getPhase() == null
                || game.getPhaseHandler().getPhase().isBefore(PhaseType.COMBAT_DECLARE_ATTACKERS);

        if (!facingLethal && myTurn && beforeCombat && attackIsLethalOrNearly(ai, opp)) {
            return true;
        }

        if (facingLethal) {
            return false;
        }

        // value comparison with own losses adjusted
        CardCollection mine = creaturesHit(ai);
        CardCollection theirs = creaturesHit(opp);
        if (theirs.isEmpty()) {
            return false; // stock logic already handles this
        }
        int myLoss = lossValue(ai, mine);
        int oppLoss = ComputerUtilCard.evaluateCreatureList(theirs);
        int myBoard = ComputerUtilCard.evaluateCreatureList(ai.getCreaturesInPlay());
        int oppBoard = ComputerUtilCard.evaluateCreatureList(opp.getCreaturesInPlay());

        // ahead on board and the wipe costs us at least as much as it costs them: hold it
        if (myBoard > oppBoard && myLoss >= oppLoss) {
            return true;
        }
        // we lose much more than the opponent even if not ahead: hold it
        if (myLoss > oppLoss + 200 && myBoard >= oppBoard) {
            return true;
        }
        return false;
    }

    private static Player strongestBoardOpponent(Player ai) {
        Player best = null;
        int bestVal = Integer.MIN_VALUE;
        for (Player o : ai.getOpponents()) {
            int v = ComputerUtilCard.evaluateCreatureList(o.getCreaturesInPlay()) - o.getLife();
            if (best == null || v > bestVal) {
                best = o;
                bestVal = v;
            }
        }
        return best;
    }

    private static CardCollection creaturesHit(Player p) {
        CardCollection out = new CardCollection();
        for (Card c : p.getCreaturesInPlay()) {
            if (c.hasKeyword("Indestructible")) {
                continue;
            }
            out.add(c);
        }
        return out;
    }

    /** Our loss value: creature values plus commander tax for commanders that would die, minus replacement value. */
    public static int lossValue(Player ai, CardCollection lost) {
        int v = 0;
        for (Card c : lost) {
            int cv = ComputerUtilCard.evaluateCreature(c);
            if (c.isCommander()) {
                cv += 40 * (ai.getCommanderCast(c) + 1); // recast costs 2 more each time; scaled to eval units
            }
            if (c.isToken()) {
                cv = cv / 2;
            }
            v += Math.max(cv, 0);
        }
        // death-trigger replacements: each lost creature that a replacement engine sees gives some value back
        int replaced = 0;
        for (Card src : ai.getCardsIn(ZoneType.Battlefield)) {
            for (Trigger t : src.getTriggers()) {
                if (t.getMode() != TriggerType.ChangesZone) {
                    continue;
                }
                SpellAbility eff = t.getOverridingAbility();
                if (eff == null || eff.getApi() == null || !eff.getApi().name().startsWith("Token")) {
                    continue;
                }
                String dest = t.getParam("Destination");
                if (dest != null && !dest.contains("Graveyard")) {
                    continue;
                }
                replaced++;
                break;
            }
        }
        if (replaced > 0 && !lost.isEmpty()) {
            v -= Math.min(v / 2, 60 * lost.size() * replaced);
        }
        return Math.max(v, 0);
    }

    /** Would attacking {@code opp} now deal lethal or near-lethal damage (after predicted blocks)? */
    public static boolean attackIsLethalOrNearly(Player ai, Player opp) {
        Combat combat = new Combat(ai);
        boolean any = false;
        for (Card att : ai.getCreaturesInPlay()) {
            if (att.isTapped() && !att.hasKeyword("Vigilance")) {
                continue;
            }
            if (att.hasSickness() && !att.hasKeyword("Haste")) {
                continue;
            }
            combat.addAttacker(att, opp);
            any = true;
        }
        if (!any) {
            return false;
        }
        int potential = 0;
        for (Card a : combat.getAttackers()) {
            potential += Math.max(0, a.getNetPower());
        }
        int life = opp.getLife();
        // optimistic: if even all-out unblocked damage can't get close, not lethal
        if (potential < life - Math.max(2, life / 5)) {
            return false;
        }
        AiBlockController block = new AiBlockController(opp, false);
        block.assignBlockersForCombat(combat);
        int dmg = 0;
        for (Card a : combat.getAttackers()) {
            if (combat.getBlockers(a).isEmpty()) {
                dmg += Math.max(0, a.getNetCombatDamage() > 0 ? a.getNetCombatDamage() : a.getNetPower());
            }
        }
        int margin = Math.max(2, life / 5);
        return dmg >= life - margin;
    }

    /** Is the opponent likely to kill us on their next attack? */
    private static boolean opponentThreatLethal(Player ai, Player opp) {
        int pow = 0;
        for (Card c : opp.getCreaturesInPlay()) {
            pow += Math.max(0, c.getNetPower());
        }
        return pow >= ai.getLife();
    }
}
