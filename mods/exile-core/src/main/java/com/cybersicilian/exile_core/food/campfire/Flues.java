package com.cybersicilian.exile_core.food.campfire;

import com.cybersicilian.exile_core.data.ExileAttachments;
import com.cybersicilian.exile_core.net.ToClient;
import com.mojang.serialization.Codec;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.attachment.AttachmentType;

/** Fire and candle blocks have no block entity. Keep the ignited positions with their chunk. */
public final class Flues {
    private Flues() {}

    public static AttachmentType<Set<Long>> type() {
        Codec<Set<Long>> codec = Codec.LONG.listOf().xmap(HashSet::new, java.util.List::copyOf);
        return AttachmentType.<Set<Long>>builder(() -> new HashSet<>())
                .serialize(codec, set -> !set.isEmpty())
                .sync((holder, to) -> ToClient.canSync(to),
                        ByteBufCodecs.collection(HashSet::new, ByteBufCodecs.VAR_LONG))
                .build();
    }

    public static boolean chimney(net.minecraft.server.level.ServerPlayer player) {
        return com.cybersicilian.exile_core.skills.ExileSkills.has(player,
                com.cybersicilian.exile_core.skills.ConstructionCraftPerks.GOOD_DRAW);
    }

    public static void firing(Level level, BlockPos at, net.minecraft.server.level.ServerPlayer lighter) {
        if (level.isClientSide) return;
        set(level.getChunkAt(at), at, lighter != null
                && (chimney(lighter) || com.cybersicilian.exile_core.skills.FeatKit.feat(lighter, "flue") && !level.canSeeSky(at.above())));
    }

    public static boolean lit(BlockState s) {
        return s.getBlock() instanceof BaseFireBlock || s.getBlock() instanceof AbstractCandleBlock
                && s.getValue(AbstractCandleBlock.LIT);
    }

    public static boolean vented(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        var set = level.getChunkAt(pos).getExistingDataOrNull(ExileAttachments.FLUES.get());
        return set != null && set.contains(pos.asLong());
    }

    public static void set(LevelChunk chunk, BlockPos at, boolean enabled) {
        var type = ExileAttachments.FLUES.get();
        var set = enabled ? chunk.getData(type) : chunk.getExistingDataOrNull(type);
        if (set != null && (enabled ? set.add(at.asLong()) : set.remove(at.asLong()))) {
            chunk.setUnsaved(true);
            chunk.syncData(type);
        }
    }
}
