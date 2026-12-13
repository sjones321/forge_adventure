package forge.view;

import forge.game.GameType;
import forge.gamemodes.net.coop.CoopPorts;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * CLI / programmatic configuration for the dedicated headless Forge duel server.
 *
 * <p>Seat layout uses {@code type[:team]} entries where {@code type} is {@code human}
 * or {@code ai}. Teams default to FFA (seat index) when omitted.
 */
public final class DedicatedServerConfig {

    public enum SeatKind { HUMAN, AI }

    public static final class SeatSpec {
        public final SeatKind kind;
        public final int team;
        public final boolean teamExplicit;

        public SeatSpec(final SeatKind kind, final int team, final boolean teamExplicit) {
            this.kind = kind;
            this.team = team;
            this.teamExplicit = teamExplicit;
        }
    }

    private String bindAddress = "0.0.0.0";
    private int port = CoopPorts.GAME_PORT;
    /** Lazily resolved — avoid touching {@link GameType} during {@code --help} before Localizer is ready. */
    private String formatName = "Commander";
    private final List<SeatSpec> seats = new ArrayList<>();
    private final List<Path> aiDeckPaths = new ArrayList<>();
    private boolean autoStart = true;
    private boolean bandwidthLogging = false;
    private boolean helpOnly = false;

    public String bindAddress() { return bindAddress; }
    public int port() { return port; }
    public GameType format() { return parseFormat(formatName); }
    public List<SeatSpec> seats() { return seats; }
    public List<Path> aiDeckPaths() { return aiDeckPaths; }
    public boolean autoStart() { return autoStart; }
    public boolean bandwidthLogging() { return bandwidthLogging; }
    public boolean helpOnly() { return helpOnly; }

    public DedicatedServerConfig bindAddress(final String bind) {
        this.bindAddress = bind == null || bind.isBlank() ? "0.0.0.0" : bind.trim();
        return this;
    }

