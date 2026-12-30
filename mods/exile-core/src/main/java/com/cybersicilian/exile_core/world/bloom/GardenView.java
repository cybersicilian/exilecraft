package com.cybersicilian.exile_core.world.bloom;

import com.cybersicilian.exile.rules.growth.BloomStage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Only the stage of tended flowers travels with a chunk. Field marks own their saved dates and gardeners. */
public record GardenView(Map<Long, BloomStage> flowers) {
    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    private static final GardenView EMPTY = new GardenView(Map.of());
    private static final Supplier<AttachmentType<GardenView>> VIEW = TYPES.register("garden_blooms",
            () -> AttachmentType.builder(() -> EMPTY).sync(new Sync()).build());

    public static void init(IEventBus bus) { TYPES.register(bus); }

    @Nullable
    public static BloomStage at(Level level, BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        var view = chunk == null ? null : chunk.getExistingDataOrNull(VIEW.get());
        return view == null ? null : view.flowers.get(pos.asLong());
    }

    public static void show(ServerLevel level, BlockPos pos, @Nullable BloomStage stage) {
        if (at(level,pos) == stage) return;
        var chunk = level.getChunkAt(pos);
        var previous = chunk.getExistingDataOrNull(VIEW.get());
        var changes = new HashMap<>(previous == null ? EMPTY.flowers : previous.flowers);
        if (stage == null) changes.remove(pos.asLong());
        else changes.put(pos.asLong(), stage);
        chunk.setData(VIEW.get(), new GardenView(Map.copyOf(changes)));
    }

    private static final class Sync implements AttachmentSyncHandler<GardenView> {
        @Override public boolean sendToPlayer(IAttachmentHolder holder, ServerPlayer to) {
            return ToClient.canSync(to);
        }

        @Override public void write(RegistryFriendlyByteBuf buf, GardenView view, boolean initialSync) {
            buf.writeMap(view.flowers, (b,pos) -> b.writeLong(pos), (b,stage) -> b.writeEnum(stage));
        }

        @Override public GardenView read(IAttachmentHolder holder, RegistryFriendlyByteBuf buf, @Nullable GardenView previous) {
            Map<Long,BloomStage> flowers = buf.readMap(b -> b.readLong(), b -> b.readEnum(BloomStage.class));
            var old = previous == null ? EMPTY.flowers : previous.flowers;
            if (holder instanceof LevelChunk chunk && chunk.getLevel().isClientSide()) {
                var cells = new HashSet<>(old.keySet());
                cells.addAll(flowers.keySet());
                for (long cell : cells) {
                    if (flowers.get(cell) == old.get(cell)) continue;
                    var pos = BlockPos.of(cell);
                    var block = chunk.getBlockState(pos);
                    chunk.getLevel().sendBlockUpdated(pos,block,block,Block.UPDATE_CLIENTS);
                }
            }
            return new GardenView(Map.copyOf(flowers));
        }
    }
}
