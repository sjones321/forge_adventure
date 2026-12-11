package forge.ai.deckguide;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import forge.ai.ComputerUtilMana;
import forge.card.MagicColor;
import forge.card.mana.ManaCost;
import forge.game.Game;
import forge.game.card.Card;
import forge.game.card.CardCollectionView;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.zone.ZoneType;

/**
 * Builds {@link GameFacts} from live Forge {@link Game} / {@link Player} state for Prototype 1
 * (mulligan, bottoming, land sequencing). Later slices can extend this class or add fact keys
 * without rewriting the markdown parser.
 */
public final class GameStateFactExtractor {

    /** Named cheap plays from the Talrand guide (and similar mono-blue spellslinger decks). */
    private static final Set<String> CHEAP_PLAY_NAMES = Set.of(
            // one-mana digs
            "Opt", "Consider", "Ponder", "Brainstorm", "Sleight of Hand",
            // one-mana creatures
            "Spectral Sailor", "Illvoi Galeblade",
            // two-mana draw / class / memory
            "Accumulate Wisdom", "Deduce", "Deliberate", "Think Twice", "Curate", "Chart a Course",
            "Proft's Eidetic Memory", "Wizard Class",
            // two-mana creatures / reducers / rocks
            "Geist of Saint Thalia", "Mischievous Mystic", "Buzz Bots", "Arcane Signet", "Mind Stone",
            "Sapphire Medallion", "Favorable Winds",
            // cheap interaction
            "Counterspell", "Mana Leak", "Don't Make a Sound", "Essence Scatter", "Negate", "Swan Song",
            "Pongify", "Rapid Hybridization", "Banishing Betrayal", "Geistwave", "Resculpt",
            "Into the Roil", "Repulse");

    private static final Set<String> EXPENSIVE_SPELL_NAMES = Set.of(
            "Windreader Sphinx", "Treasure Cruise", "Curator of Destinies", "Zuko's Exile",
            "Mulldrifter", "Stockman");

    private GameStateFactExtractor() {
    }

