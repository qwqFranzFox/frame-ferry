package dev.a6300.companion.data;

import dev.a6300.companion.core.ShotFormat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One shutter press, as the gallery sees it: a JPEG, a RAW, or both.
 *
 * In RAW+JPEG mode the camera queues two objects and the app saves two files
 * from the same capture. The gallery shows them as one tile, badged
 * {@code RAW} / {@code JPEG} / {@code RAW+J} -- so "how many photos" and "how
 * much did that cost" both read the way a photographer expects.
 *
 * Pairing (see docs/adr/0005-gallery-pairs-raw-jpeg.md):
 *   1. file-name stem: both files are named from the same capture time, so
 *      {@code A6300-20261206-235736.JPG} + {@code .ARW} are exact;
 *   2. otherwise the two files must be adjacent in the import order and no
 *      more than {@link #PAIR_WINDOW_MS} apart. This is only for files imported
 *      by an older build, which named the RAW from its own pull time.
 *
 * Pure: no Android types, so the merge is testable without a device.
 */
public final class Capture {

    /**
     * Time-only fallback window. The observed gap between a JPEG and its RAW is
     * 4-5 s (JPEG transfer, session reopen, RAW transfer); 12 s leaves room for
     * a slow link without reaching a second shutter press.
     */
    public static final long PAIR_WINDOW_MS = 12_000L;

    /** What the tile shows and what a tap opens; never null. */
    public final Shot primary;

    /** The RAW of a RAW+JPEG capture; null for a single file. */
    public final Shot companion;

    private Capture(Shot primary, Shot companion) {
        this.primary = primary;
        this.companion = companion;
    }

    public static Capture lone(Shot shot) {
        return new Capture(shot, null);
    }

    public long takenAtMs() {
        return primary.takenAtMs;
    }

    public long totalBytes() {
        return primary.size + (companion == null ? 0 : companion.size);
    }

    public boolean isPair() {
        return companion != null;
    }

    public Shot jpeg() {
        return pick(ShotFormat.JPEG);
    }

    public Shot raw() {
        return pick(ShotFormat.ARW);
    }

    public boolean hasJpeg() {
        return jpeg() != null;
    }

    public boolean hasRaw() {
        return raw() != null;
    }

    /**
     * RAW / JPEG / RAW+J -- the corner badge, the sheet's label and what
     * TalkBack says. One spelling everywhere.
     */
    public String label() {
        if (hasJpeg() && hasRaw()) return "RAW+J";
        if (hasRaw()) return "RAW";
        if (hasJpeg()) return "JPEG";
        return "FILE";
    }

    /** Both files, primary first. */
    public List<Shot> files() {
        List<Shot> out = new ArrayList<>(2);
        out.add(primary);
        if (companion != null) out.add(companion);
        return out;
    }

    /** One line for TalkBack: "RAW+J，A6300-…JPG 4.1 MB + A6300-…ARW 23.6 MB". */
    public String describe() {
        StringBuilder sb = new StringBuilder(label());
        for (Shot s : files()) {
            sb.append(s == primary ? "，" : " + ").append(s.name).append(' ')
                    .append(s.sizeLabel());
        }
        return sb.toString();
    }

    /**
     * Merge files into captures, preserving the input order (newest first).
     * A file is used by at most one capture; an unpaired file becomes its own.
     */
    public static List<Capture> of(List<Shot> newestFirst) {
        List<Capture> out = new ArrayList<>();
        if (newestFirst == null || newestFirst.isEmpty()) return out;
        int n = newestFirst.size();
        int[] partner = new int[n];
        Arrays.fill(partner, -1);

        pairByStem(newestFirst, partner);
        pairByAdjacency(newestFirst, partner);

        boolean[] emitted = new boolean[n];
        for (int i = 0; i < n; i++) {
            if (emitted[i]) continue;
            emitted[i] = true;
            Shot shot = newestFirst.get(i);
            int other = partner[i];
            if (other < 0) {
                out.add(lone(shot));
                continue;
            }
            emitted[other] = true;
            Shot mate = newestFirst.get(other);
            if (shot.format == ShotFormat.JPEG) {
                out.add(new Capture(shot, mate));
            } else if (mate.format == ShotFormat.JPEG) {
                out.add(new Capture(mate, shot));
            } else {
                out.add(lone(shot));
            }
        }
        return out;
    }

    /** A6300-20261206-235736.JPG -> A6300-20261206-235736 (uppercase). */
    public static String stem(String name) {
        if (name == null) return "";
        String s = name.trim();
        int dot = s.lastIndexOf('.');
        if (dot > 0) s = s.substring(0, dot);
        return s.toUpperCase(Locale.US);
    }

    // ------------------------------------------------------------ pairing

    /**
     * Exact stem match. Only used when the stem has exactly one JPEG and one
     * RAW: two files of the same kind would make the pairing a guess.
     */
    private static void pairByStem(List<Shot> shots, int[] partner) {
        Map<String, List<Integer>> jpegs = new HashMap<>();
        Map<String, List<Integer>> raws = new HashMap<>();
        for (int i = 0; i < shots.size(); i++) {
            Shot s = shots.get(i);
            String stem = stem(s.name);
            if (stem.isEmpty()) continue;
            if (s.format == ShotFormat.JPEG) index(jpegs, stem, i);
            else if (s.format == ShotFormat.ARW) index(raws, stem, i);
        }
        for (Map.Entry<String, List<Integer>> e : jpegs.entrySet()) {
            List<Integer> r = raws.get(e.getKey());
            if (r == null || e.getValue().size() != 1 || r.size() != 1) continue;
            int ji = e.getValue().get(0);
            int ri = r.get(0);
            partner[ji] = ri;
            partner[ri] = ji;
        }
    }

    /**
     * Import-order pairing for files that do not share a name: the RAW is
     * downloaded right after its JPEG, so the two sit next to each other.
     */
    private static void pairByAdjacency(List<Shot> shots, int[] partner) {
        for (int i = 0; i < shots.size() - 1; i++) {
            if (partner[i] >= 0 || partner[i + 1] >= 0) continue;
            Shot a = shots.get(i);
            Shot b = shots.get(i + 1);
            if (!oppositeFormats(a, b)) continue;
            if (Math.abs(a.takenAtMs - b.takenAtMs) > PAIR_WINDOW_MS) continue;
            partner[i] = i + 1;
            partner[i + 1] = i;
        }
    }

    private static boolean oppositeFormats(Shot a, Shot b) {
        return (a.format == ShotFormat.JPEG && b.format == ShotFormat.ARW)
                || (a.format == ShotFormat.ARW && b.format == ShotFormat.JPEG);
    }

    private static void index(Map<String, List<Integer>> map, String stem, int i) {
        List<Integer> list = map.get(stem);
        if (list == null) {
            list = new ArrayList<>(1);
            map.put(stem, list);
        }
        list.add(i);
    }

    private Shot pick(ShotFormat format) {
        if (primary.format == format) return primary;
        if (companion != null && companion.format == format) return companion;
        return null;
    }

    @Override
    public String toString() {
        return label() + " " + primary.name;
    }
}
