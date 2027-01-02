package com.bubline.dexhub;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Zero-key official Nintendo US eShop trailer scraper using Nintendo's public
 * Cloudinary video CDN (assets.nintendo.com) with 480p / 25s / muted H.264 MP4 output,
 * plus canonical title aliasing for Nintendo/recomp wrapper packages.
 */
public class NintendoTrailerScraper {

    private static final String TAG = "DreamDeckNinVid";
    private static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64)";
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 15_000;
    private static final Pattern NEXT_DATA_RE = Pattern.compile(
        "<script\\s+id=\"__NEXT_DATA__\"\\s+type=\"application/json\">(.*?)</script>",
        Pattern.DOTALL);

    public static String canonicalGameTitle(String pkg, String rawTitle) {
        String p = (pkg != null) ? pkg.trim().toLowerCase(Locale.US) : "";
        String t = (rawTitle != null) ? rawTitle.trim() : "";
        String tl = t.toLowerCase(Locale.US);

        if (p.equals("com.bubline.totk") || tl.equals("tears of the kingdom")) {
            return "The Legend of Zelda: Tears of the Kingdom";
        }
        if (p.equals("com.bubline.smo")) return "Super Mario Odyssey";
        if (p.equals("com.bubline.metroidprime")) return "Metroid Prime Remastered";
        if (p.equals("com.bubline.mkwdeluxex") || tl.equals("mario kart deluxe")) {
            return "Mario Kart Wii";
        }
        if (p.equals("com.bubline.burnout")) return "Burnout Paradise Remastered";
        if (p.equals("com.bubline.mcd2")) return "Minecraft Dungeons II";
        if (p.equals("com.mhgu.recomp") || tl.equals("monster hunter gu")) {
            return "Monster Hunter Generations Ultimate";
        }
        if (p.equals("com.linkzenic.soh") || tl.equals("ship of harkinian")) {
            return "The Legend of Zelda: Ocarina of Time";
        }
        if (p.equals("org.wwhdrecomp.wwhd") || tl.equals("wind waker hd")) {
            return "The Legend of Zelda: The Wind Waker HD";
        }
        return t;
    }

    public static boolean scrapeTrailer(String pkg, String rawTitle) {
        File dir = ArtworkScraper.ensurePkgDirPublic(pkg);
        if (dir == null) return false;

        String canon = canonicalGameTitle(pkg, rawTitle);
        if (canon.isEmpty()) return false;

        List<String> candidateSlugs = new ArrayList<>();
        String directSlug = slugify(canon);
        if (!directSlug.isEmpty()) {
            candidateSlugs.add(directSlug.endsWith("-switch") ? directSlug : (directSlug + "-switch"));
        }

        for (int idx = 0; idx < candidateSlugs.size(); idx++) {
            String slug = candidateSlugs.get(idx);
            if (trySlug(slug, dir)) return true;

            // Only query Nintendo EU search if Candidate 1 fails/has 0 videos
            if (idx == 0 && candidateSlugs.size() < 2) {
                String fallbackSlug = findFallbackSlugFromNintendoEu(canon);
                if (fallbackSlug != null && !candidateSlugs.contains(fallbackSlug)) {
                    candidateSlugs.add(fallbackSlug);
                }
            }
        }
        return false;
    }

    private static boolean trySlug(String slug, File dir) {
        try {
            String url = "https://www.nintendo.com/us/store/products/" + slug + "/";
            String html = httpGetText(url);
            if (html == null || html.isEmpty()) return false;

            Matcher m = NEXT_DATA_RE.matcher(html);
            if (!m.find()) return false;

            JSONObject nd = new JSONObject(m.group(1));
            JSONObject pp = nd.optJSONObject("props");
            if (pp != null) pp = pp.optJSONObject("pageProps");
            if (pp == null) return false;

            JSONObject product = findExactProduct(pp, slug);
            if (product == null) return false;

            JSONArray gallery = product.optJSONArray("productGallery");
            if (gallery == null || gallery.length() == 0) return false;

            String publicId = null;
            for (int i = 0; i < gallery.length(); i++) {
                JSONObject item = gallery.optJSONObject(i);
                if (item == null) continue;
                String type = item.optString("type", "");
                String pid = item.optString("publicId", "");
                if ("video".equalsIgnoreCase(type) || pid.contains("/Video/")) {
                    if (!pid.isEmpty()) {
                        publicId = pid;
                        break;
                    }
                }
            }
            if (publicId == null || publicId.isEmpty()) return false;

            while (publicId.startsWith("/")) publicId = publicId.substring(1);
            String primary = "https://assets.nintendo.com/video/upload/q_auto:eco,w_854,du_25,ac_none/" + publicId + ".mp4";
            if (ArtworkScraper.downloadVideoPublic(primary, dir, "video")) return true;

            String fallback = "https://assets.nintendo.com/video/upload/q_auto:eco,w_854/" + publicId + ".mp4";
            return ArtworkScraper.downloadVideoPublic(fallback, dir, "video");
        } catch (Throwable t) {
            Log.w(TAG, "Nintendo eShop trailer check failed for slug " + slug + ": " + t.getMessage());
            return false;
        }
    }

    private static JSONObject findExactProduct(Object node, String slug) {
        if (node instanceof JSONObject) {
            JSONObject obj = (JSONObject) node;
            JSONArray gal = obj.optJSONArray("productGallery");
            if (gal != null) {
                String urlKey = obj.optString("urlKey", "");
                String objSlug = obj.optString("slug", "");
                String objUrl = obj.optString("url", "");
                if (slug.equalsIgnoreCase(urlKey)
                    || slug.equalsIgnoreCase(objSlug)
                    || objUrl.contains("/" + slug + "/")) {
                    return obj;
                }
            }
            JSONArray names = obj.names();
            if (names != null) {
                for (int i = 0; i < names.length(); i++) {
                    String k = names.optString(i, null);
                    if (k == null) continue;
                    JSONObject hit = findExactProduct(obj.opt(k), slug);
                    if (hit != null) return hit;
                }
            }
        } else if (node instanceof JSONArray) {
            JSONArray arr = (JSONArray) node;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject hit = findExactProduct(arr.opt(i), slug);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private static String findFallbackSlugFromNintendoEu(String canon) {
        try {
            String enc = URLEncoder.encode(canon, "UTF-8");
            String body = httpGetText("https://searching.nintendo-europe.com/en/select?q=" + enc + "&fq=type:GAME&rows=6&wt=json");
            if (body == null || body.isEmpty()) return null;
            JSONObject root = new JSONObject(body);
            JSONObject resp = root.optJSONObject("response");
            if (resp == null) return null;
            JSONArray docs = resp.optJSONArray("docs");
            if (docs == null || docs.length() == 0) return null;

            String normQ = normalize(canon);
            Set<String> qWords = sigWords(canon);
            if (qWords.isEmpty()) return null;
            String[] sequels = { "2", "3", "4", "ii", "iii", "iv" };

            for (int i = 0; i < docs.length(); i++) {
                JSONObject doc = docs.optJSONObject(i);
                if (doc == null) continue;
                String title = doc.optString("title", "");
                if (title.isEmpty()) continue;
                String normN = normalize(title);
                if (normN.isEmpty()) continue;

                boolean seqMismatch = false;
                for (String sq : sequels) {
                    if (hasToken(normN, sq) != hasToken(normQ, sq)) {
                        seqMismatch = true;
                        break;
                    }
                }
                if (seqMismatch) continue;

                Set<String> nWords = sigWords(title);
                int shared = 0;
                int extra = 0;
                for (String w : qWords) {
                    if (nWords.contains(w)) shared++;
                }
                if (shared < qWords.size()) continue;
                for (String w : nWords) {
                    if (!qWords.contains(w)) extra++;
                }
                boolean isPrefOrSuf = normN.equals(normQ)
                    || normN.startsWith(normQ + " ")
                    || normN.endsWith(" " + normQ);
                if (extra > 2 && !isPrefOrSuf) continue;

                String sl = slugify(title);
                if (sl.isEmpty()) continue;
                return sl.endsWith("-switch") ? sl : (sl + "-switch");
            }
        } catch (Throwable t) {
            Log.w(TAG, "Nintendo EU search failed for " + canon + ": " + t.getMessage());
        }
        return null;
    }

    private static String slugify(String s) {
        if (s == null) return "";
        String out = s.replace("\u2122", "").replace("\u00AE", "").replace("\u00A9", "");
        out = out.replace("'", "").replace("\u2019", "");
        out = out.replaceAll("[^a-zA-Z0-9]+", "-");
        out = out.replaceAll("^-+|-+$", "").toLowerCase(Locale.US);
        return out;
    }

    private static String normalize(String s) {
        if (s == null) return "";
        String out = s.replace("\u2122", "").replace("\u00AE", "").replace("\u00A9", "");
        return out.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static boolean hasToken(String norm, String tok) {
        return (" " + norm + " ").contains(" " + tok + " ");
    }

    private static Set<String> sigWords(String s) {
        Set<String> set = new HashSet<>();
        String[] parts = normalize(s).split("\\s+");
        for (String p : parts) {
            if (p.length() >= 3 && !p.equals("the") && !p.equals("and") && !p.equals("for")) {
                set.add(p);
            }
        }
        return set;
    }

    private static String httpGetText(String urlStr) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", UA);
            if (conn.getResponseCode() != 200) return null;
            InputStream is = conn.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            int total = 0;
            while ((r = is.read(buf)) != -1) {
                total += r;
                if (total > 6 * 1024 * 1024) break;
                bos.write(buf, 0, r);
            }
            is.close();
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
