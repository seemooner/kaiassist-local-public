package io.github.seemooner.kaiassistlocal;

import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;

/** One final consent check per reserved request, including failed checks. */
final class CircleGate {
    private final long start;
    private boolean spent;

    CircleGate(long start) { this.start = start; }

    static boolean fixedRoute(int sdk,String model) {
        return sdk == 36 && "V2307A".equals(model);
    }

    private boolean fresh(long now) {
        return start >= 0 && now >= start && now-start <= LaunchTicket.MAX_AGE_MS;
    }

    boolean take(LongSupplier clock,BooleanSupplier authorized,BooleanSupplier source,BooleanSupplier unlocked) {
        if (spent) return false;
        spent = true;
        long before = clock.getAsLong();
        if (!fresh(before) || !authorized.getAsBoolean() || !source.getAsBoolean()
                || !unlocked.getAsBoolean()) return false;
        long after = clock.getAsLong();
        return after >= before && fresh(after);
    }
}
