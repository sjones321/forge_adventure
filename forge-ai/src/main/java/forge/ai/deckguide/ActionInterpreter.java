package forge.ai.deckguide;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses THEN actions for Prototype 1 mulligan / bottom / land-drop advice.
 */
public final class ActionInterpreter {
    private static final Pattern KEEP_RX = Pattern.compile(
            "^(?:keep|you can keep|always keep)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern MULL_RX = Pattern.compile(
            "^(?:mulligan|ship it|throw it back)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern BOTTOM_RX = Pattern.compile(
            "(?i)\\bbottom\\b(?:\\s+in\\s+this\\s+order)?\\s*:\\s*(.+)");
    private static final Pattern PLAY_LAND_RX = Pattern.compile(
            "(?i)^play\\s+(?:an?\\s+)?(?:untapped\\s+|tapped\\s+)?(.+)$");
    private static final Pattern NOT_AVOID_RX = Pattern.compile(
            "(?i),\\s*not\\s+(.+)$");

    private ActionInterpreter() {
    }

    public enum MulliganVerdict {
        KEEP,
        MULLIGAN
    }

    /**
     * {@code KEEP} / {@code MULLIGAN} when the action clearly says so; otherwise {@code null}.
     * Ports the keep/mulligan recognition in Python {@code mulligan_verdict}.
     */
    public static MulliganVerdict mulliganVerdict(String action) {
        if (action == null || action.isBlank()) {
            return null;
        }
        String act = action.strip();
        if (KEEP_RX.matcher(act).find()) {
            return MulliganVerdict.KEEP;
        }
        if (MULL_RX.matcher(act).find()) {
            return MulliganVerdict.MULLIGAN;
        }
        return null;
    }

    /**
     * Ordered bottom priorities: named cards plus phrases such as {@code fifth land}.
     */
    public static final class BottomPlan {
        private final List<String> orderedNames;
        private final List<String> priorityPhrases;
        private final List<String> keepHints;
        private final String raw;

        public BottomPlan(List<String> orderedNames, List<String> priorityPhrases,
                List<String> keepHints, String raw) {
            this.orderedNames = List.copyOf(orderedNames);
            this.priorityPhrases = List.copyOf(priorityPhrases);
            this.keepHints = List.copyOf(keepHints);
            this.raw = raw;
        }

        public List<String> getOrderedNames() {
            return orderedNames;
        }

        public List<String> getPriorityPhrases() {
            return priorityPhrases;
        }

        public List<String> getKeepHints() {
            return keepHints;
        }

        public String getRaw() {
            return raw;
        }

        public boolean isEmpty() {
            return orderedNames.isEmpty() && priorityPhrases.isEmpty();
        }
    }

    /**
     * Parses T0-11-style actions:
     * {@code bottom in this order: Windreader Sphinx, Treasure Cruise, ..., a fifth land.
     * Keep cheap digs, flash creatures, Geist of Saint Thalia and one counter.}
     */
    public static BottomPlan parseBottom(String action) {
        if (action == null) {
            return null;
        }
        Matcher m = BOTTOM_RX.matcher(action.strip());
        if (!m.find()) {
            return null;
        }
        String rest = m.group(1).strip();
        String keepPart = null;
        Matcher keep = Pattern.compile("(?i)\\.\\s*Keep\\s+(.+)$").matcher(rest);
        if (keep.find()) {
            keepPart = keep.group(1).strip().replaceAll("\\.$", "");
            rest = rest.substring(0, keep.start()).strip();
        }
        rest = rest.replaceAll("\\.$", "").strip();

        List<String> names = new ArrayList<>();
        List<String> phrases = new ArrayList<>();
        for (String part : splitList(rest)) {
            String p = part.strip().replaceAll("^an?\\s+", "");
            if (p.isEmpty()) {
                continue;
            }
            if (isPriorityPhrase(p)) {
                phrases.add(p);
            } else {
                names.add(p);
            }
        }
        List<String> keepHints = new ArrayList<>();
        if (keepPart != null) {
            keepHints.addAll(splitList(keepPart));
        }
        return new BottomPlan(names, phrases, keepHints, action);
    }

    private static boolean isPriorityPhrase(String p) {
        String low = p.toLowerCase(Locale.ROOT);
        return low.matches("(?:a |the )?(?:\\w+ )?(?:land|fifth land|second reducer|extra land).*")
                || low.contains("land") && !Character.isUpperCase(p.charAt(0));
    }

