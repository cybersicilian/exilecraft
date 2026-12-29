package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.house.HouseData;
import com.cybersicilian.exile_core.lockpick.Locks;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.tags.*;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import static com.cybersicilian.exile_core.skills.OddJobsWaveEightPerks.*;

/** Fixed work belongs to the placed block, independent of the player's current loadout. */
final class FieldSites {
    private FieldSites() {}
    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, FieldSites::piston);
        NeoForge.EVENT_BUS.addListener(FieldSites::spawn);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, FieldSites::impact);
    }

    static boolean mark(ServerPlayer p, BlockPos b, String kind) {
        var l = p.serverLevel();
        if (!allowed(p, b) || Locks.keepsOut(l, b, p)) return false;
        var data = FieldMarks.get(l);
        var current = data.sites.get(b.asLong());
        if (current != null && kind.equals("mortar") && current.getString("kind").equals("wall")
                && !current.getBoolean("mortared")) {
            current.putBoolean("mortared", true);
            data.setDirty();
            return true;
        }
        if (data.sites.size() >= 4096 || current != null) return false;
        var t = new CompoundTag();
        t.putLong("pos", b.asLong());
        t.putString("kind", kind);
        t.putString("block", name(l.getBlockState(b)));
        t.putUUID("owner", Characters.id(p));
        t.putLong("end", Long.MAX_VALUE);
        data.sites.put(b.asLong(), t);
        data.setDirty();
        return true;
    }

    private static void piston(PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !event.getPistonMoveType().isExtend && !event.getState().is(Blocks.STICKY_PISTON)) return;
        if (FieldMarks.get(level).sites.isEmpty()) return;
        var moving = event.getStructureHelper();
        if (moving == null || !moving.resolve()) return;
        for (var pos : moving.getToPush()) {
            var mark = FieldMarks.get(level).sites.get(pos.asLong());
            if (mark != null && (mark.getString("kind").equals("mortar") || mark.getBoolean("mortared"))) {
                event.setCanceled(true);
                return;
            }
        }
    }

    // Never force terrain generation to count a vein. Show an explicit lower bound at the frontier.
    static void seam(ServerPlayer p, BlockPos origin) {
        var l = p.serverLevel();
        var rock = l.getBlockState(origin).getBlock();
        var seen = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        queue.add(origin);
        boolean partial = false;
        int count = 0;
        while (!queue.isEmpty() && count < 1024) {
            var b = queue.removeFirst();
            if (!seen.add(b)) continue;
            if (!l.hasChunkAt(b)) {
                partial = true;
                continue;
            }
            if (!l.getBlockState(b).is(rock)) continue;
            count++;
            for (Direction side : Direction.values()) queue.add(b.relative(side));
        }
        tell(p, p, rock.getName().getString() + " × " + count + (partial || !queue.isEmpty() ? "+" : ""));
    }

    private static HouseData.House house(ServerLevel l, BlockPos b) {
        var data = HouseData.get(l.getServer());
        return data.ownerAt(l.dimension().location().toString(), b).map(data::of).orElse(null);
    }

    static boolean clearHouse(ServerPlayer p, BlockPos b) {
        var l = p.serverLevel();
        var home = house(l, b);
        if (home == null || home.bed == null || home.bounds.length < 6 || !Characters.is(p, home.owner)) return false;
        var a = home.bounds;
        var bounds = new AABB(a[0], a[1], a[2], a[3]+1, a[4]+1, a[5]+1);
        if (!l.getEntitiesOfClass(Silverfish.class, bounds, Silverfish::isAlive).isEmpty()) return false;
        return mark(p, home.bed, "pestFree");
    }

    private static void spawn(MobSpawnEvent.PositionCheck e) {
        if (!(e.getEntity() instanceof Silverfish pest)) return;
        ServerLevel l = e.getLevel().getLevel();
        var home = house(l, pest.blockPosition());
        if (home == null || home.bed == null) return;
        var site = FieldMarks.get(l).sites.get(home.bed.asLong());
        if (site != null && site.getString("kind").equals("pestFree") && home.owner.equals(site.getUUID("owner")))
            e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }

    private static void impact(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof ThrownPotion brew) || !brew.getItem().is(Items.SPLASH_POTION)
                || !(brew.getOwner() instanceof ServerPlayer p) || !has(p, FUMIGATE)) return;
        var l = p.serverLevel();
        Vec3 hit = e.getRayTraceResult().getLocation();
        boolean cleared = false;
        for (var pest : l.getEntitiesOfClass(Silverfish.class, AABB.ofSize(hit, 8, 8, 8))) {
            if (pest.distanceToSqr(hit) <= 16)
                cleared |= pest.hurt(l.damageSources().indirectMagic(brew, p), pest.getMaxHealth());
        }
        if (e.getRayTraceResult() instanceof BlockHitResult block) {
            var b = block.getBlockPos();
            var s = l.getBlockState(b);
            if (s.getBlock() instanceof InfestedBlock nest && allowed(p, b) && !Locks.keepsOut(l,b,p))
                cleared |= l.setBlockAndUpdate(b, nest.hostStateByInfested(s));
        }
        if (cleared) {
            Cue.done(l, BlockPos.containing(hit));
            ExileXp.awardFirst(p, Skill.named("pest_control"), 5.0, "fumigate");
        }
    }
}
