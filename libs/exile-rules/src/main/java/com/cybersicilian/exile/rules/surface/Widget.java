package com.cybersicilian.exile.rules.surface;

/**
 * One drawn element of a {@link Panel}, in panel pixels (origin top-left, y down). Widgets are data: the client
 * draws them, the server never sees them, and only {@link Pressable} ones can be picked. The {@code id} of a
 * pressable is the action name the server is asked to run.
 */
public sealed interface Widget {
    int x();
    int y();
    int w();
    int h();

    /** A widget the player can press; {@code id} names the server action. */
    sealed interface Pressable extends Widget {
        String id();
    }

    /** A fill level 0..1 (heat, charge, progress). */
    record Gauge(int x, int y, int w, int h, String key, boolean vertical) implements Widget {}
    /** A fluid tank: fill 0..1 of a named fluid slot. */
    record Tank(int x, int y, int w, int h, String key) implements Widget {}
    /** An item slot; pressing it moves the held stack in or out, the server decides. */
    record Slot(int x, int y, int w, int h, String id) implements Pressable {}
    record Button(int x, int y, int w, int h, String id, String label) implements Pressable {}
    /** A stepped dial; pressing turns it one detent, sneaking turns it back. */
    record Dial(int x, int y, int w, int h, String id, int detents) implements Pressable {}
    /** Fixed text read from the machine's state under {@code key}. */
    record Text(int x, int y, int w, int h, String key) implements Widget {}
}
