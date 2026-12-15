package forge.net;

import forge.ai.deckguide.DeckGuidePaths;
import forge.deck.Deck;
import forge.deck.io.DeckSerializer;
import forge.game.GameType;
import forge.game.GameView;
import forge.game.player.PlayerView;
import forge.gamemodes.match.HostedMatch;
import forge.gamemodes.match.LobbySlot;
import forge.gamemodes.match.LobbySlotType;
import forge.gamemodes.net.ProtocolGuiGame;
import forge.gamemodes.net.event.UpdateLobbyPlayerEvent;
import forge.gamemodes.net.server.HostingServer;
import forge.gamemodes.net.server.ServerGameLobby;
import forge.view.DedicatedServer;
import forge.view.DedicatedServerConfig;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Phase 1 dedicated-server proof: two pure remote Join clients, no LOCAL host seat,
 * full-state sync default, lobby ready → auto-start → initial turn/priority handoff.
 */
@Test(timeOut = 180000)
public class DedicatedServerIntegrationTest {

    private DedicatedServer dedicated;
    private HeadlessNetworkClient clientA;
    private HeadlessNetworkClient clientB;

    @BeforeMethod
    public void setUp() {
        TestUtils.ensureFModelInitialized();
        // Dedicated / Join path under test: full-state sync.
        System.clearProperty("forge.useDeltaSync");
        System.clearProperty("forge.deltasync");
        ProtocolGuiGame.applyUseDeltaSyncProperty(false);
        Assert.assertFalse(ProtocolGuiGame.useDeltaSync,
                "Dedicated Phase 1 defaults to full-state sync");
    }

