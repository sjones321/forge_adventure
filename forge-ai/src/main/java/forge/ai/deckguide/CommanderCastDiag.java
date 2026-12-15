package forge.ai.deckguide;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import forge.ai.AiPlayDecision;
import forge.ai.ComputerUtilCost;
import forge.game.Game;
import forge.game.card.Card;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/**
 * Opt-in diagnostic logging for commander cast timing (Deck-Guide Prototype 2 / diagnosis).
 *
 * <p>Enable with {@code -Dforge.deckGuideDiag=true}. Off by default. Emits one machine-greppable
 * {@code [DGDiag] cmdturn ...} line per AI player turn in Commander-family games, separating
 * mana-castable (cost + tax / reductions payable) from AI rejection / chose-other.
 */
public final class CommanderCastDiag {
    public static final String PROP_DIAG = "forge.deckGuideDiag";
    private static final String LINE_PREFIX = "[DGDiag]";

    /** Per-player open turn accumulators (identity = player object). */
    private static final Map<Player, TurnAccum> OPEN = new ConcurrentHashMap<>();

    private CommanderCastDiag() {
    }

    public static boolean enabled() {
        return Boolean.parseBoolean(System.getProperty(PROP_DIAG, "false"));
    }

    public static boolean isCommanderFamilyGame(Game game) {
        return game != null && game.getRules() != null && game.getRules().hasCommander();
    }

    /**
     * Call at the start of each AI priority / land choice so the previous turn's summary can flush.
     * Summaries are per AI player's own turn (not responses on an opponent's turn).
     */
    public static void beginPriority(Player ai) {
        if (!enabled() || ai == null || !isCommanderFamilyGame(ai.getGame())) {
            return;
        }
        PhaseHandler ph = ai.getGame().getPhaseHandler();
        int turn = ph.getTurn();
        boolean ourTurn = ph.isPlayerTurn(ai);
        TurnAccum prev = OPEN.get(ai);
        if (prev != null && (!ourTurn || prev.turn != turn)) {
            flush(ai, prev);
            OPEN.remove(ai);
        }
        if (!ourTurn) {
            return;
        }
        OPEN.computeIfAbsent(ai, p -> new TurnAccum(turn, p.getName()));
    }

    /** Record that the AI is playing a land before considering spells this priority. */
    public static void noteLandInstead(Player ai, Card land) {
        if (!enabled() || ai == null || !isCommanderFamilyGame(ai.getGame())) {
            return;
        }
        beginPriority(ai);
        TurnAccum acc = OPEN.get(ai);
        if (acc == null) {
            return;
        }
        String name = land == null ? "?" : land.getName();
        PhaseType phase = ai.getGame().getPhaseHandler().getPhase();
        acc.instead.add("land:" + sanitize(name) + "@" + phase);
        // Re-sample castability after noting the land intent (mana may still be pre-drop).
        sampleCommanders(ai, acc);
    }

    /**
     * After evaluating candidate spells: record commander affordability / AI opinions and what
     * was chosen (or that nothing was chosen).
     *
     * @param evaluatedCommanderOpinions map of commander card name → list of AiPlayDecision names
     *                                   seen this pass (may be empty if commander SA never reached)
     * @param chosen                     SA the AI returned, or {@code null} if pass / no play
     */
    public static void noteSpellPass(Player ai,
            Map<String, List<String>> evaluatedCommanderOpinions,
            Map<String, Boolean> manaCastableByCommander,
            Map<String, Integer> taxByCommander,
            SpellAbility chosen) {
        if (!enabled() || ai == null || !isCommanderFamilyGame(ai.getGame())) {
            return;
        }
        beginPriority(ai);
        TurnAccum acc = OPEN.get(ai);
        if (acc == null) {
            return;
        }
        PhaseHandler ph = ai.getGame().getPhaseHandler();
        PhaseType phase = ph.getPhase();

        if (manaCastableByCommander != null) {
            for (Map.Entry<String, Boolean> e : manaCastableByCommander.entrySet()) {
                if (Boolean.TRUE.equals(e.getValue())) {
                    acc.manaCastableEver = true;
                    acc.manaCastableNames.add(e.getKey());
                }
                acc.seenCommanders.add(e.getKey());
            }
        }
        if (taxByCommander != null) {
            for (Map.Entry<String, Integer> e : taxByCommander.entrySet()) {
                Integer prev = acc.taxSeen.get(e.getKey());
                if (prev == null || e.getValue() > prev) {
                    acc.taxSeen.put(e.getKey(), e.getValue());
                }
            }
        }
        if (evaluatedCommanderOpinions != null) {
            for (Map.Entry<String, List<String>> e : evaluatedCommanderOpinions.entrySet()) {
                acc.seenCommanders.add(e.getKey());
                for (String opinion : e.getValue()) {
                    acc.opinions.add(opinion + "@" + phase);
                    if (AiPlayDecision.WillPlay.name().equals(opinion)) {
                        acc.willPlaySeen = true;
                    } else if (!AiPlayDecision.CantAfford.name().equals(opinion)
                            && !AiPlayDecision.CantAffordX.name().equals(opinion)) {
                        acc.rejectReasons.add(opinion + "@" + phase);
                    } else {
                        acc.rejectReasons.add(opinion + "@" + phase);
                    }
                }
            }
        }

        // Always refresh which commanders are still in Command and mana-castable this pass.
        sampleCommanders(ai, acc);

        if (chosen != null && chosen.getHostCard() != null) {
            Card host = chosen.getHostCard();
            // Identity match against the player's commander list covers MayPlay hosts that
            // still report as commanders even if zone checks are briefly inconsistent.
            boolean isCmdCast = chosen.isSpell() && host.isCommander()
                    && (host.isInZone(ZoneType.Command) || ai.getCommanders().contains(host));
            if (isCmdCast) {
                acc.cast = true;
                acc.castName = host.getName();
                acc.castPhase = phase;
            } else if (!chosen.isLandAbility()) {
                String kind = chosen.isSpell() ? "spell" : "ability";
                acc.instead.add(kind + ":" + sanitize(host.getName()) + "@" + phase);
                boolean manaNow = acc.manaCastableEver;
                if (!manaNow && manaCastableByCommander != null) {
                    for (Boolean v : manaCastableByCommander.values()) {
                        if (Boolean.TRUE.equals(v)) {
                            manaNow = true;
                            break;
                        }
                    }
                }
                if (manaNow && !acc.cast) {
                    acc.rejectReasons.add("chose_other_WillPlay@" + phase);
                }
            }
        } else if (ph.isPlayerTurn(ai)
                && (phase == PhaseType.MAIN1 || phase == PhaseType.MAIN2)
                && acc.manaCastableEver
                && !acc.cast) {
            acc.instead.add("pass@" + phase);
        }
    }

