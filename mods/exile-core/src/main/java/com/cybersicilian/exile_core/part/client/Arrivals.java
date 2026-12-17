package com.cybersicilian.exile_core.part.client;

import com.cybersicilian.exile_core.part.Shows;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * When each thing a block holds came into view, so a new one comes down into its place and settles instead of being there
 * at once. What was there when the block was first drawn, or came while nobody saw it, has always been there. For a
 * {@link Shows} block {@link PartRenderer} asks by itself; a renderer of its own asks for its {@link #seats}, where a
 * thing taken also lifts away. Render thread only.
 */
public final class Arrivals {
    /** Ticks a thing takes to settle and to lift away, and how far above its place it starts and ends, in blocks. */
    private static final double TICKS = 6, LEAVES = 4;
    private static final float ABOVE = 0.22f;
    /** Ticks undrawn after which a block's changes went unseen. */
    private static final double UNSEEN = 20;

    /** What a {@link Shows} block held last, and since when. */
    private static final class Crowd {
        Item[] items = {};
        double[] since = {};
        double seen;
    }

    private static final Map<BlockEntity, Crowd> CROWDS = new WeakHashMap<>();
    private static final Map<BlockEntity, Seats> SEATS = new WeakHashMap<>();

    private Arrivals() {}

    /** How settled each of {@code shown} is, 0 to 1, in order. */
    static float[] settled(BlockEntity be, List<Shows.Shown> shown, double now) {
        Crowd was = CROWDS.get(be);
        boolean watched = was != null && now - was.seen <= UNSEEN;
        if (was == null) CROWDS.put(be, was = new Crowd());
        was.seen = now;
        if (!watched || !same(was.items, shown)) retake(was, shown, watched, now);
        float[] out = new float[was.since.length];
        for (int i = 0; i < out.length; i++) out[i] = (float) Math.clamp((now - was.since[i]) / TICKS, 0, 1);
        return out;
    }

    private static boolean same(Item[] items, List<Shows.Shown> shown) {
        if (items.length != shown.size()) return false;
        for (int i = 0; i < items.length; i++) if (items[i] != shown.get(i).stack().getItem()) return false;
        return true;
    }

    /** Takes down what is there now; the same item is told apart by how many of it come before. */
    private static void retake(Crowd was, List<Shows.Shown> shown, boolean watched, double now) {
        Item[] items = new Item[shown.size()];
        double[] since = new double[items.length];
        for (int i = 0; i < items.length; i++) {
            items[i] = shown.get(i).stack().getItem();
            int nth = 0;
            for (int k = 0; k < i; k++) if (items[k] == items[i]) nth++;
            since[i] = watched ? now : now - TICKS;
            for (int k = 0; watched && k < was.items.length; k++) {
                if (was.items[k] == items[i] && nth-- == 0) {
                    since[i] = was.since[k];
                    break;
                }
            }
        }
        was.items = items;
        was.since = since;
    }

    /** How far above its place it is. */
    static float above(float settled) { return ABOVE * (1 - settled) * (1 - settled); }

    /** Its size as it settles: up from two thirds, a little past full, and back. */
    static float size(float settled) {
        float t = settled - 1;
        return 0.65f + 0.35f * (1 + 2.7f * t * t * t + 1.7f * t * t);
    }

    /** {@code be}'s {@code places} as they stand at {@code now}. Ask every frame it is drawn, for empty places too. */
    public static Seats seats(BlockEntity be, int places, double now) {
        Seats s = SEATS.get(be);
        if (s == null || s.held.length != places) SEATS.put(be, s = new Seats(places));
        s.watched = now - s.now <= UNSEEN;
        s.now = now;
        return s;
    }

    /** What to draw in a place: nothing when the stack is empty; how far above it stands (blocks) and its share of full size. */
    public record Seat(ItemStack stack, float above, float size) {
        static final Seat EMPTY = new Seat(ItemStack.EMPTY, 0, 1);

        public boolean empty() { return stack.isEmpty(); }
    }

    /** A block's numbered places. */
    public static final class Seats {
        private final ItemStack[] held;
        private final Item[] item;
        private final double[] since;
        /** It came into an empty place, so it comes down into it; a thing that turned into another only swells. */
        private final boolean[] fell;
        private double now = Double.NEGATIVE_INFINITY;
        private boolean watched;

        private Seats(int places) {
            held = new ItemStack[places];
            item = new Item[places];
            since = new double[places];
            fell = new boolean[places];
            java.util.Arrays.fill(held, ItemStack.EMPTY);
        }

        /** Place {@code i}, which holds {@code stack}. */
        public Seat at(int i, ItemStack stack) {
            Item is = stack.isEmpty() ? null : stack.getItem();
            if (!watched) since[i] = Double.NEGATIVE_INFINITY;
            else if (item[i] != is) {
                since[i] = now;
                fell[i] = item[i] == null;
            }
            item[i] = is;
            double age = Math.max(0, now - since[i]);
            if (is != null) {
                held[i] = stack;
                float settled = (float) Math.min(1, age / TICKS);
                return new Seat(stack, fell[i] ? above(settled) : 0, Arrivals.size(settled));
            }
            if (age >= LEAVES || held[i].isEmpty()) return Seat.EMPTY;
            float gone = (float) (age / LEAVES);
            return new Seat(held[i], ABOVE * gone, 1 - 0.7f * gone);
        }
    }
}
