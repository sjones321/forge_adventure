package forge.webtable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/**
 * Regression tests for the "stuck on Waiting…" startup stall: info-only reveals must not block
 * Match.startGame, and a pending prompt must reach the browser even while gameView == null.
 */
public class WebTableStartupPromptTest {

    @BeforeClass
    public void init() throws Exception {
        WebTableBootstrap.ensureInitialized();
    }

    @Test(timeOut = 10_000)
    public void zeroZeroAndRevealNeverBlockOrCreatePrompt() {
        final WebTableGuiGame gui = new WebTableGuiGame(WebTableBootstrap.getGuiBase());
        gui.setAutoRespond(false);
        Assert.assertTrue(gui.getChoices("Skipped cards", 0, 0, List.of("A", "B")).isEmpty());
        Assert.assertTrue(gui.getChoices("Skipped cards", -1, -1, List.of("A", "B")).isEmpty());
        gui.reveal("AI skipped these", List.of("Card X", "Card Y"));
        Assert.assertNull(gui.getPromptBridge().getPending(), "info-only reveal must not leave a pending prompt");
        final String log = String.join("\n", gui.getActionLog());
        Assert.assertTrue(log.contains("AI skipped these") && log.contains("Card X"), log);
    }

    @Test(timeOut = 20_000)
    public void pendingPromptSerializedAndResyncedWhenGameViewNull() throws Exception {
        final WebTableSession session = new WebTableSession();
        final WebTableSession.Seat seat = session.createHumanSeat("T");
        final WebTableGuiGame gui = new WebTableGuiGame(WebTableBootstrap.getGuiBase());
        gui.setAutoRespond(false);
        gui.setSeatToken(seat.token);
        seat.gui = gui;
        gui.addStateListener(seat::broadcast); // same wiring as startCommanderMatch
        Assert.assertNull(gui.getGameView());

        final CompletableFuture<Boolean> answer = CompletableFuture.supplyAsync(
                () -> gui.showConfirmDialog("Who goes first?", "Coin flip", "Play", "Draw", true));
        PromptBridgeTest.Await.waitUntil(() -> gui.getPromptBridge().getPending() != null, 3_000);

        final Map<String, Object> state = gui.buildStateMap();
        Assert.assertEquals(state.get("ready"), Boolean.FALSE);
        Assert.assertNotNull(state.get("pendingPrompt"), "pendingPrompt must be present with gameView == null");
        Assert.assertNotNull(state.get("status"));

        // A client connecting (or sending requestState) now must receive the prompt itself.
        final List<Map<String, Object>> received = new ArrayList<>();
        seat.addClient(received::add);
        session.resync(seat);
        Assert.assertTrue(received.stream().anyMatch(m -> "prompt".equals(m.get("type"))
                && "Coin flip".equals(m.get("title"))), "resync must send pending prompt: " + received);
        Assert.assertTrue(received.stream().anyMatch(m -> "state".equals(m.get("type"))
                && m.get("pendingPrompt") != null));

        final String id = gui.getPromptBridge().getPending().getId();
        Assert.assertTrue(gui.getPromptBridge().respond(id, Boolean.FALSE));
        Assert.assertFalse(answer.get(3, TimeUnit.SECONDS));
    }
}
