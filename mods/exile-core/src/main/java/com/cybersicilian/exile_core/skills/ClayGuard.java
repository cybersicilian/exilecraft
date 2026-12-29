package com.cybersicilian.exile_core.skills;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** Fired terracotta stands watch. A single real hit breaks the figure without a golem loot roll. */
final class ClayGuard {
    private static final String WATCH="exile_terracotta_watch";
    private ClayGuard(){}
    static void init(){
        add(OddJobsWaveNinePerks.TERRACOTTA_GUARD,"two fired terracotta blocks on solid ground",
                "Stand a clay figure on guard. It draws the raiders’ first blow.",
                c->c.edit() && c.h.is(Items.TERRACOTTA) && c.h.getCount()>=2
                        && c.s.isFaceSturdy(c.l,c.b,net.minecraft.core.Direction.UP),ClayGuard::stand);
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent e)->{
            if(!e.loadedFromDisk() && e.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity drop)
                Workshop.excavated(drop);
        });
        NeoForge.EVENT_BUS.addListener((EntityTickEvent.Post e)->{
            if(e.getEntity() instanceof IronGolem guard && guard.tickCount%10==0 && guard.level() instanceof ServerLevel l
                    && guard.getPersistentData().getBoolean(WATCH) && l.isRaided(guard.blockPosition())){
                for(var raider:near(guard,Raider.class,16))
                    if(raider.hasActiveRaid() && raider.hasLineOfSight(guard) && raider.getTarget()!=guard)
                        raider.setTarget(guard);
            }
        });
        NeoForge.EVENT_BUS.addListener((LivingIncomingDamageEvent e)->{
            if(e.getEntity() instanceof IronGolem guard && guard.getPersistentData().getBoolean(WATCH)
                    && guard.level() instanceof ServerLevel l && e.getAmount()>0){
                e.setCanceled(true);
                l.levelEvent(2001,guard.blockPosition(),net.minecraft.world.level.block.Block.getId(Blocks.TERRACOTTA.defaultBlockState()));
                guard.discard();
            }
        });
    }
    private static boolean stand(PerkAction c){
        var b=c.b.above();
        if(!allowed(c.p,b) || !allowed(c.p,b.above()))return false;
        var guard=EntityType.IRON_GOLEM.create(c.l);
        if(guard==null)return false;
        guard.setPos(b.getBottomCenter());
        if(!c.l.noCollision(guard))return false;
        guard.setPlayerCreated(true);
        guard.setNoAi(true);
        guard.setPersistenceRequired();
        guard.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.TERRACOTTA));
        guard.getPersistentData().putBoolean(WATCH,true);
        if(!c.l.addFreshEntity(guard))return false;
        c.h.shrink(2);
        return true;
    }
}
