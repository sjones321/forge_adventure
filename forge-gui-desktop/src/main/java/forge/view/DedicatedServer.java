package forge.view;

import forge.StaticData;
import forge.deck.Deck;
import forge.deck.io.DeckSerializer;
import forge.game.GameType;
import forge.gamemodes.match.HostedMatch;
import forge.gamemodes.match.LobbySlot;
import forge.gamemodes.match.LobbySlotType;
import forge.gamemodes.net.NetworkLogConfig;
import forge.gamemodes.net.ProtocolGuiGame;
import forge.gamemodes.net.server.FServerManager;
import forge.gamemodes.net.server.HostingServer;
import forge.gamemodes.net.server.ServerGameLobby;
import forge.gui.GuiBase;
import forge.interfaces.IUpdateable;
import forge.localinstance.properties.ForgeConstants;
import forge.localinstance.properties.ForgeNetPreferences;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;
import forge.util.storage.IStorage;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Authoritative dedicated headless Forge duel server (Phase 1).
 *
 * <p>Uses Forge's native Netty protocol ({@link FServerManager} + {@link ServerGameLobby})
 * with <strong>no LOCAL host seat</strong> — every human is a remote Join client.
 * When {@link DedicatedServerConfig#autoStart()} is on, the match starts once all human
 * seats are connected, have decks, and are ready.
 */
public final class DedicatedServer implements AutoCloseable {

    private final DedicatedServerConfig config;
    private final DedicatedServerGui gui;
    private final AtomicBoolean started = new AtomicBoolean(false);
    private final AtomicBoolean startingMatch = new AtomicBoolean(false);
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private FServerManager server;
    private ServerGameLobby lobby;
    private final List<Deck> aiDecks = new ArrayList<>();

    public DedicatedServer(final DedicatedServerConfig config) {
        this.config = config == null ? new DedicatedServerConfig().defaultTwoHumanSeats() : config;
        this.gui = new DedicatedServerGui();
    }

    public DedicatedServerConfig getConfig() {
        return config;
    }

    public DedicatedServerGui getGui() {
        return gui;
    }

    public ServerGameLobby getLobby() {
        return lobby;
    }

    public FServerManager getServerManager() {
        return server;
    }

    public HostedMatch getHostedMatch() {
        return lobby == null ? null : lobby.getHostedMatch();
    }

    public boolean isRunning() {
        return started.get() && !closed.get() && HostingServer.isHosting();
    }

    /**
     * Initialize FModel (if needed), bind the listen socket, and open the lobby.
     * Does not block; call {@link #awaitShutdown()} from {@code Main} to keep the JVM alive.
     */
    public synchronized void start() throws Exception {
        if (closed.get()) {
            throw new IllegalStateException("DedicatedServer already closed");
        }
        if (!started.compareAndSet(false, true)) {
            return;
        }

        installRuntime();
        loadAiDecks();

        server = FServerManager.getInstance();
        final String bind = "0.0.0.0".equals(config.bindAddress()) ? null : config.bindAddress();
        log("Starting dedicated server on {}:{}",
                bind == null ? "0.0.0.0" : bind, config.port());
        server.startServer(config.port(), bind, Boolean.FALSE);

        lobby = ServerGameLobby.createDedicated(config.seats().size());
        configureSeats();
        if (config.format() != GameType.Constructed) {
            lobby.applyVariant(config.format());
        }
        server.setLobby(lobby);
        lobby.setListener(new IUpdateable() {
            @Override
            public void update(final boolean fullUpdate) {
                try {
                    server.updateLobbyState();
                } catch (final Throwable ignored) {
                    // Lobby refresh must not kill the listen loop.
                }
                logLobbySnapshot();
                tryAutoStart("lobby-update");
            }

            @Override
            public void update(final int slot, final LobbySlotType type) {
                log("Seat {} -> {}", slot, type);
                tryAutoStart("seat-type");
            }
        });
        server.updateLobbyState();

        log("Lobby ready — format={}, seats={}, autoStart={}, deltaSync={}",
                config.format(), describeSeats(), config.autoStart(), ProtocolGuiGame.useDeltaSync);
        log("Clients Join with: {}:{}", preferredJoinHost(), config.port());
        logLobbySnapshot();
    }

    /** Block until {@link #close()} / JVM shutdown. */
    public void awaitShutdown() throws InterruptedException {
        final Object lock = new Object();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            close();
            synchronized (lock) {
                lock.notifyAll();
            }
        }, "dedicated-server-shutdown"));
        synchronized (lock) {
            while (!closed.get()) {
                lock.wait(1000L);
                maybeLogBandwidth();
            }
        }
    }

    @Override
    public synchronized void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        log("Shutting down dedicated server");
        try {
            if (server != null && HostingServer.isHosting()) {
                server.stopServer();
            }
        } catch (final Throwable t) {
            System.err.println("[DedicatedServer] stopServer failed: " + t.getMessage());
        }
        started.set(false);
    }

    /**
     * Attempt to start the match if auto-start rules are satisfied.
     * Safe to call from lobby listeners and from tests.
     *
     * @return true if a match start was kicked off
     */
    public boolean tryAutoStart(final String reason) {
        if (!config.autoStart() || closed.get() || lobby == null) {
            return false;
        }
        if (lobby.isMatchActive()) {
            return false;
        }
        if (!allSeatsReadyForMatch()) {
            return false;
        }
        if (!startingMatch.compareAndSet(false, true)) {
            return false;
        }
        try {
            log("Auto-starting match ({})", reason);
            ensureFormatFromDecks();
            FModel.getPreferences().setPref(FPref.UI_MATCHES_PER_GAME, "1");
            FModel.getPreferences().setPref(FPref.ENFORCE_DECK_LEGALITY, false);
            final Runnable start = lobby.startGame();
            if (start == null) {
                log("startGame() returned null — lobby not ready (see dialogs above)");
                return false;
            }
            start.run();
            final HostedMatch match = lobby.getHostedMatch();
            log("Match started — hostedMatch={}", match != null);
            return match != null;
        } catch (final Throwable t) {
            System.err.println("[DedicatedServer] Match start failed: " + t.getMessage());
            t.printStackTrace(System.err);
            return false;
        } finally {
            startingMatch.set(false);
        }
    }

    private void installRuntime() {
        if (!(GuiBase.getInterface() instanceof DedicatedServerGui)) {
            GuiBase.setInterface(gui);
        }
        ProtocolGuiGame.applyUseDeltaSyncProperty(false);
        NetworkLogConfig.activateNetworkLogging();

        final boolean bandwidth = config.bandwidthLogging()
                || "true".equalsIgnoreCase(System.getProperty("forge.net.bandwidthLogging", ""));

        if (StaticData.instance() == null) {
            FModel.initialize(null, prefs -> {
                prefs.setPref(FPref.LOAD_CARD_SCRIPTS_LAZILY, false);
                prefs.setPref(FPref.UI_LANGUAGE, "en-US");
                prefs.setPref(FPref.ENFORCE_DECK_LEGALITY, false);
                prefs.setPref(FPref.UI_ANTE, false);
                prefs.setPref(FPref.UI_MATCHES_PER_GAME, "1");
                FModel.getNetPreferences().setPref(ForgeNetPreferences.FNetPref.UPnP, "NEVER");
                if (bandwidth) {
                    FModel.getNetPreferences().setPref(
                            ForgeNetPreferences.FNetPref.NET_BANDWIDTH_LOGGING, true);
                }
                return null;
            });
        } else {
            FModel.getPreferences().setPref(FPref.ENFORCE_DECK_LEGALITY, false);
            FModel.getPreferences().setPref(FPref.UI_MATCHES_PER_GAME, "1");
            FModel.getNetPreferences().setPref(ForgeNetPreferences.FNetPref.UPnP, "NEVER");
            if (bandwidth) {
                FModel.getNetPreferences().setPref(
                        ForgeNetPreferences.FNetPref.NET_BANDWIDTH_LOGGING, true);
            }
        }

        applyDeckGuideRuntimeConfig();

        log("Runtime ready — useDeltaSync={}, bandwidthLogging={}",
                ProtocolGuiGame.useDeltaSync,
                FModel.getNetPreferences().getPrefBoolean(
                        ForgeNetPreferences.FNetPref.NET_BANDWIDTH_LOGGING));
    }

    /** Bridge DECK_GUIDES_DIR / Forge decks into forge-ai so AI seats load Deck Guides. */
    private void applyDeckGuideRuntimeConfig() {
        String guidesPref = "";
        try {
            guidesPref = FModel.getPreferences().getPref(FPref.DECK_GUIDES_DIR);
        } catch (final Exception ignored) {
            // Preferences may be incomplete in some test bootstraps.
        }
        forge.ai.deckguide.DeckGuidePaths.applyRuntimeConfig(
                guidesPref,
                forge.localinstance.properties.ForgeConstants.DECK_BASE_DIR,
                forge.localinstance.properties.ForgeConstants.USER_DIR);
        log("Deck-guide paths applied (guidesPref blank={}, decksDir set)",
                guidesPref == null || guidesPref.isBlank());
    }

    private void configureSeats() {
        final List<DedicatedServerConfig.SeatSpec> specs = config.seats();
        int aiDeckIndex = 0;
        for (int i = 0; i < specs.size(); i++) {
            final DedicatedServerConfig.SeatSpec spec = specs.get(i);
            final LobbySlot slot = lobby.getSlot(i);
            final int team = spec.teamExplicit ? spec.team : i;
            slot.setTeam(team);
            if (spec.kind == DedicatedServerConfig.SeatKind.AI) {
                slot.setType(LobbySlotType.AI);
                slot.setName("AI-" + (i + 1));
                final Deck deck = aiDecks.isEmpty()
                        ? pickDefaultAiDeck(i)
                        : aiDecks.get(Math.min(aiDeckIndex++, aiDecks.size() - 1));
                slot.setDeck(deck);
                slot.setIsReady(true);
                log("Seat {}: AI team={} deck={}", i, team, deck.getName());
            } else {
                slot.setType(LobbySlotType.OPEN);
                slot.setName("");
                slot.setDeck(null);
                slot.setIsReady(false);
                log("Seat {}: OPEN (human) team={}", i, team);
            }
        }
    }

    private void loadAiDecks() {
        aiDecks.clear();
        for (final Path path : config.aiDeckPaths()) {
            if (path == null || !Files.isRegularFile(path)) {
                throw new IllegalArgumentException("AI deck not found: " + path);
            }
            final Deck deck = DeckSerializer.fromFile(path.toFile());
            if (deck == null) {
                throw new IllegalArgumentException("Failed to parse AI deck: " + path);
            }
            aiDecks.add(deck);
            log("Loaded AI deck {} from {}", deck.getName(), path);
        }
    }

    private Deck pickDefaultAiDeck(final int seatIndex) {
        // Prefer commander precons when format is a commander variant.
        if (config.format() == GameType.Commander
                || config.format() == GameType.Oathbreaker
                || config.format() == GameType.TinyLeaders
                || config.format() == GameType.Brawl) {
            final Deck precon = firstCommanderPrecon(seatIndex);
            if (precon != null) {
                return precon;
            }
        }
        final IStorage<Deck> constructed = FModel.getDecks().getConstructed();
        if (constructed != null) {
            final Iterator<Deck> it = constructed.iterator();
            int skip = seatIndex;
            while (it.hasNext()) {
                final Deck deck = it.next();
                if (skip-- <= 0) {
                    return deck;
                }
            }
        }
        throw new IllegalStateException(
                "No AI deck available for seat " + seatIndex
                        + " — pass --ai-deck <path.dck> or install commander precons");
    }

    private static Deck firstCommanderPrecon(final int skip) {
        final File dir = new File(ForgeConstants.COMMANDER_PRECON_DIR);
        final File[] files = dir.listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".dck"));
        if (files == null || files.length == 0) {
            return null;
        }
        java.util.Arrays.sort(files);
        final File file = files[Math.floorMod(skip, files.length)];
        return DeckSerializer.fromFile(file);
    }

    private boolean allSeatsReadyForMatch() {
        if (lobby.getNumberOfSlots() < 2) {
            return false;
        }
        int filled = 0;
        for (int i = 0; i < lobby.getNumberOfSlots(); i++) {
            final LobbySlot slot = lobby.getSlot(i);
            final DedicatedServerConfig.SeatSpec spec = config.seats().get(i);
            if (spec.kind == DedicatedServerConfig.SeatKind.HUMAN) {
                if (slot.getType() != LobbySlotType.REMOTE) {
                    return false;
                }
                if (!slot.isReady() || slot.getDeck() == null) {
                    return false;
                }
            } else if (spec.kind == DedicatedServerConfig.SeatKind.AI) {
                if (slot.getType() != LobbySlotType.AI || !slot.isReady() || slot.getDeck() == null) {
                    return false;
                }
            }
            if (slot.getType() != LobbySlotType.OPEN) {
                filled++;
            }
        }
        return filled >= 2;
    }

    private void ensureFormatFromDecks() {
        if (lobby.hasVariant(config.format()) || config.format() == GameType.Constructed) {
            // Still allow deck-driven commander detection when format was Constructed.
        }
        for (int i = 0; i < lobby.getNumberOfSlots(); i++) {
            final LobbySlot slot = lobby.getSlot(i);
            if (slot == null || slot.getDeck() == null) {
                continue;
            }
            if (slot.getDeck().has(forge.deck.DeckSection.Commander)
                    && !lobby.hasVariant(GameType.Commander)
                    && !lobby.hasVariant(GameType.Oathbreaker)
                    && !lobby.hasVariant(GameType.TinyLeaders)
                    && !lobby.hasVariant(GameType.Brawl)) {
                lobby.applyVariant(GameType.Commander);
                log("Applied Commander variant from seated decks");
                return;
            }
        }
        if (config.format() != GameType.Constructed && !lobby.hasVariant(config.format())) {
            lobby.applyVariant(config.format());
        }
    }

    private void logLobbySnapshot() {
        if (lobby == null) {
            return;
        }
        final StringBuilder sb = new StringBuilder("Lobby:");
        for (int i = 0; i < lobby.getNumberOfSlots(); i++) {
            final LobbySlot slot = lobby.getSlot(i);
            final String deck = slot.getDeck() == null ? "-"
                    : (slot.getDeck().getName() == null || slot.getDeck().getName().isBlank()
                    ? "(unnamed)" : slot.getDeck().getName());
            final String name = slot.getName() == null || slot.getName().isBlank() ? "-" : slot.getName();
            sb.append(String.format(" [%d %s name=%s ready=%s deck=%s team=%d]",
                    i, slot.getType(), name, slot.isReady(), deck, slot.getTeam()));
        }
        log("{}", sb);
    }

    private String describeSeats() {
        final StringBuilder sb = new StringBuilder();
        for (int i = 0; i < config.seats().size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            final DedicatedServerConfig.SeatSpec s = config.seats().get(i);
            sb.append(s.kind.name().toLowerCase(Locale.ROOT)).append(':').append(s.team);
        }
        return sb.toString();
    }

    private String preferredJoinHost() {
        final String bind = config.bindAddress();
        if (bind != null && !bind.isBlank() && !"0.0.0.0".equals(bind) && !"*".equals(bind)) {
            return bind;
        }
        try {
            return FServerManager.getLocalAddress();
        } catch (final Throwable ignored) {
            return "127.0.0.1";
        }
    }

    private void maybeLogBandwidth() {
        if (server == null) {
            return;
        }
        final var tracker = server.getByteTracker();
        if (tracker == null || !tracker.isEnabled()) {
            return;
        }
        log("{}", tracker.getStatsSummary());
    }

    private static void log(final String format, final Object... args) {
        final String message;
        if (args == null || args.length == 0) {
            message = format;
        } else {
            // SLF4j-style {} replacement for simple stdout logging.
            final StringBuilder sb = new StringBuilder();
            int arg = 0;
            for (int i = 0; i < format.length(); i++) {
                if (arg < args.length && i + 1 < format.length()
                        && format.charAt(i) == '{' && format.charAt(i + 1) == '}') {
                    sb.append(args[arg++]);
                    i++;
                } else {
                    sb.append(format.charAt(i));
                }
            }
            message = sb.toString();
        }
        System.out.println("[DedicatedServer] " + message);
    }

    /** Entry used by {@link Main} {@code server} mode. */
    public static void run(final String[] args) {
        final DedicatedServerConfig config;
        try {
            config = DedicatedServerConfig.parse(args);
        } catch (final IllegalArgumentException ex) {
            System.err.println(ex.getMessage());
            System.err.println();
            System.out.println(DedicatedServerConfig.usage());
            System.exit(2);
            return;
        }

        System.out.println("Dedicated server mode.");
        if (config.helpOnly()) {
            System.out.println(DedicatedServerConfig.usage());
            return;
        }

        final DedicatedServer dedicated = new DedicatedServer(config);
        try {
            dedicated.start();
            dedicated.awaitShutdown();
        } catch (final InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            dedicated.close();
        } catch (final Exception ex) {
            System.err.println("[DedicatedServer] Fatal: " + ex.getMessage());
            ex.printStackTrace(System.err);
            dedicated.close();
            System.exit(1);
        }
    }
}
