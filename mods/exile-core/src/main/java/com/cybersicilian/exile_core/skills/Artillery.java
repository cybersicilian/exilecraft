package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.compat.cbc.CbcMounts;
import com.cybersicilian.exile_core.defense.TurretBlockEntity;
import com.cybersicilian.exile_core.lockpick.Locks;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import static com.cybersicilian.exile_core.skills.FightWaveTwoPerks.*;

/** The mount owns assembly, loading, direction, projectile creation and misfires. */
public final class Artillery {
    private Artillery() {}
    static void init() {
        NeoForge.EVENT_BUS.addListener(Artillery::landed);
    }
    private static boolean available(ServerPlayer p, BlockPos pos) {
        return allowed(p, pos) && !Locks.keepsOut(p.serverLevel(), pos, p);
    }
    static boolean operate(ServerPlayer p, BlockPos pos, ItemStack held) {
        if (!available(p, pos))
            return false;
        var l = p.serverLevel();
        var be = l.getBlockEntity(pos);
        if (be == null)
            return false;
        if (be instanceof TurretBlockEntity turret && has(p, PATCH))
            return turret.fort().patch(turret, p, held);
        if (!CbcMounts.isMount(be.getBlockState()))
            return false;
        var cannon = CbcMounts.gun(l, pos);
        if (cannon == null)
            return false;
        if(held.is(Items.STICK) && has(p,CLEAR_SQUIB)){
            if(cannon.getControllingPassenger()!=null && cannon.getControllingPassenger()!=p)return false;
            var shell=CbcMounts.clear(cannon);
            if(shell.isEmpty())return false;
            give(p,shell);
            sound(p,SoundEvents.IRON_TRAPDOOR_OPEN,.8f);
            return true;
        }
        if (held.isEmpty() && (has(p, CREW_CALL) || has(p, BROADSIDE) || has(p,RANGING_SHOT))) {
            if (cannon.getControllingPassenger() != null && cannon.getControllingPassenger() != p)
                return false;
            var data = state(cannon);
            if (active(cannon, "crewed") && data.hasUUID("gunner") && !Characters.is(p, data.getUUID("gunner")))
                return false;
            data.putUUID("gunner", Characters.id(p));
            data.putLong("mount", pos.asLong());
            // Index crewed mounts, without scanning all entities or limiting simultaneous guns by distance.
            var ledger = state(p);
            var mounts = ledger.getCompound("battery");
            long now = l.getGameTime();
            for (var id : java.util.Set.copyOf(mounts.getAllKeys()))
                if (mounts.getCompound(id).getLong("until") <= now) mounts.remove(id);
            var assignment = new CompoundTag();
            assignment.putLong("until", now + 2400);
            assignment.putLong("mount", pos.asLong());
            assignment.putString("dimension", l.dimension().location().toString());
            mounts.put(cannon.getStringUUID(), assignment);
            ledger.put("battery", mounts);
            start(cannon, "crewed", 2400);
            sound(p, SoundEvents.LEVER_CLICK, 1);
            return true;
        }
        if (((held.is(Items.FLINT_AND_STEEL) || held.is(com.cybersicilian.exile_core.explosive.Explosives.SLOW_MATCH.get())) || held.is(Items.TORCH)) && has(p, BROADSIDE) && crewed(cannon, p)) {
            if (!ready(p, "volley", 40))
                return false;
            var mounts = state(p).getCompound("battery");
            boolean fired = CbcMounts.volley(l, pos);
            for (var id : mounts.getAllKeys()) {
                if (id.equals(cannon.getStringUUID())) continue;
                var record = mounts.getCompound(id);
                if (record.getLong("until") <= l.getGameTime()
                        || !l.dimension().location().toString().equals(record.getString("dimension"))) continue;
                BlockPos at = BlockPos.of(record.getLong("mount"));
                if (!l.hasChunkAt(at) || !available(p, at)) continue;
                var gun = CbcMounts.gun(l, at);
                if (gun != null && id.equals(gun.getStringUUID()) && crewed(gun,p)) fired |= CbcMounts.volley(l, at);
            }
            return fired;
        }
        var d = state(cannon);
        if (!active(cannon, "crewed") || !d.hasUUID("gunner") || held.isEmpty())
            return false;
        var gunner = Characters.awake(p.server, d.getUUID("gunner"));
        if (gunner == null || gunner == p || gunner.level() != l || !gunner.blockPosition().closerThan(pos, 10)
                || !Fellows.sameParty(p, gunner) || !has(gunner, CREW_CALL))
            return false;
        var handler = l.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        if (handler == null || !ItemHandlerHelper.insertItemStacked(handler, held.copyWithCount(1), true).isEmpty())
            return false;
        if (!ItemHandlerHelper.insertItemStacked(handler, held.copyWithCount(1), false).isEmpty())
            return false;
        held.shrink(1);
        sound(p, SoundEvents.IRON_TRAPDOOR_CLOSE, 1);
        return true;
    }
    private static boolean crewed(Entity gun, ServerPlayer p) {
        return active(gun, "crewed") && state(gun).hasUUID("gunner") && Characters.is(p, state(gun).getUUID("gunner"))
                && (gun.getControllingPassenger() == null || gun.getControllingPassenger() == p);
    }
    static boolean sponge(PerkAction c) {
        var gun = CbcMounts.gun(c.l, c.b);
        if (gun == null || gun.getPersistentData().getBoolean("exile_swabbed"))
            return false;
        gun.getPersistentData().putBoolean("exile_swabbed", true);
        sound(c.p, SoundEvents.SPONGE_ABSORB, 1);
        return true;
    }
    static boolean sight(PerkAction c) {
        var gun = CbcMounts.gun(c.l, c.b);
        if (gun == null)
            return false;
        var bore=CbcMounts.bore(gun);
        if(bore==null)return false;
        Vec3 at=bore.muzzle(), v=bore.direction().scale(Turrets.CANNON.speed());
        for (int i = 0; i < 12; i++) {
            Vec3 next = at.add(v);
            if (!c.l.hasChunkAt(BlockPos.containing(next)))
                break;
            var hit = c.l.clip(new net.minecraft.world.level.ClipContext(at, next,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, gun));
            line(c.p, at, hit.getLocation());
            if (hit.getType() != HitResult.Type.MISS)
                break;
            at = next;
            v = v.add(0, -Turrets.CANNON.gravity(), 0);
        }
        return true;
    }
    /** Measure where a ranging shot actually finishes against the gunner's sight line. */
    public static void launched(Entity gun, Projectile shot) {
        var p=gun.getControllingPassenger() instanceof ServerPlayer rider ? rider :
                active(gun,"crewed") && state(gun).hasUUID("gunner") ? Characters.awake(gun.getServer(),state(gun).getUUID("gunner")) : null;
        var info = state(shot);
        info.putLong("exile_muzzle", state(gun).contains("mount")
                ? state(gun).getLong("mount") : gun.blockPosition().asLong());
        if (p != null) info.putUUID("exile_shooter", p.getUUID());
        if(p==null || p.level()!=gun.level() || !p.blockPosition().closerThan(gun.blockPosition(),24))return;
        gun.getPersistentData().remove("exile_swabbed");
        if (!has(p, RANGING_SHOT))
            return;
        var data = state(gun);
        var velocity = shot.getDeltaMovement();
        if (velocity.lengthSqr() < .01)
            return;
        if (active(gun, "adjust") && data.hasUUID("observer") && Characters.is(p, data.getUUID("observer"))) {
            var delta = readVec(data, "adjustment");
            if (delta.lengthSqr() <= .09)
                shot.setDeltaMovement(velocity.normalize().add(delta).normalize().scale(velocity.length()));
            data.remove("adjust");
            return;
        }
        var target = p.pick(128, 1, false);
        if (target.getType() != HitResult.Type.BLOCK)
            return;
        var d = state(shot);
        d.putUUID("battery", gun.getUUID());
        d.putUUID("observer", Characters.id(p));
        write(d, "origin", shot.position());
        write(d, "aim", target.getLocation());
    }
    private static void landed(EntityLeaveLevelEvent e) {
        if (!(e.getEntity() instanceof Projectile shot) || !(e.getLevel() instanceof ServerLevel l)
                || shot.getRemovalReason() == null || !shot.getRemovalReason().shouldDestroy())
            return;
        var d = shot.getPersistentData().getCompound("exile_actions");
        if (d.contains("exile_muzzle")) ArmsPerks.counter(l, shot, shot.position());
        if (!d.hasUUID("battery"))
            return;
        Entity gun = l.getEntity(d.getUUID("battery"));
        if (gun == null)
            return;
        Vec3 origin = readVec(d, "origin");
        Vec3 expected = readVec(d, "aim").subtract(origin), actual = shot.position().subtract(origin);
        if (actual.length() < 4 || expected.length() < 4)
            return;
        double lift = rangeLift(expected.horizontalDistance(), actual.horizontalDistance());
        Vec3 correction = expected.normalize().subtract(actual.normalize()).add(0, lift, 0);
        if (correction.lengthSqr() > .09)
            return;
        write(state(gun), "adjustment", correction);
        state(gun).putUUID("observer", d.getUUID("observer"));
        start(gun, "adjust", 200);
    }
    // A short round needs more elevation even if both points lie on the sight line.
    static double rangeLift(double expected, double actual) {
        return Math.clamp((expected - actual) / Math.max(4, expected) * .25, -.12, .12);
    }
    private static void write(CompoundTag d, String key, Vec3 v) {
        d.putDouble(key + "X", v.x);
        d.putDouble(key + "Y", v.y);
        d.putDouble(key + "Z", v.z);
    }
    private static Vec3 readVec(CompoundTag d, String key) {
        return new Vec3(d.getDouble(key + "X"), d.getDouble(key + "Y"), d.getDouble(key + "Z"));
    }
}
