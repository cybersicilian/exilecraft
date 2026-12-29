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
import com.cybersicilian.exile_core.forms.Werewolf;
import com.cybersicilian.exile_core.sky.LocalSeasons;
import com.cybersicilian.exile.rules.calendar.Season;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.tags.DamageTypeTags;

final class FieldAftermath {
    static void init() {
        NeoForge.EVENT_BUS.addListener(FieldAftermath::death);
        NeoForge.EVENT_BUS.addListener(FieldAftermath::drops);
        NeoForge.EVENT_BUS.addListener(FieldAftermath::incoming);
        NeoForge.EVENT_BUS.addListener(FieldAftermath::dig);
        ServerPerkTicks.add(e->tick((ServerPlayer)e.getEntity()));
        add("cursed.knock_on_wood", "bare hand on wood after an accident", "Ward off a repeat of that accident.",
                c -> c.edit() && c.h.isEmpty() && (c.s.is(BlockTags.LOGS) || c.s.is(BlockTags.PLANKS)) && active(c.p,"mishap"), c -> {
            c.data.remove("mishap"); sound(c.p,SoundEvents.WOOD_HIT,1); return c.buff("knocked",1200);
        });
        add("hunting.carry_pole", "stick beside your fresh kill", "Sling the drops together. Use again on the ground to dress it.",
                c -> marked(c.h,"kill")?c.edit():c.hand("stick|.*_pole") && active(c.p,"killed"), c -> carry(c));
        add("lich.bone_pile", "three bones on the ground", "Heap the bones. Return empty-handed to raise a servant.",
                c -> LichPerks.lich(c.p) && c.edit() && (c.h.is(Items.BONE) || c.h.isEmpty() && FieldMarks.markedAt(c.l,c.b,"bones")), c -> bones(c));
        add("lich.bottle_a_soul", "a glass bottle near your recent kill", "Catch the soul, or release a bottled soul into your reserve.",
                c -> LichPerks.lich(c.p) && (c.h.is(Items.GLASS_BOTTLE) && active(c.p,"soul") || marked(c.h,"soul")), c -> bottle(c));
        add("lich.death_rattle", "a hostile creature", "Rattle behind it to draw its attention away.",
                c -> LichPerks.lich(c.p) && c.mob instanceof Enemy, c -> {
            if(!ready(c.p,"rattle",160)) return false;
            Vec3 back=c.mob.getEyePosition().subtract(c.mob.getLookAngle().scale(4));
            c.l.playSound(null,BlockPos.containing(back),SoundEvents.SKELETON_AMBIENT,SoundSource.HOSTILE,1,1);
            c.mob.setTarget(null); c.mob.getNavigation().stop();
            c.mob.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,back);
            c.mob.getLookControl().setLookAt(back.x,back.y,back.z); return true;
        });
        add("undertaking.lay_out", "empty hand near a fallen party member", "Keep their drops together for their return.",
                c -> c.h.isEmpty() && active(c.p,"fallen"), c -> guard(c));
    }
    static void death(LivingDeathEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) {
            for(var q:p.getServer().getPlayerList().getPlayers()) if(q!=p && has(q,"warding.keepsake")
                    && p.getInventory().contains(s->read(s,"keeper").equals(Characters.id(q).toString()))) {
                tell(q,q,label(p)+" † "+p.level().dimension().location().getPath()+" "+p.blockPosition().toShortString());
                if(p.level()==q.level()) glance(q,p);
            }
        } else if(e.getSource().getEntity() instanceof ServerPlayer p && !Servants.isServant(e.getEntity()) && LichPerks.has(p,"lich.bottle_a_soul")) {
            state(p).putLong("deathSite",e.getEntity().blockPosition().asLong());
            start(p,"soul",160);
        }
    }
    static void drops(LivingDropsEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) {
            for(var item:e.getDrops()) state(item).putUUID("fallen",p.getUUID());
            for(var q:Fellows.partyNear(p,p.position(),24)) if(q!=p && has(q,"undertaking.lay_out")) {
                state(q).putUUID("friend",p.getUUID()); start(q,"fallen",6000);
            }
        } else if(e.getEntity() instanceof Animal animal && e.getSource().getEntity() instanceof ServerPlayer p && has(p,"hunting.carry_pole")) {
            for(var item:e.getDrops()) state(item).putUUID("kill",animal.getUUID());
            state(p).putUUID("quarry",animal.getUUID()); state(p).putString("game",label(animal)); start(p,"killed",300);
        }
    }
    static boolean guard(PerkAction c) {
        UUID friend=c.data.getUUID("friend");
        boolean found=false;
        for(var item:near(c.p,ItemEntity.class,5)) if(state(item).hasUUID("fallen") && state(item).getUUID("fallen").equals(friend)) {
            item.setTarget(friend); item.setUnlimitedLifetime(); item.setDeltaMovement(Vec3.ZERO); found=true;
        }
        return found;
    }
    static boolean carry(PerkAction c) {
        if(marked(c.h,"kill")) {
            if(!allowed(c.p,c.b.above())) return false;
            var cargo=c.h.get(DataComponents.CONTAINER);
            if(cargo==null) return false;
            c.h.shrink(1);
            cargo.stream().forEach(s->Block.popResource(c.l,c.b.above(),s)); return true;
        }
        var items=near(c.p,ItemEntity.class,4).stream().filter(i->state(i).hasUUID("kill")
                && state(i).getUUID("kill").equals(c.data.getUUID("quarry")) && FieldObjects.packable(i.getItem())).limit(27).toList();
        if(items.isEmpty()) return false;
        var pole=named(Items.STICK,c.data.getString("game"));
        mark(pole,"kill","1"); pole.set(DataComponents.MAX_STACK_SIZE,1);
        pole.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(items.stream().map(i->i.getItem().copy()).toList()));
        items.forEach(Entity::discard); return c.make(pole);
    }
    static boolean bones(PerkAction c) {
        if(c.h.is(Items.BONE)) return FieldMarks.place(c,"bones",3,24000);
        var map=FieldMarks.get(c.l);
        if(!Characters.is(c.p,map.sites.get(c.b.asLong()).getUUID("owner")) || !allowed(c.p,c.b.above())) return false;
        var m=EntityType.SKELETON.create(c.l);
        if(m==null || Servants.count(c.p)>=Servants.MOST) return false;
        m.setPos(c.b.above().getBottomCenter());
        if(!c.l.noCollision(m) || !Servants.bind(m,c.p,Servants.LICH,c.now+1200) || !c.l.addFreshEntity(m)) return false;
        map.sites.remove(c.b.asLong()); map.setDirty(); return true;
    }
    static boolean bottle(PerkAction c) {
        if(marked(c.h,"soul")) {
            if(LichSouls.souls(c.p)>=LichSouls.MOST) return false;
            LichSouls.set(c.p,LichSouls.souls(c.p)+1); return c.make(new ItemStack(Items.GLASS_BOTTLE));
        }
        if(!c.p.blockPosition().closerThan(BlockPos.of(c.data.getLong("deathSite")),5)) return false;
        c.data.remove("soul"); var bottle=named(Items.GLASS_BOTTLE,"Bottled soul"); mark(bottle,"soul","1");
        return c.make(bottle);
    }
    static void incoming(LivingIncomingDamageEvent e) {
        if(!(e.getEntity() instanceof ServerPlayer p) || !has(p,"cursed.knock_on_wood") || e.getSource().getEntity()!=null
                || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        String why=e.getSource().getMsgId();
        if(active(p,"knocked") && why.equals(state(p).getString("why"))) {
            e.setCanceled(true); state(p).remove("knocked"); return;
        }
        state(p).remove("knocked"); state(p).putString("why",why); start(p,"mishap",200);
    }
    static void dig(PlayerEvent.BreakSpeed e) {
        if(e.getEntity() instanceof ServerPlayer p && p.getMainHandItem().isEmpty() && has(p,"werewolf.paw_the_earth") && Werewolf.beast(p)
                && (e.getState().is(BlockTags.DIRT) || e.getState().is(BlockTags.SAND) || e.getState().is(Blocks.GRAVEL)))
            e.setNewSpeed(e.getNewSpeed()*6);
    }
    static void tick(ServerPlayer p) {
        if(p.tickCount%40!=0) return;
        ServerLevel l=p.serverLevel();
        if(has(p,"hunting.sheds") && LocalSeasons.at(l,p.blockPosition()).season()==Season.WINTER)
            for(Animal a:near(p,Animal.class,20)) if(kind(a).matches(".*(deer|elk|stag|reindeer).*") && !a.isBaby() && ready(a,"shed",240000)) {
                Item antler=BuiltInRegistries.ITEM.stream().filter(i->BuiltInRegistries.ITEM.getKey(i).getPath().equals("antler"))
                        .findFirst().orElse(Items.BONE);
                Block.popResource(l,a.blockPosition(),named(antler,"Shed antler"));
            }
        if(!LichPerks.has(p,"lich.cold_spot")) return;
        for(var b:BlockPos.withinManhattan(p.blockPosition(),4,3,4)) {
            var s=l.getBlockState(b);
            if(s.is(BlockTags.CANDLES) || s.is(Blocks.TORCH) || s.is(Blocks.WALL_TORCH))
                l.sendParticles(ParticleTypes.SMOKE,b.getX()+.5,b.getY()+.6,b.getZ()+.5,4,.05,.1,.05,.01);
        }
        for(Mob m:near(p,Mob.class,8)) if(town(m) && m.hasLineOfSight(p)) {
            Vec3 away=m.position().subtract(p.position()).normalize().scale(6).add(m.position());
            m.getNavigation().moveTo(away.x,away.y,away.z,1.1);
        }
    }
}
