package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile_command.compat.CommonsRoles.Home;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_command.role.growth.YardSite;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** Clear an authorized stockpile by hand. The ordinary fixture pass ropes the cleared ground.
 * The worker drops the actual harvest on site, where a hauler can collect it once there is space. */
final class YardWork extends Work {
    private static final String CLAIM = "prepare_yard";
    private static final int PAUSE = 80, RETRY = 2400;
    private final Map<BlockPos, Long> refused = new HashMap<>();
    private long next;
    private Home home;
    private YardSite site;
    private int cursor, swing;

    YardWork(PathfinderMob mob) { super(mob); }

    boolean start(Home town) {
        if (!town.equals(home)) {
            home = town;
            refused.clear();
            next = 0;
        }
        return find();
    }

    @Override public boolean find() {
        var level = (ServerLevel) mob.level();
        long now = level.getGameTime();
        if (now < next && next - now <= PAUSE) return false;
        next = now + PAUSE;
        if (home == null || WorkLoad.recorded(mob)) return false;
        String key = Hand.townKey(level, mob);
        if (GoalClaims.inTown(mob.getUUID(), CLAIM, key, now) != 0) return false;
        refused.values().removeIf(t -> now >= t || t - now > RETRY);
        site = YardSite.find(level, home, refused::containsKey).orElse(null);
        if (site == null || site.work().isEmpty()) return false;
        GoalClaims.hold(mob.getUUID(), CLAIM, key, key, now);
        cursor = swing = 0;
        return true;
    }

    @Override public boolean tick() {
        if (site == null || cursor >= site.work().size()) return false;
        var level = (ServerLevel) mob.level();
        var stroke = site.work().get(cursor);
        var p = stroke.at();
        if (!level.hasChunkAt(p) || !level.getBlockState(p).equals(stroke.expected())) return false;
        if (!walk(p, 2.7)) {
            if (!lost()) return true;
            gaveUp();
            return false;
        }
        mob.getLookControl().setLookAt(p.getCenter());
        if (++swing < 10) return true;
        swing = 0;
        if (!site.allows(level, home, stroke)) return false;
        var drops = Block.getDrops(stroke.expected(), level, p, null, mob, ItemStack.EMPTY);
        if (!level.destroyBlock(p, false, mob)) {
            gaveUp();
            return false;
        }
        mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        for (var stack : drops) WorkLoad.putDown(mob, stack, home.town());
        return ++cursor < site.work().size();
    }

    @Override public void gaveUp() {
        if (site != null) refused.put(site.corner(), mob.level().getGameTime() + RETRY);
    }

    @Override public int finished() { return cursor; }
    @Override public Task task() { return Task.BUILDING; }

    @Override public void stop() {
        super.stop();
        GoalClaims.release(mob.getUUID());
        site = null;
    }
}
