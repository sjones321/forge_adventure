package forge.game;

import forge.game.card.Card;
import forge.game.combat.Combat;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Opt-in full diagnostic recording for AI analysis: hands, battlefields, life, commander zone/tax,
 * mana, attacks/blocks and who controlled permanents that left the battlefield.
 * <p>Enable with {@code -Dforge.ai.fullLog=true} (default off). Every line starts with
 * {@code [FullLog]} and uses {@code key=value} fields separated by spaces; values with spaces use
 * underscores. Works in simulation mode and in the dedicated server.
 */
public final class FullAiLog {
    public static final String PROP = "forge.ai.fullLog";
    private static final String P = "[FullLog]";

    private static final Map<Game, State> STATES = new IdentityHashMap<>();

    private FullAiLog() {
    }

    public static boolean enabled() {
        return Boolean.parseBoolean(System.getProperty(PROP, "false"));
    }

    private static final class State {
        int gameNo = 0;
        int lastTurn = -1;
        final Map<Integer, String[]> bf = new HashMap<>(); // card id -> {name, controller, kind}
        final Map<Player, Integer> manaProduced = new IdentityHashMap<>();
        int producedTurn = -1;
        boolean inCombatWindow = false;
        String lastStackSource = "-";
    }

    private static State st(Game g) {
        State s = STATES.get(g);
        if (s == null) {
            s = new State();
            STATES.put(g, s);
            if (STATES.size() > 8) {
                // avoid unbounded growth across many sim games
                List<Game> old = new ArrayList<>();
                for (Game k : STATES.keySet()) {
                    if (k != g && (k.isGameOver() || STATES.size() > 8)) old.add(k);
                }
                for (Game k : old) STATES.remove(k);
            }
        }
        return s;
    }

    private static String n(Object o) {
        if (o == null) return "-";
        return o.toString().replace(' ', '_').replace('|', '/');
    }

    private static String pid(Player p) {
        return p == null ? "-" : n(p.getName());
    }

    private static void out(State s, Game g, String msg) {
        PhaseHandler ph = g.getPhaseHandler();
        System.out.println(P + " g=" + s.gameNo + " t=" + ph.getTurn() + " active=" + pid(ph.getPlayerTurn())
                + " ph=" + (ph.getPhase() == null ? "-" : ph.getPhase().name()) + " " + msg);
    }

    private static String kind(Card c) {
        if (c.isCreature()) return "creature";
        if (c.isLand()) return "land";
        if (c.isPlaneswalker()) return "planeswalker";
        if (c.isArtifact()) return "artifact";
        if (c.isEnchantment()) return "enchantment";
        return "other";
    }

    private static void snapshotBattlefield(State s, Game g) {
        s.bf.clear();
        for (Player p : g.getPlayers()) {
            for (Card c : p.getCardsIn(ZoneType.Battlefield)) {
                s.bf.put(c.getId(), new String[] {c.getName(), pid(p), kind(c)});
            }
        }
    }

    /** Called from PhaseHandler whenever the phase changes (after the change). */
    public static void onPhaseChange(Game g, PhaseType newPhase) {
        if (!enabled() || g == null || newPhase == null) return;
        try {
            State s = st(g);
            PhaseHandler ph = g.getPhaseHandler();
            int turn = ph.getTurn();
            if (newPhase == PhaseType.UNTAP || (s.lastTurn < 0)) {
                if (turn != s.lastTurn) {
                    if (turn <= 1 && s.lastTurn > 1) s.gameNo++;
                    s.lastTurn = turn;
                    logSnapshot(s, g, "turn_start");
                }
            }
            if (newPhase == PhaseType.MAIN1 || newPhase == PhaseType.MAIN2) {
                diffBattlefield(s, g);
                logDecision(s, g, "main");
            }
            if (newPhase == PhaseType.COMBAT_DECLARE_ATTACKERS) {
                diffBattlefield(s, g);
                s.inCombatWindow = true;
            }
            if (newPhase == PhaseType.COMBAT_END) {
                s.inCombatWindow = false;
            }
            if (newPhase == PhaseType.END_OF_TURN) {
                diffBattlefield(s, g);
                logEndOfTurn(s, g);
            }
            if (newPhase == PhaseType.CLEANUP) {
                diffBattlefield(s, g);
            }
            if (s.bf.isEmpty()) snapshotBattlefield(s, g);
        } catch (Throwable t) {
            // diagnostics must never break a game
        }
    }

