package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.sky.LocalSky;

final class FieldWays {
    private static final Map<ServerPlayer,Deque<Step>> tracks=new WeakHashMap<>();
    record Step(Vec3 at,long expires,ServerLevel level) {}
    static void init() {
        ServerPerkTicks.add(e->tick((ServerPlayer)e.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p) sync(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e)->{
            if (e.getEntity() instanceof ServerPlayer p) sync(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p) {
                if (has(p, ExplorationPerks.WORLDWALKER))
                    state(p).putLong("arrival:" + p.level().dimension().location(), p.blockPosition().asLong());
                sync(p);
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.item.ItemTossEvent e)->{
            if(e.getPlayer() instanceof ServerPlayer p && has(p,"wayfarer.drop_the_pack") && is(e.getEntity().getItem(),".*(backpack|satchel|pack|rucksack).*")) {
                e.getEntity().setUnlimitedLifetime(); e.getEntity().setTarget(p.getUUID());
                state(p).putUUID("pack",e.getEntity().getUUID()); pin(p,"Pack",p.blockPosition());
            }
        });
        NeoForge.EVENT_BUS.addListener((ItemEntityPickupEvent.Post e)->{
            if(e.getPlayer() instanceof ServerPlayer p && state(p).hasUUID("pack")
                    && state(p).getUUID("pack").equals(e.getItemEntity().getUUID())) {
                state(p).remove("pack"); state(p).remove("pinPack"); sync(p);
            }
        });
        add("bomb_squad.flag_it", "red banner", "Flag the charge for your party.",
                c -> c.h.is(Items.RED_BANNER) && c.edit() && ChargeMarks.near(c.l,c.b.relative(c.face)), ChargeMarks::flag);
        Coaching.init();
        add("coaching.blow_the_whistle", "a whistle or horn and a party member", "Aim at a spot up to 48 blocks away. Party members within 32 blocks see it for fifteen seconds.",
                c -> c.hand(".*(whistle|horn)"), c -> {
            var party=Fellows.partyNear(c.p,c.p.position(),32).stream().filter(q -> q != c.p && q.isAlive()).toList();
            if(party.isEmpty() || !ready(c.p,"whistle",60)) return false;
            sound(c.p,SoundEvents.NOTE_BLOCK_FLUTE.value(),2);
            var spot=c.p.pick(48,1,false).getLocation();
            for(var q:party) {
                Cue.mark(q,BlockPos.containing(spot));
                NavigationPerks.lead(q,BlockPos.containing(spot),300);
            }
            return true;
        });
        add("exploration.cairn", "three stones", "Mark this spot on the atlas. Crouch to see the landmark in the distance.",
                c -> c.edit() && c.h.is(ThrownStones.PEBBLES) && c.h.getCount()>=3, c -> { c.h.shrink(3); pin(c.p,"Cairn",c.b); Cue.mark(c.p,c.b); return true; });
        add("exploration.rubbing", "paper", "Press paper to decorative stonework. Use the rubbing to locate another matching block. The Ledger keeps the first location.",
                c -> c.h.is(Items.PAPER) && (marked(c.h, "rubbing")
                        || c.at(".*(chiseled|chiselled|carved|ruin|mossy|cracked|decorated|engraved|stone_brick).*")),
                FieldWays::rubbing);
        add("exploration.way_to_camp", "a campfire or open sky", "Mark a lit campfire. Look up under open sky to find it again. Without a mark you get a bearing to your bed.",
                c -> c.block && CampfireBlock.isLitCampfire(c.s) || c.p.getXRot() < -25
                        && c.l.canSeeSky(BlockPos.containing(c.p.getEyePosition())), c -> {
            String key = "camp:" + c.l.dimension().location();
            if (c.block && CampfireBlock.isLitCampfire(c.s)) {
                c.data.putLong(key, c.b.asLong());
                Cue.mark(c.p, c.b);
                return true;
            }
            BlockPos home = c.data.contains(key) ? BlockPos.of(c.data.getLong(key)) : Houses.bed(c.p,c.l.dimension());
            if (home == null && c.p.getRespawnDimension() == c.l.dimension()) home = c.p.getRespawnPosition();
            if (home == null) return false;
            NavigationPerks.lead(c.p, home, 1200);
            return true;
        });
        add("exploration.blaze_trail", "a blade, axe or clay ball", "Mark a tree or stone on your party’s atlases. Mark it again to remove it.",
                c -> c.edit() && (c.s.is(BlockTags.LOGS) || c.s.is(BlockTags.BASE_STONE_OVERWORLD))
                        && (c.h.is(HuntingPerks.KNIVES) || c.h.is(ItemTags.AXES) || c.h.is(ItemTags.SWORDS)
                        || c.h.is(Items.CLAY_BALL)), FieldWays::blaze);
        add("exploration.map_sense", "a filled map", "Read the distance and bearing to the nearest destination, or the centre of an unmarked map.",
                c -> c.h.is(Items.FILLED_MAP), ExplorationPerks::bearing);
        add("exploration.worldwalker", "a map or compass", "Give your party a bearing back to the place you entered this world.",
                c -> (c.h.is(Items.COMPASS) || c.h.is(Items.FILLED_MAP))
                        && c.data.contains("arrival:" + c.l.dimension().location()), c -> {
            var arrival = BlockPos.of(c.data.getLong("arrival:" + c.l.dimension().location()));
            pin(c.p, "Crossing", arrival);
            for (var q : Fellows.partyAwake(c.p))
                if (q != c.p && q.level() == c.l) pin(q, "Crossing", arrival);
            return true;
        });
        add("getting_lost.asking_for_directions", "a villager or townsperson", "Ask for a compass bearing to the nearest town in this world for one day.",
                c -> c.town() && FieldSociety.host != null, OffMap::ask);
        add("getting_lost.climb_for_a_look", "a treetop", "Follow the nearest light or smoke pot on your compass for thirty seconds.",
                c -> c.l.getBlockState(c.p.getOnPos()).is(BlockTags.LEAVES), c -> light(c));
        add("history.date_it", "masonry", "Inspect the masonry for a date. Without a building date, look for a record within 24 blocks.",
                c -> c.at(".*(stone|brick|ruin|pillar|deepslate|tuff|basalt|andesite|granite|diorite).*"),
                c -> c.say(com.cybersicilian.exile_core.history.SiteHistory.inspect(c.p,c.b)
                        .orElse("No date survives here.")));
        add("navigation.thumb_a_bearing", "", "Take a distant bearing.",
                c -> true, c -> { NavigationPerks.lead(c.p,BlockPos.containing(c.p.pick(128,1,false).getLocation()),12000); return true; });
        add("navigation.follow_the_water", "a stream", "Read the flow.",
                c -> FieldCraft.byWater(c), c -> water(c));
        add("observation.second_glance", "", "Inspect a block or creature twice.",
                c -> c.block || c.target != null, c -> {
            String odd = SecondGlance.read(c.p,c.target,c.b,true);
            return c.say(odd == null ? "Look again" : odd);
        });
        add("observation.count_heads", "", "Count everyone in sight.",
                c -> true, c -> c.say("× "+near(c.p,LivingEntity.class,24).stream().filter(c.p::hasLineOfSight).count()));
        add("performance.muster", "", "Call nearby allies to your position for fifteen seconds.",
                c -> true, c -> {
                    sound(c.p,SoundEvents.BELL_BLOCK,1);
                    for (var ally : Fellows.partyNear(c.p,c.p.position(),32)) if (ally != c.p)
                        NavigationPerks.lead(ally,c.p.blockPosition(),300);
                    return true;
                });
        add("plundering.all_clear", "a clear campfire", "Signal that camp is clear.",
                c -> c.block && CampfireBlock.isLitCampfire(c.s) && near(c.p,net.minecraft.world.entity.monster.Monster.class,16).isEmpty(), c -> { party(c,c.b); return true; });
        add("scholar.margin_notes", "spyglass", "Save the block in your Ledger and follow the bearing for one minute.",
                c -> c.h.is(Items.SPYGLASS), c -> {
            var hit=c.p.pick(96,1,false);
            if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) return false;
            var at=block.getBlockPos();
            if (!c.l.hasChunkAt(at)) return false;
            var blockName = c.l.getBlockState(at).getBlock().getName();
            LedgerNotes.add(c.p.server,Characters.id(c.p),"%s",
                    List.of(blockName.copy().append(" · " + at.toShortString())));
            NavigationPerks.lead(c.p,at,1200);
            return true;
        });
        add("scholar.compare", "an item in each hand", "Compare remaining uses and the gem beads each piece is worth.",
                c -> !c.h.isEmpty() && !c.o.isEmpty(), c -> {
            Cue.read(c.p,List.of(compare(c.h),compare(c.o))); return true;
        });
        add("scholar.footnote", "named paper", "Add a private place note.",
                c -> c.block && c.h.is(Items.PAPER) && c.h.has(DataComponents.CUSTOM_NAME), c -> note(c,label(c.h)));
        add("smuggling.lantern_code", "a lantern", "Flash the all-clear to nearby allies.",
                c -> c.hand(".*lantern"), c -> { for(var q:Fellows.partyNear(c.p,c.p.position(),64)) { glance(q,c.p); Cue.show(q,c.p.blockPosition(),c.h); } return true; });
        add("social.head_count", "", "See which party members are away.",
                c -> true, c -> {
            var away=Fellows.partyAwake(c.p).stream().filter(q->q.level()!=c.l || q.distanceTo(c.p)>32).map(Entity::getName).toList();
            if(away.isEmpty()) return c.say("✓");
            Cue.read(c.p,away); return true;
        });
        add("social.rendezvous", "a named item and a party", "Use the name in your hand for a meeting place on party maps.",
                c -> c.block && c.h.has(DataComponents.CUSTOM_NAME) && Fellows.party(c.p).isPresent(),
                c -> partyMark(c.p,c.b,label(c.h),false));
        add("spelunking.guide_string", "string", "Tie a guide line at the entrance.",
                c -> c.h.is(Items.STRING) && c.block, c -> { c.h.shrink(1); c.data.putLong("entrance",c.b.asLong()); NavigationPerks.lead(c.p,c.b,12000); return c.buff("thread",12000); });
        add("stargazing.name_a_star", "named paper at night", "Name the star you face.",
                c -> clear(c) && c.h.is(Items.PAPER) && c.h.has(DataComponents.CUSTOM_NAME), c -> {
            c.data.putString("star",label(c.h)); c.data.putFloat("pitch",c.p.getXRot()); c.data.putFloat("yaw",c.p.getYRot());
            return note(c,label(c.h));
        });
        add("stargazing.constellation", "a named star at night", "Join your star to the one you face.",
                c -> clear(c) && c.data.contains("star"), c -> {
            for(ServerPlayer q:Fellows.partyNear(c.p,c.p.position(),24))
                line(q,star(c.p),c.p.getEyePosition().add(c.p.getLookAngle().scale(12)));
            return true;
        });
        add("wayfarer.road_song", "", "Sing to keep pack animals moving.",
                c -> true, c -> { sound(c.p,SoundEvents.NOTE_BLOCK_FLUTE.value(),1); return c.buff("roadSong",600); });
    }
    static Component compare(ItemStack s) {
        String wear = s.isDamageableItem() ? " · " + (s.getMaxDamage()-s.getDamageValue()) + "/" + s.getMaxDamage() : "";
        return s.getHoverName().copy().append(wear + " · " +
                com.cybersicilian.exile_core.purse.Purse.format(TradePerks.baseFairUnit(s)));
    }
    private static boolean rubbing(PerkAction c) {
        if (marked(c.h, "rubbing")) {
            var id = net.minecraft.resources.ResourceLocation.tryParse(read(c.h, "rubbing"));
            if (id == null) return false;
            var block = BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
            if (block == null || block == Blocks.AIR) return false;
            var at = c.p.blockPosition();
            var matches = BlockSense.near(c.l, at, 16, s -> s.is(block), 512);
            for (var other : matches) {
                if (other.distSqr(at) < 16) continue;
                NavigationPerks.lead(c.p, other, 600);
                Cue.mark(c.p, other);
                return true;
            }
            return false;
        }
        var block = c.s.getBlock();
        var copy = named(Items.PAPER, "Rubbing · " + block.getName().getString());
        mark(copy, "rubbing", BuiltInRegistries.BLOCK.getKey(block).toString());
        return c.make(copy) && note(c, label(copy));
    }

