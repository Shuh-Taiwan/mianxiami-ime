package tw.simple.mianxiamiime;

import android.content.Context;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A code table imported by the user (.lime or .cin). Stored locally as TSV.
 * Nothing here touches the network.
 */
public class CodeTable {

    public static class Entry {
        public final String code;
        public final String word;
        public final int score;

        Entry(String code, String word, int score) {
            this.code = code;
            this.word = word;
            this.score = score;
        }
    }

    private static final String STORE_FILE = "codetable.tsv";

    // code -> entries, insertion order preserved
    private final LinkedHashMap<String, List<Entry>> byCode = new LinkedHashMap<>();
    private final Map<String, Map<Character, Double>> nextWeightCache = new HashMap<>();
    private int entryCount = 0;

    public int size() {
        return entryCount;
    }

    public boolean isEmpty() {
        return entryCount == 0;
    }

    private void add(String code, String word, int score) {
        if (code == null || word == null) return;
        code = code.trim().toLowerCase();
        word = word.trim();
        if (code.isEmpty() || word.isEmpty()) return;
        List<Entry> list = byCode.get(code);
        if (list == null) {
            list = new ArrayList<>();
            byCode.put(code, list);
        }
        for (Entry e : list) {
            if (e.word.equals(word)) return; // duplicate, keep first
        }
        list.add(new Entry(code, word, score));
        entryCount++;
    }

    private void finishLoading() {
        for (List<Entry> list : byCode.values()) {
            Collections.sort(list, new Comparator<Entry>() {
                @Override
                public int compare(Entry a, Entry b) {
                    return Integer.compare(b.score, a.score);
                }
            });
        }
        nextWeightCache.clear();
    }

    // ------------------------------------------------------------------ parse

