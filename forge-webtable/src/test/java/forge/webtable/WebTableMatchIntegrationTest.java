package forge.webtable;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import forge.localinstance.properties.ForgeConstants;
import forge.webtable.prompt.PendingPrompt;
import forge.webtable.prompt.PromptBridge;
import forge.webtable.prompt.PromptKind;

/**
 * Boots a real Commander match under an isolated test USER_DIR and exercises
 * the IGuiGame bridge without hanging on core prompts.
 */
public class WebTableMatchIntegrationTest {

    @BeforeClass
    public void init() throws Exception {
        WebTableBootstrap.ensureInitialized();
        WebTableBootstrap.assertTestUserDirBound();
        WebTableBootstrap.ensureSampleCommanderDecks();
    }

    @Test
    public void commanderMatchBootstrapsWithCommandZoneAndHiddenAiHand() throws Exception {
        final WebTableSession listSession = new WebTableSession();
        final List<Map<String, Object>> decks = listSession.listCommanderDecks();
        Assert.assertTrue(decks.size() >= 2, "need at least two commander decks, found " + decks.size());

        final File humanDeck = new File(String.valueOf(decks.get(0).get("path")));
        final File aiDeck = new File(String.valueOf(decks.get(1).get("path")));
        Assert.assertTrue(humanDeck.isFile());
        Assert.assertTrue(aiDeck.isFile());

        final Path user = Path.of(ForgeConstants.USER_DIR).toAbsolutePath().normalize();
        Assert.assertTrue(user.toString().contains("test-user-home"),
                "test USER_DIR must be surefire isolation dir: " + user);

        final WebTableSession session = new WebTableSession();
        session.createHumanSeat("Tester");

        final Map<String, Object> start = session.startCommanderMatch(humanDeck, aiDeck);
        Assert.assertEquals(start.get("ok"), Boolean.TRUE);

        final WebTableGuiGame gui = session.getHumanGui();
        Assert.assertNotNull(gui);
        // Auto-answer so mulligan / priority do not hang the game thread in CI.
        gui.setAutoRespond(true);

        final long deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(120);
        Map<String, Object> snapshot = null;
        while (System.currentTimeMillis() < deadline) {
            // Keep the human seat moving so the AI can act and zones update.
            try {
                final var controller = session.getHumanController();
                if (controller != null) {
                    controller.selectButtonOk();
                }
            } catch (final Exception ignored) {
                // Input may not be ready.
            }
            gui.publishState();
            snapshot = gui.buildStateMap();
            if (Boolean.TRUE.equals(snapshot.get("ready")) && snapshot.get("players") instanceof List<?> players
                    && players.size() == 2) {
                @SuppressWarnings("unchecked")
                final List<Map<String, Object>> plist = (List<Map<String, Object>>) snapshot.get("players");
                final boolean hasCommand = plist.stream().anyMatch(p -> {
                    final Object cmd = p.get("command");
                    return cmd instanceof List<?> l && !l.isEmpty();
                });
                final boolean life40ish = plist.stream().allMatch(p -> {
                    final Object life = p.get("life");
                    return life instanceof Number n && n.intValue() > 0 && n.intValue() <= 40;
                });
                final Map<String, Object> viewer = plist.stream()
                        .filter(p -> Boolean.TRUE.equals(p.get("isViewer")))
                        .findFirst().orElse(null);
                final Map<String, Object> ai = plist.stream()
                        .filter(p -> !Boolean.TRUE.equals(p.get("isViewer")))
                        .findFirst().orElse(null);
                if (hasCommand && life40ish && viewer != null && ai != null) {
                    Assert.assertTrue(ai.get("hand") instanceof List<?> hand && hand.isEmpty(),
                            "AI hand cards must not leak to human view");
                    Assert.assertTrue(((Number) ai.get("handCount")).intValue() >= 0);
                    Assert.assertTrue(viewer.get("hand") instanceof List<?>);
                    Assert.assertEquals(viewer.get("life"), 40);
                    Assert.assertEquals(ai.get("life"), 40);
                    return;
                }
            }
            Thread.sleep(150);
        }

        Assert.fail("Did not observe a ready Commander state with hidden AI hand. last=" + snapshot);
    }

    @Test
    public void promptBridgeHandlesMulliganPassYesNoAndChoices() throws Exception {
        final PromptBridge bridge = new PromptBridge();
        bridge.setTimeoutMs(5_000);

        // Mulligan-style confirm
        final Thread t1 = new Thread(() -> Assert.assertTrue(
                bridge.askConfirm("Keep this hand?", "Mulligan", true)), "prompt-t1");
        t1.start();
        PromptBridgeTest.Await.waitUntil(() -> bridge.getPending() != null, 2_000);
        PendingPrompt p = bridge.getPending();
        Assert.assertEquals(p.getKind(), PromptKind.CONFIRM);
        bridge.respond(p.getId(), Boolean.TRUE);
        t1.join(3_000);

        // Choice list
        final Thread t2 = new Thread(() -> Assert.assertEquals(
                bridge.askChoices("Choose a card", 1, 1, List.of("Forest", "Island"), String::valueOf),
                List.of("Forest")), "prompt-t2");
        t2.start();
        PromptBridgeTest.Await.waitUntil(() -> bridge.getPending() != null, 2_000);
        p = bridge.getPending();
        Assert.assertEquals(p.getKind(), PromptKind.CHOICES);
        bridge.respond(p.getId(), List.of(0));
        t2.join(3_000);

        // Auto pass-priority shape via GuiGame buttons is covered by match test;
        // yes/no + choices above prove the generic prompt surface does not hang.
        final WebTableGuiGame gui = new WebTableGuiGame(WebTableBootstrap.getGuiBase());
        gui.setAutoRespond(true);
        Assert.assertTrue(gui.showConfirmDialog("OK?", "Title", "Yes", "No", true));
        Assert.assertEquals(gui.getChoices("Pick", 1, 1, List.of("X", "Y")), List.of("X"));
    }
}
