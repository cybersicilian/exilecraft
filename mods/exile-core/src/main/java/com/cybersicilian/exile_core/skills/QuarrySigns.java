package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.calendar.Season;
import com.cybersicilian.exile_core.bestiary.BestiaryBook;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.hunt.HuntTrophies;
import com.cybersicilian.exile_core.sky.LocalSeasons;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

final class QuarrySigns {
    private static final String TARGET = "quarry_id";

    private QuarrySigns() {}

    static void register() {
        add("hunting.bedding_grounds", "empty main hand", "Scout for bedding grounds and read the local hour the animal rested.",
                c -> c.h.isEmpty(), QuarrySigns::bed);
        add("hunting.quarry_sign", "filled map covering the track", "Use the map on a print. Hold it to update the trail as the animal moves.",
                c -> c.block && c.h.is(Items.FILLED_MAP), QuarrySigns::map);
        add("hunting.legendary_game", "empty main hand", "Start a hunt once a day. Follow the lead to the toughest adult in this biome.",
                c -> c.h.isEmpty(), QuarrySigns::hunt);
        add("hunting.trophy_score", "a living quarry or a mount", "Appraise live quarry. Use an empty hand on a mount to compare scores.",
                c -> c.mob != null && HuntTrophies.earnsTrophies(c.mob.getType()), QuarrySigns::judge);
        add("hunting.hunting_lodge", "a mounted trophy in a hunting lodge", "Scout from a mounted trophy in a lodge with three trophies and a weapon rack. Keep beds and stoves outside.",
                c -> c.block && HuntTrophies.mountedAt(c.l,c.b).isPresent(), QuarrySigns::lodge);
    }

    static boolean game(Animal a) {
        return FeatKit.wild(a) && !a.isPassenger() && !a.isVehicle() && !a.isLeashed()
                && !a.getPersistentData().getCompound("exile_actions").contains("brand");
    }

    static void flush(ServerPlayer p, Animal bird) {
        if (!bird.onGround() || !game(bird) || active(bird,"startled")) return;
        for (Animal big : near(bird,Animal.class,5)) {
            if (big.getBbWidth() < .85 || !game(big) || !big.hasLineOfSight(bird)) continue;
            var away = bird.position().subtract(big.position()).multiply(1,0,1);
            if (away.lengthSqr() < .01 || away.normalize().dot(big.getDeltaMovement()) < .035) continue;
            start(bird,"startled",100);
            push(bird,away.normalize().scale(.45).add(0,.4,0));
            Cue.mark(p,big.blockPosition());
            break;
        }
    }

    static boolean scat(PerkAction c) {
        for (var v : FieldHistory.get(c.l).tracks) {
            if (c.now-v.time() > 24000) break;
            if (v.animal().isEmpty() || v.meal().isBlank() || !v.pos().closerThan(c.b,6)) continue;
            BlockPos last = v.pos();
            for (var later : FieldHistory.get(c.l).tracks) {
                if (later.time() <= v.time()) break;
                if (later.animal().equals(v.animal())) {
                    last = later.pos();
                    break;
                }
            }
            NavigationPerks.lead(c.p,last,300);
            return c.say(v.name()+" · "+v.meal()+" · "+(c.now-v.time())/20+" s ago");
        }
        return c.say("No fresh droppings.");
    }

    static boolean map(PerkAction c) {
        var saved = MapItem.getSavedData(c.h,c.l);
        if (saved == null || !ChartPerks.covers(saved,c.l,c.b)) return c.say("Outside this map.");
        for (var v : FieldHistory.get(c.l).tracks) {
            if (c.now-v.time() > 24000) break;
            if (v.animal().isEmpty() || !v.pos().closerThan(c.b,2.5)) continue;
            var species = ResourceLocation.tryParse(v.species());
            if (species == null || BestiaryBook.of(species).isEmpty()) continue;
            var tracked = HuntingPerks.trackedQuarries(c.p);
            if (!tracked.contains(v.species())) {
                var data = c.p.getPersistentData();
                data.putString(HuntingPerks.TRACKS_KEY,(tracked.isEmpty() ? "" : String.join(",",tracked)+",")+v.species());
            }
            mark(c.h,TARGET,v.animal());
            refresh(c.p);
            ExileXp.awardFirst(c.p,com.cybersicilian.exile.rules.Skill.HUNTING,3.0,"quarry:"+species);
            return c.say(v.name()+" · "+(c.now-v.time())/20+" s ago");
        }
        return c.say("No fresh bestiary print.");
    }

    static void refresh(ServerPlayer p) {
        var level = p.serverLevel();
        for (var held : p.getHandSlots()) {
            if (!held.is(Items.FILLED_MAP) || !marked(held,TARGET)) continue;
            var saved = MapItem.getSavedData(held,level);
            if (saved == null || saved.dimension != level.dimension()) continue;
            var id = read(held,TARGET);
            int n = 0;
            for (var v : FieldHistory.get(level).tracks) {
                if (level.getGameTime()-v.time() > 24000) break;
                if (!v.animal().equals(id) || !ChartPerks.covers(saved,level,v.pos())) continue;
                saved.addDecoration(n == 0 ? MapDecorationTypes.TARGET_X : MapDecorationTypes.TARGET_POINT,
                        level,"quarry_"+n,v.pos().getX()+.5,v.pos().getZ()+.5,180,n == 0 ? Component.literal(v.name()) : null);
                if (++n == 8) break;
            }
            while (n < 8) saved.removeDecoration("quarry_"+n++);
        }
    }

