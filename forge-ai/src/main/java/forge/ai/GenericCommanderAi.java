package forge.ai;

import java.util.Map;

import forge.game.Game;
import forge.game.GameEntityCounterTable;
import forge.game.ability.AbilityKey;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardLists;
import forge.game.card.CardPredicates;
import forge.game.player.Player;
import forge.game.replacement.ReplacementEffect;
import forge.game.replacement.ReplacementLayer;
import forge.game.replacement.ReplacementType;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/**
 * Deck-agnostic Commander-family AI tweaks (Prototype 2).
 *
 * <p>Enabled by default. Disable for A/B vs stock with {@code -Dforge.ai.genericCommander=false}.
 * Optional deck guides still override mulligan / land / bottom when they fire, except the
 * hard mulligan floor (see {@link #PROP_MULLIGAN_FLOOR}) which always wins.
 *
 * <p>Behaviors when {@link #PROP} is enabled:
 * <ul>
 *   <li>Allow casting the commander in Main1 (skip the usual “wait for Main2” hold)</li>
 *   <li>Prefer a WillPlay commander cast over other WillPlay spells the same priority</li>
 *   <li>Commander mulligan: force mull on 0–1 or 6+ lands in a 7-card look (London, no free)</li>
 *   <li>Land sequencing: when an untapped land would not make a new spell castable, prefer a tapland</li>
 * </ul>
 *
 * <p>Always (independent of {@link #PROP}, own switch default on): never take a London mulligan
 * that would leave fewer than {@link #MULLIGAN_FLOOR} cards after bottoming.
 */
public final class GenericCommanderAi {
    /** A/B switch. Default {@code true}. Set {@code false} to restore stock commander timing / mull / lands. */
    public static final String PROP = "forge.ai.genericCommander";
    /**
     * Hard London mulligan floor for Commander-family games. Default {@code true}.
     * Independent of {@link #PROP} so guides cannot mulligan into 4 / 3 / 1 / 0.
     */
    public static final String PROP_MULLIGAN_FLOOR = "forge.ai.commanderMulliganFloor";
    /** Minimum post-bottom hand size; never mulligan into fewer than this many cards. */
    public static final int MULLIGAN_FLOOR = 5;

    private GenericCommanderAi() {
    }

    public static boolean enabled() {
        String v = System.getProperty(PROP);
        if (v == null || v.isBlank()) {
            return true; // default on
        }
        return Boolean.parseBoolean(v.trim());
    }

    /** Hard mulligan floor switch. Default {@code true}. */
    public static boolean mulliganFloorEnabled() {
        String v = System.getProperty(PROP_MULLIGAN_FLOOR);
        if (v == null || v.isBlank()) {
            return true;
        }
        return Boolean.parseBoolean(v.trim());
    }

    public static boolean applies(Game game) {
        return enabled() && game != null && game.getRules() != null && game.getRules().hasCommander();
    }

    public static boolean applies(Player player) {
        return player != null && applies(player.getGame());
    }

    /** Commander-family game regardless of the genericCommander A/B switch. */
    public static boolean isCommanderFamily(Player player) {
        return player != null && player.getGame() != null && player.getGame().getRules() != null
                && player.getGame().getRules().hasCommander();
    }

    /** Main1 hold exception: cast commander as soon as it is otherwise playable. */
    public static boolean allowCommanderInMain1(Card card) {
        return card != null && card.isCommander();
    }

    /**
     * Among candidate WillPlay SAs, prefer casting a commander from Command when present.
     *
     * @return the commander SA if one should win, otherwise {@code preferred} unchanged
     */
    public static SpellAbility preferCommanderCast(Player ai, SpellAbility preferred,
            Iterable<SpellAbility> willPlayCandidates) {
        if (!applies(ai) || preferred == null) {
            return preferred;
        }
        if (isCommanderCastFromCommand(preferred)) {
            return preferred;
        }
        SpellAbility commander = null;
        for (SpellAbility sa : willPlayCandidates) {
            if (isCommanderCastFromCommand(sa)) {
                commander = sa;
                break;
            }
        }
        return commander != null ? commander : preferred;
    }

    public static boolean isCommanderCastFromCommand(SpellAbility sa) {
        if (sa == null || !sa.isSpell()) {
            return false;
        }
        Card host = sa.getHostCard();
        if (host == null || !host.isCommander()) {
            return false;
        }
        return host.isInZone(ZoneType.Command);
    }

