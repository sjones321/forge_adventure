package forge.app;

import com.badlogic.gdx.Gdx;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import forge.deck.CardPool;
import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.gui.GuiBase;
import forge.item.PaperCard;
import forge.util.BuildInfo;
import forge.util.ImageFetcher;
import forge.util.ImageUtil;
import forge.util.ScryfallRateLimiter;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Missing card and token pictures. Cards go in Forge's Cache\\pics\\cards;
 * tokens go in Cache\\pics\\tokens. Named Scryfall fetch, plus Forge's
 * ImageFetcher when a t: key is on the card.
 */
final class BattlefieldPics {
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "battlefield-pics");
        t.setDaemon(true);
        return t;
    });

    private static final Set<String> queued = ConcurrentHashMap.newKeySet();
    private static final Set<String> failed = ConcurrentHashMap.newKeySet();
    private static final AtomicInteger pending = new AtomicInteger();
    private static final AtomicInteger got = new AtomicInteger();
    private static volatile Consumer<String> note;

    static void listen(Consumer<String> listener) {
        note = listener;
    }

    static boolean failed(String name) {
        return name != null && failed.contains(fold(name));
    }

    static boolean busy() {
        return pending.get() > 0;
    }

    static void wantDeck(Deck deck) {
        if (deck == null) return;
        List<String> names = new ArrayList<>();
        for (Map.Entry<DeckSection, CardPool> section : deck) {
            CardPool pool = section.getValue();
            if (pool == null) continue;
            for (Map.Entry<PaperCard, Integer> row : pool) {
                PaperCard paper = row.getKey();
                if (paper == null) continue;
                names.add(paper.getName());
                // MDFC / transform / pathway backs are separate picture files.
                try {
                    if (paper.hasBackFace() && paper.getOtherFace() != null
                            && paper.getOtherFace().getName() != null
                            && !paper.getOtherFace().getName().isBlank()) {
                        names.add(paper.getOtherFace().getName());
                    }
                } catch (RuntimeException ignored) {
                    /* printed name fetch still runs for the front */
                }
            }
        }
        want(names);
    }

    static void want(Collection<String> names) {
        if (names == null) return;
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String name : names) {
            if (name != null && !name.isBlank()) unique.add(name.trim());
        }
        for (String name : unique) want(name);
    }

    static void want(String name) {
        if (name == null || name.isBlank()) return;
        String key = fold(name);
        if (failed.contains(key) || queued.contains(key)) return;
        if (BattlefieldPrototype.hasScan(name)) return;
        queued.add(key);
        pending.incrementAndGet();
        WORK.execute(() -> fetchNamed(name, key));
    }

    static boolean tokenFailed(String name) {
        return tokenFailed(name, null);
    }

    static boolean tokenFailed(String name, String imageKey) {
        if (imageKey != null && failed.contains(fold(imageKey))) return true;
        return name != null && failed.contains(tokenKey(name));
    }

    static void wantToken(String name) {
        wantToken(name, null, null);
    }

    static void wantToken(String name, String imageKey) {
        wantToken(name, imageKey, null);
    }

    /** Printed name on the tile, plus Forge's t:/c: key when the CardView has one. */
    static void wantToken(String name, String imageKey, String typeLine) {
        if (BattlefieldTokenArt.usesCardArt(imageKey)) {
            want(name);
            return;
        }
        if (name == null || name.isBlank()) return;
        String key = imageKey != null && !imageKey.isBlank() ? fold(imageKey) : tokenKey(name);
        if (failed.contains(key) || queued.contains(key)) return;
        if (BattlefieldPrototype.hasTokenScan(name, imageKey)) return;
        queued.add(key);
        pending.incrementAndGet();
        askForgeToken(name, imageKey);
        WORK.execute(() -> fetchToken(name, imageKey, typeLine, key));
    }

    static void arrived(Path file) {
        if (file != null) arrivedName(file.getFileName().toString(), null);
    }

    private static void arrivedName(String name) {
        arrivedName(name, null);
    }

    private static void arrivedName(String name, String imageKey) {
        failed.remove(fold(name));
        failed.remove(tokenKey(name));
        if (imageKey != null) failed.remove(fold(imageKey));
        post(() -> {
            BattlefieldPrototype.scansChanged(name, imageKey);
            say();
        });
    }

    private static void fetchToken(String name, String imageKey, String typeLine, String key) {
        try {
            if (BattlefieldPrototype.hasTokenScan(name, imageKey)) {
                arrivedName(name, imageKey);
                return;
            }
            Path dest = tokenDestFor(name, imageKey);
            if (Files.isRegularFile(dest) && Files.size(dest) > 20_000L) {
                arrivedName(name, imageKey);
                return;
            }
            boolean saved = false;
            for (String url : BattlefieldTokenArt.scryfallDirectUrls(imageKey)) {
                try {
                    if (url != null && saveUrl(url, dest)) {
                        saved = true;
                        break;
                    }
                } catch (Exception ignored) {
                    /* try t-set vs set, then search */
                }
            }
            if (!saved) {
                String imageUrl = scryfallTokenImage(name, imageKey, typeLine);
                if (imageUrl != null) saved = saveUrl(imageUrl, dest);
            }
            if (!saved) {
                failed.add(key);
                return;
            }
            got.incrementAndGet();
            arrivedName(name, imageKey);
        } catch (Exception failedDownload) {
            System.err.println("Token picture: " + name + " — " + failedDownload.getMessage());
            failed.add(key);
        } finally {
            pending.decrementAndGet();
            post(BattlefieldPics::say);
        }
    }

    /**
     * Forge's t: key (script|set|collector) writes the official token file
     * ({@code set/cn_script.jpg}). Lookup now matches that path.
     */
    private static void askForgeToken(String name, String imageKey) {
        if (!BattlefieldTokenArt.isTokenKey(imageKey) || !imageKey.contains("|")) return;
        try {
            if (GuiBase.getInterface() == null) return;
            ImageFetcher fetcher = GuiBase.getInterface().getImageFetcher();
            if (fetcher == null) return;
            fetcher.fetchImage(imageKey, () -> arrivedName(name, imageKey));
        } catch (RuntimeException ignored) {
            /* Direct Scryfall fetch still runs. */
        }
    }

    private static String scryfallTokenImage(String name, String imageKey, String typeLine) throws Exception {
        String q = BattlefieldTokenArt.scryfallSearchQuery(name, imageKey, typeLine);
        String url = "https://api.scryfall.com/cards/search?q="
                + URLEncoder.encode(q, StandardCharsets.UTF_8)
                + "&unique=prints&order=released&dir=desc";
        String body = readText(url);
        if (body == null || body.isBlank()) return null;
        JsonObject root;
        try {
            root = JsonParser.parseString(body).getAsJsonObject();
        } catch (RuntimeException badJson) {
            return null;
        }
        if (!root.has("data") || !root.get("data").isJsonArray()) return null;
        JsonArray data = root.getAsJsonArray("data");
        String printed = fold(BattlefieldTokenArt.printedOf(name));
        BattlefieldTokenArt.KeyParts parts = BattlefieldTokenArt.parse(imageKey);
        String wantSet = parts != null && parts.set() != null ? parts.set().toLowerCase(Locale.ROOT) : null;
        String wantCn = parts != null ? parts.collector() : null;
        String exact = null;
        String setHit = null;
        String any = null;
        for (JsonElement el : data) {
            if (el == null || !el.isJsonObject()) continue;
            JsonObject card = el.getAsJsonObject();
            String cardName = card.has("name") && card.get("name").isJsonPrimitive()
                    ? card.get("name").getAsString() : "";
            String img = imageUri(card);
            if (img == null) continue;
            if (any == null) any = img;
            String set = card.has("set") && card.get("set").isJsonPrimitive()
                    ? card.get("set").getAsString().toLowerCase(Locale.ROOT) : "";
            String cn = card.has("collector_number") && card.get("collector_number").isJsonPrimitive()
                    ? card.get("collector_number").getAsString() : "";
            boolean nameHit = fold(BattlefieldTokenArt.printedOf(cardName)).equals(printed);
            if (wantSet != null && (set.equals(wantSet) || set.equals("t" + wantSet))) {
                if (wantCn != null && wantCn.equalsIgnoreCase(cn)) return img;
                if (setHit == null) setHit = img;
            }
            if (nameHit && exact == null) exact = img;
        }
        if (setHit != null) return setHit;
        return exact != null ? exact : any;
    }

    private static String imageUri(JsonObject card) {
        String url = uriFrom(card);
        if (url != null) return url;
        if (!card.has("card_faces") || !card.get("card_faces").isJsonArray()) return null;
        JsonArray faces = card.getAsJsonArray("card_faces");
        if (faces.isEmpty() || !faces.get(0).isJsonObject()) return null;
        return uriFrom(faces.get(0).getAsJsonObject());
    }

    private static String uriFrom(JsonObject node) {
        if (node == null || !node.has("image_uris") || !node.get("image_uris").isJsonObject()) return null;
        JsonObject uris = node.getAsJsonObject("image_uris");
        if (uris.has("normal") && uris.get("normal").isJsonPrimitive()) {
            return uris.get("normal").getAsString();
        }
        if (uris.has("large") && uris.get("large").isJsonPrimitive()) {
            return uris.get("large").getAsString();
        }
        return null;
    }

    private static String readText(String url) throws Exception {
        ScryfallRateLimiter.acquire(url);
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("Accept", "application/json");
        conn.setRequestProperty("User-Agent", BuildInfo.getUserAgent());
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(30000);
        int code = conn.getResponseCode();
        if (code != HttpURLConnection.HTTP_OK) {
            ScryfallRateLimiter.noteIfRateLimited(code, url, conn.getHeaderField("Retry-After"));
            conn.disconnect();
            return null;
        }
        try (InputStream in = conn.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } finally {
            conn.disconnect();
        }
    }

    private static boolean saveUrl(String url, Path dest) throws Exception {
        ScryfallRateLimiter.acquire(url);
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("Accept", "*/*");
        conn.setRequestProperty("User-Agent", BuildInfo.getUserAgent());
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(30000);
        int code = conn.getResponseCode();
        if (code != HttpURLConnection.HTTP_OK) {
            ScryfallRateLimiter.noteIfRateLimited(code, url, conn.getHeaderField("Retry-After"));
            conn.disconnect();
            return false;
        }
        Files.createDirectories(dest.getParent());
        Path tmp = dest.resolveSibling(dest.getFileName().toString() + ".tmp");
        try (InputStream in = conn.getInputStream(); OutputStream out = Files.newOutputStream(tmp)) {
            in.transferTo(out);
        } finally {
            conn.disconnect();
        }
        if (Files.size(tmp) < 1000) {
            Files.deleteIfExists(tmp);
            return false;
        }
        Files.deleteIfExists(dest);
        Files.move(tmp, dest);
        return true;
    }

    private static Path tokenDestFor(String name, String imageKey) {
        String relative = BattlefieldTokenArt.destRelative(name, imageKey);
        Path base = tokensDir();
        Path dest = base.resolve(relative).normalize();
        if (!dest.startsWith(base)) dest = base.resolve(relative.replace('/', '_').replace('\\', '_'));
        return dest;
    }

    static Path tokensDir() {
        try {
            String dir = forge.localinstance.properties.ForgeConstants.CACHE_TOKEN_PICS_DIR;
            if (dir != null && !dir.isBlank()) {
                Path path = Path.of(dir);
                Files.createDirectories(path);
                return path;
            }
        } catch (Throwable ignored) {
            /* prefs not up yet */
        }
        String local = System.getenv("LOCALAPPDATA");
        if (local != null && !local.isBlank()) {
            Path dir = Path.of(local, "Forge", "Cache", "pics", "tokens");
            try {
                Files.createDirectories(dir);
                return dir;
            } catch (Exception ignored) {
                // Fall through.
            }
        }
        Path fallback = Path.of("pics", "tokens").toAbsolutePath().normalize();
        try {
            Files.createDirectories(fallback);
        } catch (Exception ignored) {
            // Caller will fail the write.
        }
        return fallback;
    }

    private static String tokenPrinted(String name) {
        String text = name.trim();
        String folded = text.toLowerCase(Locale.ROOT);
        if (folded.endsWith(" token")) text = text.substring(0, text.length() - 6).trim();
        return text;
    }

    private static String tokenKey(String name) {
        return "t:" + fold(tokenPrinted(name));
    }

    private static void fetchNamed(String name, String key) {
        try {
            if (BattlefieldPrototype.hasScan(name)) {
                arrivedName(name);
                return;
            }
            Path dest = destFor(name);
            if (Files.isRegularFile(dest) && Files.size(dest) > 20_000L) {
                arrivedName(name);
                return;
            }
            // Named ?format=image always redirects to the front face — even when
            // the lookup was the back name of an MDFC. Resolve the matching face URI.
            String imageUrl = scryfallFaceImage(name);
            if (imageUrl == null || !saveUrl(imageUrl, dest)) {
                failed.add(key);
                return;
            }
            got.incrementAndGet();
            arrivedName(name);
        } catch (Exception failedDownload) {
            System.err.println("Card picture: " + name + " — " + failedDownload.getMessage());
            failed.add(key);
        } finally {
            pending.decrementAndGet();
            post(BattlefieldPics::say);
        }
    }

    /**
     * Front or back art for the printed name. Dual-faced Scryfall cards keep
     * image_uris on each face; the card-level ?format=image link is front-only.
     */
    private static String scryfallFaceImage(String name) throws Exception {
        String url = "https://api.scryfall.com/cards/named?exact="
                + URLEncoder.encode(name, StandardCharsets.UTF_8);
        String body = readText(url);
        if (body == null || body.isBlank()) return null;
        JsonObject root;
        try {
            root = JsonParser.parseString(body).getAsJsonObject();
        } catch (RuntimeException badJson) {
            return null;
        }
        String want = fold(name);
        if (root.has("card_faces") && root.get("card_faces").isJsonArray()) {
            JsonArray faces = root.getAsJsonArray("card_faces");
            String frontUri = null;
            for (int i = 0; i < faces.size(); i++) {
                JsonElement el = faces.get(i);
                if (el == null || !el.isJsonObject()) continue;
                JsonObject face = el.getAsJsonObject();
                String faceName = face.has("name") && face.get("name").isJsonPrimitive()
                        ? face.get("name").getAsString() : "";
                String uri = uriFrom(face);
                if (uri == null) continue;
                if (i == 0) frontUri = uri;
                if (fold(faceName).equals(want)) return uri;
            }
            if (frontUri != null) return frontUri;
        }
        return uriFrom(root);
    }

    private static Path destFor(String name) {
        String stem = ImageUtil.toMWSFilename(name);
        if (stem == null || stem.isBlank()) stem = name.replace('/', ' ');
        return picsDir().resolve(stem + ".fullborder.jpg");
    }

    static Path picsDir() {
        String local = System.getenv("LOCALAPPDATA");
        if (local != null && !local.isBlank()) {
            Path dir = Path.of(local, "Forge", "Cache", "pics", "cards");
            try {
                Files.createDirectories(dir);
                return dir;
            } catch (Exception ignored) {
                // Fall through.
            }
        }
        Path fallback = Path.of("pics", "cards").toAbsolutePath().normalize();
        try {
            Files.createDirectories(fallback);
        } catch (Exception ignored) {
            // Caller will fail the write.
        }
        return fallback;
    }

    private static void say() {
        Consumer<String> listener = note;
        if (listener == null) return;
        int left = pending.get();
        int have = got.get();
        if (left <= 0) {
            listener.accept(have > 0
                    ? "Pictures ready (" + have + "). Start, Host, or Join."
                    : null);
            return;
        }
        listener.accept("Getting pictures… " + have + " saved, " + left + " still coming.");
    }

    private static void post(Runnable work) {
        if (Gdx.app != null) Gdx.app.postRunnable(work);
        else work.run();
    }

    private static String fold(String name) {
        return name.toLowerCase(Locale.ROOT).replace('\u2019', '\'');
    }
}
