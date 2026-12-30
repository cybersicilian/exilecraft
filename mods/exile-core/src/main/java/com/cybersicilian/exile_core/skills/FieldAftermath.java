package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.forms.Werewolf;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.tags.DamageTypeTags;

final class FieldAftermath {
    static void init() {
        NeoForge.EVENT_BUS.addListener(FieldAftermath::death);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, FieldAftermath::drops);
        NeoForge.EVENT_BUS.addListener(FieldAftermath::incoming);
        NeoForge.EVENT_BUS.addListener(FieldAftermath::accident);
        CompanyPerks.registerHandoff();
        NeoForge.EVENT_BUS.addListener(FieldAftermath::dig);
        ServerPerkTicks.add(e->tick((ServerPlayer)e.getEntity()));
        add("cursed.knock_on_wood", "a bare hand and wood", "Touch a log or planks after environmental damage. Your next accident is cancelled if it has the same cause.",
                c -> c.edit() && c.h.isEmpty() && (c.s.is(BlockTags.LOGS) || c.s.is(BlockTags.PLANKS)) && c.data.contains("lastAccident"), c -> {
            c.data.putString("avert",c.data.getString("lastAccident"));
            c.data.remove("lastAccident");
            sound(c.p,SoundEvents.WOOD_HIT,1); return true;
        });
        add("hunting.carry_pole", "a stick near whole game or with game in your off hand", "Sling the carcass. Dress it on the ground with an off-hand knife.",
                FieldGear::match, FieldGear::carry);
        add("lich.bone_pile", "three bones on the ground", "Heap the bones. Return empty-handed to raise a servant.",
                c -> LichPerks.lich(c.p) && c.edit() && (c.h.is(Items.BONE) || c.h.isEmpty() && FieldMarks.markedAt(c.l,c.b,"bones")), c -> bones(c));
        add("lich.bottle_a_soul", "a glass bottle near your recent kill", "Catch the soul. Release it later as a wisp that a lich can collect.",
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
            state(p).putString("soulWorld", p.level().dimension().location().toString());
            start(p,"soul",160);
        }
    }
    static void drops(LivingDropsEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) {
            for(var item:e.getDrops()) state(item).putUUID("fallen",p.getUUID());
            for(var q:Fellows.partyNear(p,p.position(),24)) if(q!=p && has(q,"undertaking.lay_out")) {
                state(q).putUUID("friend",p.getUUID()); start(q,"fallen",6000);
            }
        } else if (e.getSource().getEntity() instanceof ServerPlayer p) {
            if (e.getEntity() instanceof Animal animal && (has(p,"hunting.carry_pole")
                    || p.getOffhandItem().is(HuntingPerks.KNIVES) && has(p,"cooking.butchery")))
                FieldGear.kill(e,animal,p);
            if (WolfKin.sharing(p) && !Servants.isServant(e.getEntity()))
                for (var drop : e.getDrops()) WolfKin.share(drop, p);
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
    static boolean bones(PerkAction c) {
        if (c.h.is(Items.BONE)) {
            if (!c.s.isFaceSturdy(c.l, c.b, Direction.UP) || !c.l.isEmptyBlock(c.b.above())
                    || !allowed(c.p,c.b.above()) || !FieldMarks.place(c,"bones",3,Long.MAX_VALUE - c.now)) return false;
            for (int i=0; i<3; i++) {
                var bone = EntityType.ITEM_DISPLAY.create(c.l);
                if (bone == null) break;
                bone.getSlot(0).set(new ItemStack(Items.BONE));
                bone.getPersistentData().putLong("exile_bone_pile", c.b.asLong());
                bone.setPos(c.b.getCenter().add(0, 0.58 + i * 0.06, 0));
                bone.setYRot(i*60);
                bone.setXRot(90);
                c.l.addFreshEntity(bone);
            }
            return true;
        }
        var map=FieldMarks.get(c.l);
        if(!Characters.is(c.p,map.sites.get(c.b.asLong()).getUUID("owner")) || !allowed(c.p,c.b.above())) return false;
        var m=EntityType.SKELETON.create(c.l);
        if(m==null || Servants.count(c.p)>=Servants.MOST) return false;
        m.setPos(c.b.above().getBottomCenter());
        long until = has(c.p,LichPerks.LORD_OF_BONES) ? Servants.FOREVER : c.now + LichPerks.RISEN;
        if (!c.l.noCollision(m) || !Servants.bind(m,c.p,Servants.LICH,until)) return false;
        if (!c.l.addFreshEntity(m)) {
            Servants.release(m);
            return false;
        }
        map.sites.remove(c.b.asLong()); map.setDirty(); return true;
    }
    static boolean bottle(PerkAction c) {
        if(marked(c.h,"soul")) {
            Vec3 at = c.p.getEyePosition().add(c.p.getLookAngle().scale(1.6));
            if (!c.l.isEmptyBlock(BlockPos.containing(at)) || c.l.clip(new net.minecraft.world.level.ClipContext(
                    c.p.getEyePosition(), at, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, c.p)).getType() != HitResult.Type.MISS) return false;
            AreaEffectCloud soul = new AreaEffectCloud(c.l, at.x, at.y, at.z);
            soul.setRadius(0.65F);
            soul.setDuration(600);
            soul.setWaitTime(0);
            soul.setParticle(ParticleTypes.SOUL);
            soul.getPersistentData().putBoolean("exile_loose_soul", true);
            if (!c.l.addFreshEntity(soul)) return false;
            return c.make(new ItemStack(Items.GLASS_BOTTLE));
        }
        if (!c.l.dimension().location().toString().equals(c.data.getString("soulWorld"))) return false;
        if(!c.p.blockPosition().closerThan(BlockPos.of(c.data.getLong("deathSite")),5)) return false;
        c.data.remove("soul"); var bottle=named(Items.GLASS_BOTTLE,"Bottled soul"); mark(bottle,"soul","1");
        return c.make(bottle);
    }
    private static String mishap(ServerPlayer p,net.minecraft.world.damagesource.DamageSource source) {
        if (source.getEntity()!=null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !has(p,"cursed.knock_on_wood")) return "";
        return source.typeHolder().unwrapKey().map(key -> key.location().toString()).orElse(source.getMsgId());
    }

    private static void accident(LivingDamageEvent.Post e) {
        if (e.getNewDamage()<=0 || !(e.getEntity() instanceof ServerPlayer p)) return;
        String type=mishap(p,e.getSource());
        if (type.isEmpty()) return;
        var d=state(p);
        d.remove("avert");
        d.putString("lastAccident",type);
    }

    static void incoming(LivingIncomingDamageEvent e) {
        if(e.isCanceled() || e.getAmount()<=0 || !(e.getEntity() instanceof ServerPlayer p)) return;
        String type=mishap(p,e.getSource());
        if (type.isEmpty() || !type.equals(state(p).getString("avert"))) return;
        state(p).remove("avert");
        sound(p,SoundEvents.WOOD_HIT,.65f);
        e.setCanceled(true);
    }
    static void dig(PlayerEvent.BreakSpeed e) {
        if(e.getEntity() instanceof ServerPlayer p && p.getMainHandItem().isEmpty() && has(p,"werewolf.paw_the_earth") && Werewolf.beast(p)
                && (e.getState().is(BlockTags.DIRT) || e.getState().is(BlockTags.SAND) || e.getState().is(Blocks.GRAVEL)))
            e.setNewSpeed(e.getNewSpeed()*6);
    }
    static void tick(ServerPlayer p) {
        if(p.tickCount%40!=0) return;
        ServerLevel l=p.serverLevel();
        if(has(p,"hunting.sheds") && p.tickCount%200==0) QuarrySigns.sheds(p);
    }
}
