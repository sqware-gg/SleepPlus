package dev.sleepplus.util;

import java.util.Locale;

public final class TimeFormatter {
    private TimeFormatter() {
    }

    public static String clock(long tick) {
        long normalized = normalize(tick);
        long totalMinutes = ((normalized + 6000L) % 24000L) * 60L / 1000L;
        long hours = (totalMinutes / 60L) % 24L;
        long minutes = totalMinutes % 60L;
        return String.format(Locale.ROOT, "%02d:%02d", hours, minutes);
    }

    public static long normalize(long tick) {
        long normalized = tick % 24000L;
        return normalized < 0L ? normalized + 24000L : normalized;
    }

    public static long ticksUntil(long tick, long targetTick) {
        long normalized = normalize(tick);
        long target = normalize(targetTick);
        long delta = target - normalized;
        return delta < 0L ? delta + 24000L : delta;
    }
}
