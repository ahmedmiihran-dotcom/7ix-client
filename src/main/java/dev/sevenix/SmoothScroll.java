package dev.sevenix;

import java.util.Map;
import java.util.WeakHashMap;

/** Eases list scrolling towards where the wheel asked it to go. */
public final class SmoothScroll {
    private static final class State {
        double target;
        double shown;
        long time;
    }

    private static final Map<Object, State> STATES = new WeakHashMap<>();

    private SmoothScroll() {}

    public static void scroll(Object list, double current, double delta, double max) {
        State state = STATES.get(list);
        if (state == null || Math.abs(state.shown - current) > 0.5) {
            state = new State();
            state.target = state.shown = current;
            state.time = System.currentTimeMillis();
            STATES.put(list, state);
        }
        state.target = Math.max(0, Math.min(max, state.target - delta));
    }

    /** The position to show this frame, or a negative number when nothing is moving. */
    public static double next(Object list, double current) {
        State state = STATES.get(list);
        if (state == null) return -1;
        // Something else moved the list (scrollbar drag, keyboard), so stop easing.
        if (Math.abs(state.shown - current) > 0.5) {
            STATES.remove(list);
            return -1;
        }
        long now = System.currentTimeMillis();
        double step = 1 - Math.exp(-(now - state.time) / 60.0);
        state.time = now;
        state.shown += (state.target - state.shown) * step;
        if (Math.abs(state.target - state.shown) < 0.5) {
            STATES.remove(list);
            return state.target;
        }
        return state.shown;
    }
}
