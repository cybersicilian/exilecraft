package com.cybersicilian.exile_core.food;

import java.util.Objects;
import java.util.function.LongSupplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Food stacks that differ only by their {@link FoodStamp} stack anywhere (#84): in the player's inventory, chests,
 * hoppers, item handlers, dropped items. Vanilla and NeoForge merge two stacks by asking
 * {@code ItemStack.isSameItemSameComponents} and then growing the target; {@code FoodStackMergeMixin} makes that
 * question ignore the stamp and, when the target then grows, gives it the merged stamp: the older (settled) batch day
 * and the lower grade, so a merge costs a little freshness, never a slot, and topping up never freshens old food.
 * {@code ItemStack.matches} stays strict, so a stamp change still syncs to the client.
 *
 * <p>The grow is matched to the comparison just before it on the same thread, by identity or by stamp (a dropped item
 * merges into a copy of its stack), and only until the next exact comparison or {@link #PENDING_NANOS}, so a stale
 * comparison never touches a later, unrelated stack.
 */
public final class FoodMerge {
    /** How long a stamp-only comparison waits for its grow: well under a tick. */
    static final long PENDING_NANOS = 50_000_000L;
    /** {@link #clientToday} before the client has a level. */
    public static final long NO_DAY = Long.MIN_VALUE;

    private record Pending(Item item, ItemStack a, ItemStack b, FoodStamp sa, FoodStamp sb, long at) {}

    private static final ThreadLocal<Pending> PENDING = new ThreadLocal<>();
    private static volatile LongSupplier clientToday = () -> NO_DAY;

    private FoodMerge() {}

    /** The client's day for predicted merges (set by {@code FoodClient}); the server corrects them anyway. */
    public static void clientClock(LongSupplier today) { clientToday = today; }

    private static boolean ready() { return ExileFood.STAMP.isBound(); }

    private static FoodStamp stamp(ItemStack s) { return s.get(ExileFood.STAMP.get()); }

    /** Two stacks of one item whose stamps differ (the strict half of {@code ItemStack.matches}). */
    public static boolean stampsDiffer(ItemStack a, ItemStack b) {
        if (!ready() || a.isEmpty() || b.isEmpty() || a.getItem() != b.getItem()) return false;
        return !Objects.equals(stamp(a), stamp(b));
    }

    /**
     * Called when vanilla found {@code a} and {@code b} different: true when they differ only by stamp, so they may
     * stack. Remembers the pair for the grow that follows.
     */
    public static boolean sameButStamp(ItemStack a, ItemStack b) {
        if (!stampsDiffer(a, b) || !FoodStacks.sameButStamp(a, b)) return false;
        PENDING.set(new Pending(a.getItem(), a, b, stamp(a), stamp(b), System.nanoTime()));
        return true;
    }

    /** Two stacks compared equal outright: the grow that follows is theirs, not a stamp merge's. */
    public static void sameExactly() {
        if (PENDING.get() != null) PENDING.remove();
    }

    /** {@code stack} is about to hold {@code count}: when that is a merge just compared, it takes the merged stamp. */
    public static void growing(ItemStack stack, int count) {
        Pending p = PENDING.get();
        if (p == null || count <= stack.getCount() || stack.isEmpty()) return;
        if (System.nanoTime() - p.at > PENDING_NANOS) {
            PENDING.remove();
            return;
        }
        FoodStamp own = stamp(stack);
        boolean same = stack.getItem() == p.item;
        FoodStamp other;
        if (stack == p.a || (same && Objects.equals(own, p.sa))) other = p.sb;
        else if (stack == p.b || (same && Objects.equals(own, p.sb))) other = p.sa;
        else return;
        PENDING.remove();
        FoodStamp merged = merged(own, other);
        if (merged != null && !merged.equals(own)) stack.set(ExileFood.STAMP.get(), merged);
    }

    /**
     * The stamp of {@code target} after {@code other} joins it. A stack without a stamp is food not yet stamped (as
     * fresh as today), so the stamped one wins. A target in storage stays stored at its rate from today on.
     */
    static FoodStamp merged(FoodStamp target, FoodStamp other) {
        if (other == null) return target;
        if (target == null) return other;
        long today = today();
        if (today == NO_DAY) today = Math.max(Math.max(target.batchDay(), other.batchDay()),
                Math.max(target.storedDay(), other.storedDay()));
        FoodStamp m = FoodStamp.merge(target, other, today);
        return target.stored() ? m.keptAt(today, target.storedRate()) : m;
    }

    /** Today on the server thread (the overworld's clock), the client's day on the client, else {@link #NO_DAY}. */
    static long today() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isSameThread()) return FoodStacks.today(server.overworld());
        return clientToday.getAsLong();
    }
}
