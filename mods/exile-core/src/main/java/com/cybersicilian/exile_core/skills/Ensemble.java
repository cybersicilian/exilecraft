package com.cybersicilian.exile_core.skills;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.level.block.NoteBlock;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import static com.cybersicilian.exile_core.skills.FightWaveTwoPerks.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** Each performance has its own clock. Only musicians and listeners who joined count toward a chorus. */
final class Ensemble {
    private static final int BEAT=10, CAP=16;
    private static final ResourceLocation FRACTURE=ResourceLocation.fromNamespaceAndPath("exile_core","shatter_note");
    private Ensemble(){}
    static void init(){
        NeoForge.EVENT_BUS.addListener(Ensemble::response);
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.LeftClickBlock e)->{
            if(!(e.getEntity() instanceof ServerPlayer p) || !has(p,SHATTER_NOTE))return;
            var s=p.level().getBlockState(e.getPos());
            if(s.getBlock() instanceof NoteBlock && s.getValue(NoteBlock.NOTE)>=18 && allowed(p,e.getPos()))shatter(p,e.getPos());
        });
    }
    static boolean onBeat(long elapsed){
        return elapsed>=0 && (elapsed%BEAT<=2 || elapsed%BEAT>=BEAT-2);
    }
    static int drain(int inspiration,boolean medley){
        return Math.max(0,inspiration-(medley?2:1));
    }
    private static void inspire(ServerPlayer p,int points){
        var d=state(p);
        int n=Math.min(CAP,d.getInt("inspiration")+points);
        d.putInt("inspiration",n);
        p.displayClientMessage(Component.literal("♫ "+n+" / "+CAP),true);
    }
    static void startSong(ServerPlayer p,String song){
        if(song.isBlank() || !ready(p,"ensembleBeat",4))return;
        var d=state(p);
        long now=p.level().getGameTime();
        boolean continuing=active(p,"phrase");
        boolean timed = continuing && onBeat(now-d.getLong("downbeat"));
        if(!continuing || timed)inspire(p,4);
        else if(active(p,"tuned"))d.remove("tuned");
        else {d.remove("secondVoice");d.putLong("downbeat",now);}
        if(!continuing){d.putLong("downbeat",now);d.remove("secondVoice");}
        String old=d.getString("voice");
        if(timed && !old.equals(song) && has(p,MEDLEY) && d.getInt("inspiration")>=2)d.putString("secondVoice",old);
        d.putString("voice",song);
        start(p,"phrase",160);
        if(song.startsWith("seek") && has(p,SHATTER_NOTE))shatter(p,p.blockPosition());
        if(has(p,TOWNSONG))townsong(p);
        var group=group(p);
        for(var a:group)if(a!=p && active(a,"phrase") && (has(p,HARMONY)||has(a,HARMONY))){
            inspire(a,2);inspire(p,2);
        }
        perform(p,group);
    }
    static void join(ServerPlayer bard,ServerPlayer listener){
        if(bard==listener)return;
        var d=state(listener);
        d.putUUID("chorister",bard.getUUID());
        start(listener,"inChorus",140);
    }
    static void countIn(ServerPlayer bard, ServerPlayer musician, String voice) {
        var leader = state(bard);
        var d = state(musician);
        d.putLong("downbeat", leader.getLong("downbeat"));
        d.putString("voice", voice);
        d.remove("secondVoice");
        start(musician,"phrase",160);
        inspire(musician,4);
        perform(musician,group(musician));
    }

    private static UUID conductor(ServerPlayer p) {
        return active(p,"inChorus") && state(p).hasUUID("chorister") ? state(p).getUUID("chorister") : p.getUUID();
    }

    private static List<ServerPlayer> group(ServerPlayer p){
        var members=new ArrayList<ServerPlayer>();members.add(p);
        var conductor = conductor(p);
        var leader = state(p);
        for (var a : near(p,ServerPlayer.class,16)) {
            boolean playing = active(a, "phrase");
            if (conductor.equals(conductor(a)) && (playing || active(a,"inChorus"))) members.add(a);
            else if (playing && onBeat(Math.abs(state(a).getLong("downbeat") - leader.getLong("downbeat")))
                    && (state(a).getString("voice").equals(leader.getString("voice"))
                        || com.cybersicilian.exile_core.company.Fellows.sameParty(p,a))) members.add(a);
        }
        return members;
    }
    static void tick(ServerPlayer p){
        if(!active(p,"phrase"))return;
        var d=state(p);
        if((p.level().getGameTime()-d.getLong("downbeat"))%20!=0)return;
        boolean dual=d.contains("secondVoice");
        int points=d.getInt("inspiration");
        if(points<2){dual=false;d.remove("secondVoice");}
        if(points<=0){d.remove("phrase");return;}
        d.putInt("inspiration",drain(points,dual));
        perform(p,group(p));
    }
    private static void perform(ServerPlayer p,List<ServerPlayer> group){
        var d=state(p);
        HornPerks.sustain(p,d.getString("voice"),null);
        if(d.contains("secondVoice"))HornPerks.sustain(p,d.getString("secondVoice"),null);
        if(group.size()<2)return;
        if(has(p,DUET) && group.stream().anyMatch(a->a!=p && active(a,"phrase")
                && !state(a).getString("voice").equals(d.getString("voice"))))
            for(var a:group)fx(a,MobEffects.DAMAGE_RESISTANCE,30);
        if(group.size()>=3 && group.stream().anyMatch(member -> has(member,GRAND_CHORUS))){
            for(var a:group)if(active(a,"phrase")){
                HornPerks.sustain(a,state(a).getString("voice"),group);
                if(state(a).contains("secondVoice"))HornPerks.sustain(a,state(a).getString("secondVoice"),group);
            }
        }
    }
    private static void response(LivingIncomingDamageEvent e){
        if(!(e.getSource().getEntity() instanceof ServerPlayer attacker) || !(e.getEntity() instanceof Enemy)
                || e.getAmount()<=0)return;
        for(var bard:near(attacker,ServerPlayer.class,16)){
            if(!active(bard,"phrase") || !SentinelPerks.ally(bard,attacker) || !has(bard,CALL_AND_RESPONSE))continue;
            if(onBeat(bard.level().getGameTime()-state(bard).getLong("downbeat")) && ready(bard,"answer",6))inspire(bard,CAP);
        }
    }
    private static void townsong(ServerPlayer p){
        for(var m:near(p,Mob.class,16)){
            if(!town(m) || m instanceof Enemy || !ready(m,"townsong",1200))continue;
            if (FieldSociety.host != null) {
                FieldSociety.host.favour(p,m,1);
                FieldSociety.host.encourage(p,m);
            }
            if(m instanceof Villager v){
                v.getGossips().add(p.getUUID(),GossipType.MINOR_POSITIVE,2);
                if (v.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.WORK) && v.shouldRestock())
                    v.restock();
            }
            fx(m,MobEffects.MOVEMENT_SPEED,300);
        }
    }
    private static void shatter(ServerPlayer p,BlockPos pos){
        if(!ready(p,"shatter",60))return;
        for(var m:HornPerks.foes(p,16)){
            if(!m.blockPosition().closerThan(pos,14) || !kind(m).matches(".*(glass|crystal|amethyst|quartz).*"))continue;
            var armor=m.getAttribute(Attributes.ARMOR);
            if(armor!=null && armor.getValue()>0 && armor.getModifier(FRACTURE)==null)
                armor.addTransientModifier(new AttributeModifier(FRACTURE,-1,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            m.stopUsingItem();
            sound(m,SoundEvents.AMETHYST_CLUSTER_BREAK,1.6f);
        }
    }
}
