package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.scene.Scenes;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.DoorBlock;

/** One witness, one visit. Admin openings and existing saved visits never get an invitation. */
final class PrivateFunction {
    final UUID witness;
    private final List<BoulDelegate> cast = new ArrayList<>();
    private int age;

    PrivateFunction(UUID witness) { this.witness = witness; }

    static void invite(MinecraftServer server, long seed) {
        if (!HouseRules.privateDoor(seed)) return;
        HouseData data = HouseData.get(server);
        if (data.spent) return;
        data.invitation = seed;
        data.setDirty();
    }

    static boolean intercept(ServerPlayer p, EmporiumData.Visit v, BlockPos back, float yaw) {
        if (v.entered || !HouseRules.privateDoor(v.seed) || !Scenes.seen(p, EmporiumVisits.INTRO)
                || p.isSpectator() || !p.isAlive() || p.isPassenger()) return false;
        HouseData data = HouseData.get(p.server);
        ServerLevel house = p.server.getLevel(HouseOfBoul.LEVEL);
        if (house == null || data.spent || data.invitation != v.seed || p.level() == house) return false;
        HouseRooms.chamber(house);
        PrivateFunction show = new PrivateFunction(p.getUUID());
        if (!show.seat(house)) return false;
        var trip = new HouseData.Journey(v.door.dimension(), back, yaw, EmporiumVisits.pos(v.door));
        if (!HouseOfBoul.travel(p, house, HouseRooms.GALLERY, trip, 10)) {
            show.clear();
            return false;
        }
        data.performance = show;
        data.invitation = 0;
        data.spent = true;
        data.setDirty();
        return true;
    }

    boolean seat(ServerLevel house) {
        BlockPos center = HouseRooms.CHAMBER;
        for (var seat : HouseRules.SEATS) {
            BoulDelegate actor = HouseOfBoul.DELEGATE.get().create(house);
            if (actor == null) { clear(); return false; }
            actor.moveTo(center.getX() + seat.x() + 0.5, center.getY() + 1.5,
                    center.getZ() + seat.z() + 0.5, seat.yaw(), 0);
            actor.setCustomName(net.minecraft.network.chat.Component.literal(HouseRules.ROLL.get(cast.size()) + " Boul"));
            actor.setYHeadRot(seat.yaw());
            actor.setYBodyRot(seat.yaw());
            if (!house.addFreshEntity(actor)) { clear(); return false; }
            cast.add(actor);
        }
        return true;
    }

    void clear() {
        cast.forEach(BoulDelegate::discard);
        cast.clear();
    }

    static void shut(MinecraftServer server, HouseData.Journey trip) {
        if (trip == null || trip.door() == null) return;
        ServerLevel level = EmporiumVisits.level(server, trip.dimension());
        if (level == null) return;
        var state = level.getBlockState(trip.door());
        if (state.getBlock() instanceof DoorBlock door && state.getValue(DoorBlock.OPEN))
            door.setOpen(null, level, state, trip.door(), false);
    }

    void tick(MinecraftServer server, HouseData data) {
        ServerPlayer p = server.getPlayerList().getPlayer(witness);
        if (p == null || !p.isAlive() || p.level().dimension() != HouseOfBoul.LEVEL
                || !HouseRooms.GALLERY.closerToCenterThan(p.position(), 5)
                || ++age >= HouseRules.CLOSE || cast.stream().anyMatch(BoulDelegate::isRemoved)) {
            clear();
            data.performance = null;
            if (p != null && p.isAlive() && p.level().dimension() == HouseOfBoul.LEVEL) {
                HouseOfBoul.leave(p, data);
            } else {
                shut(server, data.visits.get(witness));
                if (p != null) data.departed(witness);
            }
            return;
        }
        int index = HouseRules.beat(age);
        if (index == cast.getFirst().beat()) return;
        for (var actor : cast) {
            actor.beat(index);
            if (age == HouseRules.FREEZE) {
                float turn = (float) Math.toDegrees(Math.atan2(actor.getX() - p.getX(), p.getZ() - actor.getZ()));
                actor.setYHeadRot(turn);
            }
        }
        if (age != HouseRules.FREEZE)
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WANDERING_TRADER_AMBIENT,
                    SoundSource.NEUTRAL, 0.45F, 1.5F + index * 0.07F);
    }
}
