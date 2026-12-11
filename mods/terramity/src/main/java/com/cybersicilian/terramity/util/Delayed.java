package com.cybersicilian.terramity.util;

import com.cybersicilian.terramity.Terramity;
import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.BooleanSupplier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Work run a number of server ticks from now: Terramity's {@code queueServerWork}, which every boss move and summon
 * countdown is built on. A task carries a guard (the boss still alive, the block still there) checked when it fires,
 * so a move cut short by death does nothing. Tasks are not saved: a server stop drops them, as upstream's did.
 */
@EventBusSubscriber(modid = Terramity.MOD_ID)
public final class Delayed {
    private record Task(long due, long order, BooleanSupplier guard, Runnable work) {}

    private static final PriorityQueue<Task> QUEUE = new PriorityQueue<>((a, b) ->
            a.due != b.due ? Long.compare(a.due, b.due) : Long.compare(a.order, b.order));
    private static long now;
    private static long order;

    private Delayed() {}

    /** Runs {@code work} on the server thread {@code ticks} ticks from now, if {@code guard} still holds then. */
    public static void after(int ticks, BooleanSupplier guard, Runnable work) {
        QUEUE.add(new Task(now + Math.max(1, ticks), order++, guard, work));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        now++;
        List<Task> due = new ArrayList<>();
        while (!QUEUE.isEmpty() && QUEUE.peek().due <= now) due.add(QUEUE.poll());
        for (Task task : due) {
            if (task.guard.getAsBoolean()) task.work.run();
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        QUEUE.clear();
    }
}
