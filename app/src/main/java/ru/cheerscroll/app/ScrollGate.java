package ru.cheerscroll.app;

/** Pure Java: accumulate small deltas, drop bursts while a gesture is running. */
public final class ScrollGate {
    private float total;
    private long lastInput = -1, lastSwipe = -1;
    public void reset() { total = 0; lastInput = -1; lastSwipe = -1; }
    public int accept(float delta, long now, float threshold, int cooldown, boolean busy) {
        if (!Float.isFinite(delta) || delta == 0) return 0;
        if (busy || (lastSwipe >= 0 && now - lastSwipe < cooldown)) { total = 0; return 0; }
        if (lastInput < 0 || now - lastInput > 350 || (total != 0 && Math.signum(total) != Math.signum(delta))) total = 0;
        lastInput = now;
        total += delta;
        if (Math.abs(total) < threshold) return 0;
        int direction = total > 0 ? 1 : -1;
        total = 0;
        lastSwipe = now;
        return direction;
    }
}