    static boolean note(PerkAction c,String text) {
        LedgerNotes.add(c.p.server,Characters.id(c.p),"%s",List.of(Component.literal(text+" · "+c.b.toShortString())));
        Cue.done(c.l,c.b); return true;
    }
    private static boolean clear(PerkAction c) { return c.p.getXRot()<0 && !c.l.isRaining() && LocalSky.nightAt(c.l,c.b) && c.l.canSeeSky(c.p.blockPosition()); }
    static Vec3 star(ServerPlayer p) { return p.getEyePosition().add(Vec3.directionFromRotation(state(p).getFloat("pitch"),state(p).getFloat("yaw")).scale(12)); }
    static boolean water(PerkAction c) {
        for(var b:BlockPos.betweenClosed(c.b.offset(-1,-1,-1),c.b.offset(1,1,1))) {
            var f=c.l.getFluidState(b); if(!f.is(FluidTags.WATER)) continue;
            var flow=f.getFlow(c.l,b);
            if(flow.lengthSqr()>.001) { NavigationPerks.lead(c.p,BlockPos.containing(b.getCenter().add(flow.scale(16))),300); return true; }
        } return false;
    }
    static boolean light(PerkAction c) {
        var b = OffMap.beacon(c.l,c.p.blockPosition());
        if (b == null) return false;
        Cue.mark(c.p,b);
        NavigationPerks.lead(c.p,b,600);
        return true;
    }
    static void pin(ServerPlayer p,String key,BlockPos pos) {
        state(p).putLong("pin"+key,pos.asLong());
        state(p).putString("world"+key,p.level().dimension().location().toString());
        NavigationPerks.lead(p,pos,1200); sync(p);
    }
    static void party(PerkAction c,BlockPos pos) {
        pin(c.p,"Meeting",pos);
        for(ServerPlayer q:Fellows.partyAwake(c.p)) if(q!=c.p && q.level()==c.l) pin(q,"Meeting",pos);
    }
    private static String trailKey(ServerPlayer p) {
        return "blazes:" + p.level().dimension().location();
    }

