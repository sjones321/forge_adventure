package forge.app;

import forge.ImageKeys;
import forge.localinstance.properties.ForgeConstants;
import forge.util.ImageUtil;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How Battlefield finds token art. Forge stores tokens under
 * {@code t:script|set|collector} filenames ({@code mh3/4_w_1_1_spirit_flying.jpg}),
 * not the printed name ({@code Spirit.fullborder.jpg}). Token copies of real cards
 * keep a {@code c:} image key and should use card scans.
 */
final class BattlefieldTokenArt {
    private static final Pattern COLLECTOR_PREFIX = Pattern.compile("^(\\d+[a-z]?)_(.+)$");
    private static final Set<String> COLOR_CODES = Set.of(
            "w", "u", "b", "r", "g", "c", "wu", "wb", "wr", "wg", "ub", "ur", "ug",
            "br", "bg", "rg", "wub", "wur", "wug", "wbr", "wbg", "wrg", "ubr", "ubg",
            "urg", "brg", "wubr", "wubg", "wurg", "wbrg", "ubrg", "wubrg",
            "colorless", "gold", "multicolor");
    private static final Set<String> KEYWORDS = Set.of(
            "flying", "vigilance", "haste", "trample", "lifelink", "deathtouch",
            "menace", "defender", "reach", "hexproof", "indestructible", "prowess",
            "first", "strike", "double", "shadow", "horsemanship", "absorb",
            "ward", "protection");

    private BattlefieldTokenArt() {
    }

    static boolean usesCardArt(String imageKey) {
        return imageKey != null && imageKey.startsWith(ImageKeys.CARD_PREFIX);
    }

    static boolean isTokenKey(String imageKey) {
        return imageKey != null && imageKey.startsWith(ImageKeys.TOKEN_PREFIX)
                && !ImageKeys.getTokenKey(ImageKeys.HIDDEN_CARD).equalsIgnoreCase(imageKey);
    }

    /**
     * Stems to look up in the token picture index (already scan-folded by the caller).
     * Order is exact Forge filenames first, then the printed name.
     */
    static List<String> lookupStems(String printedName, String imageKey) {
        LinkedHashSet<String> stems = new LinkedHashSet<>();
        KeyParts parts = parse(imageKey);
        if (parts != null && parts.script != null && !parts.script.isBlank()) {
            String script = foldStem(parts.script);
            stems.add(script);
            if (parts.set != null && !parts.set.isBlank()) {
                String set = parts.set.toLowerCase(Locale.ROOT);
                if (parts.collector != null && !parts.collector.isBlank()) {
                    String cn = parts.collector.toLowerCase(Locale.ROOT);
                    stems.add(script + "_" + set + "_" + cn);
                    stems.add(cn + "_" + script);
                    stems.add(set + "_" + cn + "_" + script);
                }
                stems.add(set + "_" + script);
            }
        }
        addPrinted(stems, printedName);
        return new ArrayList<>(stems);
    }

    /** Extra index keys for a token filename stem such as {@code 4_w_1_1_spirit_flying}. */
    static List<String> indexAliases(String stem) {
        if (stem == null || stem.isBlank()) return List.of();
        LinkedHashSet<String> aliases = new LinkedHashSet<>();
        String folded = foldStem(stem);
        aliases.add(folded);
        Matcher m = COLLECTOR_PREFIX.matcher(folded);
        if (m.matches()) aliases.add(m.group(2));
        int last = folded.lastIndexOf('_');
        if (last > 0) {
            String maybeSet = folded.substring(last + 1);
            if (maybeSet.length() >= 2 && maybeSet.length() <= 5 && maybeSet.chars().allMatch(Character::isLetterOrDigit)) {
                aliases.add(folded.substring(0, last));
            }
        }
        return new ArrayList<>(aliases);
    }

