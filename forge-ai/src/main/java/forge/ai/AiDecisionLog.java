package forge.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lightweight ring of recent AI decision lines for the Battlefield duel screen.
 * Disabled by default; {@link #setEnabled(boolean)} turns capture on for live play.
 */
public final class AiDecisionLog {
    private static final int CAPACITY = 80;
    private static volatile boolean enabled;
    private static final List<String> RECENT = new CopyOnWriteArrayList<>();
    private static final List<String> LATEST_TURN = new CopyOnWriteArrayList<>();
    private static volatile int latestTurnNumber = -1;

    private AiDecisionLog() {
    }

    public static void setEnabled(boolean on) {
        enabled = on;
        if (!on) {
            RECENT.clear();
            LATEST_TURN.clear();
            latestTurnNumber = -1;
        }
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void clear() {
        RECENT.clear();
        LATEST_TURN.clear();
        latestTurnNumber = -1;
    }

    public static void note(int turn, String line) {
        if (!enabled || line == null || line.isBlank()) {
            return;
        }
        if (turn != latestTurnNumber) {
            latestTurnNumber = turn;
            LATEST_TURN.clear();
        }
        String entry = line.trim();
        LATEST_TURN.add(entry);
        RECENT.add(entry);
        while (RECENT.size() > CAPACITY) {
            RECENT.remove(0);
        }
    }

    public static List<String> recent() {
        return Collections.unmodifiableList(new ArrayList<>(RECENT));
    }

    public static List<String> latestTurn() {
        return Collections.unmodifiableList(new ArrayList<>(LATEST_TURN));
    }

    public static int latestTurnNumber() {
        return latestTurnNumber;
    }
}
