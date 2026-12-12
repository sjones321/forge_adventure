package forge.webtable;

import java.io.File;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import com.google.common.collect.ImmutableMap;
import com.google.gson.JsonObject;

import forge.deck.Deck;
import forge.deck.io.DeckSerializer;
import forge.game.GameType;
import forge.game.card.CardView;
import forge.game.player.PlayerView;
import forge.game.player.RegisteredPlayer;
import forge.gamemodes.match.HostedMatch;
import forge.gui.GuiBase;
import forge.interfaces.IGameController;
import forge.localinstance.properties.ForgeConstants;
import forge.player.GamePlayerUtil;
import forge.player.PlayerControllerHuman;
import forge.util.ITriggerEvent;
import forge.webtable.prompt.PendingPrompt;

/**
 * One live tabletop session: seats keyed by token, one Forge match, JSON fan-out.
 * Designed so a second human seat (Tiny over Tailscale) is an add-seat, not a rewrite.
 */
public final class WebTableSession {
    public static final class Seat {
        public final String token;
        public final String label;
        public final boolean human;
        public volatile WebTableGuiGame gui;
        public volatile RegisteredPlayer registered;
        public volatile PlayerView playerView;
        private final List<Consumer<Map<String, Object>>> clients = new CopyOnWriteArrayList<>();

        Seat(final String label, final boolean human) {
            this.token = UUID.randomUUID().toString();
            this.label = label;
            this.human = human;
        }

        public void addClient(final Consumer<Map<String, Object>> client) {
            clients.add(client);
        }

        public void removeClient(final Consumer<Map<String, Object>> client) {
            clients.remove(client);
        }

        void broadcast(final Map<String, Object> msg) {
            for (final Consumer<Map<String, Object>> c : clients) {
                try {
                    c.accept(msg);
                } catch (final Exception e) {
                    System.err.println("[WebTable] seat broadcast error: " + e.getMessage());
                }
            }
        }
    }

    private final ConcurrentHashMap<String, Seat> seats = new ConcurrentHashMap<>();
    private volatile Seat humanSeat;
    private volatile HostedMatch hostedMatch;
    private volatile WebTableGuiGame humanGui;
    private volatile boolean matchStarted;

    public Seat createHumanSeat(final String label) {
        final Seat seat = new Seat(label, true);
        seats.put(seat.token, seat);
        humanSeat = seat;
        return seat;
    }

    public Seat getHumanSeat() {
        return humanSeat;
    }

    public Seat getSeat(final String token) {
        return token == null ? null : seats.get(token);
    }

    public boolean isMatchStarted() {
        return matchStarted;
    }

    public WebTableGuiGame getHumanGui() {
        return humanGui;
    }

    public synchronized Map<String, Object> startCommanderMatch(final File humanDeckFile, final File aiDeckFile) {
        if (matchStarted) {
            throw new IllegalStateException("Match already started");
        }
        WebTableBootstrap.ensureInitialized();
        final Deck humanDeck = DeckSerializer.fromFile(humanDeckFile);
        final Deck aiDeck = DeckSerializer.fromFile(aiDeckFile);
        if (humanDeck == null || aiDeck == null) {
            throw new IllegalArgumentException("Could not load one or both decks");
        }

        final Seat seat = humanSeat != null ? humanSeat : createHumanSeat("You");
        final RegisteredPlayer human = RegisteredPlayer.forCommander(humanDeck)
                .setPlayer(GamePlayerUtil.getGuiPlayer("You", 0, 0, false));
        final RegisteredPlayer ai = RegisteredPlayer.forCommander(aiDeck)
                .setPlayer(GamePlayerUtil.createAiPlayer("Forge AI", 1, 0));

        seat.registered = human;
        final WebTableGuiBase base = (WebTableGuiBase) GuiBase.getInterface();
        humanGui = (WebTableGuiGame) base.getNewGuiGame();
        humanGui.setSeatToken(seat.token);
        humanGui.setAutoRespond(false);
        seat.gui = humanGui;
        base.setActiveGuiGame(humanGui);

        humanGui.addStateListener(state -> {
            seat.playerView = humanGui.getHumanPlayer();
            seat.broadcast(state);
        });
        humanGui.getPromptBridge().setListener(prompt -> {
            final Map<String, Object> msg = new LinkedHashMap<>();
            msg.put("type", "prompt");
            msg.put("seatToken", seat.token);
            msg.putAll(prompt.toClientMap());
            seat.broadcast(msg);
            humanGui.publishState();
        });

        hostedMatch = base.hostMatch();
        final List<RegisteredPlayer> players = new ArrayList<>();
        players.add(human);
        players.add(ai);
        // Mark started BEFORE the game thread runs so early pre-game prompts / reconnects see it.
        matchStarted = true;
        humanGui.setMatchStarted(true);
        try {
            hostedMatch.startMatch(GameType.Commander, EnumSet.of(GameType.Commander), players,
                    ImmutableMap.of(human, humanGui));
        } catch (final RuntimeException e) {
            matchStarted = false;
            humanGui.setMatchStarted(false);
            throw e;
        }

        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("seatToken", seat.token);
        result.put("humanDeck", humanDeck.getName());
        result.put("aiDeck", aiDeck.getName());
        result.put("message", "Commander match started");
        return result;
    }

