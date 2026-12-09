package com.cybersicilian.exile_tinkers.forge;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Hot metal thrown into a bath quenches there (#300): a dropped piece with heat on it that lands in a quench bath
 * ({@link ForgeTable#quenchAt}, water and the rest from {@code exile/forging/quench}) is quenched as if dunked by hand.
 * When the one who threw it is a smith still on the server, it is their quench ({@link ForgeEvents#quench}: temper,
 * crack chance, skill); otherwise it only cools, and a forged steel keeps the temper it had (soft until quenched),
 * save a part pressed by machine, which takes a novice's quench ({@link PressedParts#quench}, #303).
 */
public final class HotMetal {
    /** Ticks between looks at a dropped stack. */
    static final int POLL = 5;

    private HotMetal() {
    }

    @SubscribeEvent
    static void onTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof ItemEntity item && item.tickCount % POLL == 0
                && item.level() instanceof ServerLevel level && item.isAlive()
                && item.getItem().has(Forge.HEAT.get())) {
            dropped(level, item);
        }
    }

    static void dropped(ServerLevel level, ItemEntity item) {
        BlockPos at = item.blockPosition();
        Optional<ForgeTable.Quench> bath = ForgeTable.quenchAt(level.getBlockState(at), level.getFluidState(at));
        if (bath.isEmpty()) {
            return;
        }
        ItemStack stack = item.getItem().copy();
        Optional<ForgeTable.Metal> metal = ForgeTable.metalFor(stack);
        if (metal.isPresent() && item.getOwner() instanceof ServerPlayer smith && !smith.hasDisconnected()) {
            ForgeEvents.quench(smith, stack, metal.get(), bath.get(), at, level.getGameTime());
        } else {
            // a pressed part off a belt's end quenches as a novice would (#303); anything else only cools
            metal.ifPresent(m -> PressedParts.quench(stack, m, bath.get(), Heat.of(stack, level.getGameTime())));
            stack.remove(Forge.HEAT.get());
            level.playSound(null, at, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.9F, 0.8F);
            level.sendParticles(ParticleTypes.CLOUD, item.getX(), item.getY() + 0.3, item.getZ(), 8,
                    0.2, 0.1, 0.2, 0.02);
        }
        item.setItem(stack);   // a fresh stack, so the cooled piece syncs and stacks again
    }
}