    /**
     * Land-drop preference: preferred names, avoided names, and conditional preferences.
     */
    public static final class LandPreference {
        private final List<String> prefer;
        private final List<String> avoid;
        private final List<ConditionalPrefer> conditionals;
        private final boolean untappedPreferred;
        private final String raw;

        public LandPreference(List<String> prefer, List<String> avoid,
                List<ConditionalPrefer> conditionals, boolean untappedPreferred, String raw) {
            this.prefer = List.copyOf(prefer);
            this.avoid = List.copyOf(avoid);
            this.conditionals = List.copyOf(conditionals);
            this.untappedPreferred = untappedPreferred;
            this.raw = raw;
        }

        public List<String> getPrefer() {
            return prefer;
        }

        public List<String> getAvoid() {
            return avoid;
        }

        public List<ConditionalPrefer> getConditionals() {
            return conditionals;
        }

        public boolean isUntappedPreferred() {
            return untappedPreferred;
        }

        public String getRaw() {
            return raw;
        }
    }

    public static final class ConditionalPrefer {
        private final String name;
        private final String conditionText;

        public ConditionalPrefer(String name, String conditionText) {
            this.name = name;
            this.conditionText = conditionText;
        }

        public String getName() {
            return name;
        }

        public String getConditionText() {
            return conditionText;
        }
    }

    /**
     * Parses land actions such as:
     * <ul>
     *   <li>{@code play an untapped Island, not Rivendell, Fountainport or Reliquary Tower}</li>
     *   <li>{@code play Rivendell; ...}</li>
     *   <li>{@code play it: Island first, Rivendell if you control a legendary creature, ...}</li>
     * </ul>
     */
    public static LandPreference parseLand(String action) {
        if (action == null || action.isBlank()) {
            return null;
        }
        String act = action.strip();
        String low = act.toLowerCase(Locale.ROOT);
        if (!(low.startsWith("play ") || low.contains("play it:") || low.contains("island first")
                || low.contains("play your land"))) {
            return null;
        }

        boolean untapped = low.contains("untapped");
        List<String> prefer = new ArrayList<>();
        List<String> avoid = new ArrayList<>();
        List<ConditionalPrefer> conditionals = new ArrayList<>();

        // "..., not A, B or C"
        Matcher not = NOT_AVOID_RX.matcher(act);
        String head = act;
        if (not.find()) {
            head = act.substring(0, not.start()).strip();
            String avoidPart = not.group(1).strip().replaceAll("[;.].*$", "").strip();
            avoid.addAll(splitList(avoidPart));
        }

        // "play it: Island first, Rivendell if ..., Otawara after that, ..."
        Matcher chain = Pattern.compile("(?i)(?:play\\s+it:\\s*|:\\s*)(.+)$").matcher(act);
        if (low.contains("first") || low.contains(" after ") || Pattern.compile("(?i)\\bif\\b").matcher(act).find()
                && (low.contains("island") || low.contains("rivendell") || low.contains("play it"))) {
            String chainText = null;
            if (chain.find()) {
                chainText = chain.group(1) != null ? chain.group(1) : chain.group(2);
            }
            if (chainText == null && low.contains("first")) {
                int idx = low.indexOf("island first");
                if (idx >= 0) {
                    chainText = act.substring(idx);
                }
            }
            if (chainText != null) {
                parseLandChain(chainText.replaceAll("[;.].*$", ""), prefer, conditionals);
                return new LandPreference(prefer, avoid, conditionals, untapped, action);
            }
        }

        // "play an untapped Island" / "play Rivendell"
        Matcher play = PLAY_LAND_RX.matcher(head.split("[;.]")[0].strip());
        if (play.matches()) {
            String what = play.group(1).strip()
                    .replaceFirst("(?i)^untapped\\s+", "")
                    .replaceFirst("(?i)^tapped\\s+", "")
                    .strip();
            // strip trailing "you will..." etc already cut by NOT_AVOID
            what = what.replaceAll("(?i)\\s+you\\b.*$", "").strip();
            if (!what.isEmpty() && !what.equalsIgnoreCase("your land")
                    && !what.equalsIgnoreCase("it")
                    && !what.equalsIgnoreCase("a land")
                    && !what.equalsIgnoreCase("land")) {
                prefer.add(capitalizeLandName(what));
            }
        }

        if (prefer.isEmpty() && avoid.isEmpty() && conditionals.isEmpty()
                && !low.matches("(?i).*play your land.*")) {
            // Still a land action (e.g. "play your land and pass") with no named preference
            return new LandPreference(prefer, avoid, conditionals, untapped, action);
        }
        if (prefer.isEmpty() && avoid.isEmpty() && conditionals.isEmpty()) {
            return new LandPreference(prefer, avoid, conditionals, untapped, action);
        }
        return new LandPreference(prefer, avoid, conditionals, untapped, action);
    }

