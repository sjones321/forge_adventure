package forge.view;

import forge.GuiDesktop;
import forge.gamemodes.match.HostedMatch;
import forge.gui.interfaces.IGuiGame;
import forge.localinstance.skin.FSkinProp;
import forge.localinstance.skin.ISkinImage;

import java.util.List;

/**
 * Headless {@link GuiDesktop} for the dedicated duel server.
 *
 * <p>No local match UI is ever issued ({@link #getNewGuiGame()} returns {@code null});
 * every human seat is a remote Join client served by {@code RemoteClientGuiGame}.
 * {@link #hostMatch()} returns a plain {@link HostedMatch} without the Swing
 * {@code Singletons} control path used by interactive desktop hosting.
 */
public final class DedicatedServerGui extends GuiDesktop {

    private volatile HostedMatch lastMatch;

    @Override
    public HostedMatch hostMatch() {
        lastMatch = new HostedMatch();
        return lastMatch;
    }

    public HostedMatch getLastMatch() {
        return lastMatch;
    }

    @Override
    public IGuiGame getNewGuiGame() {
        // Dedicated seats are never LOCAL — refuse any accidental local Match UI.
        return null;
    }

    @Override
    public void showSpellShop() { }

    @Override
    public void showBazaar() { }

    // Force console-safe dialogs even under Xvfb (isHeadless() may be false in CI).

    @Override
    public int showOptionDialog(final String message, final String title,
                                final FSkinProp icon, final List<String> options,
                                final int defaultOption) {
        System.out.println("[DedicatedServer] dialog dismissed: " + title + " — " + message);
        return -1;
    }

    @Override
    public void showImageDialog(final ISkinImage image, final String message, final String title) {
        System.out.println("[DedicatedServer] image dialog: " + title + " — " + message);
    }

    @Override
    public String showInputDialog(final String message, final String title,
                                  final FSkinProp icon, final String initialInput,
                                  final List<String> inputOptions, final boolean isNumeric) {
        if (initialInput != null) {
            return initialInput;
        }
        if (inputOptions != null && !inputOptions.isEmpty()) {
            return inputOptions.get(0);
        }
        return isNumeric ? "0" : "";
    }

    @Override
    public String showFileDialog(final String title, final String defaultDir) {
        return null;
    }

    @Override
    public void showBugReportDialog(final String title, final String text, final boolean showExitAppBtn) {
        System.err.println("[DedicatedServer] Bug report — " + title + ":");
        System.err.println(text);
    }

    @Override
    public forge.sound.IAudioClip createAudioClip(final String filename) {
        return null;
    }

    @Override
    public forge.sound.IAudioMusic createAudioMusic(final String filename) {
        return null;
    }

    @Override
    public void startAltSoundSystem(final String filename, final boolean isSynchronized) { }
}
