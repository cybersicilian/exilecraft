package com.cybersicilian.exile_command.logic;

/**
 * Recalling a squad twice in quick succession means "show me them", as in any RTS: the view turns to the squad. The
 * squads themselves belong to the town and live on the server (#1049); only this timing is the client's.
 */
public final class DoubleTap {
    /** Two recalls of one squad closer than this turn the view to it. */
    public static final long WINDOW_MS = 350;

    private int last = -1;
    private long lastAt;

    /** Records a recall of {@code key} at {@code now}; true when it repeats the last one quickly. */
    public boolean recall(int key, long now) {
        boolean repeat = key == last && now - lastAt <= WINDOW_MS;
        last = key;
        lastAt = now;
        return repeat;
    }
}