    private static void logSnapshot(State s, Game g, String why) {
        for (Player p : g.getPlayers()) {
            StringBuilder hand = new StringBuilder();
            for (Card c : p.getCardsIn(ZoneType.Hand)) {
                if (hand.length() > 0) hand.append(',');
                hand.append(n(c.getName()));
            }
            StringBuilder cmd = new StringBuilder();
            for (Card c : p.getCommanders()) {
                if (cmd.length() > 0) cmd.append(',');
                String zone = c.getZone() == null ? "-" : c.getZone().getZoneType().name();
                int tax = 0;
                try { tax = 2 * p.getCommanderCast(c); } catch (Throwable ignored) { }
                cmd.append(n(c.getName())).append(':').append(zone).append(":tax").append(tax);
            }
            out(s, g, "snapshot=" + why + " player=" + pid(p) + " life=" + p.getLife()
                    + " handSize=" + p.getCardsIn(ZoneType.Hand).size() + " hand=[" + hand + "]"
                    + " lands=" + countLands(p) + " library=" + p.getCardsIn(ZoneType.Library).size()
                    + " commander=[" + cmd + "]");
        }
        for (Player p : g.getPlayers()) {
            StringBuilder b = new StringBuilder();
            for (Card c : p.getCardsIn(ZoneType.Battlefield)) {
                if (b.length() > 0) b.append('|');
                b.append(n(c.getName())).append('#').append(c.getId()).append(':').append(kind(c));
                if (c.isCreature()) b.append(':').append(c.getNetPower()).append('/').append(c.getNetToughness());
                b.append(c.isTapped() ? ":T" : ":U");
                if (c.isCreature() && c.hasSickness()) b.append(":sick");
            }
            out(s, g, "board=" + why + " controller=" + pid(p) + " perms=[" + b + "]");
        }
        snapshotBattlefield(s, g);
    }

    private static int countLands(Player p) {
        int k = 0;
        for (Card c : p.getCardsIn(ZoneType.Battlefield)) if (c.isLand()) k++;
        return k;
    }

    private static void logDecision(State s, Game g, String why) {
        Player p = g.getPhaseHandler().getPlayerTurn();
        if (p == null) return;
        StringBuilder hand = new StringBuilder();
        for (Card c : p.getCardsIn(ZoneType.Hand)) {
            if (hand.length() > 0) hand.append(',');
            hand.append(n(c.getName()));
        }
        int untapped = 0, sources = 0;
        for (Card c : p.getCardsIn(ZoneType.Battlefield)) {
            if (!c.getManaAbilities().isEmpty()) {
                sources++;
                if (!c.isTapped()) untapped++;
            }
        }
        out(s, g, "decision=" + why + " player=" + pid(p) + " hand=[" + hand + "] manaSources=" + sources
                + " untappedManaSources=" + untapped + " pool=" + p.getManaPool().totalMana());
    }

    private static void logEndOfTurn(State s, Game g) {
        for (Player p : g.getPlayers()) {
            int produced = s.producedTurn == g.getPhaseHandler().getTurn() ? s.manaProduced.getOrDefault(p, 0) : 0;
            int untapped = 0, sources = 0;
            for (Card c : p.getCardsIn(ZoneType.Battlefield)) {
                if (!c.getManaAbilities().isEmpty()) {
                    sources++;
                    if (!c.isTapped()) untapped++;
                }
            }
            out(s, g, "end_of_turn player=" + pid(p) + " manaProducedThisTurn=" + produced
                    + " poolLeft=" + p.getManaPool().totalMana() + " untappedManaSources=" + untapped
                    + " manaSources=" + sources + " handSize=" + p.getCardsIn(ZoneType.Hand).size()
                    + " life=" + p.getLife());
        }
        s.manaProduced.clear();
    }