    @AfterMethod
    public void tearDown() {
        if (clientA != null) {
            try {
                clientA.close();
            } catch (final Exception ignored) { }
            clientA = null;
        }
        if (clientB != null) {
            try {
                clientB.close();
            } catch (final Exception ignored) { }
            clientB = null;
        }
        if (dedicated != null) {
            dedicated.close();
            dedicated = null;
        }
        // Give Netty a moment to release the port for later tests.
        try {
            Thread.sleep(250);
        } catch (final InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    public void configParsesSeatLayoutAndHelp() {
        final DedicatedServerConfig help = DedicatedServerConfig.parse(new String[] {"server", "--help"});
        Assert.assertTrue(help.helpOnly());

        final DedicatedServerConfig twoVTwo = DedicatedServerConfig.parse(new String[] {
                "server",
                "--seats", "human:0,human:0,human:1,human:1",
                "--format", "Commander",
                "--port", "36750",
                "--bind", "127.0.0.1",
                "--bandwidth-log"
        });
        Assert.assertEquals(twoVTwo.seats().size(), 4);
        Assert.assertEquals(twoVTwo.seats().get(0).team, 0);
        Assert.assertEquals(twoVTwo.seats().get(2).team, 1);
        Assert.assertEquals(twoVTwo.port(), 36750);
        Assert.assertEquals(twoVTwo.bindAddress(), "127.0.0.1");
        Assert.assertTrue(twoVTwo.bandwidthLogging());
        Assert.assertEquals(twoVTwo.format(), GameType.Commander);

        final DedicatedServerConfig humanAi = DedicatedServerConfig.parse(new String[] {
                "server", "--seats", "human,ai"
        });
        Assert.assertEquals(humanAi.seats().size(), 2);
        Assert.assertEquals(humanAi.seats().get(0).kind, DedicatedServerConfig.SeatKind.HUMAN);
        Assert.assertEquals(humanAi.seats().get(1).kind, DedicatedServerConfig.SeatKind.AI);
    }

    @Test
    public void createDedicatedLobbyHasNoLocalSeat() {
        final ServerGameLobby lobby = ServerGameLobby.createDedicated(2);
        Assert.assertEquals(lobby.getNumberOfSlots(), 2);
        Assert.assertEquals(lobby.getSlot(0).getType(), LobbySlotType.OPEN);
        Assert.assertEquals(lobby.getSlot(1).getType(), LobbySlotType.OPEN);
        for (int i = 0; i < lobby.getNumberOfSlots(); i++) {
            Assert.assertNotEquals(lobby.getSlot(i).getType(), LobbySlotType.LOCAL,
                    "Dedicated lobby must not keep a LOCAL host seat");
        }
    }

    @Test(timeOut = 180000, description = "Two remote Join clients on dedicated server with full-state sync")
    public void twoRemoteClientsJoinReadyAndStart() throws Exception {
        final int port = PortAllocator.allocatePort();
        final Deck deckA = TestDeckLoader.createMinimalDeck("Mountain", 10);
        final Deck deckB = TestDeckLoader.createMinimalDeck("Forest", 10);

        dedicated = new DedicatedServer(new DedicatedServerConfig()
                .defaultTwoHumanSeats()
                .bindAddress("127.0.0.1")
                .port(port)
                .format(GameType.Constructed)
                .autoStart(true)
                .bandwidthLogging(true));
        dedicated.start();
        Assert.assertTrue(HostingServer.isHosting(), "Dedicated server should be hosting");
        Assert.assertFalse(ProtocolGuiGame.useDeltaSync, "Full-state sync must stay active");

        final ServerGameLobby lobby = dedicated.getLobby();
        Assert.assertNotNull(lobby);
        Assert.assertEquals(lobby.getSlot(0).getType(), LobbySlotType.OPEN);
        Assert.assertEquals(lobby.getSlot(1).getType(), LobbySlotType.OPEN);

        // Stagger connections to avoid Netty broadcast deadlock (same as UnifiedNetworkHarness).
        clientA = new HeadlessNetworkClient("Alice", "127.0.0.1", port);
        Assert.assertTrue(clientA.connect(30_000), "Alice should connect");
        Thread.sleep(800);
        offerDeckAndReady(clientA, deckA);

        Thread.sleep(3000);
        clientB = new HeadlessNetworkClient("Bob", "127.0.0.1", port);
        Assert.assertTrue(clientB.connect(30_000), "Bob should connect");
        Thread.sleep(800);
        offerDeckAndReady(clientB, deckB);

        // Wait until both seats are REMOTE + ready (auto-start may already have fired).
        final long lobbyDeadline = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < lobbyDeadline) {
            if (bothHumansReady(lobby)) {
                break;
            }
            Thread.sleep(200);
        }
        Assert.assertTrue(bothHumansReady(lobby),
                "Both human seats should be REMOTE with decks and ready");

        // Auto-start (or nudge if the last ready raced the listener).
        if (!lobby.isMatchActive() && dedicated.getHostedMatch() == null) {
            Assert.assertTrue(dedicated.tryAutoStart("test-nudge"),
                    "Match should start once both remotes are ready");
        }

        final long startDeadline = System.currentTimeMillis() + 45_000;
        while (System.currentTimeMillis() < startDeadline) {
            if (dedicated.getHostedMatch() != null) {
                break;
            }
            Thread.sleep(200);
        }
        final HostedMatch match = dedicated.getHostedMatch();
        Assert.assertNotNull(match, "HostedMatch should exist after auto-start");
        Assert.assertNotNull(match.getGame(), "Match game should be live");

        Assert.assertTrue(clientA.waitForGameStart(60_000),
                "Alice should receive openView / full-state sync");
        Assert.assertTrue(clientB.waitForGameStart(60_000),
                "Bob should receive openView / full-state sync");

        Assert.assertTrue(clientA.isOpenViewCalled(), "Alice openView");
        Assert.assertTrue(clientB.isOpenViewCalled(), "Bob openView");
        Assert.assertTrue(clientA.getFullStateSyncsReceived() > 0
                        || clientA.getSetGameViewCount() > 0,
                "Alice should receive full-state setGameView");
        Assert.assertTrue(clientB.getFullStateSyncsReceived() > 0
                        || clientB.getSetGameViewCount() > 0,
                "Bob should receive full-state setGameView");
        Assert.assertFalse(ProtocolGuiGame.useDeltaSync, "Delta sync must remain off");

        // Initial turn / priority handoff: wait until a turn player exists after mulligans.
        final long turnDeadline = System.currentTimeMillis() + 60_000;
        GameView view = null;
        while (System.currentTimeMillis() < turnDeadline) {
            view = clientA.getGameView();
            if (view != null && view.getPlayerTurn() != null && view.getPlayers() != null
                    && view.getPlayers().size() == 2) {
                break;
            }
            Thread.sleep(250);
        }
        Assert.assertNotNull(view, "Alice should have a GameView");
        Assert.assertEquals(view.getPlayers().size(), 2, "Two players in GameView");
        final PlayerView turn = view.getPlayerTurn();
        Assert.assertNotNull(turn, "A player should have the turn after priority handoff");

        // No LOCAL seat appeared mid-match.
        for (int i = 0; i < lobby.getNumberOfSlots(); i++) {
            final LobbySlot slot = lobby.getSlot(i);
            Assert.assertNotEquals(slot.getType(), LobbySlotType.LOCAL,
                    "No LOCAL seat during dedicated play");
        }
    }

    @Test(timeOut = 180000, description = "human,ai dedicated 1v1: one Join client auto-starts vs AI")
    public void humanVsAiJoinReadyAndStart() throws Exception {
        final int port = PortAllocator.allocatePort();
        final Deck humanDeck = TestDeckLoader.createMinimalDeck("Mountain", 10);
        final Deck aiDeck = TestDeckLoader.createMinimalDeck("Forest", 10);

        final Path aiDeckFile = Files.createTempFile("dedicated-ai-", ".dck");
        DeckSerializer.writeDeck(aiDeck, aiDeckFile.toFile());
        aiDeckFile.toFile().deleteOnExit();

        dedicated = new DedicatedServer(new DedicatedServerConfig()
                .seatsFromSpec("human,ai")
                .bindAddress("127.0.0.1")
                .port(port)
                .format(GameType.Constructed)
                .autoStart(true)
                .addAiDeck(aiDeckFile)
                .bandwidthLogging(true));
        dedicated.start();
        Assert.assertTrue(HostingServer.isHosting(), "Dedicated server should be hosting");

        // Deck-guide runtime bridge must be applied for AI seats.
        Assert.assertNotNull(System.getProperty(DeckGuidePaths.PROP_DECKS_DIR),
                "DeckGuidePaths should receive DECK_BASE_DIR");
        Assert.assertNotNull(System.getProperty(DeckGuidePaths.PROP_DECKGUIDE_USER_DIR),
                "DeckGuidePaths should receive USER_DIR");

        final ServerGameLobby lobby = dedicated.getLobby();
        Assert.assertEquals(lobby.getSlot(0).getType(), LobbySlotType.OPEN, "Human seat waits for Join");
        Assert.assertEquals(lobby.getSlot(1).getType(), LobbySlotType.AI, "AI seat preloaded");
        Assert.assertTrue(lobby.getSlot(1).isReady(), "AI seat ready");
        Assert.assertNotNull(lobby.getSlot(1).getDeck(), "AI seat has a deck");

        clientA = new HeadlessNetworkClient("Steve", "127.0.0.1", port);
        Assert.assertTrue(clientA.connect(30_000), "Human client should connect");
        Thread.sleep(800);
        offerDeckAndReady(clientA, humanDeck);

        final long lobbyDeadline = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < lobbyDeadline) {
            final LobbySlot human = lobby.getSlot(0);
            if (human.getType() == LobbySlotType.REMOTE && human.isReady() && human.getDeck() != null) {
                break;
            }
            Thread.sleep(200);
        }
        Assert.assertEquals(lobby.getSlot(0).getType(), LobbySlotType.REMOTE);
        Assert.assertTrue(lobby.getSlot(0).isReady());

        if (!lobby.isMatchActive() && dedicated.getHostedMatch() == null) {
            Assert.assertTrue(dedicated.tryAutoStart("human-ai-nudge"),
                    "Match should start with one ready human + AI");
        }

        final long startDeadline = System.currentTimeMillis() + 45_000;
        while (System.currentTimeMillis() < startDeadline && dedicated.getHostedMatch() == null) {
            Thread.sleep(200);
        }
        final HostedMatch match = dedicated.getHostedMatch();
        Assert.assertNotNull(match, "HostedMatch should exist for human vs AI");
        Assert.assertNotNull(match.getGame(), "Game should be live");
        Assert.assertEquals(match.getGame().getPlayers().size(), 2);

        Assert.assertTrue(clientA.waitForGameStart(60_000),
                "Human should receive openView / full-state sync");
        Assert.assertTrue(clientA.isOpenViewCalled()
                        || clientA.getSetGameViewCount() > 0
                        || clientA.getFullStateSyncsReceived() > 0,
                "Human should receive full-state sync");

        final long turnDeadline = System.currentTimeMillis() + 60_000;
        GameView view = null;
        while (System.currentTimeMillis() < turnDeadline) {
            view = clientA.getGameView();
            if (view != null && view.getPlayerTurn() != null && view.getPlayers() != null
                    && view.getPlayers().size() == 2) {
                break;
            }
            Thread.sleep(250);
        }
        Assert.assertNotNull(view, "Human should have a GameView");
        Assert.assertEquals(view.getPlayers().size(), 2);
        Assert.assertNotNull(view.getPlayerTurn(), "Turn/priority handoff should occur");
        Assert.assertEquals(lobby.getSlot(1).getType(), LobbySlotType.AI,
                "AI seat stays AI through match start");
        Assert.assertNotEquals(lobby.getSlot(0).getType(), LobbySlotType.LOCAL);
    }

    private static void offerDeckAndReady(final HeadlessNetworkClient client, final Deck deck) {
        final int slot = client.getAssignedSlot();
        Assert.assertTrue(slot >= 0, "Client must have a lobby slot before ready");
        client.getClient().send(UpdateLobbyPlayerEvent.deckUpdate(deck));
        if (deck.getName() != null && !deck.getName().isBlank()) {
            client.getClient().send(UpdateLobbyPlayerEvent.setDeckSchemePlaneVanguard(
                    deck.getName(), null, null, null));
        }
        client.setReady();
    }

    private static boolean bothHumansReady(final ServerGameLobby lobby) {
        int readyRemotes = 0;
        for (int i = 0; i < lobby.getNumberOfSlots(); i++) {
            final LobbySlot slot = lobby.getSlot(i);
            if (slot.getType() == LobbySlotType.REMOTE && slot.isReady() && slot.getDeck() != null) {
                readyRemotes++;
            }
        }
        return readyRemotes >= 2;
    }
}
