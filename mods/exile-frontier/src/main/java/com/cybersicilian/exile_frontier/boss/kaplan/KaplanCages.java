package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/**
 * The Pit Hall's six fire cages (docs/bosses/23-kaplan.md, Summon and arena; the Hand's Cage Throw, #1942): braziers
 * in iron bars on chains over the Pit's side gaps, at his hood. From phase 3 his Hand snaps one off its chain and
 * throws it; the cage's blocks go ({@link FightBlocks}), so the Hall darkens as they go, and a leash reset or his
 * death hangs every one again. The chains stay where they hang.
 */
final class KaplanCages {
    private final KaplanEntity him;
    private final FightBlocks[] cages = new FightBlocks[KaplanArena.CAGES];
    /** A bit per cage still on its chain. */
    private int hung = (1 << KaplanArena.CAGES) - 1;

    KaplanCages(KaplanEntity him) {
        this.him = him;
    }

    /** Notes each cage as it hangs now, unless a save already noted it. */
    void settle(ServerLevel level, KaplanArena arena) {
        for (int i = 0; i < cages.length; i++) {
            FightBlocks loaded = cages[i];
            cages[i] = new FightBlocks(arena.cageBox(i));
            if (loaded != null && loaded.taken() && loaded.box().equals(cages[i].box())) {
                cages[i] = loaded;
            } else {
                cages[i].take(level);
            }
        }
    }

    /** Cages still hanging. */
    int left() {
        return Integer.bitCount(hung);
    }

    boolean hangs(int i) {
        return (hung & (1 << i)) != 0;
    }

    /** The hanging cage nearest {@code to}, or -1 when none is left. */
    int nearest(Vec3 to) {
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < cages.length; i++) {
            if (!hangs(i)) continue;
            double d = Vec3.atCenterOf(him.arena().cage(i)).distanceToSqr(to);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /** Cage i's chain snaps: its blocks go with his hand. Returns where it hung. */
    Vec3 snap(ServerLevel level, int i) {
        hung &= ~(1 << i);
        if (cages[i] != null) cages[i].clear(level);
        BlockPos at = him.arena().cage(i);
        return Vec3.atCenterOf(at);
    }

    /** Every cage hung again, burning (a reset, his death). */
    void restoreAll(ServerLevel level) {
        for (FightBlocks cage : cages) {
            if (cage != null) cage.restore(level);
        }
        hung = (1 << KaplanArena.CAGES) - 1;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Hung", hung);
        ListTag list = new ListTag();
        for (FightBlocks cage : cages) list.add(cage == null ? new CompoundTag() : cage.save());
        tag.put("Cages", list);
        return tag;
    }

    void load(CompoundTag tag, KaplanArena arena, HolderGetter<Block> blocks) {
        if (!tag.contains("Hung")) return;
        hung = tag.getInt("Hung") & ((1 << KaplanArena.CAGES) - 1);
        ListTag list = tag.getList("Cages", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), cages.length); i++) {
            cages[i] = new FightBlocks(arena.cageBox(i));
            cages[i].load(list.getCompound(i), blocks);
        }
    }
}