    /**
     * Full fact bag for the given AI player. Safe when zones are empty (pregame / mulligan).
     */
    public static GameFacts extract(Player player) {
        GameFacts f = new GameFacts();
        if (player == null) {
            return f;
        }
        Game game = player.getGame();
        PhaseHandler ph = game == null ? null : game.getPhaseHandler();

        CardCollectionView hand = player.getCardsIn(ZoneType.Hand);
        List<CardView> handCards = toViews(hand);
        f.put("hand_cards", handCards);
        f.put("hand_size", hand.size());

        int landsInHand = count(hand, Card::isLand);
        f.put("lands_in_hand", landsInHand);

        int cheap = countCheapPlays(hand);
        f.put("cheap_plays_in_hand", cheap);

        f.put("mulligans", player.getStats() == null ? 0 : player.getStats().getMulliganCount());
        f.put("mulligan_count", f.getInt("mulligans"));

        // on_play: first player in turn order went first
        Boolean onPlay = null;
        if (game != null && !game.getPlayers().isEmpty()) {
            Player first = game.getPlayers().get(0);
            // During mulligan, turn may be 0; still know who is first in the match seat order.
            onPlay = first != null && first.equals(player);
            // Prefer phase handler when available and turn has started.
            if (ph != null && ph.getTurn() > 0) {
                // Reconstruct: if player's first turn number matches seat expectation is hard;
                // use whether this player has taken fewer turns than opponents when turn>0.
                // Safer: RegisteredPlayer / match first-player flag is not always exposed —
                // fall back to "player is the starting player if they act first on turn 1".
            }
        }
        f.put("on_play", onPlay);

        if (ph != null) {
            boolean myTurn = ph.isPlayerTurn(player);
            f.put("my_turn", myTurn);
            // Player-local turn: count how many turns this player has taken (approx = game turn for 1v1)
            int turn = playerTurnNumber(player, ph);
            f.put("turn", turn);
            boolean main = ph.is(PhaseType.MAIN1) || ph.is(PhaseType.MAIN2);
            f.put("main_phase", main);
            PhaseType phase = ph.getPhase();
            f.put("combat", phase != null && phase.name().startsWith("COMBAT"));
            f.put("phase", phase == null ? null : phase.name());
        }

        f.put("my_life", player.getLife());
        Player opp = firstOpponent(player);
        if (opp != null) {
            f.put("opp_life", opp.getLife());
            CardCollectionView oppBf = opp.getCardsIn(ZoneType.Battlefield);
            f.put("opp_bf", toViews(oppBf));
            f.put("opp_lands", count(oppBf, Card::isLand));
            f.put("opp_creatures", count(oppBf, Card::isCreature));
            f.put("opp_untapped_creatures", count(oppBf, c -> c.isCreature() && !c.isTapped()));
            f.put("opp_open_mana", ComputerUtilMana.getAvailableManaEstimate(opp, false));
        }

        CardCollectionView bf = player.getCardsIn(ZoneType.Battlefield);
        f.put("my_bf", toViews(bf));
        int landsInPlay = count(bf, Card::isLand);
        f.put("lands_in_play", landsInPlay);
        f.put("lands", landsInPlay);
        f.put("untapped_lands", count(bf, c -> c.isLand() && !c.isTapped()));

        int mana = ComputerUtilMana.getAvailableManaEstimate(player, false);
        f.put("mana", mana);
        f.put("u_mana", countColorManaEstimate(player, MagicColor.BLUE));
        f.put("U_mana", f.getInt("u_mana"));

        boolean landDropLeft = player.canPlayLand(null, true, null)
                || player.getLandsPlayedThisTurn() < player.getMaxLandPlays();
        // canPlayLand(null) may NPE depending on version — prefer lands-played check
        try {
            landDropLeft = player.getLandsPlayedThisTurn() < Math.max(1, player.getMaxLandPlays());
            if (player.getMaxLandPlaysInfinite()) {
                landDropLeft = true;
            }
        } catch (Exception ignored) {
            landDropLeft = player.getLandsPlayedThisTurn() < 1;
        }
        f.put("land_drop_left", landDropLeft);
        f.put("land_drop", landDropLeft ? 1 : 0);

        f.put("lib", player.getCardsIn(ZoneType.Library).size());
        f.put("gy", player.getCardsIn(ZoneType.Graveyard).size());
        f.put("gy_cards", toViews(player.getCardsIn(ZoneType.Graveyard)));

        f.put("ims_in_hand", count(hand, c -> c.isInstant() || c.isSorcery()));
        f.put("cantrips_in_hand", countCantrips(hand));
        f.put("counters_in_hand", count(hand, GameStateFactExtractor::looksLikeCounter));

        f.put("castable_1drops", countCastableAt(hand, player, 1));
        f.put("castable_2drops", countCastableAt(hand, player, 2));
        f.put("has_1drop_blue", hasOneManaBluePlay(hand));
        f.put("untapped_lands_in_hand", countUntappedCapableLandsInHand(hand));
        f.put("tapped_utility_lands_in_hand", countTappedUtilityLandsInHand(hand));

        // Commander helpers (Brawl / Commander)
        putCommanderFacts(f, player);

        f.put("drakes", count(bf, c -> c.getType().hasSubtype("Drake")));
        f.put("fliers", count(bf, c -> c.isCreature() && c.hasKeyword("Flying")));
        f.put("my_creatures", count(bf, Card::isCreature));
        f.put("reducers", countReducers(bf));
        f.put("no_max_hand", hasNoMaxHand(bf));
        f.put("spock_in_play", containsName(bf, "Mr. Spock"));
        f.put("opp_sweeper_seen", Boolean.FALSE); // unknown until later slice tracks history
        f.put("stack_spell.kind", "none");
        f.put("mulligan", ph == null || ph.getTurn() <= 0);

        return f;
    }

    /** Facts for mulligan evaluation (opening hand). */
    public static GameFacts extractMulligan(Player player, boolean onPlayHint) {
        GameFacts f = extract(player);
        f.put("mulligan", Boolean.TRUE);
        if (onPlayHint || f.getBool("on_play") == null) {
            // Prefer explicit hint from match when available
            if (player.getGame() != null && !player.getGame().getPlayers().isEmpty()) {
                f.put("on_play", player.getGame().getPlayers().get(0).equals(player));
            }
        }
        return f;
    }

