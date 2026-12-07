package forge.gamemodes.net;

import forge.game.GameView;
import forge.game.phase.PhaseType;
import forge.game.player.PlayerView;
import forge.localinstance.properties.ForgeConstants;
import forge.util.IHasForgeLog;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Stall/desync diagnostics for DeltaSync: a ring buffer of recent sync messages
 * and timestamped dump files under {@link ForgeConstants#NETWORK_LOGS_DIR}
 * (Forge user networklogs — never the adventure save dir).
 */
public final class DeltaSyncDiagnostics implements IHasForgeLog {

    public static final int RING_CAPACITY = 50;
    /** No applyDelta/setGameView progress while waiting or able to act. */
    public static final long STALL_TIMEOUT_MS = 8_000L;
    public static final int MAX_RESYNC_ATTEMPTS = 5;
    public static final long RESYNC_BACKOFF_BASE_MS = 750L;
    public static final long RESYNC_BACKOFF_CAP_MS = 8_000L;

    private static final DateTimeFormatter FILE_TS =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").withZone(ZoneOffset.UTC);

    public enum SyncMsgType {
        APPLY_DELTA,
        SET_GAME_VIEW,
        CHECKSUM_OK,
        CHECKSUM_MISMATCH,
        RESYNC_REQUEST,
        RESYNC_SERVED,
        STALL
    }

    public static final class SyncMessage {
        public final long wallClockMs;
        public final SyncMsgType type;
        public final long seq;
        public final Integer checksum;
        public final Integer clientChecksum;
        public final int turn;
        public final String phase;
        public final String priorityHolder;
        public final String pendingPrompt;
        public final String note;

        SyncMessage(long wallClockMs, SyncMsgType type, long seq, Integer checksum, Integer clientChecksum,
                    int turn, String phase, String priorityHolder, String pendingPrompt, String note) {
            this.wallClockMs = wallClockMs;
            this.type = type;
            this.seq = seq;
            this.checksum = checksum;
            this.clientChecksum = clientChecksum;
            this.turn = turn;
            this.phase = phase;
            this.priorityHolder = priorityHolder;
            this.pendingPrompt = pendingPrompt;
            this.note = note;
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder(160);
            sb.append(Instant.ofEpochMilli(wallClockMs)).append(' ')
                    .append(type).append(" seq=").append(seq);
            if (checksum != null) {
                sb.append(" checksum=").append(checksum);
            }
            if (clientChecksum != null) {
                sb.append(" clientChecksum=").append(clientChecksum);
            }
            sb.append(" turn=").append(turn)
                    .append(" phase=").append(phase)
                    .append(" priority=").append(priorityHolder)
                    .append(" prompt=").append(pendingPrompt);
            if (note != null && !note.isEmpty()) {
                sb.append(" note=").append(note);
            }
            return sb.toString();
        }
    }

    private final String role;
    private final Object ringLock = new Object();
    private final SyncMessage[] ring = new SyncMessage[RING_CAPACITY];
    private int ringNext;
    private int ringCount;

    private final AtomicLong lastProgressMs = new AtomicLong(System.currentTimeMillis());
    private final AtomicInteger resyncAttempts = new AtomicInteger();
    private final AtomicLong lastResyncRequestMs = new AtomicLong(0L);
    private final AtomicBoolean capDumpWritten = new AtomicBoolean(false);
    private volatile boolean resyncInFlight;
    private volatile String lastPrompt = "";
    private volatile Path logDirOverride;

    public DeltaSyncDiagnostics(String role) {
        this.role = role == null ? "unknown" : role;
    }

    /** Tests only: redirect dump files away from the real user networklogs dir. */
    public void setLogDirOverride(Path dir) {
        this.logDirOverride = dir;
    }

    public Path getLogDir() {
        Path override = logDirOverride;
        if (override != null) {
            return override;
        }
        return Path.of(ForgeConstants.NETWORK_LOGS_DIR);
    }

    public void notePrompt(String prompt) {
        lastPrompt = prompt == null ? "" : prompt;
    }

    public String getLastPrompt() {
        return lastPrompt;
    }

    public void noteProgress() {
        lastProgressMs.set(System.currentTimeMillis());
    }

    public long getLastProgressMs() {
        return lastProgressMs.get();
    }

    public boolean isResyncInFlight() {
        return resyncInFlight;
    }

    public void setResyncInFlight(boolean inFlight) {
        resyncInFlight = inFlight;
    }

    /** Full snapshot applied successfully — clear in-flight and reset the attempt budget. */
    public void noteResyncRecovered() {
        resyncInFlight = false;
        resyncAttempts.set(0);
        capDumpWritten.set(false);
    }

    public int getResyncAttempts() {
        return resyncAttempts.get();
    }

    /**
     * @return true if a new resync request should be sent (respects backoff + cap)
     */
    public boolean tryBeginResyncRequest(String reason) {
        long now = System.currentTimeMillis();
        int attempt = resyncAttempts.get();
        if (attempt >= MAX_RESYNC_ATTEMPTS) {
            record(SyncMsgType.RESYNC_REQUEST, -1L, null, null, null,
                    "BLOCKED cap=" + MAX_RESYNC_ATTEMPTS + " reason=" + reason);
            // Cap dump once — stall/frame loops must not rewrite the file every tick.
            if (capDumpWritten.compareAndSet(false, true)) {
                netLog.error("[DeltaSync] Resync loop cap reached ({} attempts). Dumping diagnostics.",
                        MAX_RESYNC_ATTEMPTS);
                dump("resync-cap", null, null, reason);
            }
            return false;
        }
        long backoff = Math.min(RESYNC_BACKOFF_CAP_MS,
                RESYNC_BACKOFF_BASE_MS * (1L << Math.min(attempt, 4)));
        long last = lastResyncRequestMs.get();
        if (resyncInFlight && now - last < backoff) {
            return false;
        }
        if (now - last < backoff && attempt > 0) {
            return false;
        }
        resyncAttempts.incrementAndGet();
        lastResyncRequestMs.set(now);
        resyncInFlight = true;
        record(SyncMsgType.RESYNC_REQUEST, -1L, null, null, null,
                "attempt=" + (attempt + 1) + " reason=" + reason);
        return true;
    }

    public void noteResyncServed(long seq) {
        record(SyncMsgType.RESYNC_SERVED, seq, null, null, null, "host-served-full-state");
        noteProgress();
    }

    public void recordDelta(long seq, Integer checksum, GameView view, String note) {
        record(SyncMsgType.APPLY_DELTA, seq, checksum, null, view, note);
        noteProgress();
    }

    public void recordSetGameView(long seq, GameView view, String note) {
        record(SyncMsgType.SET_GAME_VIEW, seq, null, null, view, note);
        noteProgress();
        noteResyncRecovered();
    }

    public void recordChecksumOk(long seq, int checksum, GameView view) {
        record(SyncMsgType.CHECKSUM_OK, seq, checksum, null, view, null);
    }

    public void recordChecksumMismatch(long seq, int serverChecksum, int clientChecksum, GameView view) {
        record(SyncMsgType.CHECKSUM_MISMATCH, seq, serverChecksum, clientChecksum, view, null);
    }

    public void recordStall(GameView view, String note) {
        record(SyncMsgType.STALL, -1L, null, null, view, note);
    }

    private void record(SyncMsgType type, long seq, Integer checksum, Integer clientChecksum,
                        GameView view, String note) {
        int turn = -1;
        String phase = "?";
        String priority = "?";
        if (view != null) {
            turn = view.getTurn();
            PhaseType p = view.getPhase();
            phase = p != null ? p.name() : "null";
            PlayerView active = view.getPlayerTurn();
            priority = active != null ? active.getName() + "#" + active.getId() : "none";
        }
        SyncMessage msg = new SyncMessage(System.currentTimeMillis(), type, seq, checksum, clientChecksum,
                turn, phase, priority, lastPrompt, note);
        synchronized (ringLock) {
            ring[ringNext] = msg;
            ringNext = (ringNext + 1) % RING_CAPACITY;
            if (ringCount < RING_CAPACITY) {
                ringCount++;
            }
        }
    }

    public List<SyncMessage> snapshotRing() {
        synchronized (ringLock) {
            List<SyncMessage> out = new ArrayList<>(ringCount);
            int start = ringCount < RING_CAPACITY ? 0 : ringNext;
            for (int i = 0; i < ringCount; i++) {
                out.add(ring[(start + i) % RING_CAPACITY]);
            }
            return out;
        }
    }

    /**
     * Write a timestamped diagnostic dump and log its path to the console / network log.
     * @return absolute path of the dump file, or null on failure
     */
    public Path dump(String kind, Integer serverChecksum, Integer clientChecksum, String detail) {
        Path dir = getLogDir();
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            netLog.error(e, "[DeltaSync] Cannot create diagnostics dir {}", dir);
            return null;
        }
        String safeKind = kind == null ? "event" : kind.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]+", "-");
        String name = "deltasync-" + role + "-" + safeKind + "-" + FILE_TS.format(Instant.now()) + ".log";
        Path file = dir.resolve(name);
        List<SyncMessage> messages = snapshotRing();
        try (BufferedWriter w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write("DeltaSync diagnostics dump");
            w.newLine();
            w.write("role=" + role);
            w.newLine();
            w.write("kind=" + kind);
            w.newLine();
            w.write("writtenAt=" + Instant.now());
            w.newLine();
            if (detail != null) {
                w.write("detail=" + detail);
                w.newLine();
            }
            if (serverChecksum != null) {
                w.write("serverChecksum=" + serverChecksum);
                w.newLine();
            }
            if (clientChecksum != null) {
                w.write("clientChecksum=" + clientChecksum);
                w.newLine();
            }
            w.write("resyncAttempts=" + resyncAttempts.get());
            w.newLine();
            w.write("resyncInFlight=" + resyncInFlight);
            w.newLine();
            w.write("lastProgressAgeMs=" + (System.currentTimeMillis() - lastProgressMs.get()));
            w.newLine();
            w.write("pendingPrompt=" + lastPrompt);
            w.newLine();
            w.write("--- ring buffer (oldest first, max " + RING_CAPACITY + ") ---");
            w.newLine();
            for (SyncMessage msg : messages) {
                w.write(msg.toString());
                w.newLine();
            }
        } catch (IOException e) {
            netLog.error(e, "[DeltaSync] Failed writing diagnostics to {}", file);
            return null;
        }
        String absolute = file.toAbsolutePath().normalize().toString();
        netLog.error("[DeltaSync] Wrote diagnostics dump: {}", absolute);
        System.out.println("[DeltaSync] Wrote diagnostics dump: " + absolute);
        return file;
    }

    /**
     * True when no sync progress for {@link #STALL_TIMEOUT_MS} and the caller
     * believes the local seat is waiting on the host or should be able to act.
     */
    public boolean isStalled(long nowMs) {
        return nowMs - lastProgressMs.get() >= STALL_TIMEOUT_MS;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof DeltaSyncDiagnostics d && Objects.equals(role, d.role);
    }

    @Override
    public int hashCode() {
        return Objects.hash(role);
    }
}