    /**
     * Commander-family mulligan override for London (no free mulligan assumed by caller rules).
     *
     * @return {@code Boolean.TRUE} keep, {@code Boolean.FALSE} mulligan, {@code null} no opinion (use stock)
     */
    public static Boolean adviseMulliganKeep(Player ai, int cardsToReturn) {
        if (!applies(ai)) {
            return null;
        }
        CardCollection hand = new CardCollection(ai.getCardsIn(ZoneType.Hand));
        if (hand.isEmpty()) {
            return Boolean.TRUE;
        }
        // Never advise a mulligan that the hard floor would block.
        if (wouldMulliganBelowFloor(ai, cardsToReturn)) {
            return Boolean.TRUE;
        }
        // London redraws to max then bottoms; score the full look, not the post-bottom size.
        int lands = CardLists.count(hand, CardPredicates.LANDS);
        int handSize = hand.size();
        // Only apply the hard 0–1 / 6+ rule on a full (or near-full) look so we do not force
        // suicidal mulligans once the hand is already small.
        if (handSize >= 6) {
            if (lands <= 1) {
                return Boolean.FALSE;
            }
            if (lands >= 6) {
                return Boolean.FALSE;
            }
        }
        return null; // leave midrange hands to stock scoreHand
    }

    /**
     * London: next mulligan redraws to max hand then bottoms {@code cardsToReturn + 1}.
     * (Same accounting as {@code LlmOpponent.estimateHandAfterMulligan}.)
     */
    public static int estimateHandAfterMulligan(Player ai, int cardsToReturn) {
        int max = ai != null ? ai.getMaxHandSize() : 7;
        if (max <= 0) {
            max = 7;
        }
        int tuck = Math.max(0, cardsToReturn) + 1;
        return Math.max(0, max - tuck);
    }

    /**
     * Whether taking another mulligan now would leave fewer than {@link #MULLIGAN_FLOOR} cards
     * after London bottoming. Pure size math — does not check Commander / property switches.
     */
    public static boolean wouldMulliganBelowFloor(Player ai, int cardsToReturn) {
        return estimateHandAfterMulligan(ai, cardsToReturn) < MULLIGAN_FLOOR;
    }

    /**
     * Safety floor for Commander-family: force keep when another mulligan would leave
     * {@code < }{@link #MULLIGAN_FLOOR} cards. Honors {@link #PROP_MULLIGAN_FLOOR} (default on)
     * and does <em>not</em> require {@link #PROP} so it still blocks guide suicides when
     * genericCommander is off for A/B.
     */
    public static boolean shouldForceKeepMulliganFloor(Player ai, int cardsToReturn) {
        if (!mulliganFloorEnabled() || !isCommanderFamily(ai)) {
            return false;
        }
        return wouldMulliganBelowFloor(ai, cardsToReturn);
    }

    /**
     * When {@code preferTaplands} is true, filter {@code landList} down to known ETB-tapped lands
     * if any exist; otherwise return {@code landList} unchanged.
     */
    public static CardCollection preferTaplandsIf(Player ai, CardCollection landList, boolean preferTaplands) {
        if (!applies(ai) || !preferTaplands || landList == null || landList.size() <= 1) {
            return landList;
        }
        CardCollection tapped = new CardCollection();
        for (Card land : landList) {
            if (entersTappedHeuristic(ai, land)) {
                tapped.add(land);
            }
        }
        return tapped.isEmpty() ? landList : tapped;
    }

    /** Shared ETB-tapped heuristic (replacement Tap on Moved). */
    public static boolean entersTappedHeuristic(Player player, Card land) {
        if (land == null || player == null || land.getZone() == null) {
            return false;
        }
        final Map<AbilityKey, Object> repParams = AbilityKey.mapFromAffected(land);
        repParams.put(AbilityKey.Origin, land.getZone().getZoneType());
        repParams.put(AbilityKey.Destination, ZoneType.Battlefield);
        GameEntityCounterTable table = new GameEntityCounterTable();
        repParams.put(AbilityKey.EffectOnly, true);
        repParams.put(AbilityKey.CounterTable, table);
        repParams.put(AbilityKey.CounterMap, table.column(land));

        for (ReplacementEffect re : player.getGame().getReplacementHandler()
                .getReplacementList(ReplacementType.Moved, repParams, ReplacementLayer.Other)) {
            SpellAbility reSA = re.ensureAbility();
            if (reSA == null || ApiType.Tap != reSA.getApi()) {
                continue;
            }
            reSA.setActivatingPlayer(reSA.getHostCard().getController());
            if (reSA.metConditions()) {
                return true;
            }
        }
        return false;
    }
}
