package forge.ai;

import forge.game.Game;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.cost.Cost;
import forge.game.cost.CostPart;
import forge.game.cost.CostSacrifice;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

import java.util.List;

/**
 * Generic (deck-agnostic) ramp AI: cast mana rocks, mana dorks and land-ramp early and
 * before combat, play guild Signets and similar mana rocks that carry {@code AI:RemoveDeck:All},
 * and let the AI pay with Treasures and other self-sacrificing mana sources again.
 * <p>Switch: {@link #PROP} ({@code -Dforge.ai.genericRamp=false} restores stock behavior).
 */
public final class GenericRampAi {
    public static final String PROP = "forge.ai.genericRamp";

    /** Ramp is preferred over bigger spells on the AI's own turns up to this turn number. */
    public static final int EARLY_TURN = 4;

    private GenericRampAi() {
    }

    public static boolean enabled() {
        String v = System.getProperty(PROP);
        if (v == null || v.isBlank()) {
            return true; // default on
        }
        return Boolean.parseBoolean(v.trim());
    }

    private static boolean isManaApi(SpellAbility sa) {
        return sa != null && (sa.getApi() == ApiType.Mana || sa.getApi() == ApiType.ManaReflected);
    }

    private static boolean sacrificesOther(Cost cost) {
        if (cost == null) {
            return false;
        }
        for (CostPart part : cost.getCostParts()) {
            if (part instanceof CostSacrifice && !part.payCostFromSource()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Mana ability on a Treasure (or Lotus Petal and the like) that sacrifices its own source.
     * Stock code since the filter-land/signet autopay change skips every sacrifice-cost mana
     * ability; this lets the self-sacrificing ones back in while altars stay excluded.
     */
    public static boolean isSelfSacrificingManaAbility(SpellAbility a) {
        if (!enabled() || !isManaApi(a)) {
            return false;
        }
        Cost cost = a.getPayCosts();
        if (cost == null || !cost.hasSpecificCostType(CostSacrifice.class)) {
            return false;
        }
        return !sacrificesOther(cost);
    }

    /**
     * Noncreature artifact (or enchantment) mana rock whose activated abilities are all mana
     * abilities that only tap, pay mana, and/or sacrifice the rock itself, and that produce real
     * mana. Excludes sacrifice outlets (Ashnod's Altar, Krark-Clan Ironworks), creature-tapping
     * rocks (Springleaf Drum) and Doubling Cube.
     */
    public static boolean isManaRock(Card card) {
        if (card == null || card.isLand() || card.isCreature()) {
            return false;
        }
        if (!(card.isArtifact() || card.isEnchantment()) || card.isPlaneswalker()) {
            return false;
        }
        if (card.getManaCost() != null && card.getManaCost().getCMC() > 4) {
            return false;
        }
        boolean hasMana = false;
        for (SpellAbility sa : card.getSpellAbilities()) {
            if (sa.isSpell() || sa.isTrigger() || sa.isReplacementAbility() || sa.isManaAbility()) {
                continue;
            }
            // Draw rocks (Mind Stone, Commander's Sphere, Lockets, Orazca Relic): a non-mana
            // activated ability is fine if it sacrifices the rock itself and nothing else.
            Cost ac = sa.getPayCosts();
            if (ac != null && ac.hasSpecificCostType(CostSacrifice.class) && !sacrificesOther(ac)) {
                boolean selfSac = false;
                for (CostPart part : ac.getCostParts()) {
                    if (part instanceof CostSacrifice && part.payCostFromSource()) {
                        selfSac = true;
                    }
                }
                if (selfSac) {
                    continue;
                }
            }
            return false; // other non-mana activated ability: not mainly a mana rock
        }
        for (SpellAbility ma : card.getManaAbilities()) {
            if (!isManaApi(ma)) {
                continue;
            }
            Cost cost = ma.getPayCosts();
            if (sacrificesOther(cost)) {
                return false;
            }
            if (cost != null) {
                for (CostPart part : cost.getCostParts()) {
                    String cn = part.getClass().getSimpleName();
                    if (!(cn.equals("CostTap") || cn.equals("CostPartMana") || part instanceof CostSacrifice)) {
                        return false; // tap creatures, discard, pay life, etc.
                    }
                }
            }
            if (ma.getManaPart() != null && ma.getManaPart().isSpecialMana()) {
                return false; // Doubling Cube
            }
            hasMana = true;
        }
        return hasMana;
    }

    /** Creature that taps for mana (Llanowar Elves, Birds of Paradise...). */
    public static boolean isManaDork(Card card) {
        if (card == null || !card.isCreature() || card.isLand()) {
            return false;
        }
        if (card.getManaCost() != null && card.getManaCost().getCMC() > 3) {
            return false;
        }
        for (SpellAbility ma : card.getManaAbilities()) {
            if (isManaApi(ma) && !sacrificesOther(ma.getPayCosts())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isLandSearchToBattlefield(SpellAbility sa) {
        if (sa == null || (sa.getApi() != ApiType.ChangeZone && sa.getApi() != ApiType.ChangeZoneAll)) {
            return false;
        }
        String origin = sa.getParamOrDefault("Origin", "");
        String dest = sa.getParamOrDefault("Destination", "");
        String type = sa.getParamOrDefault("ChangeType", "");
        if (!origin.contains("Library") || !dest.equals("Battlefield")) {
            return false;
        }
        return type.contains("Land") || type.contains("Forest") || type.contains("Plains")
                || type.contains("Island") || type.contains("Swamp") || type.contains("Mountain");
    }

    private static boolean chainSearchesLand(SpellAbility sa, Card host, int depth) {
        if (sa == null || depth > 4) {
            return false;
        }
        if (isLandSearchToBattlefield(sa)) {
            return true;
        }
        SpellAbility sub = sa.getSubAbility();
        if (sub != null && chainSearchesLand(sub, host, depth + 1)) {
            return true;
        }
        return false;
    }

    private static boolean svarSearchesLand(Card card, String svar, int depth) {
        if (card == null || svar == null || depth > 4 || !card.hasSVar(svar)) {
            return false;
        }
        String s = card.getSVar(svar);
        boolean cz = s.contains("ChangeZone");
        boolean lib = s.contains("Origin$ Library");
        boolean bf = s.contains("Destination$ Battlefield");
        boolean land = s.contains("Land") || s.contains("Forest") || s.contains("Plains")
                || s.contains("Island") || s.contains("Swamp") || s.contains("Mountain");
        if (cz && lib && bf && land) {
            return true;
        }
        for (String part : s.split("\\|")) {
            String p = part.trim();
            if (p.startsWith("SubAbility$")) {
                if (svarSearchesLand(card, p.substring("SubAbility$".length()).trim(), depth + 1)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Ramp spell or permanent: mana rock, mana dork, or something that puts lands from the
     * library onto the battlefield (Rampant Growth, Cultivate, Wood Elves, Sakura-Tribe Elder,
     * Wayfarer's Bauble...). Only spells are considered for the searchers.
     */
    public static boolean isRamp(SpellAbility sa) {
        if (sa == null || sa.getHostCard() == null) {
            return false;
        }
        Card card = sa.getHostCard();
        if (sa.isSpell()) {
            if (card.isPermanent() && (isManaRock(card) || isManaDork(card))) {
                return true;
            }
            if (chainSearchesLand(sa, card, 0)) {
                return true;
            }
            // Cultivate-style: search to library top level, then remembered land to battlefield
            for (SpellAbility cur = sa; cur != null; cur = cur.getSubAbility()) {
                String sub = cur.getParam("SubAbility");
                if (sub != null && svarSearchesLand(card, sub, 0)) {
                    return true;
                }
            }
            if (card.isPermanent()) {
                // ETB land-search creatures / artifacts: Wood Elves, Farhaven Elf, Solemn Simulacrum
                for (var trig : card.getTriggers()) {
                    String exec = trig.getParam("Execute");
                    if (exec != null && svarSearchesLand(card, exec, 0)) {
                        return true;
                    }
                }
                // Sakura-Tribe Elder, Burnished Hart, Wayfarer's Bauble
                for (SpellAbility ab : card.getSpellAbilities()) {
                    if (ab.isActivatedAbility() && chainSearchesLand(ab, card, 0)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Counterspell targeting: true if {@code tgt} is a pure ramp spell (land ramp or a mana rock)
     * that is usually not worth spending a counterspell card on.
     */
    public static boolean isRampSpellToSpareFromCounter(SpellAbility tgt) {
        if (!enabled() || tgt == null || !tgt.isSpell() || tgt.getHostCard() == null) {
            return false;
        }
        Card card = tgt.getHostCard();
        if (card.isCreature() && !isManaDork(card)) {
            // land-ramp creatures like Wood Elves are still ramp, keep checking below
        }
        if (tgt.getPayCosts() != null && tgt.getPayCosts().getTotalMana() != null
                && tgt.getPayCosts().getTotalMana().getCMC() > 4) {
            return false;
        }
        return isRamp(tgt);
    }

    /** Narrow RemoveDeck:All exception: mana rocks whose main job is producing mana. */
    public static boolean allowRemovedManaRock(Card card) {
        return enabled() && card != null && ComputerUtilCard.isCardRemAIDeck(card) && isManaRock(card);
    }

    /** True when no commander of {@code ai} is currently castable from the command zone. */
    public static boolean commanderOutOfReach(Player ai) {
        if (ai == null || ai.getGame() == null) {
            return true;
        }
        for (Card cmd : ai.getCommanders()) {
            if (cmd == null || !cmd.isInZone(ZoneType.Command)) {
                continue;
            }
            for (SpellAbility sa : cmd.getSpellAbilities()) {
                if (sa.isSpell()) {
                    try {
                        if (ComputerUtilCost.canPayCost(sa, ai, false)) {
                            return false;
                        }
                    } catch (RuntimeException ex) {
                        // treat as not castable
                    }
                }
            }
        }
        return true;
    }

    private static boolean commanderOnBattlefield(Player ai) {
        for (Card cmd : ai.getCommanders()) {
            if (cmd != null && cmd.isInZone(ZoneType.Battlefield)) {
                return true;
            }
        }
        return false;
    }

    /** Main1 exception: play ramp permanents before combat while the commander is out of reach. */
    public static boolean allowRampInMain1(Player ai, SpellAbility sa) {
        if (!enabled() || ai == null || sa == null || !sa.isSpell()) {
            return false;
        }
        Card card = sa.getHostCard();
        if (card == null || !card.isPermanent()) {
            return false;
        }
        if (!isRamp(sa)) {
            return false;
        }
        return commanderOutOfReach(ai);
    }

    /** Whether ramp should outrank bigger spells right now. */
    public static boolean preferRampNow(Player ai) {
        if (!enabled() || ai == null) {
            return false;
        }
        Game game = ai.getGame();
        if (game == null) {
            return false;
        }
        int turn = ai.getTurn();
        if (turn <= EARLY_TURN) {
            return true;
        }
        return !commanderOnBattlefield(ai) && commanderOutOfReach(ai);
    }

    /**
     * Among WillPlay candidates (already in stock order, commander preference applied), pick the
     * first ramp spell when ramp is preferred now. Never overrides a commander cast.
     */
    public static SpellAbility preferRamp(Player ai, SpellAbility preferred, List<SpellAbility> willPlay) {
        if (preferred == null || willPlay == null || willPlay.isEmpty()) {
            return preferred;
        }
        if (GenericCommanderAi.isCommanderCastFromCommand(preferred)) {
            return preferred;
        }
        if (!preferRampNow(ai) || isRamp(preferred)) {
            return preferred;
        }
        for (SpellAbility sa : willPlay) {
            if (isRamp(sa)) {
                return sa;
            }
        }
        return preferred;
    }
}
