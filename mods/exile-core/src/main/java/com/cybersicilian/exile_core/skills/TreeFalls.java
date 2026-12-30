package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.company.Fellows;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Bridge the cut event to the actual Dynamic Trees entity, including its serialized cargo. */
public final class TreeFalls {
    private TreeFalls() {}
    public interface Trunk {
        BlockPos exile$cut();
        Direction exile$tool();
        void exile$tool(Direction tool);
    }

    private record Cut(Direction mark, int sticks, boolean shout, boolean domino, java.util.UUID player, long tick) {}
    private static final Map<ServerLevel, Map<Long, Cut>> cuts = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<Long, Direction>> marks = new WeakHashMap<>();

    static void mark(ServerLevel level, BlockPos pos, Direction face) {
        var entries = marks.computeIfAbsent(level, l -> new LinkedHashMap<>());
        entries.put(pos.asLong(), face);
        if (entries.size() > 256) entries.remove(entries.keySet().iterator().next());
    }

    static void cut(ServerPlayer p, BlockPos pos, int branches) {
        var level = p.serverLevel();
        var notches = marks.get(level);
        Direction aim = notches == null ? null : notches.remove(pos.asLong());
        int sticks = ExileSkills.has(p, LoggingPerks.LIMBING)
                ? Math.min(LoggingPerks.MAX_STICKS, branches / LoggingPerks.BRANCHES_PER_STICK) : 0;
        boolean shout = ExileSkills.has(p, LoggingPerks.TIMBER);
        boolean domino = TreeFellPerks.canTopple() && ExileSkills.has(p, TreeFellPerks.DOMINO);
        if (aim != null || sticks > 0 || shout || domino) {
            var pending = cuts.computeIfAbsent(level, l -> new LinkedHashMap<>());
            long now = level.getGameTime();
            pending.values().removeIf(c -> now - c.tick > 4);
            pending.put(pos.asLong(), new Cut(aim, sticks, shout, domino, p.getUUID(), now));
        }
    }

    public static int start(ServerLevel level, Trunk trunk, net.minecraft.world.entity.Entity tree) {
        var pending = cuts.get(level);
        if (pending == null) return 0;
        var pos = trunk.exile$cut();
        var job = pending.remove(pos.asLong());
        if (job == null || level.getGameTime() - job.tick > 4) return 0;
        // FalloverAnimationHandler tips the crown away from the tool side.
        if (job.mark != null) trunk.exile$tool(job.mark.getOpposite());
        if (job.domino) tree.getPersistentData().putUUID(TreeFellPerks.FELLER, job.player);
        if (job.shout && level.getPlayerByUUID(job.player) instanceof ServerPlayer p)
            warn(p, pos, trunk.exile$tool().getOpposite());
        return job.sticks;
    }

    public static void branches(List<ItemStack> cargo, int sticks) {
        cargo.add(new ItemStack(Items.STICK, sticks));
        // Dry twigs are accepted directly by the kiln_kindling tag.
        cargo.add(new ItemStack(Items.DEAD_BUSH, Math.max(1, sticks / 3)));
    }

    private static void warn(ServerPlayer p, BlockPos cut, Direction fall) {
        var level = p.serverLevel();
        level.playSound(null, cut, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.PLAYERS, 1.5F, 1.4F);
        FeatCalls.ring(p);
        if (fall.getAxis().isVertical()) fall = p.getDirection();
        var side = fall.getClockWise();
        var lane = new AABB(cut.getCenter(), cut.relative(fall, LoggingPerks.CLEAR_RADIUS).getCenter()).inflate(2);
        for (var mob : level.getEntitiesOfClass(PathfinderMob.class, lane)) {
            var goal = clear(level, mob.blockPosition(), cut, side);
            if (goal != null) mob.getNavigation().moveTo(goal.getX()+.5, goal.getY(), goal.getZ()+.5, 1.3);
        }
        for (var friend : Fellows.partyNear(p, cut.getCenter(), LoggingPerks.CLEAR_RADIUS + 2)) {
            if (friend == p || !lane.contains(friend.position()) || !friend.onGround() || friend.isPassenger()
                    || friend.isShiftKeyDown()) continue;
            var goal = clear(level, friend.blockPosition(), cut, side);
            if (goal != null)
                PerkAction.push(friend, Vec3.atBottomCenterOf(goal).subtract(friend.position()).normalize().scale(.4));
        }
    }

    private static BlockPos clear(ServerLevel level, BlockPos feet, BlockPos cut, Direction side) {
        if ((feet.getX()-cut.getX()) * side.getStepX() + (feet.getZ()-cut.getZ()) * side.getStepZ() < 0)
            side = side.getOpposite();
        for (int n = 1; n <= 2; n++) {
            BlockPos step = feet.relative(side, n);
            if (!level.hasChunkAt(step) || !level.isEmptyBlock(step) || !level.isEmptyBlock(step.above())
                    || !level.getBlockState(step.below()).isFaceSturdy(level, step.below(), Direction.UP)) return null;
        }
        return feet.relative(side, 2);
    }
}