    /** Reuse the ten-second track sample. A still animal at night or one actually asleep leaves a bed. */
    static void rest(ServerLevel level, Animal a, CompoundTag d) {
        if (!game(a) || !a.onGround()) return;
        if (!LocalSky.nightAt(level,a.blockPosition())) return;
        if (!a.isSleeping() && (!d.contains("track") || !BlockPos.of(d.getLong("track")).closerThan(a.blockPosition(),2)
                || level.getGameTime()-d.getLong("passed") > 220)) return;
        var pos = a.blockPosition();
        d.putLong("bedground",pos.asLong());
        d.putLong("bedded",level.getGameTime());
        d.putLong("bedhour",LocalSky.solarTickOfDayAt(level,pos));
        if (kind(a).matches(".*(deer|elk|stag|reindeer|moose).*") && !a.isBaby()
                && LocalSeasons.at(level,pos).season()==Season.WINTER && !active(a,"shed"))
            d.putLong("winterBed",pos.asLong());
    }

    static boolean bed(PerkAction c) {
        var best = near(c.p,Animal.class,48).stream().filter(a -> game(a) && state(a).contains("bedground")
                && c.now-state(a).getLong("bedded") <= 24000)
                .min(Comparator.comparingDouble(a -> BlockPos.of(state(a).getLong("bedground")).distSqr(c.p.blockPosition())))
                .orElse(null);
        if (best == null) return c.say("No recent bedding grounds.");
        var d = state(best);
        int hour = (int)((d.getLong("bedhour")/1000+6)%24);
        return lead(c,best,BlockPos.of(d.getLong("bedground"))," · "+hour+":00");
    }

    static void sheds(ServerPlayer p) {
        var l = p.serverLevel();
        for (Animal a : near(p,Animal.class,40)) {
            var d = state(a);
            if (!d.contains("winterBed") || !game(a)) continue;
            var pos = BlockPos.of(d.getLong("winterBed"));
            if (!pos.closerThan(p.blockPosition(),20) || pos.closerThan(a.blockPosition(),4)
                    || !allowed(p,pos) || !l.isEmptyBlock(pos) || !ready(a,"shed",240000)) continue;
            var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(kind(a).contains("moose")
                    ? "alexsmobs:moose_antler" : "naturalist:antler"))
                    .or(() -> BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("twilightdelight:antler")))
                    .orElse(Items.BONE);
            Block.popResource(l,pos,named(item,"Shed antler"));
            Cue.mark(p,pos);
            d.remove("winterBed");
        }
    }

    static boolean hunt(PerkAction c) {
        var pos = c.p.blockPosition();
        long day = LocalSky.localDayAt(c.l,pos);
        var record = c.p.getPersistentData();
        if (record.contains(HuntingPerks.LEGENDARY_DAY_KEY) && record.getLong(HuntingPerks.LEGENDARY_DAY_KEY)>=day)
            return c.say("You have chosen today’s quarry.");
        var biome = c.l.getBiome(pos);
        var prey = near(c.p,Animal.class,64).stream()
                .filter(a -> game(a) && !a.isBaby() && !HuntingPerks.isLegendaryQuarry(a)
                        && HuntTrophies.earnsTrophies(a.getType()) && c.l.getBiome(a.blockPosition()).equals(biome))
                .max(Comparator.comparingInt(a -> HuntingPerks.trophyScore(a,0))).orElse(null);
        if (prey == null) return c.say("No adult game here.");
        prey.getPersistentData().putBoolean(HuntingPerks.LEGENDARY_KEY,true);
        record.putLong(HuntingPerks.LEGENDARY_DAY_KEY,day);
        return lead(c,prey,prey.blockPosition()," · Legendary");
    }

    static boolean judge(PerkAction c) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(c.mob.getType()).toString();
        int next = c.p.getData(HuntTrophies.KILLS).count(id)+1;
        if (HuntingPerks.isLegendaryQuarry(c.mob)) next = Math.max(50,next);
        return c.say(label(c.mob)+" · "+HuntingPerks.trophyScore(c.mob,next));
    }

    static boolean lodge(PerkAction c) {
        if (!HuntingPerks.inHuntingLodge(c.p)) return c.say("Stand inside the hunting lodge.");
        var id = HuntTrophies.mountedAt(c.l,c.b).orElse(null);
        var quarry = near(c.p,Mob.class,96).stream()
                .filter(m -> BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).equals(id) && FeatKit.wild(m)
                        && (!(m instanceof Animal a) || game(a)))
                .min(Comparator.comparingDouble(m -> m.distanceToSqr(c.p))).orElse(null);
        if (quarry == null) return c.say("No sign of that species nearby.");
        return lead(c,quarry,quarry.blockPosition(),"");
    }

    private static boolean lead(PerkAction c,Mob prey,BlockPos pos,String suffix) {
        Cue.mark(c.p,pos);
        NavigationPerks.lead(c.p,pos,1200);
        return c.say(label(prey)+suffix+" · "+pos.toShortString());
    }
}
