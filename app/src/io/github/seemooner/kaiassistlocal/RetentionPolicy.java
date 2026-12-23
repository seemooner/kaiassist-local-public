package io.github.seemooner.kaiassistlocal;

/** Selects recent error summaries by write order and serialized byte size. */
public final class RetentionPolicy {
    private static final long MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000;
    private static final int MAX_BYTES = 1_048_576;

    private RetentionPolicy() {}

    public static boolean[] keep(long nowMs, long[] timestampsMs, int[] recordBytes) {
        if (nowMs < 0 || timestampsMs == null || recordBytes == null
                || timestampsMs.length != recordBytes.length) {
            throw new IllegalArgumentException("Expected nonnegative time and parallel record arrays");
        }
        boolean[] kept = new boolean[timestampsMs.length];
        int remaining = MAX_BYTES;
        for (int i = kept.length - 1; i >= 0; i--) {
            long timestamp = timestampsMs[i];
            int bytes = recordBytes[i];
            // Subtract only after proving 0 <= timestamp <= nowMs.
            if (timestamp < 0 || timestamp > nowMs || nowMs - timestamp >= MAX_AGE_MS
                    || bytes <= 0 || bytes > MAX_BYTES) {
                continue;
            }
            if (bytes > remaining) break;
            kept[i] = true;
            remaining -= bytes;
        }
        return kept;
    }
}
