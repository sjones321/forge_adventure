package forge.ai.deckguide;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardCollectionView;
import forge.game.player.Player;

/**
 * Prototype 1 deck-guide advisor: mulligan keep/mull, London bottoming, and land-drop preference.
 * Returns {@code null} when the guide has no applicable rule so callers fall back to stock Forge AI.
 */
public final class DeckGuideAdvisor {

    private DeckGuideAdvisor() {
    }

    /**
     * {@code Boolean.TRUE} = keep, {@code Boolean.FALSE} = mulligan, {@code null} = no guide advice.
     */
    public static Boolean adviseMulliganKeep(Player player, int cardsToReturn) {
        return adviseMulliganKeep(player, null, cardsToReturn);
    }

    /**
     * @param firstPlayer the player who goes first this game (from {@code MulliganService}),
     *                    or {@code null} to infer cautiously
     */
    public static Boolean adviseMulliganKeep(Player player, Player firstPlayer, int cardsToReturn) {
        DeckGuide guide = DeckGuideLoader.forPlayer(player);
        if (guide == null) {
            DeckGuideLogger.logDecision("mulligan", null, null, null, false);
            return null;
        }
        GameFacts facts = GameStateFactExtractor.extractMulligan(player, firstPlayer);
        facts.put("cards_to_return", cardsToReturn);
        CardResolver cards = GameStateFactExtractor.resolverFor(player, guide);

        for (GuideRule r : guide.rulesOfKind("mulligan")) {
            ActionInterpreter.MulliganVerdict v = ActionInterpreter.mulliganVerdict(r.getAction());
            if (v == null) {
                continue;
            }
            Boolean ok;
            try {
                ok = ConditionEvaluator.condition(r.getCondition(), facts.asMap(), cards, guide);
            } catch (Exception e) {
                DeckGuideLogger.log("Rule " + r.getId() + " evaluation error (skipped): " + e.getMessage());
                continue;
            }
            if (ok == null) {
                continue; // unknown — never guess
            }
            if (Boolean.TRUE.equals(ok)) {
                boolean keep = v == ActionInterpreter.MulliganVerdict.KEEP;
                DeckGuideLogger.logDecision("mulligan", r, facts, keep ? "keep" : "mulligan", true);
                return keep;
            }
        }
        DeckGuideLogger.logDecision("mulligan", null, facts, null, false);
        return null;
    }

    /**
     * Cards to bottom from {@code hand}, up to {@code cardsToReturn}. Returns {@code null} to
     * fall back to stock AI for the entire decision. When the guide only partially fills the
     * list, the caller should top up with stock AI for the remainder.
     */
    public static CardCollection adviseBottom(Player player, CardCollectionView hand, int cardsToReturn) {
        if (cardsToReturn <= 0 || hand == null || hand.isEmpty()) {
            return null;
        }
        DeckGuide guide = DeckGuideLoader.forPlayer(player);
        if (guide == null) {
            DeckGuideLogger.logDecision("bottom", null, null, null, false);
            return null;
        }
        GameFacts facts = GameStateFactExtractor.extractMulligan(player, null);
        CardResolver cards = GameStateFactExtractor.resolverFor(player, guide);

        GuideRule bottomRule = null;
        ActionInterpreter.BottomPlan plan = null;
        for (GuideRule r : guide.rulesOfKind("mulligan")) {
            ActionInterpreter.BottomPlan p = ActionInterpreter.parseBottom(r.getAction());
            if (p == null || p.isEmpty()) {
                continue;
            }
            // Prefer rules that mention bottoming; fire when "you must bottom" / always for T0-11
            Boolean ok;
            try {
                String cond = r.getCondition();
                // "you must bottom cards after a mulligan" → true when cardsToReturn > 0
                if (cond.toLowerCase(Locale.ROOT).contains("must bottom")
                        || cond.toLowerCase(Locale.ROOT).contains("bottom cards")) {
                    ok = cardsToReturn > 0;
                } else {
                    ok = ConditionEvaluator.condition(cond, facts.asMap(), cards, guide);
                }
            } catch (Exception e) {
                continue;
            }
            if (Boolean.TRUE.equals(ok) || ok == null && condLooksLikeBottomTrigger(r.getCondition())) {
                // If condition unknown but action is clearly a bottom plan and we must return cards,
                // apply the priority list (still deterministic priorities, not a guessed keep/mull).
                if (ok == null && cardsToReturn > 0 && condLooksLikeBottomTrigger(r.getCondition())) {
                    ok = Boolean.TRUE;
                }
                if (Boolean.TRUE.equals(ok)) {
                    bottomRule = r;
                    plan = p;
                    break;
                }
            }
        }
        if (plan == null) {
            DeckGuideLogger.logDecision("bottom", null, facts, null, false);
            return null;
        }

        CardCollection chosen = new CardCollection();
        CardCollection remaining = new CardCollection(hand);

        // 1) Named priorities in order
        for (String name : plan.getOrderedNames()) {
            if (chosen.size() >= cardsToReturn) {
                break;
            }
            Card match = findByName(remaining, name);
            if (match != null) {
                chosen.add(match);
                remaining.remove(match);
                DeckGuideLogger.log("  bottom pick: " + match.getName() + " (named priority)");
            }
        }
        // 2) Phrase priorities (e.g. fifth land)
        for (String phrase : plan.getPriorityPhrases()) {
            if (chosen.size() >= cardsToReturn) {
                break;
            }
            Card match = matchPhrase(remaining, phrase, hand);
            if (match != null) {
                chosen.add(match);
                remaining.remove(match);
                DeckGuideLogger.log("  bottom pick: " + match.getName() + " (" + phrase + ")");
            }
        }

        if (chosen.isEmpty()) {
            DeckGuideLogger.logDecision("bottom", bottomRule, facts, "no matching cards; fallback", false);
            return null;
        }
        DeckGuideLogger.logDecision("bottom", bottomRule, facts,
                chosen.size() + " card(s): " + names(chosen), true);
        return chosen;
    }