    private static void diffBattlefield(State s, Game g) {
        if (s.bf.isEmpty()) { snapshotBattlefield(s, g); return; }
        Map<Integer, String[]> now = new HashMap<>();
        for (Player p : g.getPlayers()) {
            for (Card c : p.getCardsIn(ZoneType.Battlefield)) {
                now.put(c.getId(), new String[] {c.getName(), pid(p), kind(c)});
            }
        }
        // stack source as cause hint
        String cause = "-";
        try {
            if (!g.getStack().isEmpty()) {
                SpellAbility top = g.getStack().peekAbility();
                if (top != null && top.getHostCard() != null) {
                    cause = n(top.getHostCard().getName()) + (top.isSpell() ? "(spell)" : "(ability)");
                }
            }
        } catch (Throwable ignored) { }
        for (Map.Entry<Integer, String[]> e : s.bf.entrySet()) {
            if (!now.containsKey(e.getKey())) {
                String[] v = e.getValue();
                String dest = "?";
                try {
                    outer:
                    for (Player q : g.getPlayers()) {
                        for (ZoneType z : new ZoneType[] {ZoneType.Graveyard, ZoneType.Exile, ZoneType.Hand, ZoneType.Command, ZoneType.Library}) {
                            for (Card c : q.getCardsIn(z)) {
                                if (c.getId() == e.getKey()) { dest = z.name(); break outer; }
                            }
                        }
                    }
                } catch (Throwable ignored) { }
                out(s, g, "left_bf card=" + n(v[0]) + "#" + e.getKey() + " controller=" + v[1] + " kind=" + v[2]
                        + " to=" + dest + " stackTop=" + cause + (s.inCombatWindow ? " combat=true" : ""));
            }
        }
        s.bf.clear();
        s.bf.putAll(now);
    }

    /** Mana production, from Player.fireManaAdded. */
    public static void onManaAdded(Player p, int amount) {
        if (!enabled() || p == null || p.getGame() == null) return;
        try {
            State s = st(p.getGame());
            int turn = p.getGame().getPhaseHandler().getTurn();
            if (s.producedTurn != turn) { s.manaProduced.clear(); s.producedTurn = turn; }
            s.manaProduced.merge(p, amount, Integer::sum);
        } catch (Throwable ignored) { }
    }

    public static void onAttackersDeclared(Game g, Combat combat) {
        if (!enabled() || g == null || combat == null) return;
        try {
            State s = st(g);
            Player att = g.getPhaseHandler().getPlayerTurn();
            StringBuilder b = new StringBuilder();
            for (Card c : combat.getAttackers()) {
                if (b.length() > 0) b.append('|');
                Object def = combat.getDefenderByAttacker(c);
                b.append(n(c.getName())).append('#').append(c.getId()).append(':').append(c.getNetPower()).append('/')
                        .append(c.getNetToughness()).append("->").append(n(def));
            }
            StringBuilder life = new StringBuilder();
            for (Player p : g.getPlayers()) life.append(pid(p)).append('=').append(p.getLife()).append(' ');
            out(s, g, "attackers player=" + pid(att) + " count=" + combat.getAttackers().size() + " list=[" + b + "] life " + life.toString().trim());
        } catch (Throwable ignored) { }
    }

    public static void onBlockersDeclared(Game g, Combat combat) {
        if (!enabled() || g == null || combat == null) return;
        try {
            State s = st(g);
            StringBuilder b = new StringBuilder();
            for (Card a : combat.getAttackers()) {
                if (b.length() > 0) b.append('|');
                b.append(n(a.getName())).append('#').append(a.getId()).append("<-");
                List<String> bl = new ArrayList<>();
                for (Card x : combat.getBlockers(a)) {
                    bl.add(n(x.getName()) + "#" + x.getId() + ":" + x.getNetPower() + "/" + x.getNetToughness() + "(" + pid(x.getController()) + ")");
                }
                b.append(bl.isEmpty() ? "unblocked" : String.join(",", bl));
            }
            out(s, g, "blocks " + b);
        } catch (Throwable ignored) { }
    }

    public static void onGameOver(Game g) {
        if (!enabled() || g == null) return;
        try {
            State s = st(g);
            diffBattlefield(s, g);
            StringBuilder life = new StringBuilder();
            for (Player p : g.getPlayers()) life.append(pid(p)).append('=').append(p.getLife()).append(' ');
            out(s, g, "game_over outcome=" + n(g.getOutcome()) + " life " + life.toString().trim());
        } catch (Throwable ignored) { }
    }
}
