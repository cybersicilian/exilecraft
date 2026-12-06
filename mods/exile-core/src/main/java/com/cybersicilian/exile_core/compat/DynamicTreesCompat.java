package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.SkillXpTable;
import com.cybersicilian.exile_core.skills.LoggingPerks;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Dynamic Trees (mod id {@code dynamictrees}). Its branches are in {@code #minecraft:logs}, so breaking one trains
 * Logging through the skill XP table like any log. One cut fells everything above it, though, so this pays the rest of
 * the felled tree too: the table's Logging XP and calories for each further branch block above the cut, up to
 * {@link #MAX_BRANCHES}. Same skill, one action.
 */
final class DynamicTreesCompat {
    static final int MAX_BRANCHES = 128;
    static final TagKey<Block> BRANCHES =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCompat.DYNAMIC_TREES, "branches"));

    private DynamicTreesCompat() {}

    static void init(IEventBus game) {
        game.register(new DynamicTreesCompat());
    }

    @SubscribeEvent
    public void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player instanceof FakePlayer || player.isCreative()) return;
        if (!event.getState().is(BRANCHES)) return;
        SkillXpTable.Award a = SkillXpTable.INSTANCE.forBlock(event.getState());
        if (a == null || !a.trains(Skill.LOGGING)) return;
        int rest = branchesAbove(event.getLevel(), event.getPos());
        if (rest <= 0) return;
        LoggingPerks.felled(player, event.getPos(), rest);
        ExileXp.of(player).calories().drain(a.calories() * rest);
        ExileXp.award(player, Skill.LOGGING, a.xp() * rest);
    }

    /** Branch blocks joined to {@code cut} at or above its height, not counting the cut itself. */
    static int branchesAbove(LevelAccessor level, BlockPos cut) {
        Set<BlockPos> seen = new HashSet<>();
        seen.add(cut);
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(cut);
        int count = 0;
        while (!open.isEmpty() && count < MAX_BRANCHES) {
            BlockPos at = open.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = at.relative(d);
                if (n.getY() < cut.getY() || !seen.add(n) || !level.getBlockState(n).is(BRANCHES)) continue;
                open.add(n);
                if (++count >= MAX_BRANCHES) break;
            }
        }
        return count;
    }
}
