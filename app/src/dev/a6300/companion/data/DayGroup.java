package dev.a6300.companion.data;

import java.time.LocalDate;
import java.util.List;

/** One date heading in the gallery: "今天 周六" and the captures under it. */
public final class DayGroup {

    public final LocalDate day;
    public final List<Capture> captures;

    public DayGroup(LocalDate day, List<Capture> captures) {
        this.day = day;
        this.captures = captures;
    }

    public int count() {
        return captures.size();
    }

    public long totalBytes() {
        long n = 0;
        for (Capture c : captures) n += c.totalBytes();
        return n;
    }
}
