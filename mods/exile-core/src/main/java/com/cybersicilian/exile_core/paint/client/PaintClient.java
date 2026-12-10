package com.cybersicilian.exile_core.paint.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.paint.ChunkPaint;
import com.cybersicilian.exile_core.paint.PaintItem;
import com.cybersicilian.exile_core.paint.PaintKind;
import com.cybersicilian.exile_core.paint.Paints;
import com.cybersicilian.exile_core.wiring.WireReveal;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Paint's client side (#1555): each chunk's synced paint goes into {@link PaintView} and the blocks whose paint changed
 * redraw on every path; the Ghost Coat follows the wires' reveal; the pot's liquid takes its paint's colour.
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class PaintClient {
    private static final boolean FLYWHEEL = ModList.get().isLoaded("flywheel");
    private static final boolean CREATE = ModList.get().isLoaded("create");

    private PaintClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterColorHandlersEvent.Item e) -> e.register((stack, tint) -> {
            PaintKind k = PaintItem.kind(stack);
            return tint == 0 && k != null ? k.liquid() : 0xFFFFFFFF;
        }, Paints.PAINT.get()));
    }

    /** A chunk's paint arrived in full or changed ({@code ChunkPaint.SYNC}): the view takes it; changed blocks redraw. */
    public static void received(ChunkPos chunk, Int2IntMap paints) {
        Int2IntMap was = PaintView.chunk(chunk.toLong());
        IntOpenHashSet changed = new IntOpenHashSet();
        for (Int2IntMap.Entry e : was.int2IntEntrySet()) if (paints.get(e.getIntKey()) != e.getIntValue()) changed.add(e.getIntKey());
        for (Int2IntMap.Entry e : paints.int2IntEntrySet()) if (was.get(e.getIntKey()) != e.getIntValue()) changed.add(e.getIntKey());
        if (changed.isEmpty()) return;
        PaintView.setChunk(chunk, paints);
        for (int k : changed) redraw(ChunkPaint.pos(chunk, k));
    }

    /** Re-mesh the block's section (and the neighbours whose faces a Ghost Coat uncovers); refresh its visual. */
    private static void redraw(BlockPos p) {
        Minecraft mc = Minecraft.getInstance();
        mc.levelRenderer.setBlocksDirty(p.getX() - 1, p.getY() - 1, p.getZ() - 1, p.getX() + 1, p.getY() + 1, p.getZ() + 1);
        if (FLYWHEEL && mc.level != null) PaintFlywheel.refresh(mc.level, p);
    }

    /**
     * The Ghost Coat follows the wires' rule: shown while you hold a wrench or wear goggles. Contraptions carrying a
     * Ghost re-mesh too, since their blocks are not in the level's sections (#1597).
     */
    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        boolean now = mc.player != null && WireReveal.reveals(mc.player);
        if (now == PaintView.revealed()) return;
        PaintView.setRevealed(now);
        PaintView.forEachGhost(PaintClient::redraw);
        if (CREATE && mc.level != null) PaintContraptions.revealChanged(mc.level);
    }

    /**
     * A chunk (re)arrives or leaves: its paint starts empty, and what the server sends next ({@code ChunkWatchEvent.Sent})
     * fills it. A chunk sent again in place keeps its attachment, so a stale copy is dropped here too.
     */
    @SubscribeEvent
    static void chunk(ChunkEvent.Load e) {
        if (!e.getLevel().isClientSide() || !(e.getChunk() instanceof LevelChunk chunk)) return;
        if (chunk.hasData(Paints.CHUNK.get())) chunk.removeData(Paints.CHUNK.get());
        PaintView.dropChunk(chunk.getPos());
    }

    @SubscribeEvent
    static void chunk(ChunkEvent.Unload e) {
        if (e.getLevel().isClientSide()) PaintView.dropChunk(e.getChunk().getPos());
    }

    @SubscribeEvent
    static void unload(LevelEvent.Unload e) {
        if (e.getLevel().isClientSide()) PaintView.clear();
    }
}
