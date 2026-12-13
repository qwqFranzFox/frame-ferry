package dev.a6300.companion.test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

import dev.a6300.companion.core.ObjectInfo;
import dev.a6300.companion.core.PtCodec;
import dev.a6300.companion.core.PtContainer;
import dev.a6300.companion.core.ShotFormat;
import dev.a6300.companion.data.Capture;
import dev.a6300.companion.data.SavePolicy;
import dev.a6300.companion.data.DayGroup;
import dev.a6300.companion.data.Shot;
import dev.a6300.companion.data.ShotGroups;
import dev.a6300.companion.data.ShotNaming;
import dev.a6300.companion.ui.GridView;
import dev.a6300.companion.ui.Style;

/**
 * The JVM test surface. Deliberately has no dependency on JUnit, and none of the
 * classes under test touch Android: wire format, naming, grouping and labels.
 */
public final class RunTests {

    private static int passed;
    private static int failed;
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));

        commandLayout();
        containerRoundTrip();
        objectInfoParsing();
        jpegExtraction();
        sniffFormats();
        naming();
        captures();
        grouping();
        grid();
        styles();
        savePolicy();
        dayTitles();
        sizeLabels();

        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void commandLayout() {
        byte[] cmd = PtCodec.command(0x1008, new int[]{0xFFFFC001}, 7);
        eq("command length", 16, cmd.length);
        eq("command container type", 1, PtCodec.u16(cmd, 4));
        eq("command code", 0x1008, PtCodec.u16(cmd, 6));
        eq("command transaction id", 7, PtCodec.u32(cmd, 8));
        eq("command parameter", 0xFFFFC001, PtCodec.u32(cmd, 12));

        byte[] noParams = PtCodec.command(0x1003, new int[0], 2);
        eq("empty command length", 12, noParams.length);
    }

    private static void containerRoundTrip() {
        byte[] cmd = PtCodec.command(0x1009, new int[]{42, 43}, 9);
        PtContainer parsed = PtCodec.parse(cmd);
        check("container parsed", parsed != null, "null");
        eq("container type", 1, parsed.type);
        eq("container param count", 2, parsed.params.length);
        eq("container first param", 42, parsed.params[0]);
        eq("container second param", 43, parsed.params[1]);
        check("short buffer rejected", PtCodec.parse(new byte[8]) == null, "accepted");
    }

    private static void objectInfoParsing() {
        byte[] payload = new byte[12 + 0x35 + 4];
        PtCodec.putInt(payload, 0, payload.length);
        PtCodec.putShort(payload, 4, PtCodec.TYPE_DATA);
        int p = 12;
        PtCodec.putShort(payload, p + 4, 0x3801);
        PtCodec.putInt(payload, p + 8, 5273143);
        payload[p + 0x34] = 2;
        byte[] name = "AB".getBytes(java.nio.charset.StandardCharsets.UTF_16LE);
        System.arraycopy(name, 0, payload, p + 0x35, name.length);

        ObjectInfo info = PtCodec.objectInfo(payload);
        check("object info ok", info.ok, info.toString());
        eq("object format", 0x3801, info.format);
        eq("object size", 5273143, info.size);
        eq("object name", "AB", info.name);
        check("short object info rejected", !PtCodec.objectInfo(new byte[10]).ok, "accepted");
        check("64-byte object info rejected", !PtCodec.objectInfo(new byte[64]).ok, "accepted");

        byte[] minimal = new byte[12 + 0x34 + 1];       // exactly the name-length byte
        PtCodec.putInt(minimal, 0, minimal.length);
        PtCodec.putShort(minimal, 4, PtCodec.TYPE_DATA);
        PtCodec.putShort(minimal, 6, 0x2001);
        ObjectInfo minimalInfo = PtCodec.objectInfo(minimal);
        check("minimal object info ok", minimalInfo.ok, minimalInfo.toString());
        eq("minimal object name", "", minimalInfo.name);
        String dirty = "DSC01281.JPG" + (char) 0 + (char) 0xFFFD + (char) 0xFFFD;
        byte[] named = new byte[12 + 0x35 + dirty.length() * 2];
        PtCodec.putInt(named, 0, named.length);
        PtCodec.putShort(named, 4, PtCodec.TYPE_DATA);
        named[12 + 0x34] = (byte) dirty.length();
        byte[] nameBytes = dirty.getBytes(java.nio.charset.StandardCharsets.UTF_16LE);
        System.arraycopy(nameBytes, 0, named, 12 + 0x35, nameBytes.length);
        eq("object name trims NUL junk", "DSC01281.JPG", PtCodec.objectInfo(named).name);
    }

    private static void jpegExtraction() {
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0,
                0x11, 0x22, (byte) 0xFF, (byte) 0xD9};
        byte[] container = new byte[10 + jpeg.length + 12];
        System.arraycopy(jpeg, 0, container, 10, jpeg.length);
        container[container.length - 1] = (byte) 0xD9;      // a second EOI further out

        byte[] out = PtCodec.jpeg(container);
        check("jpeg found", out != null, "null");
        eq("jpeg length", jpeg.length, out.length);
        eq("jpeg ends with EOI", 0xD9, out[out.length - 1] & 0xFF);
        check("no jpeg in empty buffer", PtCodec.jpeg(new byte[10]) == null, "accepted");
    }

    private static void sniffFormats() {
        eq("sniff JPEG", ShotFormat.JPEG,
                PtCodec.sniff(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00}));
        eq("sniff ARW (little TIFF)", ShotFormat.ARW,
                PtCodec.sniff(new byte[]{0x49, 0x49, 0x2A, 0x00}));
        eq("sniff ARW (big TIFF)", ShotFormat.ARW,
                PtCodec.sniff(new byte[]{0x4D, 0x4D, 0x00, 0x2A}));
        eq("sniff unknown", ShotFormat.UNKNOWN,
                PtCodec.sniff(new byte[]{1, 2, 3, 4}));
    }

    private static void naming() {
        long ts = ZonedDateTime.of(2026, 12, 6, 22, 30, 45, 0, SHANGHAI)
                .toInstant().toEpochMilli();
        eq("JPEG file name", "A6300-20261206-223045.JPG",
                ShotNaming.fileName(ShotFormat.JPEG, ts));
        eq("ARW file name", "A6300-20261206-223045.ARW",
                ShotNaming.fileName(ShotFormat.ARW, ts));
    }

    private static void captures() {
        long t = ZonedDateTime.of(2026, 12, 6, 23, 57, 36, 0, SHANGHAI)
                .toInstant().toEpochMilli();

        // our own naming: both files carry the same capture time, so the stem matches
        List<Capture> pair = Capture.of(Arrays.asList(
                arw(2, "A6300-20261206-235736.ARW", 24753408L, t),
                jpg(1, "A6300-20261206-235736.JPG", 4328340L, t)));
        eq("pair count", 1, pair.size());
        eq("pair badge", "RAW+J", pair.get(0).label());
        eq("pair single label", "RAW+J", pair.get(0).label());
        eq("pair shows the jpeg", ShotFormat.JPEG, pair.get(0).primary.format);
        eq("pair bytes", 24753408L + 4328340L, pair.get(0).totalBytes());
        eq("pair files", 2, pair.get(0).files().size());
        eq("pair raw", ShotFormat.ARW, pair.get(0).raw().format);
        eq("pair jpeg", ShotFormat.JPEG, pair.get(0).jpeg().format);
        check("pair describes itself",
                pair.get(0).describe().contains("RAW+J")
                        && pair.get(0).describe().contains(".ARW"),
                pair.get(0).describe());

        eq("jpeg alone badge", "JPEG", Capture.of(Arrays.asList(
                jpg(3, "A6300-20261206-230000.JPG", 5000000L, t))).get(0).label());
        eq("raw alone badge", "RAW", Capture.of(Arrays.asList(
                arw(4, "A6300-20261206-230000.ARW", 24000000L, t))).get(0).label());
        eq("unknown alone badge", "FILE", Capture.of(Arrays.asList(
                new Shot(5, "content://5", "x.BIN", 10L, t, ShotFormat.UNKNOWN))).get(0).label());

        // v1.0.0 files: the RAW was named from its own pull time, ~5 s later
        List<Capture> legacy = Capture.of(Arrays.asList(
                arw(6, "A6300-20261206-220512.ARW", 24880384L, t + 5000),
                jpg(7, "A6300-20261206-220507.JPG", 5199211L, t)));
        eq("legacy pair merges", 1, legacy.size());
        eq("legacy pair badge", "RAW+J", legacy.get(0).label());
        eq("legacy pair shows the jpeg", ShotFormat.JPEG, legacy.get(0).primary.format);

        eq("far apart does not merge", 2, Capture.of(Arrays.asList(
                arw(8, "A6300-20261206-220512.ARW", 24880384L, t + 30000),
                jpg(9, "A6300-20261206-220507.JPG", 5199211L, t))).size());

        eq("two jpegs never merge", 2, Capture.of(Arrays.asList(
                jpg(10, "a.JPG", 100L, t + 2000),
                jpg(11, "b.JPG", 100L, t))).size());

        // two captures back to back: each RAW pairs with its own JPEG
        List<Capture> burst = Capture.of(Arrays.asList(
                arw(12, "A6300-20261206-220512.ARW", 24000000L, t + 6000),
                jpg(13, "A6300-20261206-220507.JPG", 5000000L, t + 1000),
                arw(14, "A6300-20261206-220458.ARW", 24000000L, t + 1000),
                jpg(15, "A6300-20261206-220453.JPG", 5000000L, t - 4000)));
        eq("burst pair count", 2, burst.size());
        eq("burst first is RAW+J", "RAW+J", burst.get(0).label());
        eq("burst second is RAW+J", "RAW+J", burst.get(1).label());
        eq("burst first raw", 12L, burst.get(0).raw().id);

        // an ambiguous stem (two RAWs, one JPEG) must not double-pair
        List<Capture> ambiguous = Capture.of(Arrays.asList(
                arw(16, "A6300-20261206-220512.ARW", 24000000L, t + 6000),
                arw(17, "A6300-20261206-220512.ARW", 24000000L, t + 5000),
                jpg(18, "A6300-20261206-220512.JPG", 5000000L, t + 1000)));
        eq("ambiguous stem count", 2, ambiguous.size());
        eq("ambiguous keeps one pair", 1L,
                ambiguous.stream().filter(Capture::isPair).count());

        eq("null shots -> no captures", 0, Capture.of(null).size());
        eq("empty shots -> no captures", 0, Capture.of(new ArrayList<>()).size());

        eq("stem drops the extension", "A6300-20261206-235736",
                Capture.stem("A6300-20261206-235736.JPG"));
        eq("stem of a bare name", "PHOTO", Capture.stem("photo"));
        eq("stem of null", "", Capture.stem(null));

        // a pair pulled across midnight stays on the day it was shot
        long lateJpeg = ZonedDateTime.of(2026, 12, 6, 23, 59, 58, 0, SHANGHAI)
                .toInstant().toEpochMilli();
        List<Capture> midnight = Capture.of(Arrays.asList(
                arw(19, "A6300-20261206-235958.ARW", 24000000L, lateJpeg + 5000),
                jpg(20, "A6300-20261206-235958.JPG", 5000000L, lateJpeg)));
        List<DayGroup> late = ShotGroups.byDay(midnight, SHANGHAI);
        eq("midnight pair is one day", 1, late.size());
        eq("midnight pair day", LocalDate.of(2026, 12, 6), late.get(0).day);
    }

    private static void grouping() {
        long evening = at(2026, 12, 6, 22, 30);
        long morning = at(2026, 12, 6, 8, 0);
        long yesterday = at(2026, 12, 5, 23, 0);

        List<Capture> captures = Capture.of(Arrays.asList(
                jpg(1, "a.JPG", 100, evening),
                arw(2, "b.ARW", 200, morning),
                jpg(3, "c.JPG", 300, yesterday)));

        List<DayGroup> groups = ShotGroups.byDay(captures, SHANGHAI);
        eq("group count", 2, groups.size());
        eq("newest day first", LocalDate.of(2026, 12, 6), groups.get(0).day);
        eq("newest day count", 2, groups.get(0).count());
        eq("newest day bytes", 300L, groups.get(0).totalBytes());
        eq("second day", LocalDate.of(2026, 12, 5), groups.get(1).day);
        eq("day count matches captures", 3,
                groups.get(0).count() + groups.get(1).count());

        eq("null list -> empty", 0, ShotGroups.byDay(null, SHANGHAI).size());
        eq("empty list -> empty", 0, ShotGroups.byDay(new ArrayList<>(), SHANGHAI).size());
    }

    private static void grid() {
        // dp values: a phone is ~380 wide, a tablet ~1170 in landscape
        eq("phone stays at three columns", 3, GridView.columns(380, 190));
        eq("narrow window keeps three", 3, GridView.columns(200, 190));
        eq("tablet portrait columns", 4, GridView.columns(790, 190));
        eq("tablet landscape columns", 6, GridView.columns(1170, 190));
        eq("zero width is safe", 3, GridView.columns(0, 190));
        eq("phone cell", 122, GridView.cellSize(380, 3, 6));
        eq("tablet cell", 190, GridView.cellSize(1170, 6, 6));
        eq("cell never collapses", 1, GridView.cellSize(10, 3, 6));
        // contact sheets: two columns on a phone, more as the window widens
        eq("phone contact sheet", 2, GridView.columns(380, 300, 2));
        eq("wide contact sheet", 3, GridView.columns(1170, 300, 2));
    }

    private static void styles() {
        eq("five skins", 5, Style.ALL.length);
        eq("letters", "A/B/C/D/E", Style.ALL[0].letter + "/" + Style.ALL[1].letter
                + "/" + Style.ALL[2].letter + "/" + Style.ALL[3].letter
                + "/" + Style.ALL[4].letter);
        eq("by letter", Style.PAPER, Style.byLetter("B", Style.DARKROOM));
        eq("sketch light", Style.SKETCH_LIGHT, Style.byLetter("D", Style.DARKROOM));
        eq("sketch dark", Style.SKETCH_DARK, Style.byLetter("E", Style.DARKROOM));
        eq("by kind name", Style.INSTRUMENT, Style.byLetter("INSTRUMENT", Style.DARKROOM));
        eq("unknown letter falls back", Style.DARKROOM, Style.byLetter("Z", Style.DARKROOM));
        eq("absent letter falls back", Style.DARKROOM, Style.byLetter(null, Style.DARKROOM));

        check("A is a grid", Style.DARKROOM.gallery == Style.Gallery.GRID, "wrong shape");
        check("B is a contact sheet",
                Style.PAPER.gallery == Style.Gallery.CONTACT_SHEET, "wrong shape");
        check("C is a list", Style.INSTRUMENT.gallery == Style.Gallery.LIST, "wrong shape");
        check("D and E are grids",
                Style.SKETCH_LIGHT.gallery == Style.Gallery.GRID
                        && Style.SKETCH_DARK.gallery == Style.Gallery.GRID, "wrong shape");
        check("light skins are B and D",
                Style.PAPER.light && Style.SKETCH_LIGHT.light
                        && !Style.DARKROOM.light && !Style.INSTRUMENT.light
                        && !Style.SKETCH_DARK.light, "wrong");
        check("C gets the segmented bar", Style.INSTRUMENT.segmented, "not segmented");
        check("B is serif", Style.PAPER.serif, "not serif");
        check("D and E are sketch",
                Style.SKETCH_LIGHT.sketch && Style.SKETCH_DARK.sketch
                        && !Style.DARKROOM.sketch && !Style.PAPER.sketch
                        && !Style.INSTRUMENT.sketch, "wrong sketch flag");

        eq("B stat labels", "ROLL", Style.PAPER.statLabels[0]);
        eq("C stat labels", "IMPORTED", Style.INSTRUMENT.statLabels[0]);
        eq("A stat labels", "本次导入", Style.DARKROOM.statLabels[0]);
        eq("D stat labels", "本次导入", Style.SKETCH_LIGHT.statLabels[0]);
        for (Style st : Style.ALL) {
            eq(st.letter + " has three stat labels", 3, st.statLabels.length);
            check(st.letter + " text on bg is legible",
                    Style.contrast(st.text, st.bg) >= 4.5,
                    "contrast " + Style.contrast(st.text, st.bg));
            check(st.letter + " muted on bg is legible",
                    Style.contrast(st.muted, st.bg) >= 4.5,
                    "contrast " + Style.contrast(st.muted, st.bg));
            check(st.letter + " accent on bg is legible",
                    Style.contrast(st.accent, st.bg) >= 4.5,
                    "contrast " + Style.contrast(st.accent, st.bg));
            check(st.letter + " has a name and a note",
                    !st.name.isEmpty() && !st.note.isEmpty(), "empty");
        }
        check("radius ceiling shrinks A -> B -> C",
                Style.DARKROOM.radiusCap > Style.PAPER.radiusCap
                        && Style.PAPER.radiusCap > Style.INSTRUMENT.radiusCap, "not ordered");
    }

    private static void savePolicy() {
        SavePolicy all = new SavePolicy(true, true);
        SavePolicy jpegOnly = new SavePolicy(true, false);
        SavePolicy rawOnly = new SavePolicy(false, true);
        SavePolicy none = new SavePolicy(false, false);

        check("both keeps jpeg", all.allows(ShotFormat.JPEG), "dropped");
        check("both keeps raw", all.allows(ShotFormat.ARW), "dropped");
        check("jpeg only keeps jpeg", jpegOnly.allows(ShotFormat.JPEG), "dropped");
        check("jpeg only drops raw", !jpegOnly.allows(ShotFormat.ARW), "kept");
        check("raw only keeps raw", rawOnly.allows(ShotFormat.ARW), "dropped");
        check("raw only drops jpeg", !rawOnly.allows(ShotFormat.JPEG), "kept");
        check("unknown survives a single-format choice", jpegOnly.allows(ShotFormat.UNKNOWN),
                "dropped");
        check("nothing selected keeps nothing",
                !none.allows(ShotFormat.JPEG) && !none.allows(ShotFormat.ARW), "kept");
        check("none flag", none.none() && !all.none(), "wrong");
        check("null format is dropped", !all.allows(null), "kept");
    }

    private static void dayTitles() {
        LocalDate today = LocalDate.of(2026, 12, 6);
        eq("today label", "今天", ShotGroups.dayTitle(today, today));
        eq("yesterday label", "昨天", ShotGroups.dayTitle(today.minusDays(1), today));
        eq("today code", "TODAY", ShotGroups.dayCode(today, today));
        eq("yesterday code", "YESTERDAY", ShotGroups.dayCode(today.minusDays(1), today));
        eq("same-year code", "12-04", ShotGroups.dayCode(LocalDate.of(2026, 12, 4), today));
        eq("older-year code", "2025-12-04",
                ShotGroups.dayCode(LocalDate.of(2025, 12, 4), today));
        eq("this year label", "3月9日",
                ShotGroups.dayTitle(LocalDate.of(2026, 3, 9), today));
        eq("previous year label", "2025年12月4日",
                ShotGroups.dayTitle(LocalDate.of(2025, 12, 4), today));
        check("weekday is not empty", !ShotGroups.weekday(today, Locale.CHINA).isEmpty(),
                "empty");
    }

    private static void sizeLabels() {
        eq("bytes", "12 B", Shot.sizeLabel(12));
        eq("kilobytes", "2 KB", Shot.sizeLabel(2048));
        eq("megabytes", "5.0 MB", Shot.sizeLabel(5 * 1024 * 1024));
        eq("gigabytes", "1.50 GB", Shot.sizeLabel(3L * 512 * 1024 * 1024));
    }

    private static Shot jpg(long id, String name, long size, long takenAt) {
        return new Shot(id, "content://" + id, name, size, takenAt, ShotFormat.JPEG);
    }

    private static Shot arw(long id, String name, long size, long takenAt) {
        return new Shot(id, "content://" + id, name, size, takenAt, ShotFormat.ARW);
    }

    private static long at(int y, int m, int d, int h, int min) {
        return ZonedDateTime.of(y, m, d, h, min, 0, 0, SHANGHAI)
                .toInstant().toEpochMilli();
    }

    private static void eq(String name, Object expected, Object actual) {
        check(name, Objects.equals(expected, actual),
                "expected " + expected + ", got " + actual);
    }

    private static void check(String name, boolean ok, String detail) {
        if (ok) {
            passed++;
            System.out.println("  ok   " + name);
        } else {
            failed++;
            System.out.println("  FAIL " + name + "  -> " + detail);
        }
    }

    private RunTests() {
    }
}