    /**
     * Parse a .lime or .cin table.
     * .lime:  code|word|score|basescore   (comma/tab/space separators also accepted)
     * .cin:   code word [score]           inside %chardef begin/end
     * Metadata lines (@...@, %...) are skipped.
     */
    public static CodeTable parse(InputStream in) throws Exception {
        List<String> lines = new ArrayList<>();
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8));
        String line;
        boolean first = true;
        while ((line = reader.readLine()) != null) {
            if (first && line.startsWith("\uFEFF")) line = line.substring(1); // BOM
            first = false;
            lines.add(line);
        }
        reader.close();

        boolean hasChardef = false;
        boolean escaped = false;
        for (String l : lines) {
            String t = l.trim();
            if (t.equalsIgnoreCase("%chardef begin")) hasChardef = true;
            if (t.startsWith("@format@") && t.contains("lime-text-v2")) escaped = true;
        }

        CodeTable table = new CodeTable();
        boolean inChardef = !hasChardef;
        boolean inKeyname = false;

        for (String raw : lines) {
            String t = raw.trim();
            if (t.isEmpty() || t.startsWith("#")) continue;
            if (t.equalsIgnoreCase("%chardef begin")) { inChardef = true; continue; }
            if (t.equalsIgnoreCase("%chardef end")) { inChardef = false; continue; }
            if (t.equalsIgnoreCase("%keyname begin")) { inKeyname = true; continue; }
            if (t.equalsIgnoreCase("%keyname end")) { inKeyname = false; continue; }
            if (!inChardef || inKeyname) continue;
            if (t.startsWith("@") || t.startsWith("%")) continue; // metadata

            String[] parts;
            if (escaped) {
                parts = splitEscaped(t);
            } else if (t.contains("|")) {
                parts = t.split("\\|", -1);
            } else if (t.contains("\t")) {
                parts = t.split("\t", -1);
            } else if (t.contains(",")) {
                parts = t.split(",", -1);
            } else {
                parts = t.split("\\s+");
            }
            if (parts.length < 2) continue;

            String code = parts[0].trim();
            String word = parts[1].trim();
            int score = 0;
            for (int i = 2; i < parts.length && i <= 3; i++) {
                try {
                    int v = Integer.parseInt(parts[i].trim());
                    if (v > score) score = v;
                } catch (NumberFormatException ignored) {
                    // not a number, ignore
                }
            }
            table.add(code, word, score);
        }
        table.finishLoading();
        return table;
    }

    /** Split on unescaped | and unescape \| \@ \\ (lime-text-v2). */
    private static String[] splitEscaped(String s) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                cur.append(s.charAt(++i));
            } else if (c == '|') {
                out.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        out.add(cur.toString());
        return out.toArray(new String[0]);
    }

    // ------------------------------------------------------------------ store

    public void save(Context ctx) throws Exception {
        File f = new File(ctx.getFilesDir(), STORE_FILE);
        BufferedWriter w = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(f), StandardCharsets.UTF_8));
        for (List<Entry> list : byCode.values()) {
            for (Entry e : list) {
                w.write(e.code);
                w.write('\t');
                w.write(e.word);
                w.write('\t');
                w.write(Integer.toString(e.score));
                w.newLine();
            }
        }
        w.close();
    }

    public static CodeTable load(Context ctx) {
        CodeTable table = new CodeTable();
        File f = new File(ctx.getFilesDir(), STORE_FILE);
        if (!f.exists()) return table;
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(
                    new FileInputStream(f), StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                String[] p = line.split("\t", -1);
                if (p.length < 2) continue;
                int score = 0;
                if (p.length >= 3) {
                    try { score = Integer.parseInt(p[2].trim()); }
                    catch (NumberFormatException ignored) { }
                }
                table.add(p[0], p[1], score);
            }
            reader.close();
        } catch (Exception ignored) {
            // corrupted store -> behave as empty, user can re-import
            return new CodeTable();
        }
        table.finishLoading();
        return table;
    }

    // ------------------------------------------------------------------ query

    /**
     * Candidates for a typed code: exact matches first (by score),
     * then longer codes starting with it (shorter code first, then score).
     */
    public List<Entry> candidates(String prefix, int limit) {
        return candidates(prefix, limit, ModeChars.SCRIPT_T);
    }

    /** Candidates filtered to a script mode (,,t / ,,c / ,,j). */
    public List<Entry> candidates(String prefix, int limit, int script) {
        List<Entry> out = new ArrayList<>();
        if (prefix == null || prefix.isEmpty()) return out;
        Set<String> seenWords = new HashSet<>();

        List<Entry> exact = byCode.get(prefix);
        if (exact != null) {
            List<Entry> exactFiltered = new ArrayList<>();
            for (Entry e : exact) {
                if (ModeChars.passes(e.word, script)) exactFiltered.add(e);
            }
            Collections.sort(exactFiltered, new Comparator<Entry>() {
                @Override
                public int compare(Entry a, Entry b) {
                    return Integer.compare(ModeChars.rank(a.word, script),
                            ModeChars.rank(b.word, script));
                }
            });
            for (Entry e : exactFiltered) {
                if (seenWords.add(e.word)) out.add(e);
                if (out.size() >= limit) return out;
            }
        }

        List<Entry> longer = new ArrayList<>();
        for (Map.Entry<String, List<Entry>> en : byCode.entrySet()) {
            String code = en.getKey();
            if (code.length() > prefix.length() && code.startsWith(prefix)) {
                longer.addAll(en.getValue());
            }
        }
        Collections.sort(longer, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                int d = Integer.compare(ModeChars.rank(a.word, script),
                        ModeChars.rank(b.word, script));
                if (d != 0) return d;
                d = Integer.compare(a.code.length(), b.code.length());
                if (d != 0) return d;
                return Integer.compare(b.score, a.score);
            }
        });
        for (Entry e : longer) {
            if (!ModeChars.passes(e.word, script)) continue;
            if (seenWords.add(e.word)) out.add(e);
            if (out.size() >= limit) break;
        }
        return out;
    }

    /**
     * How likely each character is to come next after {@code prefix},
     * based on the imported table itself. Characters that can never
     * follow the prefix are absent from the map.
     * Weight grows with the number of entries behind that next character,
     * compressed with log so a dominant branch does not swallow everything.
     */
    /** Next-word suggestions after committed text: pairs of
     *  {display, suffixToCommit}. Tries the whole committed text first,
     *  then its last character as anchor, so suggestions stay plentiful. */
    public List<String[]> suggestionsAfter(String committed, int limit) {
        return suggestionsAfter(committed, limit, ModeChars.SCRIPT_T);
    }

    public List<String[]> suggestionsAfter(String committed, int limit, int script) {
        List<String[]> out = new ArrayList<>();
        if (committed == null || committed.isEmpty()) return out;
        Set<String> seen = new HashSet<>();
        for (int anchorLen = Math.min(committed.length(), 3);
                anchorLen >= 1 && out.size() < limit; anchorLen--) {
            String anchor = committed.substring(committed.length() - anchorLen);
            List<Entry> hits = new ArrayList<>();
            for (List<Entry> list : byCode.values()) {
                for (Entry e : list) {
                    if (e.word.length() > anchorLen
                            && e.word.startsWith(anchor)
                            && ModeChars.passes(e.word, script)) {
                        hits.add(e);
                    }
                }
            }
            Collections.sort(hits, new Comparator<Entry>() {
                @Override
                public int compare(Entry a, Entry b) {
                    int d = Integer.compare(b.score, a.score);
                    if (d != 0) return d;
                    return Integer.compare(a.word.length(), b.word.length());
                }
            });
            for (Entry e : hits) {
                String suffix = e.word.substring(anchorLen);
                if (seen.add(suffix)) {
                    out.add(new String[]{e.word, suffix});
                    if (out.size() >= limit) break;
                }
            }
        }
        return out;
    }

    public Map<Character, Double> nextKeyWeights(String prefix) {
        Map<Character, Double> cached = nextWeightCache.get(prefix);
        if (cached != null) return cached;

        Map<Character, Double> counts = new HashMap<>();
        for (Map.Entry<String, List<Entry>> en : byCode.entrySet()) {
            String code = en.getKey();
            if (code.length() > prefix.length() && code.startsWith(prefix)) {
                char next = code.charAt(prefix.length());
                Double cur = counts.get(next);
                counts.put(next, (cur == null ? 0.0 : cur) + en.getValue().size());
            }
        }
        Map<Character, Double> weights = new HashMap<>();
        for (Map.Entry<Character, Double> en : counts.entrySet()) {
            weights.put(en.getKey(), Math.log1p(en.getValue()));
        }
        nextWeightCache.put(prefix, weights);
        return weights;
    }
}