    public DedicatedServerConfig port(final int port) {
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port out of range: " + port);
        }
        this.port = port;
        return this;
    }

    public DedicatedServerConfig format(final GameType format) {
        this.formatName = format == null ? "Commander" : format.name();
        return this;
    }

    public DedicatedServerConfig formatName(final String formatName) {
        this.formatName = formatName == null || formatName.isBlank() ? "Commander" : formatName.trim();
        return this;
    }

    public DedicatedServerConfig autoStart(final boolean autoStart) {
        this.autoStart = autoStart;
        return this;
    }

    public DedicatedServerConfig bandwidthLogging(final boolean bandwidthLogging) {
        this.bandwidthLogging = bandwidthLogging;
        return this;
    }

    public DedicatedServerConfig helpOnly(final boolean helpOnly) {
        this.helpOnly = helpOnly;
        return this;
    }

    public DedicatedServerConfig addAiDeck(final Path path) {
        if (path != null) {
            aiDeckPaths.add(path);
        }
        return this;
    }

    /** Default 1v1: two remote human seats, FFA teams. */
    public DedicatedServerConfig defaultTwoHumanSeats() {
        seats.clear();
        seats.add(new SeatSpec(SeatKind.HUMAN, 0, false));
        seats.add(new SeatSpec(SeatKind.HUMAN, 1, false));
        return this;
    }

    public DedicatedServerConfig seatsFromSpec(final String spec) {
        seats.clear();
        if (spec == null || spec.isBlank()) {
            return defaultTwoHumanSeats();
        }
        final String[] parts = spec.split(",");
        for (int i = 0; i < parts.length; i++) {
            seats.add(parseSeat(parts[i].trim(), i));
        }
        if (seats.size() < 2 || seats.size() > 4) {
            throw new IllegalArgumentException(
                    "Phase 1 supports 2–4 seats, got " + seats.size() + " from: " + spec);
        }
        int humans = 0;
        for (final SeatSpec seat : seats) {
            if (seat.kind == SeatKind.HUMAN) {
                humans++;
            }
        }
        if (humans < 1) {
            throw new IllegalArgumentException("At least one human seat is required: " + spec);
        }
        return this;
    }

    private static SeatSpec parseSeat(final String raw, final int index) {
        if (raw.isEmpty()) {
            throw new IllegalArgumentException("Empty seat entry at index " + index);
        }
        final String[] bits = raw.split(":", 2);
        final SeatKind kind = parseKind(bits[0].trim());
        if (bits.length == 1 || bits[1].isBlank()) {
            return new SeatSpec(kind, index, false);
        }
        final int team = Integer.parseInt(bits[1].trim());
        return new SeatSpec(kind, team, true);
    }

    private static SeatKind parseKind(final String raw) {
        final String key = raw.toLowerCase(Locale.ROOT);
        return switch (key) {
            case "human", "h", "remote" -> SeatKind.HUMAN;
            case "ai", "computer", "cpu" -> SeatKind.AI;
            default -> throw new IllegalArgumentException(
                    "Unknown seat type '" + raw + "' (expected human or ai)");
        };
    }

    public static DedicatedServerConfig parse(final String[] args) {
        final DedicatedServerConfig config = new DedicatedServerConfig().defaultTwoHumanSeats();
        // args[0] is "server"; remaining tokens are flags.
        for (int i = 1; i < args.length; i++) {
            final String arg = args[i];
            switch (arg) {
                case "--help", "-h", "help" -> config.helpOnly(true);
                case "--bind", "-b" -> config.bindAddress(requireValue(args, ++i, arg));
                case "--port", "-p" -> config.port(Integer.parseInt(requireValue(args, ++i, arg)));
                case "--format", "-f" -> config.formatName(requireValue(args, ++i, arg));
                case "--seats", "-s" -> config.seatsFromSpec(requireValue(args, ++i, arg));
                case "--ai-deck" -> config.addAiDeck(Path.of(requireValue(args, ++i, arg)));
                case "--auto-start" -> config.autoStart(true);
                case "--no-auto-start" -> config.autoStart(false);
                case "--bandwidth-log" -> config.bandwidthLogging(true);
                default -> throw new IllegalArgumentException("Unknown server argument: " + arg);
            }
        }
        return config;
    }

    private static String requireValue(final String[] args, final int index, final String flag) {
        if (index >= args.length) {
            throw new IllegalArgumentException(flag + " requires a value");
        }
        return args[index];
    }

    private static GameType parseFormat(final String raw) {
        final String key = raw.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        return switch (key) {
            case "commander", "edh" -> GameType.Commander;
            case "constructed", "standard", "legacy", "modern", "vintage" -> GameType.Constructed;
            case "oathbreaker" -> GameType.Oathbreaker;
            case "tinyleaders", "tiny_leaders", "tiny-leaders" -> GameType.TinyLeaders;
            case "brawl" -> GameType.Brawl;
            default -> {
                try {
                    yield GameType.valueOf(raw.trim());
                } catch (final IllegalArgumentException ex) {
                    throw new IllegalArgumentException("Unknown format: " + raw);
                }
            }
        };
    }

    public static String usage() {
        return """
                Dedicated server mode.

                Usage:
                  java -jar <forge-desktop-jar> server [options]

                Options:
                  --bind <addr>           Bind address (default 0.0.0.0)
                  --port <port>           TCP port (default 36743)
                  --format <name>         Commander (default), Constructed, Oathbreaker, TinyLeaders, Brawl
                  --seats <spec>          Comma list of human|ai[:team] (default human,human). 2–4 seats.
                                          Examples: human,human | human:0,human:0,human:1,human:1 | human,ai
                  --ai-deck <path>        .dck path for the next AI seat (repeatable)
                  --auto-start            Start when all human seats are connected, decked, and ready (default)
                  --no-auto-start         Keep waiting; call start from API/tests only
                  --bandwidth-log         Enable Forge NET_BANDWIDTH_LOGGING
                  --help                  Show this help and exit

                Sync / logging JVM flags:
                  -Dforge.useDeltaSync=false|true   Full-state (default for dedicated) or delta sync
                  -Dforge.deltasync=false|true      Legacy alias for forge.useDeltaSync
                  -Dforge.net.bandwidthLogging=true Same as --bandwidth-log

                Both human players Join with BattlefieldPrototype (or stock Join) as pure remote clients.
                Card art stays client-local; the server never transfers art.
                """;
    }

}
