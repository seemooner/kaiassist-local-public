package io.github.seemooner.kaiassistlocal;

/** One-shot hold detector; pass monotonic event times and cancel on pointer up. */
public final class PillHold {
    private boolean active;
    private long start, last;
    private float x0, y0, slop;

    public void down(long ms, float x, float y, float slop) {
        active = ms >= 0 && Float.isFinite(x) && Float.isFinite(y)
                && Float.isFinite(slop) && slop >= 0;
        start = last = ms;
        x0 = x;
        y0 = y;
        this.slop = slop;
    }

    public void move(long ms, float x, float y, int pointers) {
        if (advance(ms) && (pointers != 1 || !Float.isFinite(x) || !Float.isFinite(y)
                || Math.hypot((double) x - x0, (double) y - y0) > slop)) {
            cancel();
        }
    }

    public boolean poll(long ms, boolean allowed) {
        if (!advance(ms) || !allowed) {
            cancel();
            return false;
        }
        if (ms - start < 500) return false;
        cancel();
        return true;
    }

    public void cancel() {
        active = false;
    }

    private boolean advance(long ms) {
        if (!active) return false;
        // With nonnegative start and nondecreasing ms, subtraction cannot overflow.
        if (ms < last || ms - start > 1000) {
            cancel();
            return false;
        }
        last = ms;
        return true;
    }
}
