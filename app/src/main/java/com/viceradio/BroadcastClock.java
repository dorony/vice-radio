package com.viceradio;

/** A station has a continuously moving schedule even when nothing is playing. */
final class BroadcastClock {
    static final long EPOCH_MS = 1735689600000L;
    record Cue(int segment, long offsetMs) {}

    static Cue at(String station, long wallTime, long[] lengths) {
        long total = 0;
        for (long length : lengths) {
            if (length <= 0) throw new IllegalArgumentException("Non-positive duration");
            total = Math.addExact(total, length);
        }
        if (total == 0) throw new IllegalArgumentException("Empty program");
        long phase = Math.floorMod((long) station.hashCode() * 4199L, total);
        long shift = Math.floorMod(Math.floorMod(wallTime, total) - Math.floorMod(EPOCH_MS, total), total);
        long position = shift >= total - phase ? shift - (total - phase) : shift + phase;
        for (int i = 0; i < lengths.length; i++) {
            if (position < lengths[i]) return new Cue(i, position);
            position -= lengths[i];
        }
        throw new AssertionError();
    }

    static int step(int count, int index, int delta) {
        if (count == 0) return -1;
        return index < 0 ? (delta < 0 ? count - 1 : 0) : Math.floorMod(index + delta, count);
    }
}