    /**
     * Preferred land from {@code landList}, or {@code null} to use stock AI.
     */
    public static Card adviseLandToPlay(Player player, CardCollection landList) {
        if (player == null || landList == null || landList.isEmpty()) {
            return null;
        }
        DeckGuide guide = DeckGuideLoader.forPlayer(player);
        if (guide == null) {
            DeckGuideLogger.logDecision("land", null, null, null, false);
            return null;
        }
        GameFacts facts = GameStateFactExtractor.extract(player);
        CardResolver cards = GameStateFactExtractor.resolverFor(player, guide);
        Integer turn = facts.getInt("turn");

        List<GuideRule> landRules = new ArrayList<>();
        for (GuideRule r : guide.getRules()) {
            if ("mulligan".equals(r.getKind()) || "facts".equals(r.getKind())) {
                continue;
            }
            // Turn 1 / Turn 2 lists, or Mana and sequencing topic
            boolean turnMatch = "turn".equals(r.getKind()) && r.getTurn() != null && turn != null
                    && r.getTurn().equals(turn);
            boolean manaSeq = r.getSection() != null
                    && r.getSection().toLowerCase(Locale.ROOT).contains("mana and sequencing");
            // Also allow turn_from that covers this turn
            boolean turnFrom = "turn_from".equals(r.getKind()) && r.getTurn() != null && turn != null
                    && turn >= r.getTurn();
            if (!(turnMatch || manaSeq || turnFrom)) {
                continue;
            }
            ActionInterpreter.LandPreference pref = ActionInterpreter.parseLand(r.getAction());
            if (pref == null) {
                continue;
            }
            landRules.add(r);
        }

        for (GuideRule r : landRules) {
            Boolean ok;
            try {
                ok = ConditionEvaluator.condition(r.getCondition(), facts.asMap(), cards, guide);
            } catch (Exception e) {
                DeckGuideLogger.log("Rule " + r.getId() + " land eval error (skipped): " + e.getMessage());
                continue;
            }
            if (!Boolean.TRUE.equals(ok)) {
                continue;
            }
            ActionInterpreter.LandPreference pref = ActionInterpreter.parseLand(r.getAction());
            if (pref == null) {
                continue;
            }
            Card pick = pickLand(landList, pref, facts, player);
            if (pick != null && landList.contains(pick)) {
                DeckGuideLogger.logDecision("land", r, facts, pick.getName(), true);
                return pick;
            }
        }
        DeckGuideLogger.logDecision("land", null, facts, null, false);
        return null;
    }

    // -- helpers ------------------------------------------------------------------

    private static boolean condLooksLikeBottomTrigger(String cond) {
        if (cond == null) {
            return false;
        }
        String low = cond.toLowerCase(Locale.ROOT);
        return low.contains("bottom") || low.contains("you must bottom");
    }