    /** Emit a guide decision line in the same greppable style (when diag is on). */
    public static void noteGuideDecision(String kind, GuideRule rule, String actionOrCard, boolean usedGuide) {
        if (!enabled()) {
            return;
        }
        String ruleId = rule == null ? "-" : rule.getId();
        emit(String.format(Locale.ROOT,
                "guide kind=%s rule=%s used=%s action=%s",
                sanitize(kind),
                sanitize(ruleId),
                usedGuide,
                sanitize(actionOrCard == null || actionOrCard.isBlank() ? (usedGuide ? "-" : "fallback") : actionOrCard)));
    }

    /** Force-flush all open turn summaries (e.g. end of match). */
    public static void flushAll() {
        if (!enabled()) {
            OPEN.clear();
            return;
        }
        for (Map.Entry<Player, TurnAccum> e : new ArrayList<>(OPEN.entrySet())) {
            flush(e.getKey(), e.getValue());
        }
        OPEN.clear();
    }

    /**
     * Inspect commanders currently in the Command zone for this player: mana castable?
     * Does not mutate AI state beyond temporary castFrom used by cost adjustment (restored).
     */
    public static CommanderSample sampleCommandersNow(Player ai) {
        CommanderSample out = new CommanderSample();
        if (ai == null) {
            return out;
        }
        for (Card cmd : ai.getCommanders()) {
            if (cmd == null || !cmd.isInZone(ZoneType.Command)) {
                continue;
            }
            String name = cmd.getName();
            out.names.add(name);
            int tax = ai.getCommanderCast(cmd) * 2;
            out.taxByName.put(name, tax);
            SpellAbility castSa = findPrimaryCastSa(cmd, ai);
            boolean manaOk = false;
            if (castSa != null) {
                castSa.setActivatingPlayer(ai);
                // ComputerUtilMana.calculateManaCost (test path) sets castFrom to the card's
                // zone so CostAdjustment applies commander tax for Command-zone casts.
                manaOk = ComputerUtilCost.canPayCost(castSa, ai, false);
            }
            out.manaByName.put(name, manaOk);
            if (manaOk) {
                out.anyManaCastable = true;
            }
        }
        return out;
    }

    private static void sampleCommanders(Player ai, TurnAccum acc) {
        CommanderSample s = sampleCommandersNow(ai);
        acc.seenCommanders.addAll(s.names);
        for (Map.Entry<String, Boolean> e : s.manaByName.entrySet()) {
            if (Boolean.TRUE.equals(e.getValue())) {
                acc.manaCastableEver = true;
                acc.manaCastableNames.add(e.getKey());
            }
        }
        for (Map.Entry<String, Integer> e : s.taxByName.entrySet()) {
            Integer prev = acc.taxSeen.get(e.getKey());
            if (prev == null || e.getValue() > prev) {
                acc.taxSeen.put(e.getKey(), e.getValue());
            }
        }
        // Still in command?
        if (s.names.isEmpty() && !acc.cast) {
            // Commander left Command without us seeing a cast choice (opponent effect, etc.)
            for (Card cmd : ai.getCommanders()) {
                if (cmd != null && cmd.isInPlay()) {
                    acc.cast = true;
                    acc.castName = cmd.getName();
                    acc.castPhase = ai.getGame().getPhaseHandler().getPhase();
                    acc.rejectReasons.add("commander_on_battlefield_without_choice_log");
                }
            }
        }
    }

