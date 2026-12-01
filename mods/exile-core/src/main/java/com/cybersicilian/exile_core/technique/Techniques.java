package com.cybersicilian.exile_core.technique;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Techniques (#1457): a player animation every viewer sees, with server callbacks on its named marks, so a use-key
 * action's effect lands on the right frame (the throw leaves the hand on {@code release}, the blow lands on
 * {@code hit}). One technique runs per player; a new one replaces the old. It stops early if the player dies, changes
 * hotbar slot, swaps hands, changes dimension or logs out. See {@code docs/techniques.md}.
 */
public final class Techniques {
    private Techniques() {}

    /** Set by the client init so this class never loads client code on a server. */
    public static volatile Consumer<TechniquePayload> onPayload = p -> {};

    private static final Map<UUID, Running> RUNNING = new HashMap<>();

    /** A technique in progress on one player: ticks since it started, and the next mark to fire. */
    private static final class Running {
        final ResourceLocation id;
        final Technique technique;
        final TechniqueListener listener;
        final List<Technique.Mark> marks;
        final int slot;
        final ResourceKey<Level> level;
        int age;
        int nextMark;

        Running(ResourceLocation id, Technique technique, TechniqueListener listener, ServerPlayer player) {
            this.id = id;
            this.technique = technique;
            this.listener = listener;
            this.marks = technique.schedule();
            this.slot = player.getInventory().selected;
            this.level = player.level().dimension();
        }
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(TechniquePayload.TYPE,
                TechniquePayload.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onPayload.accept(msg))));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(TechniqueTable.INSTANCE));
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p) tick(p);
        });
        NeoForge.EVENT_BUS.addListener((LivingSwapItemsEvent.Hands e) -> {
            if (e.getEntity() instanceof ServerPlayer p) cancel(p, TechniqueListener.Cancel.SWAPPED);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) cancel(p, TechniqueListener.Cancel.LOGGED_OUT);
        });
        ThrowRelease.init();
    }

    /**
     * Plays technique {@code id} on {@code player} for them and everyone tracking them, and calls {@code listener} on
     * its marks. Marks at tick 0 fire before this returns.
     *
     * @return false (and nothing happens) when no technique has that id
     */
    public static boolean play(ServerPlayer player, ResourceLocation id, TechniqueListener listener) {
        Technique t = TechniqueTable.get(id).orElse(null);
        if (t == null) {
            ExileCore.LOGGER.warn("No technique {}", id);
            return false;
        }
        cancel(player, TechniqueListener.Cancel.REPLACED);
        Running run = new Running(id, t, listener, player);
        RUNNING.put(player.getUUID(), run);
        send(player, new TechniquePayload(player.getId(), t.animation(), t.priority(), t.speed(), t.fadeIn(), true));
        fireDue(player, run);
        return true;
    }

    /** Plays {@code id} with no callbacks: the animation alone. */
    public static boolean play(ServerPlayer player, ResourceLocation id) { return play(player, id, TechniqueListener.NONE); }

    /** The id of the technique running on this player, or null. */
    public static ResourceLocation running(ServerPlayer player) {
        Running run = RUNNING.get(player.getUUID());
        return run == null ? null : run.id;
    }

    /** Cuts this player's technique short, if any (its listener hears {@link TechniqueListener.Cancel#STOPPED}). */
    public static void stop(ServerPlayer player) { cancel(player, TechniqueListener.Cancel.STOPPED); }

    private static void tick(ServerPlayer player) {
        Running run = RUNNING.get(player.getUUID());
        if (run == null) return;
        TechniqueListener.Cancel why = interrupted(player, run);
        if (why != null) {
            cancel(player, why);
            return;
        }
        run.age++;
        fireDue(player, run);
        if (RUNNING.get(player.getUUID()) == run && run.age >= run.technique.serverLength()) {
            RUNNING.remove(player.getUUID());
            run.listener.onEnd(player);
        }
    }

    private static TechniqueListener.Cancel interrupted(ServerPlayer player, Running run) {
        if (!player.isAlive() || player.isRemoved()) return TechniqueListener.Cancel.DIED;
        if (player.getInventory().selected != run.slot) return TechniqueListener.Cancel.SWAPPED;
        if (player.level().dimension() != run.level) return TechniqueListener.Cancel.LEFT_LEVEL;
        return null;
    }

    /** Fires every mark that is due; stops early if a callback started another technique or stopped this one. */
    private static void fireDue(ServerPlayer player, Running run) {
        while (run.nextMark < run.marks.size() && RUNNING.get(player.getUUID()) == run) {
            Technique.Mark mark = run.marks.get(run.nextMark);
            if (mark.serverTick() > run.age) return;
            run.nextMark++;
            run.listener.onMark(player, mark.name());
        }
    }

    private static void cancel(ServerPlayer player, TechniqueListener.Cancel why) {
        Running run = RUNNING.remove(player.getUUID());
        if (run == null) return;
        Technique t = run.technique;
        if (why != TechniqueListener.Cancel.LOGGED_OUT && why != TechniqueListener.Cancel.REPLACED) {
            send(player, new TechniquePayload(player.getId(), t.animation(), t.priority(), t.speed(), t.fadeOut(), false));
        }
        run.listener.onCancel(player, why);
    }

    private static void send(ServerPlayer player, TechniquePayload payload) {
        ToClient.send(player, payload);
        PacketDistributor.sendToPlayersTrackingEntity(player, payload);
    }
}
