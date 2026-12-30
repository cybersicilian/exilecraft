package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** A temporary passenger anchor over a real supporting block, in the vehicle's local coordinates. */
final class RoofSeat extends Interaction {
    private interface Deck {
        UUID id();
        Vec3 point();
        default Entity train() { return null; }
    }

    private final Deck deck;
    private final UUID owner;

    private RoofSeat(ServerPlayer p,Deck deck,Vec3 point) {
        super(EntityType.INTERACTION,p.level());
        this.deck=deck;
        owner=Characters.id(p);
        var size=saveWithoutId(new net.minecraft.nbt.CompoundTag());
        size.putFloat("height",.04f);
        size.putFloat("width",.04f);
        load(size);
        setNoGravity(true);
        setInvulnerable(true);
        setPos(point);
    }

    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPickable() { return false; }
    Entity train() { return deck.train(); }

    private static boolean clear(ServerPlayer p,Vec3 at) {
        if (at==null || !p.level().hasChunkAt(BlockPos.containing(at))) return false;
        var box=p.getBoundingBox().move(at.subtract(p.position())).deflate(.04);
        return p.level().getWorldBorder().isWithinBounds(box) && !p.level().getBlockCollisions(p,box).iterator().hasNext();
    }

    @Override public void tick() {
        super.tick();
        if (!(getFirstPassenger() instanceof ServerPlayer p) || !p.isAlive() || !Characters.is(p,owner)
                || !ExileSkills.has(p,OddJobsWaveSevenPerks.ROOF_RIDER)) { discard(); return; }
        var next=deck.point();
        if (!clear(p,next) || position().distanceToSqr(next)>16*16) { discard(); return; }
        setPos(next);
        p.resetFallDistance();
    }

    static UUID under(ServerPlayer p,boolean sit) {
        if (p.isPassenger() || p.isVehicle() || p.isFallFlying() || p.isSpectator()) return null;
        Deck deck=null;
        if (ModList.get().isLoaded("create")) deck=Rail.at(p);
        if (deck==null && ModList.get().isLoaded("sable")) deck=Ship.at(p);
        if (deck==null) return null;
        var at=deck.point();
        if (!clear(p,at) || !at.closerThan(p.position(),.85)) return null;
        if (sit) {
            var seat=new RoofSeat(p,deck,at);
            if (!p.serverLevel().addFreshEntity(seat)) return null;
            if (!p.startRiding(seat,true)) { seat.discard(); return null; }
        }
        return deck.id();
    }

    private record Rail(com.simibubi.create.content.trains.entity.CarriageContraptionEntity car,BlockPos floor) implements Deck {
        static Deck at(ServerPlayer p) {
            for (var e:p.level().getEntitiesOfClass(com.simibubi.create.content.trains.entity.CarriageContraptionEntity.class,
                    p.getBoundingBox().inflate(1))) {
                var local=e.toLocalVector(p.position(),1);
                var rail=new Rail(e,BlockPos.containing(local.add(0,-.25,0)));
                var point=rail.point();
                if (point!=null && point.closerThan(p.position(),.85)) return rail;
            }
            return null;
        }
        public Entity train() { return car; }
        public UUID id() { return car.getUUID(); }
        public Vec3 point() {
            if (!car.isAlive() || car.getContraption()==null) return null;
            var blocks=car.getContraption().getBlocks();
            var below=blocks.get(floor);
            if (below==null || !below.state().blocksMotion() || blocks.containsKey(floor.above())
                    || blocks.containsKey(floor.above(2))) return null;
            return car.toGlobalVector(floor.above().getBottomCenter(),1);
        }
    }

    private record Ship(dev.ryanhcode.sable.sublevel.ServerSubLevel ship,BlockPos floor) implements Deck {
        static Deck at(ServerPlayer p) {
            var riding=dev.ryanhcode.sable.companion.SableCompanion.INSTANCE.getTrackingSubLevel(p);
            if (!(riding instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel ship)) return null;
            var local=ship.logicalPose().transformPositionInverse(p.position());
            return new Ship(ship,BlockPos.containing(local.add(0,-.25,0)));
        }
        public UUID id() { return ship.getUniqueId(); }
        public Vec3 point() {
            var world=ship.getLevel();
            if (ship.isRemoved() || !world.hasChunkAt(floor) || !world.getBlockState(floor).blocksMotion()
                    || !world.isEmptyBlock(floor.above()) || !world.isEmptyBlock(floor.above(2))) return null;
            return ship.logicalPose().transformPosition(floor.above().getBottomCenter());
        }
    }
}
