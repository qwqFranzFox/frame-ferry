package dev.a6300.companion.data;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Date grouping for the gallery. Pure functions: given captures and a clock/zone,
 * the sections are deterministic. This is the part of the gallery that is worth
 * testing without a device or MediaStore.
 *
 * A RAW+JPEG pair is one {@link Capture}, so it lands in the day of its JPEG
 * (the capture time) rather than being split by the RAW's pull time.
 */
public final class ShotGroups {

    private ShotGroups() {
    }

    /**
     * Group newest-first captures by local calendar day, preserving input order
     * inside each day and the newest day first.
     */
    public static List<DayGroup> byDay(List<Capture> newestFirst, ZoneId zone) {
        Map<LocalDate, List<Capture>> byDate = new LinkedHashMap<>();
        if (newestFirst != null) {
            for (Capture c : newestFirst) {
                LocalDate d = Instant.ofEpochMilli(c.takenAtMs()).atZone(zone).toLocalDate();
                List<Capture> bucket = byDate.get(d);
                if (bucket == null) {
                    bucket = new ArrayList<>();
                    byDate.put(d, bucket);
                }
                bucket.add(c);
            }
        }
        List<DayGroup> out = new ArrayList<>(byDate.size());
        for (Map.Entry<LocalDate, List<Capture>> e : byDate.entrySet()) {
            out.add(new DayGroup(e.getKey(), e.getValue()));
        }
        return out;
    }

    /** 今天 / 昨天 / 12月4日 / 2025年12月4日 */
    public static String dayTitle(LocalDate day, LocalDate today) {
        if (day == null) return "";
        if (day.equals(today)) return "今天";
        if (day.equals(today.minusDays(1))) return "昨天";
        if (day.getYear() == today.getYear()) {
            return day.getMonthValue() + "月" + day.getDayOfMonth() + "日";
        }
        return day.getYear() + "年" + day.getMonthValue() + "月" + day.getDayOfMonth() + "日";
    }

    /** TODAY / YESTERDAY / 12-06 / 2025-12-04: the instrument skin's day code. */
    public static String dayCode(LocalDate day, LocalDate today) {
        if (day == null) return "";
        if (day.equals(today)) return "TODAY";
        if (day.equals(today.minusDays(1))) return "YESTERDAY";
        if (day.getYear() == today.getYear()) {
            return String.format(Locale.US, "%02d-%02d",
                    day.getMonthValue(), day.getDayOfMonth());
        }
        return String.format(Locale.US, "%04d-%02d-%02d",
                day.getYear(), day.getMonthValue(), day.getDayOfMonth());
    }

    /** 周六 / 星期六, according to the device locale. */
    public static String weekday(LocalDate day, Locale locale) {
        if (day == null) return "";
        return day.getDayOfWeek().getDisplayName(TextStyle.SHORT, locale == null ? Locale.CHINA : locale);
    }
}
