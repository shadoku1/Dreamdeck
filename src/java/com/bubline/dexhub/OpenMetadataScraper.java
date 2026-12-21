package com.bubline.dexhub;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Free, open, zero-key automatic game description & metadata scraper using:
 *   1. Wikipedia MediaWiki API (direct exact lookup + scored search fallback)
 *   2. Google Play Store public metadata page (for Android games without an exact Wikipedia page)
 */
public class OpenMetadataScraper {

    private static final String TAG = "OpenMeta";
    private static final int TIMEOUT_MS = 6000;
    private static final String WIKI_UA = "DreamDeck/6.2 (https://github.com/shadoku1/Dreamdeck; Android Game Launcher)";
    private static final String PLAY_UA = "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36";

    private static final Handler UI = new Handler(Looper.getMainLooper());

    private static final String[] GAME_HINTS = {
        "video game", "action-adventure", "platform game", "racing game", "role-playing",
        "sandbox game", "roguelike", "shooter", "fighting game", "simulation game",
        "puzzle game", "sports game", "kart racing", "survival game", "strategy game",
        "beat 'em up", "hack and slash", "metroidvania", "rhythm game", "stealth game",
        "source-available port", "decompilation", "fan game", "rom hack", "game mod"
    };

    private static final String[] GENRES = {
        "Action-adventure", "Action role-playing", "Role-playing", "Kart racing", "Racing",
        "Platform", "Sandbox", "Roguelike", "First-person shooter", "Third-person shooter",
        "Shooter", "Fighting", "Survival", "Strategy", "Simulation", "Puzzle", "Sports",
        "Stealth", "Metroidvania", "Rhythm", "Horror", "Adventure", "Action"
    };

    private static final Set<String> STOP_WORDS = new HashSet<>();
    static {
        String[] sw = {
            "the", "and", "for", "of", "in", "to", "a", "an",
            "video", "game", "edition", "deluxe", "hd", "remastered"
        };
        for (String w : sw) STOP_WORDS.add(w);
    }

    private static final Pattern YEAR_PAT = Pattern.compile("\\b(19[789]\\d|20[0-3]\\d)\\b");
    private static final Pattern DEV_PAT = Pattern.compile(
        "developed(?:\\s+and\\s+published)?\\s+by\\s+(?:the\\s+\\w+\\s+(?:company|studio|developer)\\s+)?([A-Z][A-Za-z0-9&'\\-\\. ]{1,40}?)(?:\\s+for\\b|\\s+and\\s+published|\\s+in\\b|,|\\.)"
    );
    private static final Pattern IPA_PAREN_PAT = Pattern.compile(
        "\\(\\s*[^)]{0,80}(?:pronounced|/|ˈ|ˌ|ə|ɪ|ɔ|æ|ʃ|θ|ŋ|ː)[^)]*\\)"
    );
    private static final Pattern EMPTY_PAREN_PAT = Pattern.compile("\\(\\s*\\)");
    private static final Pattern CITE_PAT = Pattern.compile("\\[\\d+\\]");
    private static final Pattern META_TAG_PAT = Pattern.compile("<meta\\s+[^>]+>", Pattern.CASE_INSENSITIVE);
    private static final Pattern META_CONTENT_PAT = Pattern.compile("content\\s*=\\s*\"([^\"]+)\"", Pattern.CASE_INSENSITIVE);

    public interface Callback {
        void onResult(boolean updated, GameMetadata meta);
    }

    public static void fetchAndSaveAsync(final Context ctx, final String pkg, final String title,
                                         final String tag, final boolean forceOverwrite, final Callback cb) {
        final Context appCtx = ctx.getApplicationContext();
        Thread t = new Thread(() -> {
            boolean updated = fetchAndSave(appCtx, pkg, title, tag, forceOverwrite);
            final GameMetadata meta = GameMetadata.load(pkg);
            if (cb != null) {
                UI.post(() -> cb.onResult(updated, meta));
            }
        }, "open-meta");
        t.setDaemon(true);
        t.start();
    }