    private static boolean blaze(PerkAction c) {
        String key = trailKey(c.p);
        long point = c.b.asLong();
        boolean remove = java.util.Arrays.stream(c.data.getLongArray(key)).anyMatch(x -> x == point);
        var recipients = new HashSet<>(Fellows.partyAwake(c.p));
        recipients.add(c.p);
        for (var player : recipients) {
            if (player.level() != c.l) continue;
            var data = state(player);
            long[] trail = java.util.Arrays.stream(data.getLongArray(key)).filter(x -> x != point).toArray();
            if (!remove) {
                int start = Math.max(0, trail.length - 11);
                trail = java.util.Arrays.copyOfRange(trail, start, trail.length + 1);
                trail[trail.length - 1] = point;
            }
            data.putLongArray(key, trail);
            sync(player);
        }
        Cue.mark(c.p, c.b);
        return true;
    }

    private static final Map<ServerPlayer,UUID> SHOWN = new WeakHashMap<>();
    static boolean partyMark(ServerPlayer p,BlockPos pos,String label,boolean tag) {
        var company = Fellows.party(p).orElse(null);
        if (company==null) return false;
        var data = FieldMarks.get(p.serverLevel());
        var pin = data.partyPins.computeIfAbsent(company.id(),id -> new CompoundTag());
        pin.putUUID("party",company.id());
        String key = tag ? "Tag" : "Meeting";
        String title = label.replaceAll("\\s+"," ").strip();
        if (title.isEmpty()) return false;
        pin.putString(key,title.substring(0,title.offsetByCodePoints(0,Math.min(32,title.codePointCount(0,title.length())))));
        pin.putLong(key+"At",pos.asLong());
        data.setDirty();
        sync(p);
        for (ServerPlayer q:Fellows.partyAwake(p)) if (q.level()==p.level()) sync(q);
        return true;
    }