    public List<Map<String, Object>> listCommanderDecks() {
        WebTableBootstrap.ensureInitialized();
        try {
            WebTableBootstrap.ensureSampleCommanderDecks();
        } catch (final Exception e) {
            System.err.println("[WebTable] sample deck copy: " + e.getMessage());
        }
        final File dir = new File(ForgeConstants.DECK_COMMANDER_DIR);
        final List<Map<String, Object>> out = new ArrayList<>();
        final File[] files = dir.listFiles((d, name) -> name.toLowerCase().endsWith(".dck"));
        if (files == null) {
            return out;
        }
        for (final File f : files) {
            final Map<String, Object> m = new LinkedHashMap<>();
            m.put("file", f.getName());
            m.put("path", f.getAbsolutePath());
            try {
                final Deck deck = DeckSerializer.fromFile(f);
                m.put("name", deck == null ? f.getName() : deck.getName());
                m.put("commanders", deck == null ? List.of() : deck.getCommanders().stream()
                        .map(Object::toString).toList());
            } catch (final Exception e) {
                m.put("name", f.getName());
                m.put("error", e.getMessage());
            }
            out.add(m);
        }
        out.sort((a, b) -> String.valueOf(a.get("name")).compareToIgnoreCase(String.valueOf(b.get("name"))));
        return out;
    }

    public boolean handleClientMessage(final String seatToken, final JsonObject msg) {
        final Seat seat = getSeat(seatToken);
        if (seat == null || seat.gui == null) {
            return false;
        }
        final String type = msg.has("type") ? msg.get("type").getAsString() : "";
        switch (type) {
            case "promptResponse":
                return seat.gui.getPromptBridge().respondJson(msg);
            case "action":
                return handleAction(seat, msg);
            case "ping":
                seat.broadcast(Map.of("type", "pong"));
                return true;
            case "requestState":
                resync(seat);
                return true;
            default:
                return false;
        }
    }

    /**
     * Re-send the current state AND any active pending prompt to a seat's clients. Works even while
     * the game view is still null (pre-game prompts such as reveals, coin flip, mulligan).
     */
    public void resync(final Seat seat) {
        if (seat == null || seat.gui == null) {
            return;
        }
        seat.gui.publishState();
        final PendingPrompt pending = seat.gui.getPromptBridge().getPending();
        if (pending != null && !pending.isDone()) {
            final Map<String, Object> msg = new LinkedHashMap<>();
            msg.put("type", "prompt");
            msg.put("seatToken", seat.token);
            msg.putAll(pending.toClientMap());
            seat.broadcast(msg);
        }
    }

    private boolean handleAction(final Seat seat, final JsonObject msg) {
        final IGameController controller = controllerFor(seat);
        if (controller == null) {
            return false;
        }
        final String action = msg.has("action") ? msg.get("action").getAsString() : "";
        switch (action) {
            case "ok":
            case "pass":
            case "endTurn":
                controller.selectButtonOk();
                return true;
            case "cancel":
                controller.selectButtonCancel();
                return true;
            case "selectCard": {
                final int cardId = msg.get("cardId").getAsInt();
                final CardView card = findCard(seat, cardId);
                if (card == null) {
                    return false;
                }
                return controller.selectCard(card, null, dummyTrigger(msg));
            }
            case "selectPlayer": {
                final int playerId = msg.get("playerId").getAsInt();
                final PlayerView pv = findPlayer(seat, playerId);
                if (pv == null) {
                    return false;
                }
                controller.selectPlayer(pv, dummyTrigger(msg));
                return true;
            }
            case "concede":
                controller.concede();
                return true;
            default:
                return false;
        }
    }

    private IGameController controllerFor(final Seat seat) {
        final PlayerView pv = seat.gui.getHumanPlayer();
        if (pv == null) {
            return null;
        }
        return seat.gui.getGameController(pv);
    }

    private CardView findCard(final Seat seat, final int id) {
        if (seat.gui.getGameView() == null) {
            return null;
        }
        for (final PlayerView p : seat.gui.getGameView().getPlayers()) {
            for (final forge.game.zone.ZoneType z : forge.game.zone.ZoneType.values()) {
                final forge.util.collect.FCollectionView<CardView> cards = p.getCards(z);
                if (cards == null) {
                    continue;
                }
                for (final CardView c : cards) {
                    if (c != null && c.getId() == id) {
                        return c;
                    }
                }
            }
        }
        return null;
    }

    private PlayerView findPlayer(final Seat seat, final int id) {
        if (seat.gui.getGameView() == null) {
            return null;
        }
        for (final PlayerView p : seat.gui.getGameView().getPlayers()) {
            if (p.getId() == id) {
                return p;
            }
        }
        return null;
    }

    private static ITriggerEvent dummyTrigger(final JsonObject msg) {
        final boolean right = msg.has("right") && msg.get("right").getAsBoolean();
        return new ITriggerEvent() {
            @Override
            public int getButton() {
                return right ? 3 : 1;
            }

            @Override
            public int getX() {
                return 0;
            }

            @Override
            public int getY() {
                return 0;
            }
        };
    }

    public PendingPrompt getPendingPrompt() {
        return humanGui == null ? null : humanGui.getPromptBridge().getPending();
    }

    /** Expose human controller for tests. */
    public PlayerControllerHuman getHumanController() {
        if (humanGui == null || humanGui.getHumanPlayer() == null) {
            return null;
        }
        final IGameController c = humanGui.getGameController(humanGui.getHumanPlayer());
        return c instanceof PlayerControllerHuman pch ? pch : null;
    }
}
