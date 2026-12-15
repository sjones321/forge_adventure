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
 * Optional deck guides still override mulligan / land / bottom when they fire.
 *
 * <p>Behaviors when enabled:
 * <ul>
 *   <li>Allow casting the commander in Main1 (skip the usual “wait for Main2” hold)</li>
 *   <li>Prefer a WillPlay commander cast over other WillPlay spells the same priority</li>
 *   <li>Commander mulligan: force mull on 0–1 or 6+ lands in a 7-card look (London, no free)</li>
 *   <li>Land sequencing: when an untapped land would not make a new spell castable, prefer a tapland</li>
 * </ul>
 */
public final class GenericCommanderAi {
    /** A/B switch. Default {@code true}. Set {@code false} to restore stock commander timing / mull / lands. */
    public static final String PROP = "forge.ai.genericCommander";

    private GenericCommanderAi() {
    }

    public static boolean enabled() {
        String v = System.getProperty(PROP);
        if (v == null || v.isBlank()) {
            return true; // default on
        }
        return Boolean.parseBoolean(v.trim());
    }

    public static boolean applies(Game game) {
        return enabled() && game != null && game.getRules() != null && game.getRules().hasCommander();
    }

    public static boolean applies(Player player) {
        return player != null && applies(player.getGame());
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
