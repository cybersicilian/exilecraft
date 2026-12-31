package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.SkillGains;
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
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.purse.Purse;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.event.level.NoteBlockEvent;

public final class FieldSongs {
    private FieldSongs() {}
    static boolean instrument(PerkAction c) { return OddJobsWaveEightPerks.isInstrument(c.h); }
    static void init() {
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,FieldSongs::note);
        NeoForge.EVENT_BUS.addListener(FieldSongs::use);
        ServerPerkTicks.add(e -> tick((ServerPlayer)e.getEntity()));
        add("carousing.bar_song", "an instrument and a tavern audience", "Play for at least one awake patron. Allies in the room within ten blocks join in and recover for five seconds. Wait a minute to play again.",
                c -> instrument(c) && !active(c.p, "barSong") && TavernPerks.venue(c) != null, TavernPerks::chorus);
        add("musicianship.hum_a_few_bars", "paper after hearing a song", "Write down the last tune you heard.",
                c -> c.h.is(Items.PAPER) && c.data.contains("tune"), c -> c.make(named(Items.PAPER,"♫ "+c.data.getString("tune"))));
        add("musicianship.busk", "a hat on solid ground", "Set out your hat. Play nearby for tips, then retrieve it.",
                c -> c.edit() && (c.hand(".*(hat|helmet|cap)") || FieldMarks.markedAt(c.l,c.b,"hat")), c -> hat(c));
        add("performance.sound_the_hour", "a horn at twilight", "Wake sleepers and sound the local hour.",
                c -> c.hand(".*horn") && twilight(c), c -> hour(c,true));
        add("performance.tune_up", "an instrument", "Tune up to recover from the next missed beat.",
                c -> instrument(c), c -> c.buff("tuned",1200));
        add("performance.play_a_request", "an instrument and a townsperson", "Hear their request. Play it back with that instrument.",
                c -> c.town() && instrument(c), c -> {
            String song=c.data.getString("lastSong");
            if(song.isEmpty()) song=title(c.h);
            c.data.putUUID("audience",c.mob.getUUID()); c.data.putString("request",song);
            return c.say("Play “"+song+"” for me.");
        });
        add("performance.count_in", "an instrument", "Keep holding the instrument for four beats. Musicians within ten blocks crouch to join.",
                c -> instrument(c), c -> {
            if (counts.containsKey(c.p)) return false;
            counts.put(c.p,new Count(c.h,c.now));
            sound(c.p,SoundEvents.WOODEN_BUTTON_CLICK_ON,1);
            return true;
        });
        add("performance.hum_along", "an instrument near a crouching ally", "Lead a chorus. Nearby allies can hum along.",
                c -> instrument(c), c -> play(c));
        add("watchkeeping.sound_off", "night watch", "Call the local hour to reassure nearby townsfolk.",
                c -> LocalSky.nightAt(c.l,c.b) && c.h.isEmpty(), c -> hour(c,false));
    }
    static void note(NoteBlockEvent.Play e) {
        if(e.isCanceled() || !(e.getLevel() instanceof ServerLevel l)) return;
        HandPlayed.sounded(l,e.getPos(),e.getVanillaNoteId());
        for(var p:l.players())
            if(p.isShiftKeyDown() && p.blockPosition().closerThan(e.getPos(),12) && has(p,"musicianship.hum_a_few_bars"))
                remember(p,SongPerks.noteName(e.getVanillaNoteId()));
    }
    static void remember(ServerPlayer p,String note) {
        var d=state(p);
        String tune=(active(p,"music")?d.getString("tune")+" ":"")+note;
        d.putString("tune",tune.substring(Math.max(0,tune.length()-96))); start(p,"music",80);
    }
    static void use(PlayerInteractEvent.RightClickItem e) {
        if(e.getEntity() instanceof ServerPlayer p && (FightWaveTwoPerks.isInstrument(e.getItemStack()) || OddJobsWaveEightPerks.isInstrument(e.getItemStack())
                || e.getItemStack().getItem() instanceof net.minecraft.world.item.InstrumentItem)
                && !p.getCooldowns().isOnCooldown(e.getItemStack().getItem())) heard(p,null,e.getItemStack());
    }
    static boolean play(PerkAction c) {
        sound(c.p,SoundEvents.NOTE_BLOCK_HARP.value(),1);
        heard(c.p,null); return true;
    }
    static boolean hat(PerkAction c) {
        var sites=FieldMarks.get(c.l);
        if(FieldMarks.markedAt(c.l,c.b,"hat")) {
            var t=sites.sites.get(c.b.asLong());
            if(!Characters.is(c.p,t.getUUID("owner"))) return false;
            give(c.p,ItemStack.parseOptional(c.l.registryAccess(),t.getCompound("hat")));
            sites.sites.remove(c.b.asLong()); sites.setDirty(); return true;
        }
        var hat=c.h.copyWithCount(1);
        if(!FieldMarks.place(c,"hat",1,24000)) return false;
        sites.sites.get(c.b.asLong()).put("hat",hat.save(c.l.registryAccess()));
        c.data.putLong("hat",c.b.asLong()); return true;
    }
    static void join(ServerPlayer p) { join(p, p); }

    static void join(ServerPlayer performer, ServerPlayer p) {
        int ticks = SkillGains.raised(140, 140 * ExileSkills.bonus(performer, "performance.song_duration"), 1200);
        Ensemble.join(performer,p); start(p,"singing",ticks);
        p.serverLevel().sendParticles(ParticleTypes.NOTE,p.getX(),p.getEyeY()+.4,p.getZ(),1,0,0,0,0);
    }
    private static String title(ItemStack stack) {
        var horn=stack.get(DataComponents.INSTRUMENT);
        return horn==null?label(stack):horn.unwrapKey().map(k->k.location().getPath().replace('_',' ')).orElse(label(stack));
    }
    public static void heard(ServerPlayer p,ResourceLocation melody) {
        heard(p, melody, p.getMainHandItem());
    }
    private static void heard(ServerPlayer p,ResourceLocation melody,ItemStack instrument) {
        CompanyPerks.pipe(p);
        var d=state(p);
        String song=melody==null?title(instrument):melody.getPath().replace('_',' ');
        if(melody!=null) d.putString("lastSong",song);
        if(!ready(p,"beat",4) && melody==null) return;
        Ensemble.startSong(p,song);
        for(ServerPlayer q:near(p,ServerPlayer.class,12)) if(q.isShiftKeyDown()) {
            if(has(q,"musicianship.hum_a_few_bars")) remember(q,song);
            if(has(p,"performance.hum_along") && Fellows.sameParty(p,q) && !OddJobsWaveEightPerks.isInstrument(q.getMainHandItem())) join(p,q);
        }
        if(has(p,"performance.play_a_request") && d.hasUUID("audience") && p.serverLevel().getEntity(d.getUUID("audience")) instanceof Mob m
                && m.isAlive() && m.distanceTo(p)<10 && song.equals(d.getString("request")) && ready(m,"tip",12000)) {
            Purse.add(p,2); d.remove("audience"); sound(m,SoundEvents.VILLAGER_YES,1);
        }
        if(has(p,"musicianship.busk") && d.contains("hat")) {
            BlockPos b=BlockPos.of(d.getLong("hat"));
            var site=FieldMarks.get(p.serverLevel()).sites.get(b.asLong());
            if(site!=null && site.contains("hat") && Characters.is(p,site.getUUID("owner")) && p.blockPosition().closerThan(b,5))
                for(Mob m:near(p,Mob.class,7)) if(town(m) && ready(m,"tip",12000)) {
                    double tip = ExileSkills.bonus(p, "musicianship.coin_busking");
                    Purse.add(p, tip > 0 ? 1 + SkillGains.whole(tip, p.getRandom().nextDouble()) : 1);
                    Cue.mark(p,b); sound(m,SoundEvents.EXPERIENCE_ORB_PICKUP,1);
                }
        }
        if(has(p,"performance.tune_up") || has(p,"performance.count_in") || has(p,"performance.hum_along")
                || has(p,"carousing.bar_song") || has(p,"musicianship.busk")) join(p);
    }
    private record Count(ItemStack instrument,long start) {}
    private static final Map<ServerPlayer,Count> counts = new WeakHashMap<>();

    private static void countIn(ServerPlayer p,Count count) {
        long elapsed = p.level().getGameTime() - count.start;
        if (!p.isAlive() || !has(p,"performance.count_in") || p.getMainHandItem()!=count.instrument
                || elapsed < 0 || elapsed > 30) {
            counts.remove(p);
            return;
        }
        if (elapsed == 0 || elapsed % 10 != 0) return;
        sound(p,SoundEvents.WOODEN_BUTTON_CLICK_ON,1);
        if (elapsed != 30) return;
        counts.remove(p);
        if (!play(new PerkAction(p))) return;
        for (ServerPlayer q : near(p,ServerPlayer.class,10)) {
            if (!q.isShiftKeyDown() || !OddJobsWaveEightPerks.isInstrument(q.getMainHandItem())) continue;
            join(p,q);
            Ensemble.countIn(p,q,title(q.getMainHandItem()));
        }
    }

    static void tick(ServerPlayer p) {
        var count = counts.get(p);
        if (count != null) countIn(p,count);
        Ensemble.tick(p);
    }
    static boolean twilight(PerkAction c) {
        long t=LocalSky.solarTickOfDayAt(c.l,c.b);
        return t<1200 || t>22800 || Math.abs(t-12000)<1200;
    }
    static boolean hour(PerkAction c,boolean wake) {
        if(!ready(c.p,"bell",600)) return false;
        long hour=(6+LocalSky.solarTickOfDayAt(c.l,c.b)/1000)%24;
        sound(c.p,SoundEvents.BELL_BLOCK,1);
        for(LivingEntity e:near(c.p,LivingEntity.class,24)) {
            if (wake && e.isSleeping() && !(e instanceof ServerPlayer sleeper && FeatKit.feat(sleeper,"heavy_sleeper"))) {
                if (e instanceof ServerPlayer sleeper) sleeper.stopSleepInBed(true, true);
                else e.stopSleeping();
            }
            if(e instanceof ServerPlayer q) tell(q,c.p,hour+":00");
            if(!wake && e instanceof Mob m && town(m)) fx(m,MobEffects.REGENERATION,200);
        }
        return c.say(hour+":00");
    }
}
