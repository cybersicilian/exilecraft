package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.purse.Purse;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** A short distraction at a visible, reachable store. The lure ends on damage, loss of the bait or loss of its owner. */
final class HoardLure {
    private static final String WAIT = "hoardLure";
    private static final Map<Monster,Bait> LURED = new WeakHashMap<>();
    private record Bait(UUID owner, BlockPos at, WeakReference<Container> chest, long until, Path route) {}
    private HoardLure() {}

    static void register() {
        add("hoarding.hoard_glare", "a chest with 16 loose gem beads", "Draw up to six nearby monsters to the chest for ten seconds.",
                c -> c.block && !active(c.p,WAIT) && stocked(HomeChests.chest(c.p,c.b,false)), HoardLure::draw);
        NeoForge.EVENT_BUS.addListener(HoardLure::tick);
        NeoForge.EVENT_BUS.addListener(HoardLure::target);
        NeoForge.EVENT_BUS.addListener(HoardLure::hit);
    }

    static boolean stocked(Container chest) {
        if (chest == null) return false;
        int count = 0;
        for (int i=0; i<HomeChests.size(chest); i++) {
            var stack = chest.getItem(i);
            if (Purse.value(stack) > 0 && (count += stack.getCount()) >= 16) return true;
        }
        return false;
    }

    static boolean visible(Monster mob, BlockPos at) {
        var hit = mob.level().clip(new ClipContext(mob.getEyePosition(), at.getCenter(), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, mob));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(at);
    }

    private static Path route(Monster mob, BlockPos at) {
        for (var dir : Direction.Plane.HORIZONTAL) {
            var end = at.relative(dir);
            if (!mob.level().hasChunkAt(end)) continue;
            Path path = mob.getNavigation().createPath(end,0);
            if (path != null && path.canReach()) return path;
        }
        return null;
    }

    private static boolean draw(PerkAction c) {
        var chest = HomeChests.chest(c.p,c.b,false);
        if (!stocked(chest) || active(c.p,WAIT)) return false;
        int moved = 0;
        for (var m : c.l.getEntitiesOfClass(Monster.class, new AABB(c.b).inflate(12))) {
            if (LURED.containsKey(m) || !m.isAlive() || m.isNoAi() || m.isPassenger() || m.isAlliedTo(c.p)
                    || m.getType().is(Tags.EntityTypes.BOSSES) || !m.position().closerThan(c.b.getCenter(),12)
                    || m.position().closerThan(c.b.getCenter(),2) || !visible(m,c.b)) continue;
            Path route = route(m,c.b);
            if (route == null || !m.getNavigation().moveTo(route,1.1)) continue;
            m.setTarget(null);
            if (m.getTarget() != null) {
                m.getNavigation().stop();
                continue;
            }
            LURED.put(m, new Bait(Characters.id(c.p),c.b.immutable(),new WeakReference<>(chest),c.l.getGameTime()+200,route));
            if (++moved >= 6) break;
        }
        if (moved == 0) return false;
        start(c.p,WAIT,600);
        Cue.done(c.l,c.b);
        return true;
    }

    private static boolean keep(Monster m, Bait bait) {
        if (!(m.level() instanceof ServerLevel level) || !m.isAlive() || m.isRemoved() || m.getTarget() != null
                || level.getGameTime() >= bait.until || !level.hasChunkAt(bait.at)) return false;
        var p = Characters.awake(level.getServer(),bait.owner);
        var box = bait.chest.get();
        if (p == null || !p.isAlive() || p.level() != level || !has(p,OddJobsWaveFivePerks.HOARD_GLARE)
                || box == null || HomeChests.chest(p,bait.at,false) != box || !stocked(box)) return false;
        m.getLookControl().setLookAt(bait.at.getX()+0.5,bait.at.getY()+0.5,bait.at.getZ()+0.5);
        return m.position().closerThan(bait.at.getCenter(),2.5) || m.getNavigation().moveTo(bait.route,1.1);
    }

    private static void release(Monster m, Bait bait) {
        if (bait != null && m.getNavigation().getPath() == bait.route) m.getNavigation().stop();
    }

    private static void tick(ServerTickEvent.Post e) {
        if (LURED.isEmpty() || e.getServer().getTickCount() % 5 != 0) return;
        LURED.entrySet().removeIf(entry -> {
            var m = entry.getKey();
            var bait = entry.getValue();
            if (m == null) return true;
            if (m.getServer() != e.getServer() || keep(m,bait)) return false;
            release(m,bait);
            return true;
        });
    }

    private static void target(LivingChangeTargetEvent e) {
        if (e.getEntity() instanceof Monster m && !m.level().isClientSide && e.getNewAboutToBeSetTarget() != null
                && LURED.containsKey(m)) e.setCanceled(true);
    }

    private static void hit(LivingDamageEvent.Post e) {
        if (e.getEntity() instanceof Monster m && !m.level().isClientSide && e.getNewDamage() > 0)
            release(m,LURED.remove(m));
    }
}