    public static CardView toView(Card c) {
        if (c == null) {
            return CardView.named("?");
        }
        String type = c.getType() == null ? "" : c.getType().toString();
        String text = "";
        try {
            text = c.getRules() != null ? c.getRules().getOracleText() : "";
        } catch (Exception ignored) {
            text = "";
        }
        ManaCost cost = c.getManaCost();
        String costStr = cost == null ? "" : cost.toString();
        int mv = c.getCMC();
        return new CardView(c.getName(), type, text == null ? "" : text, costStr, mv,
                c.isTapped(), c.isToken(), true);
    }

    public static List<CardView> toViews(CardCollectionView cards) {
        List<CardView> out = new ArrayList<>();
        if (cards == null) {
            return out;
        }
        for (Card c : cards) {
            out.add(toView(c));
        }
        return out;
    }

    public static CardResolver resolverFor(Player player, DeckGuide guide) {
        Set<String> names = new LinkedHashSet<>();
        if (guide != null) {
            names.addAll(guide.getDeckNames());
            if (guide.getCommander() != null && !guide.getCommander().isBlank()) {
                names.add(guide.getCommander());
            }
        }
        if (player != null) {
            for (ZoneType z : new ZoneType[]{ZoneType.Hand, ZoneType.Battlefield, ZoneType.Graveyard,
                    ZoneType.Library, ZoneType.Command, ZoneType.Exile}) {
                for (Card c : player.getCardsIn(z)) {
                    names.add(c.getName());
                }
            }
            for (Player p : player.getAllOtherPlayers()) {
                for (Card c : p.getCardsIn(ZoneType.Battlefield)) {
                    names.add(c.getName());
                }
            }
        }
        // Always include common basics + Talrand staples for name resolution in rules
        names.add("Island");
        names.add("Forest");
        names.add("Mountain");
        names.add("Swamp");
        names.add("Plains");
        names.addAll(CHEAP_PLAY_NAMES);
        names.addAll(EXPENSIVE_SPELL_NAMES);
        return new CardResolver(names);
    }

    // -- helpers ------------------------------------------------------------------

    private static int playerTurnNumber(Player player, PhaseHandler ph) {
        // Forge's getTurn() is the global turn number. For 1v1, the player's own turn
        // number is roughly ceil(global/2) depending on who went first — use player.getTurn().
        try {
            int t = player.getTurn();
            if (t > 0) {
                return t;
            }
        } catch (Exception ignored) {
            // fall through
        }
        return Math.max(0, ph.getTurn());
    }

    private static Player firstOpponent(Player player) {
        if (player == null) {
            return null;
        }
        var opps = player.getOpponents();
        if (opps == null || opps.isEmpty()) {
            return null;
        }
        return opps.get(0);
    }

    private static int count(CardCollectionView cards, java.util.function.Predicate<Card> pred) {
        if (cards == null) {
            return 0;
        }
        int n = 0;
        for (Card c : cards) {
            if (pred.test(c)) {
                n++;
            }
        }
        return n;
    }

    private static int countCheapPlays(CardCollectionView hand) {
        int n = 0;
        for (Card c : hand) {
            if (isCheapPlay(c)) {
                n++;
            }
        }
        return n;
    }

    static boolean isCheapPlay(Card c) {
        if (c == null || c.isLand()) {
            return false;
        }
        String name = stripAPrefix(c.getName());
        if (CHEAP_PLAY_NAMES.contains(name)) {
            return true;
        }
        if (EXPENSIVE_SPELL_NAMES.contains(name)) {
            return false;
        }
        int cmc = c.getCMC();
        return cmc > 0 && cmc <= 2;
    }

    static boolean isCheapPlayView(CardView c) {
        if (c == null || c.getType().toLowerCase(Locale.ROOT).contains("land")) {
            return false;
        }
        String name = stripAPrefix(c.getName());
        if (CHEAP_PLAY_NAMES.contains(name)) {
            return true;
        }
        if (EXPENSIVE_SPELL_NAMES.contains(name)) {
            return false;
        }
        return c.getMv() > 0 && c.getMv() <= 2;
    }

    private static String stripAPrefix(String name) {
        if (name == null) {
            return "";
        }
        return name.startsWith("A-") ? name.substring(2) : name;
    }