    private static void parseLandChain(String chain, List<String> prefer,
            List<ConditionalPrefer> conditionals) {
        // Comma-separated priorities; keep "A or B only when ..." intact (do not split on or first).
        String[] parts = chain.split(",\\s*(?:and\\s+)?");
        for (String part : parts) {
            String p = part.strip()
                    .replaceFirst("(?i)\\s+first$", "")
                    .replaceFirst("(?i)^and\\s+", "")
                    .strip();
            if (p.isEmpty()) {
                continue;
            }
            // "Fountainport or Reliquary Tower only when ..."
            Matcher only = Pattern.compile("(?i)^(.+?)\\s+only\\s+when\\s+(.+)$").matcher(p);
            if (only.matches()) {
                for (String n : splitList(only.group(1))) {
                    conditionals.add(new ConditionalPrefer(n.strip(), "only when " + only.group(2).strip()));
                }
                continue;
            }
            Matcher iff = Pattern.compile("(?i)^(.+?)\\s+if\\s+(.+)$").matcher(p);
            if (iff.matches()) {
                conditionals.add(new ConditionalPrefer(iff.group(1).strip(), iff.group(2).strip()));
                continue;
            }
            Matcher after = Pattern.compile("(?i)^(.+?)\\s+after\\s+that$").matcher(p);
            if (after.matches()) {
                prefer.add(after.group(1).strip());
                continue;
            }
            // plain name or "A or B"
            if (p.toLowerCase(Locale.ROOT).contains(" or ")) {
                for (String n : splitList(p)) {
                    prefer.add(n.strip());
                }
            } else {
                prefer.add(p);
            }
        }
    }

    private static List<String> splitList(String text) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return out;
        }
        // Protect "N or more/fewer/less" and braced mana so card lists split cleanly.
        String masked = text.replaceAll("(?i)(\\d+|\\w+)\\s+or\\s+(more|fewer|less)", "$1\u0002or\u0002$2");
        String[] parts = masked.split(",\\s*or\\s+|,\\s*|\\s+or\\s+|\\s+and\\s+");
        for (String p : parts) {
            String t = p.replace("\u0002or\u0002", " or ").strip().replaceAll("\\.$", "");
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return out;
    }

    private static String capitalizeLandName(String what) {
        // "untapped Island" already stripped; keep multi-word names as given
        return what.strip();
    }

    /**
     * Best-effort typed interpretation of a THEN action for Prototype 1.
     */
    public static InterpretedAction interpret(String action) {
        MulliganVerdict v = mulliganVerdict(action);
        if (v != null) {
            return InterpretedAction.mulligan(v, action);
        }
        BottomPlan bottom = parseBottom(action);
        if (bottom != null && !bottom.isEmpty()) {
            return InterpretedAction.bottom(bottom);
        }
        LandPreference land = parseLand(action);
        if (land != null) {
            return InterpretedAction.land(land);
        }
        return InterpretedAction.other(action);
    }

    public enum ActionKind {
        MULLIGAN,
        BOTTOM,
        LAND,
        OTHER
    }

    public static final class InterpretedAction {
        private final ActionKind kind;
        private final MulliganVerdict verdict;
        private final BottomPlan bottom;
        private final LandPreference land;
        private final String raw;

        private InterpretedAction(ActionKind kind, MulliganVerdict verdict, BottomPlan bottom,
                LandPreference land, String raw) {
            this.kind = kind;
            this.verdict = verdict;
            this.bottom = bottom;
            this.land = land;
            this.raw = raw;
        }

        static InterpretedAction mulligan(MulliganVerdict v, String raw) {
            return new InterpretedAction(ActionKind.MULLIGAN, v, null, null, raw);
        }

        static InterpretedAction bottom(BottomPlan b) {
            return new InterpretedAction(ActionKind.BOTTOM, null, b, null, b.getRaw());
        }

        static InterpretedAction land(LandPreference l) {
            return new InterpretedAction(ActionKind.LAND, null, null, l, l.getRaw());
        }

        static InterpretedAction other(String raw) {
            return new InterpretedAction(ActionKind.OTHER, null, null, null, raw);
        }

        public ActionKind getKind() {
            return kind;
        }

        public MulliganVerdict getVerdict() {
            return verdict;
        }

        public BottomPlan getBottom() {
            return bottom;
        }

        public LandPreference getLand() {
            return land;
        }

        public String getRaw() {
            return raw;
        }
    }
}
