package com.cybersicilian.exile_core.rockhound;

import com.cybersicilian.exile.rules.RingActs;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.bestiary.GemStacks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * Gems found in the rock (#1512, docs/gemstones.md § Finds): a {@link SpecimenTable} row with a {@code gem} gives that
 * gem uncut, at a purity rolled where it was found. Deeper and farther out is purer, and so is a hand that knows the
 * work:
 * <ul>
 *   <li><b>Depth</b>: none at sea level (y 63), a step for every 48 blocks below it, at most two.</li>
 *   <li><b>Ring</b>: a step for every four acts of the ring's first act (the Wake none, the Outlands nearly two;
 *       {@link RingActs}).</li>
 *   <li><b>Hand</b>: Mining and Gemcutting together, a step for every hundred levels (two masters, about two).</li>
 *   <li><b>Luck</b>: up to a step and a half.</li>
 * </ul>
 * The sum, rounded down, is the step on {@link GemStacks#PURITIES}: a novice near the surface in the Wake finds cracked
 * and chipped stones, a master deep in the Outlands flawless and perfect ones. Never below the row's floor.
 *
 * <p><b>Heartstone</b> (Gemcutting 90): a vein's heart is an ore block whose six faces still touch the same ore on at
 * least the row's {@code heart} sides when it is broken (more for an ore with bigger veins), a block from the inside
 * of the vein. A holder of the perk who breaks one gets that ore's own gem, one purity above the roll: break into the
 * vein's middle, not round its edges.
 */
public final class GemFinds {
    public static final String HEARTSTONE = "gemcutting.heartstone";
    private static final int SEA = 63;
    private static final double DEPTH_STEP = 48, MOST_DEPTH = 2, ACTS_A_STEP = 4, LEVELS_A_STEP = 100, LUCK = 1.5;

    private GemFinds() {}

    /** The gem a row finds here, uncut at its purity; empty when the game has no such gem. */
    static ItemStack cut(ServerPlayer player, ServerLevel level, BlockPos pos, SpecimenTable.Row row, RandomSource random) {
        return GemStacks.stack(row.gem(), GemStacks.PURITIES.get(purity(player, level, pos, row, random)));
    }

    /** The purity step a find rolls here (class note), a heart's one up, never below the row's floor. */
    static int purity(ServerPlayer player, ServerLevel level, BlockPos pos, SpecimenTable.Row row, RandomSource random) {
        return purity(player, level, pos, row.minPurity(), row.heart() > 0 ? 1 : 0, random);
    }

    /** The purity step a find rolls here (class note), {@code bonus} steps up, never below {@code floor}. */
    static int purity(ServerPlayer player, ServerLevel level, BlockPos pos, int floor, int bonus, RandomSource random) {
        double depth = Mth.clamp((SEA - pos.getY()) / DEPTH_STEP, 0, MOST_DEPTH);
        double ring = RingActs.firstAct(ExileServices.ring(level, pos)).orElse(0) / ACTS_A_STEP;
        double hand = (ExileSkills.level(player, Skill.MINING) + ExileSkills.level(player, Skill.GEMCUTTING)) / LEVELS_A_STEP;
        int step = Mth.floor(depth + ring + hand + random.nextDouble() * LUCK) + bonus;
        return Mth.clamp(Math.max(step, floor), 0, GemStacks.PURITIES.size() - 1);
    }

    /** Whether this break is a Heartstone find: the player holds the perk and the block was a heart of the row's ore. */
    static boolean heart(ServerPlayer player, ServerLevel level, BlockPos pos, SpecimenTable.Row row) {
        return ExileSkills.has(player, HEARTSTONE) && touching(level, pos, row) >= row.heart();
    }

    /** Shared by Streak Test and the actual break. Do not load adjacent terrain to look for ore. */
    public static int touching(ServerLevel level, BlockPos pos, SpecimenTable.Row row) {
        int touching = 0;
        for (Direction d : Direction.values()) {
            var other = pos.relative(d);
            if (level.hasChunkAt(other) && level.getBlockState(other).is(row.in())) touching++;
        }
        return touching;
    }
}
