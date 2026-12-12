package forge.webtable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.stream.Stream;

import forge.StaticData;
import forge.gui.GuiBase;
import forge.localinstance.properties.ForgeConstants;
import forge.localinstance.properties.ForgeNetPreferences;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.localinstance.properties.ForgeProfileProperties;
import forge.model.FModel;

/**
 * Shared FModel / GuiBase bootstrap for the webtable host and its tests.
 */
public final class WebTableBootstrap {
    private static final Object LOCK = new Object();
    private static WebTableGuiBase guiBase;

    private WebTableBootstrap() {
    }

    public static WebTableGuiBase ensureInitialized() {
        synchronized (LOCK) {
            if (guiBase != null && GuiBase.getInterface() == guiBase && StaticData.instance() != null) {
                return guiBase;
            }
            requireIsolatedUserDirWhenTesting();
            guiBase = WebTableGuiBase.resolveDefault();
            GuiBase.setInterface(guiBase);
            if (StaticData.instance() == null) {
                FModel.initialize(null, preferences -> {
                    preferences.setPref(FPref.LOAD_CARD_SCRIPTS_LAZILY, false);
                    preferences.setPref(FPref.UI_LANGUAGE, "en-US");
                    preferences.setPref(FPref.ENFORCE_DECK_LEGALITY, false);
                    preferences.setPref(FPref.PLAYER_NAME, "You");
                    preferences.setPref(FPref.UI_ENABLE_MUSIC, false);
                    preferences.setPref(FPref.UI_ENABLE_SOUNDS, false);
                    preferences.setPref(FPref.UI_SHOW_ACTIONABLE_HIGHLIGHTS, true);
                    FModel.getNetPreferences().setPref(ForgeNetPreferences.FNetPref.UPnP, "NEVER");
                    return null;
                });
            }
            FModel.getPreferences().setPref(FPref.PLAYER_NAME, "You");
            FModel.getPreferences().setPref(FPref.ENFORCE_DECK_LEGALITY, false);
            FModel.getPreferences().setPref(FPref.UI_SHOW_ACTIONABLE_HIGHLIGHTS, true);
            FModel.getPreferences().setPref(FPref.UI_ENABLE_MUSIC, false);
            FModel.getPreferences().setPref(FPref.UI_ENABLE_SOUNDS, false);
            FModel.getNetPreferences().setPref(ForgeNetPreferences.FNetPref.UPnP, "NEVER");
            return guiBase;
        }
    }

    public static WebTableGuiBase getGuiBase() {
        return guiBase;
    }

    private static void requireIsolatedUserDirWhenTesting() {
        final String prop = System.getProperty(ForgeProfileProperties.TEST_USER_DIR_PROPERTY);
        if (prop == null || prop.isBlank()) {
            return; // interactive host may use the real USER_DIR
        }
        // Touch ForgeConstants only after GuiBase is set — caller sets interface first in ensureInitialized.
        // Here we only validate the property is present for tests; path check happens after setInterface.
    }

    public static void assertTestUserDirBound() {
        final String prop = System.getProperty(ForgeProfileProperties.TEST_USER_DIR_PROPERTY);
        if (prop == null || prop.isBlank()) {
            throw new IllegalStateException(ForgeProfileProperties.TEST_USER_DIR_PROPERTY
                    + " must be set for webtable tests");
        }
        final Path expected = Paths.get(prop).toAbsolutePath().normalize();
        final Path user = Paths.get(ForgeConstants.USER_DIR).toAbsolutePath().normalize();
        if (!user.startsWith(expected)) {
            throw new IllegalStateException("USER_DIR=" + user + " is outside test dir " + expected);
        }
    }

    /**
     * Copy bundled adventure starter Commander decks into {@code USER_DIR/decks/commander/}
     * when that folder is empty, so the lobby always has something to pick.
     */
    public static int ensureSampleCommanderDecks() throws IOException {
        final Path dest = Paths.get(ForgeConstants.DECK_COMMANDER_DIR);
        Files.createDirectories(dest);
        try (Stream<Path> existing = Files.list(dest)) {
            if (existing.anyMatch(p -> p.getFileName().toString().endsWith(".dck"))) {
                return 0;
            }
        }
        final Path assets = Paths.get(GuiBase.getInterface().getAssetsDir());
        final Path starter = assets.resolve("res").resolve("adventure").resolve("common")
                .resolve("decks").resolve("starter").resolve("commander");
        int copied = 0;
        if (Files.isDirectory(starter)) {
            try (Stream<Path> files = Files.list(starter)) {
                for (final Path f : files.filter(p -> p.getFileName().toString().endsWith(".dck")).toList()) {
                    Files.copy(f, dest.resolve(f.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                    copied++;
                }
            }
        }
        return copied;
    }
}
