package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.carry.Carrying;
import com.cybersicilian.exile_core.data.ExileAttachments;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.SkillXpTable;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Giant trees pay Logging per tree, not per log (#71; Ian's call of 29 Nov 2026). A mod that grows a tree too big for
 * Dynamic Trees (Exile Wilderness' great and elder redwoods, trunks 5 and 7 wide and up to 160 tall) records it with
 * {@link #grown}: where its trunk stands, how far its foot reaches, and its size. The tree is felled when a player
 * breaks the last log of its foot (the trunk's lowest layer, within the foot radius), and that player is paid once,
 * as for felling {@link #logsWorth} ordinary logs (the skill XP table's award for an oak log). The record goes with the
 * payout, so each tree pays once. The trunk's own blocks pay calories and no XP per log (their entries in the skill XP
 * table), so the thousands of logs above the cut cannot be farmed.
 *
 * <p>Records live on the chunk the trunk stands in, as a chunk attachment that world generation writes too (NeoForge
 * carries it to the finished chunk). A tree whose foot was cleared by something other than a player (an explosion, a
 * machine) keeps its record and never pays. Kept as trunk position to a packed foot radius and log count.
 */
public final class GiantTrees {
    /** The widest foot a record may claim; also how far from a broken log the records are looked for. */
    public static final int MAX_FOOT = 8;
    /** The most ordinary logs one tree is worth. */
    public static final int MAX_LOGS = 512;

    public GiantTrees() {}

    /**
     * A giant tree of trunk {@code width} and {@code height} now stands with its trunk centred on {@code base} (the
     * lowest trunk layer), its foot reaching {@code footRadius} blocks from the centre. Call it from world generation
     * (a {@code WorldGenLevel}) or a sapling (a {@code ServerLevel}).
     */
    public static void grown(LevelAccessor level, BlockPos base, int footRadius, int width, int height) {
        ChunkAccess c = level.getChunk(base);
        c.getData(ExileAttachments.GIANT_TREES).put(base.asLong(), pack(Math.min(footRadius, MAX_FOOT), logsWorth(width, height)));
        c.setUnsaved(true);
    }

    /** How many ordinary logs felling a tree of this trunk width and height is worth: a quarter of width by height. */
    public static int logsWorth(int width, int height) {
        return Math.clamp((long) width * height / 4, 1, MAX_LOGS);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player instanceof FakePlayer || player.isCreative()) return;
        if (!event.getState().is(BlockTags.LOGS) || Carrying.moving(player)) return;
        int logs = felled(event.getLevel(), event.getPos());
        if (logs <= 0) return;
        SkillXpTable.Award a = SkillXpTable.INSTANCE.forBlock(Blocks.OAK_LOG.defaultBlockState());
        if (a != null && a.trains(Skill.LOGGING)) ExileXp.award(player, Skill.LOGGING, a.xp() * logs);
    }

    /**
     * The log at {@code cut} is about to be broken: if it is the last log of a recorded tree's foot, forgets the tree
     * and answers what it was worth in ordinary logs; otherwise 0.
     */
    static int felled(LevelAccessor level, BlockPos cut) {
        for (int cx = SectionPos.blockToSectionCoord(cut.getX() - MAX_FOOT); cx <= SectionPos.blockToSectionCoord(cut.getX() + MAX_FOOT); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(cut.getZ() - MAX_FOOT); cz <= SectionPos.blockToSectionCoord(cut.getZ() + MAX_FOOT); cz++) {
                ChunkAccess c = level.getChunk(cx, cz, ChunkStatus.FULL, false);
                if (c == null || !c.hasData(ExileAttachments.GIANT_TREES)) continue;
                Long2LongOpenHashMap trees = c.getData(ExileAttachments.GIANT_TREES);
                for (Long2LongMap.Entry t : trees.long2LongEntrySet()) {
                    BlockPos base = BlockPos.of(t.getLongKey());
                    int foot = foot(t.getLongValue());
                    if (base.getY() != cut.getY() || base.distToCenterSqr(cut.getCenter()) > (foot + 0.5) * (foot + 0.5)) continue;
                    if (footStands(level, base, foot, cut)) return 0;
                    trees.remove(t.getLongKey());
                    c.setUnsaved(true);
                    return logs(t.getLongValue());
                }
            }
        }
        return 0;
    }

    /** Whether any log other than {@code cut} is left in the foot's layer within {@code foot} of the centre. */
    private static boolean footStands(LevelAccessor level, BlockPos base, int foot, BlockPos cut) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -foot; dx <= foot; dx++) {
            for (int dz = -foot; dz <= foot; dz++) {
                if (dx * dx + dz * dz > (foot + 0.5) * (foot + 0.5)) continue;
                p.set(base.getX() + dx, base.getY(), base.getZ() + dz);
                if (!p.equals(cut) && level.getBlockState(p).is(BlockTags.LOGS)) return true;
            }
        }
        return false;
    }

    static long pack(int foot, int logs) { return (long) foot << 32 | logs & 0xFFFFFFFFL; }

    static int foot(long packed) { return (int) (packed >>> 32); }

    static int logs(long packed) { return (int) packed; }
}