    private static int countCantrips(CardCollectionView hand) {
        int n = 0;
        for (Card c : hand) {
            if (c.isLand()) {
                continue;
            }
            String text = "";
            try {
                text = c.getRules() != null ? c.getRules().getOracleText() : "";
            } catch (Exception ignored) {
                // ignore
            }
            if (text != null && text.toLowerCase(Locale.ROOT).matches(
                    "(?s).*(draw (a|two|three) cards?|scry|surveil|look at the top).*")
                    && c.getCMC() <= 2) {
                n++;
            }
        }
        return n;
    }

    private static boolean looksLikeCounter(Card c) {
        if (!c.isInstant() && !c.isSorcery()) {
            return false;
        }
        try {
            String text = c.getRules() != null ? c.getRules().getOracleText() : "";
            return text != null && text.toLowerCase(Locale.ROOT).contains("counter target");
        } catch (Exception e) {
            return c.getName().toLowerCase(Locale.ROOT).contains("counter");
        }
    }

    private static int countCastableAt(CardCollectionView hand, Player player, int maxCmc) {
        int mana = ComputerUtilMana.getAvailableManaEstimate(player, false);
        int n = 0;
        for (Card c : hand) {
            if (c.isLand()) {
                continue;
            }
            int cmc = c.getCMC();
            if (cmc > 0 && cmc <= maxCmc && cmc <= mana) {
                n++;
            }
        }
        return n;
    }

    private static boolean hasOneManaBluePlay(CardCollectionView hand) {
        for (Card c : hand) {
            if (c.isLand() || c.getCMC() != 1) {
                continue;
            }
            ManaCost cost = c.getManaCost();
            if (cost != null && cost.getColorProfile() != 0
                    && (cost.getColorProfile() & MagicColor.BLUE) != 0) {
                return true;
            }
            // digs / flash fliers named in the guide
            String n = stripAPrefix(c.getName());
            if (CHEAP_PLAY_NAMES.contains(n)) {
                return true;
            }
        }
        return false;
    }

    private static int countUntappedCapableLandsInHand(CardCollectionView hand) {
        int n = 0;
        for (Card c : hand) {
            if (!c.isLand()) {
                continue;
            }
            String name = c.getName();
            // Basics and most duals enter untapped; known tap/utility lands excluded below.
            if (!isTappedUtilityLand(name)) {
                n++;
            }
        }
        return n;
    }

    private static int countTappedUtilityLandsInHand(CardCollectionView hand) {
        int n = 0;
        for (Card c : hand) {
            if (c.isLand() && isTappedUtilityLand(c.getName())) {
                n++;
            }
        }
        return n;
    }

    static boolean isTappedUtilityLand(String name) {
        if (name == null) {
            return false;
        }
        String n = name.toLowerCase(Locale.ROOT);
        return n.equals("rivendell") || n.equals("fountainport") || n.equals("reliquary tower")
                || n.contains("enters the battlefield tapped") // unlikely as name
                || n.equals("otawara, soaring city") && false; // Otawara is untapped
    }

    private static int countColorManaEstimate(Player player, byte color) {
        // Approximate: count untapped lands that can produce the color.
        int n = 0;
        for (Card c : player.getCardsIn(ZoneType.Battlefield)) {
            if (!c.isLand() || c.isTapped()) {
                continue;
            }
            if (c.isBasicLand()) {
                if (color == MagicColor.BLUE && c.getName().equals("Island")) {
                    n++;
                } else if (color == MagicColor.GREEN && c.getName().equals("Forest")) {
                    n++;
                } else if (color == MagicColor.RED && c.getName().equals("Mountain")) {
                    n++;
                } else if (color == MagicColor.BLACK && c.getName().equals("Swamp")) {
                    n++;
                } else if (color == MagicColor.WHITE && c.getName().equals("Plains")) {
                    n++;
                }
            } else {
                // Nonbasics: Arcane Signet etc. counted via mana estimate elsewhere;
                // for u_mana, treat any land that isn't a colorless utility as potentially U for mono-U.
                if (color == MagicColor.BLUE && !isColorlessUtilityLand(c.getName())) {
                    n++;
                }
            }
        }
        // Mana rocks
        for (Card c : player.getCardsIn(ZoneType.Battlefield)) {
            if (c.isLand() || c.isTapped()) {
                continue;
            }
            String name = c.getName();
            if ("Arcane Signet".equals(name) || "Patchwork Banner".equals(name)) {
                if (color == MagicColor.BLUE) {
                    n++;
                }
            }
            // Mind Stone / Fountainport are colorless — skip for u_mana
        }
        return n;
    }

