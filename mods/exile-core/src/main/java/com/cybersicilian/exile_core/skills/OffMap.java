package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Getting Lost uses the same drawn map pixels for travel, food, wildlife and training. */
public final class OffMap {
    private static final ResourceLocation WADE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bushwhack");
    private static final String FOUND = "exile_travel_ration", WILD = "offMapTicks";
    static final int DAY = 24000;

    private OffMap() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(OffMap::tick);
        NeoForge.EVENT_BUS.addListener(OffMap::target);
    }

    static boolean bushwhack(ServerPlayer p) {
        return GiftPerks.has(p, OddJobsWaveSevenPerks.BUSHWHACK) && NicheActs.real(p) && ChartPerks.lost(p);
    }

    public static boolean freeStride(Player p, BlockState s) {
        if (!s.is(Blocks.SWEET_BERRY_BUSH) && !s.is(Blocks.POWDER_SNOW)) return false;
        return p instanceof ServerPlayer player ? bushwhack(player)
                : p.isLocalPlayer() && FightSync.clientHas(OddJobsWaveSevenPerks.BUSHWHACK);
    }

    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        var speed = p.getAttribute(Attributes.WATER_MOVEMENT_EFFICIENCY);
        if (speed != null) {
            boolean wade = p.onGround() && p.isInWater() && !p.isUnderWater() && !p.isPassenger()
                    && p.getFluidHeight(FluidTags.WATER) <= 1 && bushwhack(p);
            if (wade && !speed.hasModifier(WADE))
                speed.addTransientModifier(new AttributeModifier(WADE,1,AttributeModifier.Operation.ADD_VALUE));
            else if (!wade && speed.hasModifier(WADE)) speed.removeModifier(WADE);
        }
        if (!ExileSkills.has(p,OddJobsWaveSevenPerks.FERAL)) return;
        boolean lost = ChartPerks.lost(p);
        advance(p,lost);
        if (lost && p.tickCount % 40 == 0 && p.isCrouching() && p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty()
                && PerkAction.state(p).getInt(WILD) >= DAY) {
            p.serverLevel().getEntitiesOfClass(Animal.class,p.getBoundingBox().inflate(10),
                    a -> a.isAlive() && !a.isNoAi() && !a.isVehicle() && !a.isPassenger()
                            && a.getTarget() == null && a.distanceToSqr(p) > 9 && a.distanceToSqr(p) <= 100
                            && a.hasLineOfSight(p) && wild(p,a)).stream()
                    .min(java.util.Comparator.comparingDouble(a -> a.distanceToSqr(p)))
                    .ifPresent(a -> a.getNavigation().moveTo(p,1));
        }
    }

    static void advance(ServerPlayer p, boolean lost) {
        var data = PerkAction.state(p);
        if (!lost) data.remove(WILD);
        else if (data.getInt(WILD) < DAY) data.putInt(WILD,data.getInt(WILD)+1);
    }

    static boolean wild(ServerPlayer p, Animal animal) {
        return !(animal instanceof TamableAnimal pet && pet.isTame()) && !(animal instanceof AbstractHorse horse && horse.isTamed())
                && !animal.isLeashed() && !animal.hasCustomName() && animal.getLastHurtByMob() != p;
    }

    static boolean calm(ServerPlayer p, Animal animal) {
        return wild(p,animal) && ExileSkills.has(p,OddJobsWaveSevenPerks.FERAL)
                && PerkAction.state(p).getInt(WILD) >= DAY && ChartPerks.lost(p);
    }

    private static void target(LivingChangeTargetEvent e) {
        if (e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && e.getEntity() instanceof Animal animal
                && NicheActs.real(p) && calm(p,animal)) {
            e.setCanceled(true);
            ExileXp.awardFirst(p, Skill.named("getting_lost"), 6.0, "feral");
        }
    }

    static boolean ask(PerkAction c) {
        var town = FieldSociety.host.nearestTown(c.p,c.mob);
        if (town.isEmpty()) return false;
        NavigationPerks.lead(c.p,town.get(),DAY);
        Cue.done(c.l,c.mob.blockPosition());
        ExileXp.awardFirst(c.p,Skill.named("getting_lost"),4.0,"asking_for_directions");
        return true;
    }

    @Nullable
    static BlockPos beacon(ServerLevel level, BlockPos at) {
        BlockPos winner = null;
        double distance = Double.POSITIVE_INFINITY;
        var sites = FieldMarks.get(level).sites;
        for (BlockPos b : BlockPos.withinManhattan(at,10,12,10)) {
            double d = b.distSqr(at);
            if (d >= distance || !level.hasChunkAt(b)) continue;
            BlockState block = level.getBlockState(b);
            var mark = sites.get(b.asLong());
            if (block.getLightEmission(level,b) <= 0 && !(mark != null && mark.getString("kind").equals("smoke")
                    && mark.getLong("end") > level.getGameTime() && PerkAction.name(block).equals(mark.getString("block")))) continue;
            winner = b.immutable();
            distance = d;
        }
        return winner;
    }

    public static void ration(ServerPlayer p, ChestBlockEntity chest) {
        if (chest.getLevel() != p.level() || chest.getLootTable() != null || chest.getPersistentData().getBoolean(FOUND)
                || !NicheActs.real(p) || !ExileSkills.has(p,OddJobsWaveSevenPerks.LUCKY_FIND) || !ChartPerks.lost(p)) return;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            if (!chest.getItem(slot).isEmpty()) continue;
            chest.setItem(slot,new ItemStack(Items.BREAD,2));
            chest.getPersistentData().putBoolean(FOUND,true);
            chest.setChanged();
            Cue.done(p.serverLevel(),chest.getBlockPos());
            ExileXp.awardFirst(p,Skill.named("getting_lost"),5.0,"lucky_find");
            return;
        }
    }
}
