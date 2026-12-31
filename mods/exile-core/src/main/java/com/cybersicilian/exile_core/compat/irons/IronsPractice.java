package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.spellcraft.Flight;
import com.cybersicilian.exile.rules.spellcraft.SpellStudy.*;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.spellcraft.SpellPractice;
import io.redspace.ironsspellbooks.api.events.*;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Named spells use their rarity circle. Attribute actual damage to its spell source.
 * Do not guess at an old caster's identity for a detached projectile. */
final class IronsPractice {
    private IronsPractice(){}
    private record Cast(ServerPlayer owner,String spell,int circle,Attempt attempt,long tick){
        void prove(Result result){
            var key=new Function("irons_spellbooks:cast",spell,Flight.Form.BOLT,null);
            SpellPractice.finish(owner,attempt,new Evidence(circle,true,true,true,result,key));
        }
    }
    private record Hit(Cast cast,LivingEntity target){}
    private record Heal(Cast cast,LivingEntity target,float before){}
    private static final Map<ServerPlayer,Cast> now=new IdentityHashMap<>();
    private static final Map<Entity,Cast> launched=new WeakHashMap<>();
    private static final Map<Object,Hit> impacts=new IdentityHashMap<>();
    private static final List<Heal> heals=new ArrayList<>();

    static void init(){
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST,IronsPractice::cast);
        bus.addListener(EventPriority.LOWEST,(EntityJoinLevelEvent event)->{
            if(!event.getLevel().isClientSide && !event.loadedFromDisk() && event.getEntity() instanceof Projectile shot
                    && shot.getOwner() instanceof ServerPlayer p && now.containsKey(p))launched.put(shot,now.get(p));
        });
        bus.addListener(EventPriority.LOWEST,(SpellDamageEvent event)->{
            var src=event.getSpellDamageSource();
            if(src.spell()==null || !(src.getEntity() instanceof ServerPlayer p)
                    || !SpellPractice.opponent(p,event.getEntity()))return;
            Cast cast=src.getDirectEntity() instanceof Projectile shot?launched.get(shot):now.get(p);
            if(cast==null || cast.owner!=p || !cast.spell.equals(src.spell().getSpellId()))return;
            impacts.put(src,new Hit(cast,event.getEntity()));
        });
        bus.addListener((LivingDamageEvent.Post event)->{
            Hit hit=impacts.remove(event.getSource());
            if(hit!=null && hit.target==event.getEntity() && event.getNewDamage()>0)
                hit.cast.prove(hit.target.getHealth()<=0?Result.DEFEATED:Result.FOUGHT);
        });
        bus.addListener(EventPriority.LOWEST,(SpellHealEvent event)->{
            if(!(event.getEntity() instanceof ServerPlayer p) || event.getHealAmount()<=0)return;
            Cast cast=now.get(p);
            var target=event.getTargetEntity();
            if(cast!=null && target!=null && SpellPractice.ally(p,target) && target.getHealth()<target.getMaxHealth())
                heals.add(new Heal(cast,target,target.getHealth()));
        });
        bus.addListener((ServerTickEvent.Post event)->{
            for(var heal:heals)if(heal.target.isAlive() && heal.target.getHealth()>heal.before)heal.cast.prove(Result.HEALED);
            clear();
            launched.entrySet().removeIf(e->e.getKey().isRemoved()
                    || e.getValue().owner.serverLevel().getGameTime()-e.getValue().tick>400);
        });
        bus.addListener((ServerStoppedEvent event)->{clear();launched.clear();});
    }
    private static void clear(){now.clear();impacts.clear();heals.clear();}
    private static void cast(SpellOnCastEvent event){
        if(!(event.getEntity() instanceof ServerPlayer p) || !SpellPractice.player(p))return;
        now.remove(p);
        // Iron's signals before debit, including on free recasts. Match its actual debit rule.
        // Scrolls pay with the item instead of the shared Resonance pool.
        var source=event.getCastSource();
        if(source==null || source!=CastSource.SCROLL && (!source.consumesMana() || event.getManaCost()<=0))return;
        var data=MagicData.getPlayerMagicData(p);
        if(data==null || data.getPlayerRecasts().hasRecastForSpell(event.getSpellId()))return;
        var id=ResourceLocation.tryParse(event.getSpellId());
        if(id==null)return;
        var row=ActXpTable.of(IronsSpellcraft.CAST,id);
        if(row==null || !row.skills().contains(Skill.CHANNELING))return;
        var spell=SpellRegistry.getSpell(id);
        if(spell==null || spell==SpellRegistry.none() || spell instanceof PageSpell || event.getSpellLevel()<1)return;
        now.put(p,new Cast(p,id.toString(),IronsCards.circle(spell,event.getSpellLevel()),
                SpellPractice.attempt(p),p.serverLevel().getGameTime()));
    }
}