    public static boolean fetchAndSave(Context ctx, String pkg, String title, String tag, boolean forceOverwrite) {
        if (ctx == null || pkg == null || pkg.isEmpty() || title == null || title.trim().isEmpty()) {
            return false;
        }
        try {
            ArtworkScraper.init(ctx);
            GameMetadata cur = GameMetadata.load(pkg);
            if (!forceOverwrite && !cur.description.isEmpty()) {
                return false;
            }

            boolean isAndroidPkg = !pkg.startsWith("rom_")
                && !pkg.startsWith("peanuts_")
                && !pkg.startsWith("com.bubline.");
            ExternalUpdateChecker.StoreInfo si = isAndroidPkg ? ExternalUpdateChecker.getStoreInfo(ctx, pkg) : null;
            boolean isPlayStore = (si != null && si.isPlayStore);

            String safeTag = (tag != null) ? tag : "";
            String cleaned = cleanQueryTitle(title);

            GameMetadata found = null;

            // Pass 1: Wikipedia direct exact lookup (single batched HTTP GET with redirects=1)
            WikiMatch direct = wikiDirectLookup(title, cleaned, safeTag);
            if (direct != null && (direct.exactMatch || !isPlayStore)) {
                found = direct.toMetadata();
            }

            // Pass 2: Google Play Store public page for Play Store Android packages without an exact Wikipedia hit
            if (found == null && isPlayStore) {
                found = fetchPlayStoreMetadata(pkg);
            }

            // Pass 3: Wikipedia scored search fallback
            if (found == null) {
                WikiMatch search = wikiSearchLookup(title, cleaned, safeTag);
                if (search != null) {
                    found = search.toMetadata();
                }
            }

            // Pass 4: Google Play Store final fallback (for sideloaded Play Store packages)
            if (found == null && isAndroidPkg && !isPlayStore) {
                found = fetchPlayStoreMetadata(pkg);
            }

            if (found == null || found.description.isEmpty()) {
                return false;
            }

            if (forceOverwrite || cur.description.isEmpty()) {
                cur.description = found.description;
            }
            if ((forceOverwrite || cur.releaseYear.isEmpty()) && !found.releaseYear.isEmpty()) {
                cur.releaseYear = found.releaseYear;
            }
            if ((forceOverwrite || cur.genre.isEmpty()) && !found.genre.isEmpty()) {
                cur.genre = found.genre;
            }
            if ((forceOverwrite || cur.developer.isEmpty()) && !found.developer.isEmpty()) {
                cur.developer = found.developer;
            }
            if ((forceOverwrite || cur.title.isEmpty()) && !found.title.isEmpty()) {
                cur.title = found.title;
            }
            if ((forceOverwrite || cur.source.isEmpty()) && !found.source.isEmpty()) {
                cur.source = found.source;
            }

            GameMetadata.save(pkg, cur);
            Log.i(TAG, "Saved " + cur.source + " metadata for " + pkg + " (" + title + ")");
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "Open metadata lookup failed for " + title + ": " + t.getMessage());
            return false;
        }
    }

    private static class WikiMatch {
        final String title;
        final String shortDesc;
        final String extract;
        final boolean exactMatch;
        final int score;

        WikiMatch(String title, String shortDesc, String extract, boolean exactMatch, int score) {
            this.title = title;
            this.shortDesc = shortDesc;
            this.extract = extract;
            this.exactMatch = exactMatch;
            this.score = score;
        }

        GameMetadata toMetadata() {
            GameMetadata m = new GameMetadata();
            m.title = title;
            m.description = cleanWikiExtract(extract);
            m.releaseYear = extractYear(shortDesc, extract);
            m.genre = extractGenre(shortDesc, extract);
            m.developer = extractDeveloper(extract);
            m.source = "wikipedia";
            return m;
        }
    }

    private static WikiMatch wikiDirectLookup(String rawTitle, String cleaned, String tag) {
        try {
            List<String> titles = new ArrayList<>();
            addUnique(titles, rawTitle.trim());
            addUnique(titles, rawTitle.trim() + " (video game)");
            if (!cleaned.isEmpty() && !cleaned.equalsIgnoreCase(rawTitle.trim())) {
                addUnique(titles, cleaned);
                addUnique(titles, cleaned + " (video game)");
            }
            String lowTag = tag.toLowerCase(Locale.US);
            if ((lowTag.contains("dolphin") || lowTag.contains("wii"))
                && rawTitle.toLowerCase(Locale.US).contains("deluxe")) {
                String wiiTitle = rawTitle.replaceAll("(?i)\\bdeluxe\\b", "Wii").replaceAll("\\s+", " ").trim();
                addUnique(titles, wiiTitle);
                addUnique(titles, wiiTitle + " (video game)");
            }

            StringBuilder joined = new StringBuilder();
            for (int i = 0; i < titles.size(); i++) {
                if (i > 0) joined.append("|");
                joined.append(titles.get(i));
            }
            String url = "https://en.wikipedia.org/w/api.php?action=query&redirects=1&format=json"
                + "&prop=extracts|description&exintro=1&explaintext=1&exsentences=4&titles="
                + URLEncoder.encode(joined.toString(), "UTF-8");
            String body = httpGet(url, WIKI_UA);
            if (body == null) return null;
            return pickBestWikiPage(body, rawTitle, cleaned, false);
        } catch (Throwable t) {
            Log.w(TAG, "wikiDirectLookup failed for " + rawTitle + ": " + t.getMessage());
            return null;
        }
    }

    private static WikiMatch wikiSearchLookup(String rawTitle, String cleaned, String tag) {
        try {
            String base = cleaned.isEmpty() ? rawTitle.trim() : cleaned;
            String lowTag = tag.toLowerCase(Locale.US);
            List<String> queries = new ArrayList<>();
            if ((lowTag.contains("dolphin") || lowTag.contains("wii"))
                && !base.toLowerCase(Locale.US).contains("wii")) {
                queries.add(base + " Wii video game");
            }
            queries.add(base + " video game");

            for (String q : queries) {
                String url = "https://en.wikipedia.org/w/api.php?action=query&generator=search&gsrlimit=6&format=json"
                    + "&prop=extracts|description&exintro=1&explaintext=1&exsentences=4&gsrsearch="
                    + URLEncoder.encode(q, "UTF-8");
                String body = httpGet(url, WIKI_UA);
                if (body == null) continue;
                WikiMatch m = pickBestWikiPage(body, rawTitle, cleaned, true);
                if (m != null) return m;
            }
        } catch (Throwable t) {
            Log.w(TAG, "wikiSearchLookup failed for " + rawTitle + ": " + t.getMessage());
        }
        return null;
    }

    private static WikiMatch pickBestWikiPage(String jsonBody, String rawTitle, String cleaned, boolean isSearch) {
        try {
            JSONObject root = new JSONObject(jsonBody);
            JSONObject query = root.optJSONObject("query");
            if (query == null) return null;
            JSONObject pages = query.optJSONObject("pages");
            if (pages == null) return null;

            Set<String> qw = sigWords(cleaned.isEmpty() ? rawTitle : cleaned);
            String nqRaw = normalize(rawTitle);
            String nqClean = normalize(cleaned);

            WikiMatch best = null;
            Iterator<String> keys = pages.keys();
            while (keys.hasNext()) {
                String pidStr = keys.next();
                int pid;
                try { pid = Integer.parseInt(pidStr); } catch (Throwable ignored) { continue; }
                if (pid <= 0) continue;

                JSONObject p = pages.optJSONObject(pidStr);
                if (p == null) continue;
                String pt = p.optString("title", "").trim();
                String desc = p.optString("description", "").trim();
                String ext = p.optString("extract", "").trim();
                if (ext.length() < 50 || !isGamePage(desc, ext)) continue;

                String ptNoParen = pt.replaceAll("\\([^)]*\\)", " ").trim();
                String nt = normalize(ptNoParen);
                Set<String> pw = sigWords(ptNoParen);

                int shared = 0;
                int extraInTitle = 0;
                for (String w : pw) {
                    if (qw.contains(w)) shared++;
                    else extraInTitle++;
                }
                int missingFromQuery = Math.max(0, qw.size() - shared);

                boolean exact = (!nqRaw.isEmpty() && nt.equals(nqRaw))
                    || (!nqClean.isEmpty() && nt.equals(nqClean));

                if (isSearch) {
                    if (!exact) {
                        if (shared < 1) continue;
                        if (qw.size() >= 2 && shared < 2) continue;
                    }
                }

                int score = shared * 20 - extraInTitle * 5;
                if (isSearch) score -= missingFromQuery * 8;
                if (exact) score += 50;
                if (desc.toLowerCase(Locale.US).contains("series")) score -= 30;

                if (best == null || score > best.score) {
                    best = new WikiMatch(pt, desc, ext, exact, score);
                }
            }
            return best;
        } catch (Throwable t) {
            return null;
        }
    }

    private static GameMetadata fetchPlayStoreMetadata(String pkg) {
        try {
            String url = "https://play.google.com/store/apps/details?id="
                + URLEncoder.encode(pkg, "UTF-8") + "&hl=en&gl=US";
            String body = httpGet(url, PLAY_UA);
            if (body == null || body.isEmpty()) return null;

            String foundDesc = null;
            Matcher tagM = META_TAG_PAT.matcher(body);
            while (tagM.find()) {
                String tag = tagM.group();
                String low = tag.toLowerCase(Locale.US);
                if (!low.contains("name=\"description\"")
                    && !low.contains("property=\"og:description\"")
                    && !low.contains("itemprop=\"description\"")) {
                    continue;
                }
                Matcher cm = META_CONTENT_PAT.matcher(tag);
                if (cm.find()) {
                    String val = unescapeHtml(cm.group(1)).replaceAll("\\s+", " ").trim();
                    if (val.length() >= 25
                        && !val.startsWith("Enjoy millions of the latest Android apps")) {
                        foundDesc = val;
                        break;
                    }
                }
            }
            if (foundDesc == null) return null;

            GameMetadata m = new GameMetadata();
            m.description = foundDesc;
            m.source = "playstore";
            return m;
        } catch (Throwable t) {
            Log.w(TAG, "Play Store lookup failed for " + pkg + ": " + t.getMessage());
            return null;
        }
    }

    private static boolean isGamePage(String desc, String extract) {
        String d = (desc != null) ? desc.toLowerCase(Locale.US) : "";
        String e = (extract != null) ? extract.toLowerCase(Locale.US) : "";
        if (e.length() > 320) e = e.substring(0, 320);
        for (String h : GAME_HINTS) {
            if (d.contains(h) || e.contains(h)) return true;
        }
        return false;
    }

    private static String cleanQueryTitle(String title) {
        if (title == null) return "";
        String s = title.replaceAll("\\([^)]*\\)", " ");
        s = s.replaceAll("(?i)\\b(recomp|native|paid|android|port|hd)\\b", " ");
        return s.replaceAll("\\s+", " ").trim();
    }

    private static String cleanWikiExtract(String raw) {
        if (raw == null) return "";
        String s = IPA_PAREN_PAT.matcher(raw).replaceAll(" ");
        s = EMPTY_PAREN_PAT.matcher(s).replaceAll(" ");
        s = CITE_PAT.matcher(s).replaceAll("");
        s = s.replaceAll("\\s+", " ")
            .replace(" ,", ",")
            .replace(" .", ".")
            .replace(" ;", ";")
            .replace(" :", ":")
            .trim();
        if (s.length() > 460) {
            int cut = s.lastIndexOf('.', 460);
            if (cut > 180) {
                s = s.substring(0, cut + 1).trim();
            } else {
                int sp = s.lastIndexOf(' ', 457);
                s = ((sp > 180) ? s.substring(0, sp) : s.substring(0, 457)).trim() + "...";
            }
        }
        return s;
    }

    private static String extractYear(String desc, String extract) {
        if (desc != null) {
            Matcher m = YEAR_PAT.matcher(desc);
            if (m.find()) return m.group(1);
        }
        if (extract != null) {
            String head = extract.length() > 220 ? extract.substring(0, 220) : extract;
            Matcher m = YEAR_PAT.matcher(head);
            if (m.find()) return m.group(1);
        }
        return "";
    }

    private static String extractGenre(String desc, String extract) {
        String head = (extract != null && extract.length() > 220) ? extract.substring(0, 220) : (extract != null ? extract : "");
        String txt = ((desc != null ? desc : "") + " " + head).toLowerCase(Locale.US);
        for (String g : GENRES) {
            Pattern p = Pattern.compile("\\b" + Pattern.quote(g.toLowerCase(Locale.US)) + "\\b");
            if (p.matcher(txt).find()) return g;
        }
        return "";
    }

    private static String extractDeveloper(String extract) {
        if (extract == null || extract.isEmpty()) return "";
        Matcher m = DEV_PAT.matcher(extract);
        if (m.find()) {
            String dev = m.group(1).trim();
            if (dev.length() >= 2 && dev.length() <= 40) return dev;
        }
        return "";
    }

    private static String normalize(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static Set<String> sigWords(String s) {
        Set<String> set = new HashSet<>();
        String n = normalize(s);
        if (n.isEmpty()) return set;
        for (String p : n.split("\\s+")) {
            if (p.length() >= 2 && !STOP_WORDS.contains(p)) {
                set.add(p);
            }
        }
        return set;
    }

    private static void addUnique(List<String> list, String item) {
        if (item == null || item.isEmpty()) return;
        for (String existing : list) {
            if (existing.equalsIgnoreCase(item)) return;
        }
        list.add(item);
    }

    private static String unescapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">");
    }

    private static String httpGet(String urlStr, String userAgent) {
        HttpURLConnection conn = null;
        BufferedReader br = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", userAgent);
            if (conn.getResponseCode() != 200) return null;
            InputStream is = conn.getInputStream();
            br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        } catch (Throwable t) {
            return null;
        } finally {
            if (br != null) {
                try { br.close(); } catch (Throwable ignored) {}
            }
            if (conn != null) conn.disconnect();
        }
    }
}
