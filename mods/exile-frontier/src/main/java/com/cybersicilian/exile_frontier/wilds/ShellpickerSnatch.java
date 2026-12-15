package com.cybersicilian.exile_frontier.wilds;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Shellpicker's verb (docs/plans/mob-rosters.md): <b>snatch</b>. It goes for a stack that has lain on the ground
 * for {@link #LAIN} ticks or more within {@link #SIGHT} blocks, clicks its claws twice over it ({@link #CLICK} ticks,
 * the tell), lifts the whole stack overhead and runs for the nearest water within {@link #SEA} blocks. Once it has
 * been in the water {@link #UNDER} ticks it goes under the sand with what it took, and both are gone. Killed first,
 * it drops the stack (its hand always drops).
 *
 * <p>So stores go in a crate or a stockpile, off the sand, and a thrown javelin stops the runner. With its claws
 * broken it can lift nothing.
 */
final class ShellpickerSnatch extends Goal {
    static final int LAIN = 100, CLICK = 16, UNDER = 40, RUN_LIMIT = 600;
    static final double SIGHT = 12.0, REACH = 1.3;
    static final int SEA = 24;

    private final ScuttlerEntity picker;
    private @Nullable ItemEntity prize;
    private @Nullable BlockPos sea;
    private int click, wet, running;

    ShellpickerSnatch(ScuttlerEntity picker) {
        this.picker = picker;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    boolean carrying() {
        return !picker.getMainHandItem().isEmpty();
    }

    /** The nearest stack left lying within sight, or null. */
    @Nullable ItemEntity lying() {
        return picker.level().getEntitiesOfClass(ItemEntity.class, picker.getBoundingBox().inflate(SIGHT, 4.0, SIGHT),
                        item -> item.isAlive() && item.onGround() && item.getAge() >= LAIN && !item.getItem().isEmpty()).stream()
                .min(Comparator.comparingDouble((ItemEntity item) -> picker.distanceToSqr(item))).orElse(null);
    }

    @Override
    public boolean canUse() {
        if (picker.getTarget() != null) return false; // struck: it turns and bites
        if (carrying()) return true;
        if (picker.broken(LandfallParts.CLAWS) || picker.getRandom().nextInt(5) != 0) return false;
        prize = lying();
        return prize != null;
    }

    @Override
    public boolean canContinueToUse() {
        return picker.getTarget() == null && (carrying() || click > 0 || (prize != null && prize.isAlive()));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        click = wet = running = 0;
        sea = null;
    }

    @Override
    public void tick() {
        if (carrying()) {
            run();
        } else if (click > 0) {
            picker.getNavigation().stop();
            if (prize != null) picker.getLookControl().setLookAt(prize);
            if (--click == 0) lift();
        } else if (prize != null) {
            picker.getLookControl().setLookAt(prize);
            if (picker.distanceTo(prize) <= REACH) {
                click();
            } else if (picker.tickCount % 10 == 0) {
                picker.getNavigation().moveTo(prize, 1.2);
            }
        }
    }

    /** Clicks twice over the stack: the tell. Also the GameTests' way in. */
    void click() {
        click = CLICK;
        picker.tell();
        picker.playSound(SoundEvents.TURTLE_EGG_CRACK, 0.8F, 1.8F);
    }

    /** Lifts {@link #prize} overhead, if it is still there. */
    void lift() {
        if (prize == null || !prize.isAlive() || picker.broken(LandfallParts.CLAWS)) {
            prize = null;
            return;
        }
        ItemStack taken = prize.getItem().copy();
        prize.discard();
        prize = null;
        picker.setItemSlot(EquipmentSlot.MAINHAND, taken);
        picker.setDropChance(EquipmentSlot.MAINHAND, 2.0F); // always dropped, never damaged
        picker.setPersistenceRequired();
        picker.act();
        picker.playSound(SoundEvents.ITEM_PICKUP, 0.6F, 0.7F);
    }

    private void run() {
        running++;
        if (sea == null || running % 40 == 0) sea = water().orElse(null);
        if (sea != null && running % 10 == 1) {
            picker.getNavigation().moveTo(sea.getX() + 0.5, sea.getY(), sea.getZ() + 0.5, 1.5);
        }
        if (picker.isInWater()) {
            if (++wet >= UNDER) under();
        } else {
            wet = 0;
            if (running > RUN_LIMIT) { // no sea to be had: it sets the stack down and forgets it
                picker.spawnAtLocation(picker.getMainHandItem().copy());
                picker.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
        }
    }

    /** The nearest water within {@link #SEA} blocks. */
    Optional<BlockPos> water() {
        return BlockPos.findClosestMatch(picker.blockPosition(), SEA, 6,
                pos -> picker.level().getFluidState(pos).is(FluidTags.WATER));
    }

    /** Goes under the sand with what it took. */
    void under() {
        Vec3 at = picker.position();
        picker.puff(ParticleTypes.BUBBLE, at.add(0.0, 0.3, 0.0), 12, 0.4);
        picker.playSound(SoundEvents.SAND_BREAK, 0.8F, 0.8F);
        picker.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        picker.discard();
    }

    @Override
    public void stop() {
        prize = null;
        click = 0;
        picker.getNavigation().stop();
    }

    /** GameTests: whether it is clicking over a stack. */
    boolean clicking() {
        return click > 0;
    }
}
