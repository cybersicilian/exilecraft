package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.house.RoomUses;
import com.cybersicilian.exile_core.stamina.Stamina;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import static com.cybersicilian.exile_core.skills.OddJobsWaveEightPerks.*;

public final class Naps {
    private Naps() {}
    private static final String SEAT = "exile_wall_rest", DREAM = "dreaming";

    static void init() {
        ServerPerkTicks.add(Naps::sleeping);
        NeoForge.EVENT_BUS.addListener(Naps::wake);
        NeoForge.EVENT_BUS.addListener(Naps::seat);
        Hammocks.init();
    }

    static boolean wall(ServerPlayer p) {
        if (!p.onGround() || p.isPassenger() || p.isSleeping() || p.isSpectator()) return false;
        var pos = p.blockPosition();
        for (var side : Direction.Plane.HORIZONTAL) {
            BlockPos at = pos.relative(side);
            if (p.level().getBlockState(at).isFaceSturdy(p.level(),at,side.getOpposite())
                    && p.getBoundingBox().inflate(.16,0,.16).intersects(new net.minecraft.world.phys.AABB(at))) return true;
        }
        return false;
    }

    static boolean sit(PerkAction c) {
        if (!wall(c.p) || !allowed(c.p,c.p.blockPosition())) return false;
        return mount(c,c.p.position(),true);
    }

    static boolean onStore(PerkAction c) {
        if (c.p.isPassenger() || c.p.isSleeping() || c.p.isSpectator() || c.p.isFallFlying()) return false;
        var shape=c.s.getCollisionShape(c.l,c.b);
        if (shape.isEmpty()) return false;
        double y=shape.max(Direction.Axis.Y);
        var top=c.b.getBottomCenter().add(0,y,0);
        if (y<=0 || !top.closerThan(c.p.position(),2.25)
                || !c.l.noCollision(c.p,c.p.getBoundingBox().move(top.subtract(c.p.position())).deflate(.02))) return false;
        return mount(c,top,false);
    }

    private static boolean mount(PerkAction c, net.minecraft.world.phys.Vec3 at, boolean rest) {
        var seat = EntityType.INTERACTION.create(c.l);
        if (seat == null) return false;
        var tag = seat.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        tag.putFloat("width",.01f);
        tag.putFloat("height",.32f);
        seat.load(tag);
        seat.setPos(at);
        if (!rest) seat.getPersistentData().putLong("exile_hoard_seat",c.b.asLong());
        seat.getPersistentData().putLong(SEAT,c.now+200);
        if (!c.l.addFreshEntity(seat)) return false;
        if (!c.p.startRiding(seat,true)) {
            seat.discard();
            return false;
        }
        return true;
    }

    private static void seat(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Interaction seat) || !(seat.level() instanceof ServerLevel level)
                || !seat.getPersistentData().contains(SEAT)) return;
        if (seat.getFirstPassenger() instanceof ServerPlayer p && p.isAlive() && p.hurtTime==0) {
            var data=seat.getPersistentData();
            boolean store=data.contains("exile_hoard_seat");
            if (level.getGameTime()<data.getLong(SEAT) && (!store ||
                    level.getBlockEntity(BlockPos.of(data.getLong("exile_hoard_seat"))) instanceof net.minecraft.world.Container)) return;
            if (!store) {
                Stamina.refill(p);
                Cue.done(level,p.blockPosition());
            }
        }
        seat.ejectPassengers();
        seat.discard();
    }

    static boolean dreaming(ServerPlayer p) {
        return p.isSleeping() && active(p,DREAM);
    }

    private static void sleeping(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount%5!=0 || !p.isSleeping() && !FeatRest.virtual(p)) return;
        if (has(p,EARLY_BIRD)) {
            var raid = p.serverLevel().getRaidAt(p.blockPosition());
            if (raid != null && raid.isActive() && raid.getGroupsSpawned()==0 && alert(p)) return;
        }
        if (p.isSleeping() && has(p,DREAM_WALK) && FeatKit.night(p) && FeatKit.once(p,"dream_walk",1)) {
            start(p,DREAM,600);
            FightSync.send(p,false);
        }
    }

    /** Called on a confirmed muster before an invasion or raid sends its band into town. */
    public static void warning(ServerLevel level, BlockPos center) {
        for (var p : level.players())
            if (p.blockPosition().closerThan(center,96) && (p.isSleeping() || FeatRest.virtual(p)) && has(p,EARLY_BIRD)) alert(p);
    }

    private static boolean alert(ServerPlayer p) {
        if (FeatKit.feat(p,"heavy_sleeper")) return false;
        if (p.isSleeping()) p.stopSleepInBed(true,true);
        if (FeatRest.virtual(p)) {
            state(p).remove("asleep");
            p.serverLevel().updateSleepingPlayerList();
        }
        Cue.done(p.serverLevel(),p.blockPosition());
        return true;
    }

    private static void wake(PlayerWakeUpEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (state(p).contains(DREAM)) {
            state(p).remove(DREAM);
            FightSync.send(p,false);
        }
        if (!has(p,SLEEP_TALK) || FieldSociety.host==null) return;
        BlockPos bed = p.getSleepingPos().orElse(null);
        if (bed == null) return;
        var level = p.serverLevel();
        for (Mob person : level.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(32),PerkAction::town)) {
            if (!person.isAlive() || !RoomUses.sharesRoom(level,bed,person.blockPosition())) continue;
            String want = FieldSociety.host.story(p,person,"wants");
            String dream = want.isBlank() ? FieldSociety.host.story(p,person,"news") : want;
            if (dream.isBlank()) continue;
            p.sendSystemMessage(person.getDisplayName().copy().append(" · ☾ " + dream));
            return;
        }
    }
}