    /**
     * Relative path under the tokens cache, matching {@link forge.util.ImageFetcher}
     * when set and collector number are known.
     */
    static String destRelative(String printedName, String imageKey) {
        KeyParts parts = parse(imageKey);
        if (parts != null && parts.set != null && !parts.set.isBlank()
                && parts.collector != null && !parts.collector.isBlank()
                && parts.script != null && !parts.script.isBlank()) {
            return parts.set.toLowerCase(Locale.ROOT) + "/"
                    + parts.collector + "_" + parts.script.replace(' ', '_') + ".jpg";
        }
        String stem = ImageUtil.toMWSFilename(printedOf(printedName));
        if (stem == null || stem.isBlank()) stem = printedOf(printedName).replace('/', ' ');
        if (parts != null && parts.script != null && !parts.script.isBlank()
                && (stem == null || stem.isBlank() || "token".equalsIgnoreCase(stem))) {
            stem = parts.script.replace(' ', '_');
        }
        return stem + ".fullborder.jpg";
    }

    /** Direct Scryfall image URLs when set + collector number are on the Forge key. */
    static List<String> scryfallDirectUrls(String imageKey) {
        KeyParts parts = parse(imageKey);
        if (parts == null || parts.set == null || parts.set.isBlank()
                || parts.collector == null || parts.collector.isBlank()) {
            return List.of();
        }
        String set = parts.set.toLowerCase(Locale.ROOT);
        String face = parts.back ? "back" : "";
        LinkedHashSet<String> urls = new LinkedHashSet<>();
        String tokenSet = set.startsWith("t") ? set : "t" + set;
        urls.add(ForgeConstants.URL_PIC_SCRYFALL_DOWNLOAD
                + ImageUtil.getScryfallTokenDownloadUrl(parts.collector, tokenSet, "en", face));
        if (!tokenSet.equals(set)) {
            urls.add(ForgeConstants.URL_PIC_SCRYFALL_DOWNLOAD
                    + ImageUtil.getScryfallTokenDownloadUrl(parts.collector, set, "en", face));
        }
        return new ArrayList<>(urls);
    }

    /**
     * Scryfall search when the key has no set/collector. Uses script colors/P/T/type
     * when the name looks like {@code w_1_1_spirit_flying}.
     */
    static String scryfallSearchQuery(String printedName, String imageKey, String typeLine) {
        KeyParts parts = parse(imageKey);
        ScriptHint hint = hintFrom(parts == null ? null : parts.script, printedName, typeLine);
        StringBuilder q = new StringBuilder();
        if (hint.emblem) q.append("type:emblem");
        else q.append("(type:token or layout:token or layout:emblem)");
        if (hint.name != null && !hint.name.isBlank()) {
            q.append(" name:\"").append(hint.name.replace("\"", "")).append('"');
        }
        if (hint.type != null && !hint.type.isBlank()) {
            q.append(" t:").append(hint.type.toLowerCase(Locale.ROOT).replace(' ', '_'));
        }
        if (hint.power != null && hint.toughness != null) {
            q.append(" pow=").append(hint.power).append(" tou=").append(hint.toughness);
        }
        if (hint.colors != null && !hint.colors.isBlank() && !"c".equals(hint.colors)
                && !"colorless".equals(hint.colors)) {
            q.append(" c:").append(hint.colors);
        }
        for (String kw : hint.keywords) {
            q.append(" o:").append(kw);
        }
        return q.toString();
    }

    static String printedOf(String name) {
        if (name == null) return "";
        String text = name.trim();
        if (text.toLowerCase(Locale.ROOT).endsWith(" token")) {
            text = text.substring(0, text.length() - 6).trim();
        }
        return text;
    }

