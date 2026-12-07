package forge.net;

import forge.deck.Deck;
import forge.game.GameType;
import forge.game.GameView;
import forge.game.player.PlayerView;
import forge.game.player.RegisteredPlayer;
import forge.game.spellability.SpellAbilityView;
import forge.gamemodes.match.HostedMatch;
import forge.gamemodes.net.DeltaPacket;
import forge.gamemodes.net.IRemote;
import forge.gamemodes.net.NetworkChecksumUtil;
import forge.gamemodes.net.ProtocolGuiGame;
import forge.gamemodes.net.event.GuiGameEvent;
import forge.gamemodes.net.event.IdentifiableNetEvent;
import forge.gamemodes.net.event.NetEvent;
import forge.gui.FThreads;
import forge.interfaces.IGameController;
import forge.localinstance.properties.ForgeConstants;
import forge.player.GamePlayerUtil;
import forge.player.LobbyPlayerHuman;
import forge.trackable.TrackableCollection;
import forge.trackable.TrackableProperty;
import forge.util.MyRandom;
import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Self-heal coverage: host serves a full snapshot on resync, guest clears pending
 * and can keep acting. Temp log dir only — never {@link ForgeConstants#USER_ADVENTURE_DIR}.
 */
public class DeltaSyncResyncRecoveryTest {

    static final class RecordingRemote implements IRemote {
        final BlockingQueue<GuiGameEvent> buttonPrompts = new LinkedBlockingQueue<>();
        volatile TrackableCollection<PlayerView> myPlayers;
        volatile int fullStates;
        volatile String lastPrompt = "";

        @Override
        public void send(final NetEvent event) {
            final GuiGameEvent ev = (GuiGameEvent) event;
            final Object[] args = ev.getObjects();
            switch (ev.getMethod()) {
                case openView -> myPlayers = (TrackableCollection<PlayerView>) args[0];
                case setGameView -> fullStates++;
                case showPromptMessage -> lastPrompt = String.valueOf(args[1]);
                case updateButtons -> buttonPrompts.offer(ev);
                default -> { }
            }
        }

        @Override
        public Object sendAndWait(final IdentifiableNetEvent event) {
            final GuiGameEvent ev = (GuiGameEvent) event;
            final Object[] a = ev.getObjects();
            return switch (ev.getMethod()) {
                case getAbilityToPlay -> {
                    final List<SpellAbilityView> abilities = (List<SpellAbilityView>) a[1];
                    yield abilities.get(0);
                }
                case getChoices -> {
                    final List<?> choices = (List<?>) a[3];
                    final int min = (Integer) a[1];
                    yield new ArrayList<>(choices.subList(0, Math.min(choices.size(), Math.max(min, 1))));
                }
                case confirm -> a[2];
                case showConfirmDialog -> a[4];
                case showOptionDialog -> a[4];
                case showInputDialog -> a[3];
                default -> null;
            };
        }
    }

    private static Deck lands(final String name) {
        final Deck d = new Deck(name);
        d.getMain().add("Plains", 40);
        return d;
    }

    @BeforeClass
    public void init() {
        TestUtils.ensureFModelInitialized();
        Assert.assertFalse(ForgeConstants.NETWORK_LOGS_DIR.contains(
                        "adventure" + java.io.File.separator + "saves"),
                "network logs must not live under adventure saves");
    }

    @Test(timeOut = 180_000)
    public void hostServesSnapshotAndGuestRecoversAfterForcedMismatch() throws Exception {
        Path tempLogs = Files.createTempDirectory("deltasync-resync-test");
        MyRandom.setRandom(new Random(11));

        final RecordingRemote remote = new RecordingRemote();
        final ProtocolGuiGame hostGui = new ProtocolGuiGame(remote);
        hostGui.getHostDeltaSyncDiagnostics().setLogDirOverride(tempLogs);

        final RegisteredPlayer human = new RegisteredPlayer(lands("HostHuman"))
                .setPlayer(new LobbyPlayerHuman("HostHuman"));
        final RegisteredPlayer ai = new RegisteredPlayer(lands("AI"))
                .setPlayer(GamePlayerUtil.createAiPlayer("AI"));

        final HostedMatch match = new HostedMatch();
        match.startMatch(GameType.Constructed, null, List.of(human, ai), human, hostGui);

        // Drive until the first full state and a live button prompt exist.
        final long deadline = System.currentTimeMillis() + 90_000;
        GuiGameEvent firstPrompt = null;
        while (System.currentTimeMillis() < deadline && firstPrompt == null) {
            firstPrompt = remote.buttonPrompts.poll(2, TimeUnit.SECONDS);
        }
        Assert.assertNotNull(firstPrompt, "expected a button prompt");
        Assert.assertTrue(remote.fullStates >= 1, "initial setGameView should have landed");

        final int fullBefore = remote.fullStates;
        hostGui.setResyncPending();
        final long serveDeadline = System.currentTimeMillis() + 10_000;
        while (remote.fullStates <= fullBefore && System.currentTimeMillis() < serveDeadline) {
            Thread.sleep(50);
        }
        Assert.assertTrue(remote.fullStates > fullBefore,
                "host must push another setGameView for the resync without waiting on the guest");

        // Guest-side recovery: HeadlessNetworkGuiGame receives the host view, forces a mismatch,
        // then applies a fresh setGameView and must clear pending so it can act again.
        final HeadlessNetworkGuiGame guest = new HeadlessNetworkGuiGame();
        guest.getDeltaSyncDiagnostics().setLogDirOverride(tempLogs);
        final GameView hostView = hostGui.getGameView();
        Assert.assertNotNull(hostView);
        guest.setGameView(hostView);

        final AtomicInteger resyncRequests = new AtomicInteger();
        final PlayerView seat = remote.myPlayers.iterator().next();
        final IGameController guestCtl = org.mockito.Mockito.mock(IGameController.class);
        org.mockito.Mockito.doAnswer(inv -> {
            resyncRequests.incrementAndGet();
            return null;
        }).when(guestCtl).requestResync();
        guest.setOriginalGameController(seat, guestCtl);

        guest.forceChecksumMismatchResyncForTest("test-forced-mismatch");
        Assert.assertTrue(guest.isResyncPending(), "guest must block auto-pass after mismatch");
        Assert.assertEquals(resyncRequests.get(), 1, "guest must ask the host for a snapshot");

        // Host answers (already served above); guest applies the authoritative view.
        guest.setGameView(hostView);
        Assert.assertFalse(guest.isResyncPending(), "full state must clear resync pending");
        Assert.assertEquals(guest.getDeltaSyncDiagnostics().getResyncAttempts(), 0,
                "successful snapshot resets the attempt budget");

        // Guest can still receive prompts / act (show prompt + OK path).
        guest.showPromptMessage(seat, "Pass priority?", null);
        guest.updateButtons(seat, "OK", "Cancel", true, true, true);
        Assert.assertFalse(guest.isResyncPending());
        final IGameController ctl = guest.getGameController(seat);
        Assert.assertNotNull(ctl);
        ctl.selectButtonOk(); // must not throw — seat is actionable again

        // Force a checksum-mismatch applyDelta dump (wrong server checksum vs live view).
        int[] props = { TrackableProperty.Life.ordinal(), TrackableProperty.Turn.ordinal() };
        int real = NetworkChecksumUtil.computeSampledChecksum(hostView, props, null);
        DeltaPacket bad = new DeltaPacket(22L, new HashMap<>(), new HashMap<>(), real + 1, props);
        guest.applyDelta(bad);
        Assert.assertTrue(guest.isResyncPending() || resyncRequests.get() >= 1);

        boolean sawDump = false;
        try (var stream = Files.list(tempLogs)) {
            sawDump = stream.anyMatch(p -> p.getFileName().toString().startsWith("deltasync-"));
        }
        Assert.assertTrue(sawDump, "expected a deltasync-*.log dump under the temp log dir");

        // Clean up match
        final IGameController hostCtl = hostGui.getGameController(seat);
        if (hostCtl != null) {
            FThreads.invokeInEdtLater(hostCtl::concede);
        }
        final long end = System.currentTimeMillis() + 20_000;
        while (match.getGameView() != null && !match.getGameView().isGameOver() && System.currentTimeMillis() < end) {
            Thread.sleep(100);
        }
    }

    @Test
    public void mapAndMultisetChecksumHashingIsDeterministic() {
        Map<Object, Object> a = new HashMap<>();
        a.put("w", 2);
        a.put("u", 1);
        Map<Object, Object> b = new HashMap<>();
        b.put("u", 1);
        b.put("w", 2);
        Assert.assertEquals(NetworkChecksumUtil.hashPropertyValue(a), NetworkChecksumUtil.hashPropertyValue(b));

        com.google.common.collect.HashMultiset<String> m1 = com.google.common.collect.HashMultiset.create();
        m1.add("p1");
        m1.add("p1");
        m1.add("tox");
        com.google.common.collect.HashMultiset<String> m2 = com.google.common.collect.HashMultiset.create();
        m2.add("tox");
        m2.add("p1");
        m2.add("p1");
        Assert.assertEquals(NetworkChecksumUtil.hashPropertyValue(m1), NetworkChecksumUtil.hashPropertyValue(m2));
    }
}
