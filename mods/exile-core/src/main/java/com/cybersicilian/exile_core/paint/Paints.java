package com.cybersicilian.exile_core.paint;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Paint (docs/dyes.md § Paint, #1555): Terraria's paint on any placed block. The pot ({@link PaintItem}) and its
 * {@code exile_core:paint} component ({@link PaintKind}); each chunk's paint ({@link ChunkPaint}), kept and synced with
 * the chunk; the falling block's carried paint. A block keeps its paint through state changes (a door opening, a lamp
 * lighting) and loses it when it becomes another block ({@link #blockChanged}), except while a piston moves it
 * ({@link PaintCarry}). The verbs are {@link PaintUse}'s; drawing is {@code client/}'s.
 */
public final class Paints {
    private Paints() {}

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PaintKind>> KIND =
            COMPONENTS.registerComponentType("paint", b -> b.persistent(PaintKind.CODEC).networkSynchronized(PaintKind.STREAM_CODEC));
    public static final DeferredItem<PaintItem> PAINT = ITEMS.register("paint",
            () -> new PaintItem(new Item.Properties().durability(PaintItem.USES).setNoRepair()));
    /** Each chunk's paint: saved when not empty, synced in full when the chunk is sent and as deltas after. */
    public static final Supplier<AttachmentType<ChunkPaint>> CHUNK = ATTACHMENTS.register("paint",
            () -> AttachmentType.builder(ChunkPaint::new).serialize(ChunkPaint.CODEC, p -> !p.isEmpty()).sync(ChunkPaint.SYNC).build());
    /** The paint a falling block carries, saved with it and sent to who sees it, put back where it lands. */
    public static final Supplier<AttachmentType<Integer>> FALLING = ATTACHMENTS.register("falling_paint",
            () -> AttachmentType.builder(() -> Paint.NONE).serialize(Codec.INT).sync((holder, to) -> ToClient.canSync(to), ByteBufCodecs.INT).build());

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) for (PaintKind k : PaintKind.values()) e.accept(PaintItem.of(k));
        });
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(PaintGameTest.class));
        NeoForge.EVENT_BUS.register(PaintUse.class);
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.paint.client.PaintClient.init(modBus);
    }

    /** The paint at {@code pos} (0 when unpainted or not loaded), on either side: the client keeps the synced copy. */
    public static int get(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return Paint.NONE;
        ChunkPaint p = level.getChunkAt(pos).getExistingDataOrNull(CHUNK.get());
        return p == null ? Paint.NONE : p.get(pos);
    }

    /** Sets (0 clears) the paint at {@code pos}, server side; saved with the chunk and sent to everyone tracking it. */
    public static boolean set(Level level, BlockPos pos, int paint) {
        if (level.isClientSide() || !level.isLoaded(pos)) return false;
        LevelChunk chunk = level.getChunkAt(pos);
        ChunkPaint p = paint == Paint.NONE ? chunk.getExistingDataOrNull(CHUNK.get()) : chunk.getData(CHUNK.get());
        if (p == null || !p.put(pos, paint)) return false;
        chunk.setUnsaved(true);
        chunk.syncData(CHUNK.get());
        return true;
    }

    /**
     * A block in a server chunk changed ({@code mixin/paint/ChunkBlockChangePaintMixin}): it loses its paint when it
     * becomes another block. A state change keeps it, and so does a piston's move (the block becomes a moving piston and
     * back; {@link PaintCarry} moves the paint with it).
     */
    public static void blockChanged(LevelChunk chunk, BlockPos pos, BlockState was, BlockState now) {
        if (was.getBlock() == now.getBlock() || chunk.getLevel().isClientSide()) return;
        if (now.is(Blocks.MOVING_PISTON) || was.is(Blocks.MOVING_PISTON) && !now.isAir()) return;
        ChunkPaint p = chunk.getExistingDataOrNull(CHUNK.get());
        if (p == null || !p.put(pos, Paint.NONE)) return;
        chunk.setUnsaved(true);
        chunk.syncData(CHUNK.get());
    }
}