    private static boolean isColorlessUtilityLand(String name) {
        return "Fountainport".equals(name) || "Reliquary Tower".equals(name);
    }

    private static void putCommanderFacts(GameFacts f, Player player) {
        CardCollectionView cmd = player.getCardsIn(ZoneType.Command);
        List<String> commanderNames = new ArrayList<>();
        for (Card c : cmd) {
            if (c.isCommander()) {
                commanderNames.add(c.getName());
            }
        }
        // Also check battlefield / hand / GY for commander
        String zone = "gone";
        int taxCasts = 0;
        for (Card c : player.getCardsIn(ZoneType.Battlefield)) {
            if (c.isCommander()) {
                zone = "battlefield";
                commanderNames.add(c.getName());
            }
        }
        for (Card c : player.getCardsIn(ZoneType.Hand)) {
            if (c.isCommander()) {
                zone = "hand";
                commanderNames.add(c.getName());
            }
        }
        if ("gone".equals(zone)) {
            for (Card c : cmd) {
                if (c.isCommander()) {
                    zone = "command";
                    break;
                }
            }
        }
        f.put("commander_names", List.copyOf(new LinkedHashSet<>(commanderNames)));
        f.put("commander_zone", zone);
        f.put("talrand_zone", zone);
        f.put("commander_on_board", "battlefield".equals(zone));
        try {
            taxCasts = player.getCommanderCast(cmd.isEmpty() ? null : cmd.getFirst());
        } catch (Exception e) {
            taxCasts = 0;
        }
        // Talrand base 4 + 2 per cast from command
        f.put("talrand_cost", 4 + 2 * Math.max(0, taxCasts));
    }

    private static int countReducers(CardCollectionView bf) {
        int n = 0;
        for (Card c : bf) {
            String name = c.getName();
            if ("Sapphire Medallion".equals(name) || "Geist of Saint Thalia".equals(name)
                    || "Mocking Sprite".equals(name)) {
                n++;
            }
        }
        return n;
    }

    private static boolean hasNoMaxHand(CardCollectionView bf) {
        for (Card c : bf) {
            String name = c.getName();
            if ("Wizard Class".equals(name) || "Proft's Eidetic Memory".equals(name)
                    || "Reliquary Tower".equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsName(CardCollectionView cards, String namePrefix) {
        for (Card c : cards) {
            if (c.getName() != null && c.getName().startsWith(namePrefix)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Build facts from a synthetic hand for unit tests (no live {@link Player}).
     */
    public static GameFacts fromHand(List<CardView> hand, boolean onPlay, int mulligans,
            Integer turn, boolean landDropLeft, int mana, int uMana) {
        GameFacts f = new GameFacts();
        f.put("hand_cards", hand);
        f.put("hand_size", hand.size());
        int lands = 0;
        int cheap = 0;
        for (CardView c : hand) {
            if (c.getType().toLowerCase(Locale.ROOT).contains("land")) {
                lands++;
            } else if (isCheapPlayView(c)) {
                cheap++;
            }
        }
        f.put("lands_in_hand", lands);
        f.put("cheap_plays_in_hand", cheap);
        f.put("on_play", onPlay);
        f.put("mulligans", mulligans);
        f.put("mulligan_count", mulligans);
        f.put("mulligan", turn == null || turn <= 0);
        f.put("turn", turn);
        f.put("my_turn", turn != null && turn > 0);
        f.put("main_phase", turn != null && turn > 0);
        f.put("land_drop_left", landDropLeft);
        f.put("land_drop", landDropLeft ? 1 : 0);
        f.put("mana", mana);
        f.put("u_mana", uMana);
        f.put("U_mana", uMana);
        f.put("my_life", 25);
        f.put("opp_life", 25);
        return f;
    }
}