    private static SpellAbility findPrimaryCastSa(Card cmd, Player ai) {
        List<SpellAbility> all = cmd.getAllPossibleAbilities(ai, true);
        SpellAbility best = null;
        for (SpellAbility sa : all) {
            if (sa == null || !sa.isSpell()) {
                continue;
            }
            // Prefer the main cast SA (not alternate face / adventure unless only option).
            if (best == null || sa.getPayCosts().getTotalMana().getCMC() >= best.getPayCosts().getTotalMana().getCMC()) {
                best = sa;
            }
        }
        return best;
    }

    private static void flush(Player ai, TurnAccum acc) {
        if (acc == null || acc.flushed) {
            return;
        }
        acc.flushed = true;
        // Final sample for castable / still in command
        if (ai != null) {
            sampleCommanders(ai, acc);
        }

        String commanders = acc.seenCommanders.isEmpty() ? "-" : String.join(",", acc.seenCommanders);
        String taxParts;
        if (acc.taxSeen.isEmpty()) {
            taxParts = "-";
        } else {
            List<String> parts = new ArrayList<>();
            for (Map.Entry<String, Integer> e : acc.taxSeen.entrySet()) {
                parts.add(sanitize(e.getKey()) + "=" + e.getValue());
            }
            taxParts = String.join(",", parts);
        }
        String instead = acc.instead.isEmpty() ? "-" : String.join(",", acc.instead);
        String rejects = acc.rejectReasons.isEmpty() ? "-" : String.join(",", uniquePreserve(acc.rejectReasons));
        String opinions = acc.opinions.isEmpty() ? "-" : String.join(",", uniquePreserve(acc.opinions));

        String reason;
        if (acc.cast) {
            reason = "cast";
        } else if (!acc.manaCastableEver) {
            reason = "not_mana_castable";
        } else if (acc.willPlaySeen) {
            reason = "castable_but_chose_other";
        } else if (rejects.contains("MissingPhaseRestrictions")) {
            reason = "castable_but_phase_hold";
        } else {
            reason = "castable_but_rejected";
        }

        emit(String.format(Locale.ROOT,
                "cmdturn player=%s turn=%d commanders=%s manaCastable=%s tax={%s} cast=%s castName=%s castPhase=%s"
                        + " reason=%s opinions={%s} instead={%s} rejects={%s}",
                sanitize(acc.playerName),
                acc.turn,
                sanitize(commanders),
                acc.manaCastableEver,
                taxParts,
                acc.cast,
                sanitize(acc.castName == null ? "-" : acc.castName),
                acc.castPhase == null ? "-" : acc.castPhase,
                reason,
                opinions,
                instead,
                rejects));
    }

    private static List<String> uniquePreserve(List<String> in) {
        return new ArrayList<>(new LinkedHashSet<>(in));
    }

    static String sanitize(String s) {
        if (s == null || s.isBlank()) {
            return "-";
        }
        return s.replace(' ', '_').replace('|', '/').replace('=', '~').replace('{', '(').replace('}', ')');
    }

    private static void emit(String body) {
        String line = LINE_PREFIX + " " + body;
        System.out.println(line);
        // Also mirror into the deck-guide log file when that logger is in use.
        try {
            DeckGuideLogger.log(line);
        } catch (Exception ignored) {
            // never fail the game for diagnostics
        }
    }

    /** Public sample result for tests / callers that want a one-shot affordability check. */
    public static final class CommanderSample {
        public final Set<String> names = new LinkedHashSet<>();
        public final Map<String, Boolean> manaByName = new LinkedHashMap<>();
        public final Map<String, Integer> taxByName = new LinkedHashMap<>();
        public boolean anyManaCastable;
    }

    private static final class TurnAccum {
        final int turn;
        final String playerName;
        final Set<String> seenCommanders = new LinkedHashSet<>();
        final Set<String> manaCastableNames = new LinkedHashSet<>();
        final Map<String, Integer> taxSeen = new LinkedHashMap<>();
        final List<String> opinions = new ArrayList<>();
        final List<String> rejectReasons = new ArrayList<>();
        final List<String> instead = new ArrayList<>();
        boolean manaCastableEver;
        boolean willPlaySeen;
        boolean cast;
        String castName;
        PhaseType castPhase;
        boolean flushed;

        TurnAccum(int turn, String playerName) {
            this.turn = turn;
            this.playerName = playerName;
        }
    }

}