    private static Card findByName(CardCollectionView list, String name) {
        if (name == null) {
            return null;
        }
        String want = name.strip();
        for (Card c : list) {
            if (c.getName().equalsIgnoreCase(want)
                    || c.getName().toLowerCase(Locale.ROOT).startsWith(want.toLowerCase(Locale.ROOT))) {
                return c;
            }
        }
        return null;
    }

    private static Card matchPhrase(CardCollection remaining, String phrase, CardCollectionView fullHand) {
        String low = phrase.toLowerCase(Locale.ROOT);
        if (low.contains("fifth land") || low.contains("extra land") || low.matches(".*\\bland\\b.*")) {
            // Bottom a land if we still have many lands in hand
            List<Card> lands = new ArrayList<>();
            for (Card c : remaining) {
                if (c.isLand()) {
                    lands.add(c);
                }
            }
            int landsInFull = 0;
            for (Card c : fullHand) {
                if (c.isLand()) {
                    landsInFull++;
                }
            }
            // "fifth land" → only if 5+ lands originally / remaining flood
            if (low.contains("fifth") && landsInFull < 5) {
                return null;
            }
            if (!lands.isEmpty()) {
                // Prefer nonbasic / utility to keep basics
                for (Card c : lands) {
                    if (!c.isBasicLand()) {
                        return c;
                    }
                }
                return lands.get(lands.size() - 1);
            }
        }
        if (low.contains("second reducer") || low.contains("reducer")) {
            for (Card c : remaining) {
                String n = c.getName();
                if ("Sapphire Medallion".equals(n) || "Geist of Saint Thalia".equals(n)
                        || "Mocking Sprite".equals(n)) {
                    return c;
                }
            }
        }
        return null;
    }

    private static Card pickLand(CardCollection landList, ActionInterpreter.LandPreference pref,
            GameFacts facts, Player player) {
        // Prefer named lands in order, skipping avoided when alternatives exist
        List<Card> candidates = new ArrayList<>();
        for (Card c : landList) {
            candidates.add(c);
        }
        if (!pref.getAvoid().isEmpty()) {
            List<Card> filtered = new ArrayList<>();
            for (Card c : candidates) {
                if (!isAvoided(c, pref.getAvoid())) {
                    filtered.add(c);
                }
            }
            if (!filtered.isEmpty()) {
                candidates = filtered;
            }
        }
        for (String name : pref.getPrefer()) {
            Card m = findByName(new CardCollection(candidates), name);
            if (m != null) {
                return m;
            }
            // "Island" matching basic type
            if ("Island".equalsIgnoreCase(name) || "Forest".equalsIgnoreCase(name)
                    || "Mountain".equalsIgnoreCase(name) || "Swamp".equalsIgnoreCase(name)
                    || "Plains".equalsIgnoreCase(name)) {
                for (Card c : candidates) {
                    if (c.isBasicLand() && c.getName().equalsIgnoreCase(name)) {
                        return c;
                    }
                    if (c.getType() != null && c.getType().hasSubtype(name)) {
                        return c;
                    }
                }
            }
        }
        // Conditional prefers (e.g. Rivendell if legendary)
        for (ActionInterpreter.ConditionalPrefer cp : pref.getConditionals()) {
            // Only take "only when" lands when we have no better prefer — skip for prototype
            // unless prefer list was empty
            if (pref.getPrefer().isEmpty()) {
                Card m = findByName(new CardCollection(candidates), cp.getName());
                if (m != null) {
                    return m;
                }
            }
        }
        // Untapped preference: skip known taplands if alternatives exist
        if (pref.isUntappedPreferred()) {
            for (Card c : candidates) {
                if (!GameStateFactExtractor.isTappedUtilityLand(c.getName())) {
                    return c;
                }
            }
        }
        return candidates.isEmpty() ? null : null; // no confident pick → stock AI
    }

    private static boolean isAvoided(Card c, List<String> avoid) {
        for (String a : avoid) {
            if (c.getName().equalsIgnoreCase(a.strip())
                    || c.getName().toLowerCase(Locale.ROOT).contains(a.strip().toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static String names(CardCollection cols) {
        StringBuilder sb = new StringBuilder();
        for (Card c : cols) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(c.getName());
        }
        return sb.toString();
    }
}
