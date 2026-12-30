package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** Bait belongs to one rod. Feeding is a property of a live fish, observable before casting. */
public final class FishingGround {
    private FishingGround() {}

    public static boolean takeBait(ServerPlayer p, ItemStack rod) {
        if (!(rod.getItem() instanceof FishingRodItem) || !marked(rod,"bait") || !has(p,"fishing.bait_bucket"))
            return false;
        mark(rod,"bait","");
        return true;
    }

    static void graze(AbstractFish fish) {
        if (!fish.isInWater() || fish.getRandom().nextInt(6) != 0 || active(fish,"feeding")) return;
        var pos = fish.blockPosition();
        var level = fish.level();
        if (level.getFluidState(pos.above(3)).is(FluidTags.WATER)) return;
        var food = level.getBlockState(pos);
        if (food.is(Blocks.KELP) || food.is(Blocks.KELP_PLANT) || food.is(Blocks.SEAGRASS) || food.is(Blocks.TALL_SEAGRASS)
                || level.getBlockState(pos.above()).is(Blocks.LILY_PAD)) {
            FieldAnimals.meal(fish,new ItemStack(Items.SEAGRASS));
            fish.heal(1);
            start(fish,"feeding",160);
        }
    }

    static boolean rise(PerkAction c) {
        if (!ready(c.p,"read_rise",20)) return false;
        int shown = 0;
        for (AbstractFish fish : near(c.p,AbstractFish.class,18)) {
            if (!fish.isInWater() || !active(fish,"feeding")) continue;
            var at = fish.blockPosition();
            while (at.getY() < c.l.getMaxBuildHeight() && c.l.getFluidState(at).is(FluidTags.WATER))
                at = at.above();
            if (!c.l.isEmptyBlock(at)) continue;
            var water = at.below();
            double y = water.getY() + c.l.getFluidState(water).getHeight(c.l,water) + .025;
            for (int i=0;i<12;i++) {
                double angle=i*Math.PI/6;
                c.l.sendParticles(c.p,ParticleTypes.FISHING,true,fish.getX()+.48*Math.cos(angle),y,
                        fish.getZ()+.48*Math.sin(angle),1,0,0,0,0);
            }
            if (++shown==6) break;
        }
        return true;
    }

    static boolean dip(PerkAction c) {
        if (!(c.mob instanceof AbstractFish fish) || !fish.isAlive() || !fish.isInWater()
                || !allowed(c.p,fish.blockPosition()) || !c.p.hasLineOfSight(fish)
                || !c.l.getFluidState(fish.blockPosition().above(2)).isEmpty()
                || !c.l.getFluidState(fish.blockPosition().below(2)).isEmpty()
                || c.l.getFluidState(fish.blockPosition().above()).is(FluidTags.WATER)
                && c.l.getFluidState(fish.blockPosition().below()).is(FluidTags.WATER)) return false;
        ItemStack bucket=fish.getBucketItemStack();
        if (bucket.isEmpty() || !c.o.is(Items.WATER_BUCKET)) return false;
        fish.saveToBucketTag(bucket);
        c.p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,bucket);
        fish.playSound(fish.getPickupSound(),1,1);
        fish.discard();
        c.h.hurtAndBreak(1,c.p,net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        return true;
    }
}
