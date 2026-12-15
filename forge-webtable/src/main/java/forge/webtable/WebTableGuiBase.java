package forge.webtable;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.function.Consumer;

import org.jupnp.UpnpServiceConfiguration;

import forge.gamemodes.match.HostedMatch;
import forge.gui.download.GuiDownloadService;
import forge.gui.interfaces.IGuiBase;
import forge.gui.interfaces.IGuiGame;
import forge.item.PaperCard;
import forge.localinstance.skin.FSkinProp;
import forge.localinstance.skin.ISkinImage;
import forge.sound.IAudioClip;
import forge.sound.IAudioMusic;
import forge.util.FSerializableFunction;
import forge.util.ImageFetcher;
import forge.webtable.prompt.PromptBridge;

/**
 * Headless {@link IGuiBase} for the browser tabletop. No Swing. A dedicated
 * single-thread executor stands in for the EDT so {@code FControlGameEventHandler}
 * can schedule UI updates without a display.
 */
public final class WebTableGuiBase implements IGuiBase {
    private final String assetsDir;
    private final PromptBridge appPromptBridge = new PromptBridge();
    private final ExecutorService uiExecutor;
    private final Thread uiThread;
    private volatile WebTableGuiGame activeGuiGame;
    private volatile HostedMatch lastMatch;

    public WebTableGuiBase(final String assetsDir) {
        this.assetsDir = ensureTrailingSep(assetsDir);
        final ThreadFactory factory = r -> {
            final Thread t = new Thread(r, "WebTable-UI");
            t.setDaemon(true);
            return t;
        };
        // Single-thread executor: each task runs on the UI thread sequentially.
        this.uiExecutor = Executors.newSingleThreadExecutor(factory);
        // Warm the UI thread identity for isGuiThread checks during bootstrap.
        final Thread[] holder = new Thread[1];
        try {
            uiExecutor.submit(() -> holder[0] = Thread.currentThread()).get();
        } catch (final Exception e) {
            throw new IllegalStateException("Failed to start WebTable UI thread", e);
        }
        this.uiThread = holder[0];
        appPromptBridge.setAutoRespond(true);
    }

    public static WebTableGuiBase resolveDefault() {
        return new WebTableGuiBase(resolveAssetsDir());
    }

    public static String resolveAssetsDir() {
        final String override = System.getProperty("forge.webtable.assetsDir");
        if (override != null && !override.isBlank()) {
            return Paths.get(override).toAbsolutePath().normalize().toString();
        }
        // Running from repo: forge-webtable -> ../forge-gui/
        Path cwd = Paths.get("").toAbsolutePath().normalize();
        for (int i = 0; i < 6; i++) {
            final Path candidate = cwd.resolve("forge-gui");
            if (Files.isDirectory(candidate.resolve("res").resolve("cardsfolder"))) {
                return candidate.toString();
            }
            if (cwd.getParent() == null) {
                break;
            }
            cwd = cwd.getParent();
        }
        // Fallback relative (matches GuiDesktop git builds)
        return Paths.get("..", "forge-gui").toAbsolutePath().normalize().toString();
    }

    private static String ensureTrailingSep(final String dir) {
        if (dir.endsWith("/") || dir.endsWith(File.separator)) {
            return dir;
        }
        return dir + File.separator;
    }

    public PromptBridge getAppPromptBridge() {
        return appPromptBridge;
    }

    public WebTableGuiGame getActiveGuiGame() {
        return activeGuiGame;
    }

    public void setActiveGuiGame(final WebTableGuiGame gui) {
        this.activeGuiGame = gui;
    }

    public HostedMatch getLastMatch() {
        return lastMatch;
    }

    @Override
    public boolean isRunningOnDesktop() {
        return true;
    }

    @Override
    public boolean isLibgdxPort() {
        return false;
    }

    @Override
    public String getCurrentVersion() {
        return "webtable";
    }

    @Override
    public void invokeInEdtNow(final Runnable runnable) {
        if (isGuiThread()) {
            runnable.run();
        } else {
            invokeInEdtAndWait(runnable);
        }
    }

    @Override
    public void invokeInEdtLater(final Runnable runnable) {
        uiExecutor.execute(runnable);
    }