    static void sync(ServerPlayer p) {
        var d=state(p);
        var rows=new ArrayList<String>(); rows.add("#pins");
        for(String key:List.of("Cairn","Pack","Meeting","Charge","Crossing","Destination")) if(d.contains("pin"+key) && d.getString("world"+key).equals(p.level().dimension().location().toString()))
            rows.add(key+" "+d.getLong("pin"+key));
        var team = Fellows.party(p).orElse(null);
        if (team==null) SHOWN.remove(p);
        else {
            SHOWN.put(p,team.id());
            var pins = FieldMarks.get(p.serverLevel()).partyPins.get(team.id());
            if (pins!=null) for (String key:List.of("Meeting","Tag")) if (pins.contains(key))
                rows.add(key+"·"+pins.getString(key)+" "+pins.getLong(key+"At"));
        }
        int number = 0;
        for (long point : d.getLongArray(trailKey(p))) rows.add("Blaze·" + (++number) + " " + point);
        com.cybersicilian.exile_core.net.ToClient.send(p,new PerkAction.Choices(rows));
    }
    static void tick(ServerPlayer p) {
        if(p.tickCount%10!=0) return;
        var d=state(p); var l=p.serverLevel();
        if (p.tickCount%20==0 && !Objects.equals(SHOWN.get(p),Fellows.party(p).map(c->c.id()).orElse(null))) sync(p);
        if (d.contains("pinCharge") && d.getString("worldCharge").equals(l.dimension().location().toString())) {
            var pos = BlockPos.of(d.getLong("pinCharge"));
            if (l.hasChunkAt(pos) && (!ChargeMarks.banner(l,pos) || !ChargeMarks.near(l,pos))) {
                d.remove("pinCharge");
                sync(p);
            }
        }
        if(has(p,"getting_lost.retrace") || has(p,"wayfarer.beaten_path") || active(p,"thread")) {
            var path=tracks.computeIfAbsent(p,key->new ArrayDeque<>());
            while(!path.isEmpty() && (path.getFirst().level!=l || path.getFirst().expires<l.getGameTime() || path.size()>=360)) path.removeFirst();
            if(p.onGround() && (path.isEmpty() || path.getLast().at.distanceToSqr(p.position())>2))
                path.add(new Step(p.position().add(0,.1,0),l.getGameTime()+(active(p,"thread")?12000:3600),l));
            if (has(p,"wayfarer.beaten_path") && p.tickCount%20 == 0) {
                for (ServerPlayer ally : Fellows.partyAwake(p)) {
                    if (ally == p || ally.level()!=l || ally.distanceToSqr(p)<256) continue;
                    int visible=0;
                    for (var step : path.reversed()) {
                        if (step.at.distanceToSqr(ally.position())>=256 || step.at.distanceToSqr(p.position())<256) continue;
                        var v=step.at;
                        l.sendParticles(ally,ParticleTypes.COMPOSTER,true,v.x,v.y,v.z,1,0,0,0,0);
                        if (++visible==24) break;
                    }
                }
            }
            int count=0;
            for(var step:path.reversed()) if(step.at.distanceToSqr(p.position())<256 && ++count<=24) {
                var v=step.at;
                if(has(p,"wayfarer.beaten_path")) Cue.motes(l,v,ParticleTypes.COMPOSTER,1,.05);
                if(has(p,"getting_lost.retrace") || active(p,"thread")) l.sendParticles(p,ParticleTypes.END_ROD,true,v.x,v.y,v.z,1,0,0,0,0);
            }
        }
        if (p.isShiftKeyDown() && p.onGround() && has(p,"sneaking.shadow_step")) ShadowRoute.show(p);
        if(p.tickCount%40!=0) return;
        if(has(p,"stargazing.name_a_star") && d.contains("star") && LocalSky.nightAt(l,p.blockPosition()) && !l.isRaining() && p.getXRot()<0) {
            var v=star(p); l.sendParticles(p,ParticleTypes.END_ROD,true,v.x,v.y,v.z,4,.05,.05,.05,0);
            if(p.getLookAngle().dot(v.subtract(p.getEyePosition()).normalize())>.995) tell(p,p,d.getString("star"));
        }
        if(active(p,"roadSong")) for(var m:near(p,net.minecraft.world.entity.animal.horse.AbstractChestedHorse.class,12))
            if(FieldAnimals.ours(m,p)) m.getNavigation().moveTo(p,1.25);
        if (has(p, "exploration.by_ear") && p.getDeltaMovement().horizontalDistanceSqr() < .0001) {
            near(p, Mob.class, 12).stream().filter(m -> !m.isSilent() && !p.hasLineOfSight(m)
                    && m.getAmbientSoundInterval() > 0 && LorePerks.studied(p, m))
                    .min(Comparator.comparingDouble(m -> m.distanceToSqr(p))).ifPresent(m -> {
                        p.playNotifySound(SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, .4F, 1.5F);
                        tell(p, m, m.getType().getDescription().getString());
                    });
        }
    }
}