    static KeyParts parse(String imageKey) {
        if (imageKey == null || imageKey.isBlank()) return null;
        String key = imageKey;
        if (key.startsWith(ImageKeys.CARD_PREFIX)) {
            return new KeyParts(null, null, null, false, true);
        }
        if (!key.startsWith(ImageKeys.TOKEN_PREFIX)) return null;
        if (ImageKeys.getTokenKey(ImageKeys.HIDDEN_CARD).equalsIgnoreCase(key)) return null;
        boolean back = key.endsWith(ImageKeys.BACKFACE_POSTFIX);
        if (back) key = key.substring(0, key.length() - ImageKeys.BACKFACE_POSTFIX.length());
        String rest = key.substring(ImageKeys.TOKEN_PREFIX.length());
        String[] bits = rest.split("\\|");
        String script = bits[0].replace(' ', '_');
        String set = bits.length > 1 ? bits[1] : null;
        String cn = bits.length > 2 ? bits[2] : null;
        if (cn != null && cn.contains("|")) cn = cn.substring(0, cn.indexOf('|'));
        return new KeyParts(script, set, cn, back, false);
    }

    private static void addPrinted(Set<String> stems, String printedName) {
        String printed = printedOf(printedName);
        if (printed.isBlank()) return;
        stems.add(foldStem(printed));
        stems.add(foldStem(ImageUtil.toMWSFilename(printed)));
        stems.add(foldStem(printed.replace(' ', '_')));
    }

    private static String foldStem(String name) {
        if (name == null) return "";
        return name.toLowerCase(Locale.ROOT).replace('\u2019', '\'').replace('\u2018', '\'');
    }

    static ScriptHint hintFrom(String script, String printedName, String typeLine) {
        ScriptHint hint = new ScriptHint();
        String printed = printedOf(printedName);
        if (typeLine != null && !typeLine.isBlank()) {
            String lower = typeLine.toLowerCase(Locale.ROOT);
            hint.emblem = lower.contains("emblem");
            String subtype = subtypeOf(typeLine);
            if (subtype != null) hint.type = subtype;
        }
        if (script != null && !script.isBlank()) {
            String[] bits = script.toLowerCase(Locale.ROOT).split("_");
            if (bits.length > 0 && "emblem".equals(bits[0])) {
                hint.emblem = true;
                if (bits.length > 1) hint.name = joinRest(bits, 1).replace('_', ' ');
                return hint;
            }
            int i = 0;
            if (i < bits.length && COLOR_CODES.contains(bits[i])) {
                hint.colors = bits[i];
                i++;
            }
            if (i + 1 < bits.length && isInt(bits[i]) && isInt(bits[i + 1])) {
                hint.power = bits[i];
                hint.toughness = bits[i + 1];
                i += 2;
            }
            List<String> types = new ArrayList<>();
            List<String> kws = new ArrayList<>();
            for (; i < bits.length; i++) {
                if (KEYWORDS.contains(bits[i])) kws.add(bits[i]);
                else types.add(bits[i]);
            }
            if (!types.isEmpty()) hint.type = String.join(" ", types);
            hint.keywords = kws;
        }
        if (hint.name == null && printed != null && !printed.isBlank()
                && printed.indexOf('_') < 0) {
            hint.name = printed;
        }
        if (hint.type == null && printed != null && !printed.isBlank() && printed.indexOf(' ') < 0) {
            hint.type = printed;
        }
        return hint;
    }

    private static String subtypeOf(String typeLine) {
        int dash = typeLine.indexOf('\u2014');
        if (dash < 0) dash = typeLine.indexOf('-');
        if (dash < 0) return null;
        String rest = typeLine.substring(dash + 1).trim();
        if (rest.isBlank()) return null;
        String first = rest.split("\\s+")[0];
        return first.isBlank() ? null : first;
    }

    private static String joinRest(String[] bits, int from) {
        StringBuilder b = new StringBuilder();
        for (int i = from; i < bits.length; i++) {
            if (i > from) b.append('_');
            b.append(bits[i]);
        }
        return b.toString();
    }

    private static boolean isInt(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isDigit(s.charAt(i))) return false;
        }
        return true;
    }

    record KeyParts(String script, String set, String collector, boolean back, boolean cardCopy) {
    }

    static final class ScriptHint {
        String name;
        String type;
        String colors;
        String power;
        String toughness;
        boolean emblem;
        List<String> keywords = List.of();
    }
}
