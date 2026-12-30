package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.skills.TownGossip;
import com.cybersicilian.exile_legends.folk.Towns;
import com.cybersicilian.exile_legends.raids.RaidManager;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.raid.Raider;

/** Only a real post or a guard taking up pursuit counts as a successful report. */
final class TownReports implements TownGossip.Reports {
    private static SettlementData.Town home(ServerPlayer p, Mob who) {
        if (!(who instanceof TownspersonEntity) || !who.isAlive() || who.isBaby() || who.isSleeping()
                || p.level() != who.level() || p.distanceToSqr(who) > 36 || !p.hasLineOfSight(who)) return null;
        return SettlementData.get(p.server).townAt(p.serverLevel(),p.blockPosition())
                .filter(t -> t.settlement.person(who.getUUID()).isPresent()).orElse(null);
    }

    @Override public boolean reeve(ServerPlayer p, Mob speaker) {
        var town = home(p,speaker);
        return town != null && ReeveRules.hasReeve(town.settlement)
                && speaker.getUUID().equals(ReeveData.get(p.server).reeve(town.settlement.id));
    }

    @Override public boolean request(ServerPlayer p, Mob speaker) {
        var town = home(p,speaker);
        if (town == null || !reeve(p,speaker)) return false;
        var data = ReeveData.get(p.server);
        var ask = ReeveRules.extra(town.settlement,DailyTick.goods,data.open(town.settlement.id),Towns.day(p.server),
                data::newId,id -> ReeveHooks.picture(id).isPresent()).orElse(null);
        if (ask == null) return false;
        data.asks.add(ask);
        data.setDirty();
        Cue.read(p,List.of(Component.literal(town.settlement.name + " · " + ReeveHooks.what(ask))));
        return true;
    }

    @Override public boolean onWatch(ServerPlayer p, Mob speaker) {
        var town = home(p,speaker);
        return town != null && speaker instanceof TownspersonEntity guard && guard.freeToRespond(p,town.settlement.id);
    }

    private static boolean exposed(ServerPlayer p, Mob target) {
        return (target instanceof Raider || RaidManager.raider(target)) && target.isAlive() && p.distanceToSqr(target) <= 24 * 24
                && !target.isInvisibleTo(p) && !target.isAlliedTo(p) && p.hasLineOfSight(target);
    }

    @Override public boolean alert(ServerPlayer p, Mob speaker) {
        var town = home(p,speaker);
        if (town == null || !(speaker instanceof TownspersonEntity guard) || !guard.freeToRespond(p,town.settlement.id)) return false;
        var level = p.serverLevel();
        var id = town.settlement.id;
        var leaderId = TownGossip.camp(p);
        if (leaderId != null) {
            var band = com.cybersicilian.exile_legends.raids.RaidData.get(p.server).leaders.get(leaderId);
            if (band != null && band.town.equals(id) && band.hasLair && band.lairBuilt && !band.deserted
                    && band.status == com.cybersicilian.exile_legends.raids.RaidLeader.Status.ESCAPED) {
                var camp = new net.minecraft.core.BlockPos(band.lairX,town.center.getY(),band.lairZ);
                if (!guard.marchTo(p,id,camp)) return false;
                int sent = 1;
                for (var other : level.getEntitiesOfClass(TownspersonEntity.class,guard.getBoundingBox().inflate(12))) {
                    if (other == guard || other.distanceToSqr(guard)>144 || town.settlement.person(other.getUUID()).isEmpty()) continue;
                    if (other.marchTo(p,id,camp) && ++sent==3) break;
                }
                TownGossip.reported(p);
                level.playSound(null,guard.blockPosition(),SoundEvents.BELL_BLOCK,SoundSource.NEUTRAL,.9F,1.15F);
                Cue.read(p,List.of(Component.literal(sent+" → "+camp.getX()+", "+camp.getZ())));
                return true;
            }
        }
        var target = level.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(24),m -> exposed(p,m))
                .stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if (target == null || !guard.intercept(p,id,target)) return false;
        int count = 1;
        for (var other : level.getEntitiesOfClass(TownspersonEntity.class,guard.getBoundingBox().inflate(12))) {
            if (other == guard || other.distanceToSqr(guard) > 144 || town.settlement.person(other.getUUID()).isEmpty()) continue;
            if (other.intercept(p,id,target)) count++;
            if (count == 3) break;
        }
        level.playSound(null,guard.blockPosition(),SoundEvents.BELL_BLOCK,SoundSource.NEUTRAL,0.9F,1.15F);
        Cue.mark(p,target.blockPosition());
        return true;
    }
}
