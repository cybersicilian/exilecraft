package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.WorkerContacts;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.OddJobsWaveEightPerks;
import com.cybersicilian.exile_core.skills.SongPerks;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.Tags;

/** Audience membership comes from the town roster and the people actually within earshot. */
public final class TownMusic implements SongPerks.Audience {
    @Override public boolean resident(LivingEntity listener) {
        return listener instanceof TownspersonEntity person && !person.isSleeping()
                && person.talkPerson((ServerLevel)person.level()).isPresent();
    }

    @Override public void cheer(ServerLevel level,LivingEntity listener) {
        var data=SettlementData.get(level.getServer());
        data.resident(listener.getUUID()).ifPresent(r -> {
            var needs=r.person().needs;
            needs.community=Math.min(100,needs.community+12);
            data.setDirty();
        });
    }

    @Override public UUID wholeTown(ServerPlayer p) {
        var level=p.serverLevel();
        var town=SettlementData.get(p.server).townAt(level,p.blockPosition()).orElse(null);
        if (town==null || town.settlement.people.isEmpty()) return null;
        for (var member:town.settlement.people) {
            if (!(level.getEntity(member.id) instanceof TownspersonEntity body)
                    || !body.isAlive() || body.isSleeping() || body.distanceToSqr(p)>32*32) return null;
        }
        return town.settlement.id;
    }

    @Override public void listen(ServerPlayer p,int[] notes) {
        var level=p.serverLevel();
        var data=SettlementData.get(p.server);
        UUID artist=Characters.id(p);
        boolean serenade=ExileSkills.has(p,OddJobsWaveEightPerks.SERENADE);
        boolean encore=ExileSkills.has(p,OddJobsWaveEightPerks.ENCORE);
        var town=data.townAt(level,p.blockPosition()).orElse(null);
        if (!serenade && town==null) return;
        Set<UUID> heard=new HashSet<>();
        for (var body:level.getEntitiesOfClass(TownspersonEntity.class,p.getBoundingBox().inflate(32),
                e -> e.isAlive() && !e.isSleeping() && e.distanceToSqr(p)<=32*32)) {
            var r=data.resident(body.getUUID()).orElse(null);
            if (r==null) continue;
            if (serenade && body.distanceToSqr(p)<=144 && window(p,body,r.person().bed)
                    && court(body.getPersistentData(),artist,r.town().settlement.day)) {
                r.person().feel(artist,Relationship.Event.COURTED);
                data.setDirty();
                level.sendParticles(ParticleTypes.HEART,body.getX(),body.getY()+2,body.getZ(),3,.2,.1,.2,.01);
                p.displayClientMessage(Component.literal("♪ ").append(body.getDisplayName()).append(" heard your serenade"),true);
            }
            if (r.town()==town) heard.add(body.getUUID());
        }
        if (town==null) return;
        if (encore) invite(p,town,artist,heard);
        var people=town.settlement.people;
        if (notes.length>0 && !people.isEmpty() && people.stream().allMatch(r -> heard.contains(r.id))
                && town.anthem.adopt(artist,notes)) {
            data.setDirty();
            p.displayClientMessage(Component.literal("♪ "+town.settlement.name+" has adopted your song"),true);
        }
    }

    static boolean court(CompoundTag memory,UUID artist,long day) {
        String key="exileSerenade";
        var today=memory.getCompound(key);
        if (!today.contains("day") || today.getLong("day")!=day) {
            today=new CompoundTag();
            today.putLong("day",day);
            memory.put(key,today);
        }
        if (today.getBoolean(artist.toString())) return false;
        today.putBoolean(artist.toString(),true);
        return true;
    }

    /** The glass must be above the musician and separate them from this resident and their bed. */
    static boolean window(ServerPlayer p,TownspersonEntity body,Long packed) {
        var level=p.serverLevel();
        if (packed==null) return false;
        var bed=BlockPos.of(packed);
        if (!level.hasChunkAt(bed) || !level.getBlockState(bed).is(net.minecraft.tags.BlockTags.BEDS)
                || !bed.closerToCenterThan(body.position(),6)) return false;
        for (var side:Direction.Plane.HORIZONTAL) for (int d=1;d<=3;d++) for (int y=1;y<=5;y++) {
            var pane=p.blockPosition().relative(side,d).above(y);
            if (!level.hasChunkAt(pane) || !pane.closerThan(bed,6)) continue;
            var state=level.getBlockState(pane);
            if (!state.is(Tags.Blocks.GLASS_PANES) && !state.is(Tags.Blocks.GLASS_BLOCKS)) continue;
            var inward=net.minecraft.world.phys.Vec3.atLowerCornerOf(side.getNormal());
            if (bed.getCenter().subtract(pane.getCenter()).dot(inward)<=0
                    || body.position().subtract(pane.getCenter()).dot(inward)<=0) continue;
            var ray=level.clip(new ClipContext(p.getEyePosition(),pane.getCenter(),ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,p));
            if (ray.getBlockPos().equals(pane) && ray.getType()==HitResult.Type.BLOCK) return true;
        }
        return false;
    }

    private static void invite(ServerPlayer p,SettlementData.Town town,UUID artist,Set<UUID> heard) {
        var data=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        var key="exileEncore_"+artist;
        var old=data.getCompound(key);
        var s=town.settlement;
        long now=p.level().getGameTime();
        if (old.hasUUID("town") && old.getUUID("town").equals(s.id)) {
            if (now<old.getLong("again")) return;
            Set<UUID> guests=new HashSet<>();
            for (var id:old.getList("listeners",Tag.TAG_INT_ARRAY)) {
                var listener=s.person(net.minecraft.nbt.NbtUtils.loadUUID(id)).orElse(null);
                if (listener==null || !available(p,listener.id)) continue;
                guests.add(listener.id);
                WorkerContacts.of(s,listener).ties().forEach((who,tie) -> {
                    if (tie==WorkerContacts.Tie.FRIEND && s.person(who).isPresent() && available(p,who)) guests.add(who);
                });
            }
            if (!guests.isEmpty()) {
                Gatherings.call(new Gatherings.Gathering(UUID.randomUUID(),"encore",s.id,p.blockPosition(),null,
                        now,now+600,Gatherings.CROWD_ROAM,guests,Set.of()));
                p.displayClientMessage(Component.literal("♪ Encore · "+guests.size()+" invited"),true);
                old.putLong("again",now+1200);
            }
        }
        if (heard.size()<2) return;
        var next=new CompoundTag();
        var ids=new ListTag();
        for (var id:heard) ids.add(net.minecraft.nbt.NbtUtils.createUUID(id));
        next.putUUID("town",s.id);
        next.putLong("again",now+1200);
        next.put("listeners",ids);
        data.put(key,next);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG,data);
    }

    private static boolean available(ServerPlayer p,UUID id) {
        return p.serverLevel().getEntity(id) instanceof TownspersonEntity who && who.isAlive()
                && !who.isSleeping() && !who.fights() && !who.keepsPost() && who.getTarget()==null
                && Payroll.station(p.serverLevel(),who).isEmpty();
    }
}