    @Override
    public void invokeInEdtAndWait(final Runnable proc) {
        if (isGuiThread()) {
            proc.run();
            return;
        }
        try {
            uiExecutor.submit(proc).get();
        } catch (final Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void runBackgroundTask(final String message, final Runnable task) {
        final Thread t = new Thread(task, "WebTable-BG");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public boolean isGuiThread() {
        return Thread.currentThread() == uiThread;
    }

    @Override
    public String getAssetsDir() {
        return assetsDir;
    }

    @Override
    public ImageFetcher getImageFetcher() {
        return null;
    }

    @Override
    public ISkinImage getSkinIcon(final FSkinProp skinProp) {
        return null;
    }

    @Override
    public ISkinImage getUnskinnedIcon(final String path) {
        return null;
    }

    @Override
    public ISkinImage getCardArt(final PaperCard card, final boolean backFace) {
        return null;
    }

    @Override
    public ISkinImage createLayeredImage(final PaperCard card, final FSkinProp background,
                                         final String overlayFilename, final float opacity) {
        return null;
    }

    @Override
    public void clearImageCache() {
    }

    @Override
    public String encodeSymbols(final String str, final boolean formatReminderText) {
        return str;
    }

    @Override
    public int getAvatarCount() {
        return 1;
    }

    @Override
    public int getSleevesCount() {
        return 1;
    }

    @Override
    public float getScreenScale() {
        return 1f;
    }

    @Override
    public void preventSystemSleep(final boolean preventSleep) {
    }

    @Override
    public void download(final GuiDownloadService service, final Consumer<Boolean> callback) {
        callback.accept(false);
    }

    @Override
    public void copyToClipboard(final String text) {
    }

    @Override
    public void browseToUrl(final String url) throws IOException, URISyntaxException {
    }

    @Override
    public void showCardList(final String title, final String message, final List<PaperCard> list) {
    }

    @Override
    public boolean showBoxedProduct(final String title, final String message, final List<PaperCard> list) {
        return false;
    }

    @Override
    public void showBugReportDialog(final String title, final String text, final boolean showExitAppBtn) {
        System.err.println("[WebTable] Bug report: " + title + "\n" + text);
    }

    @Override
    public void showImageDialog(final ISkinImage image, final String message, final String title) {
        System.err.println("[WebTable] " + title + ": " + message);
    }

    @Override
    public int showOptionDialog(final String message, final String title, final FSkinProp icon,
                                final List<String> options, final int defaultOption) {
        // App-level dialogs (player name, etc.) auto-respond unless a match GUI is live.
        final WebTableGuiGame gui = activeGuiGame;
        if (gui != null) {
            return gui.showOptionDialog(message, title, icon, options, defaultOption);
        }
        return appPromptBridge.askOption(message, title, options, defaultOption);
    }

    @Override
    public String showInputDialog(final String message, final String title, final FSkinProp icon,
                                  final String initialInput, final List<String> inputOptions, final boolean isNumeric) {
        final WebTableGuiGame gui = activeGuiGame;
        if (gui != null) {
            return gui.showInputDialog(message, title, icon, initialInput, inputOptions, isNumeric);
        }
        return appPromptBridge.askInput(message, title, initialInput, inputOptions, isNumeric);
    }

    @Override
    public String showFileDialog(final String title, final String defaultDir) {
        return null;
    }

    @Override
    public File getSaveFile(final File defaultFile) {
        return defaultFile;
    }

    @Override
    public <T> List<T> order(final String title, final String top, final int remainingObjectsMin,
                             final int remainingObjectsMax, final List<T> sourceChoices, final List<T> destChoices) {
        return destChoices != null ? new ArrayList<>(destChoices) : new ArrayList<>();
    }

    @Override
    public <T> List<T> getChoices(final String message, final int min, final int max,
                                  final Collection<T> choices, final Collection<T> selected,
                                  final FSerializableFunction<T, String> display) {
        final List<T> list = choices == null ? List.of() : new ArrayList<>(choices);
        return appPromptBridge.askChoices(message, min, max, list,
                o -> {
                    if (display == null) {
                        return String.valueOf(o);
                    }
                    @SuppressWarnings("unchecked")
                    final T typed = (T) o;
                    return display.apply(typed);
                });
    }

    @Override
    public PaperCard chooseCard(final String title, final String message, final List<PaperCard> list) {
        return list == null || list.isEmpty() ? null : list.get(0);
    }

    @Override
    public boolean isSupportedAudioFormat(final File file) {
        return false;
    }

    @Override
    public IAudioClip createAudioClip(final String filename) {
        return null;
    }

    @Override
    public IAudioMusic createAudioMusic(final String filename) {
        return null;
    }

    @Override
    public void startAltSoundSystem(final String filename, final boolean isSynchronized) {
    }

    @Override
    public void showSpellShop() {
    }

    @Override
    public void showBazaar() {
    }

    @Override
    public IGuiGame getNewGuiGame() {
        final WebTableGuiGame gui = new WebTableGuiGame(this);
        activeGuiGame = gui;
        return gui;
    }

    @Override
    public HostedMatch hostMatch() {
        lastMatch = new HostedMatch();
        return lastMatch;
    }

    @Override
    public UpnpServiceConfiguration getUpnpPlatformService() {
        return null;
    }

    @Override
    public boolean hasNetGame() {
        return false;
    }

    public void shutdown() {
        uiExecutor.shutdownNow();
    }
}
