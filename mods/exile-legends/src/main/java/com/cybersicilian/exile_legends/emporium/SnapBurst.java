package com.cybersicilian.exile_legends.emporium;

import javax.annotation.Nullable;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Pure spectacle. No explosion physics, lasting entities, item drops, or changes to the grave. */
record SnapBurst(ServerLevel level, Vec3 at, @Nullable ServerPlayer viewer) {
    void burst() {
        sound(SoundEvents.GENERIC_EXPLODE.value(), .82F, 1.42F);
        sound(SoundEvents.SLIME_SQUISH, 1F, .62F);
        spray(ParticleTypes.EXPLOSION, 1, 0, 0);
        spray(ParticleTypes.POOF, 22, .23, .19);
        spray(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()), 82, .27, .44);
        spray(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.MELON_SLICE)), 38, .23, .32);
        spray(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()), 26, .19, .35);
        spray(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.FEATHER)), 16, .3, .24);
    }

    void squeak() {
        sound(SoundEvents.CHICKEN_HURT, .9F, 1.6F);
        spray(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.FEATHER)), 5, .08, .09);
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        if (viewer == null) level.playSound(null, at.x, at.y, at.z, sound, SoundSource.NEUTRAL, volume, pitch);
        else viewer.playNotifySound(sound, SoundSource.NEUTRAL, volume, pitch);
    }

    private void spray(ParticleOptions type, int count, double spread, double speed) {
        if (viewer == null) level.sendParticles(type, at.x, at.y, at.z, count, spread, spread, spread, speed);
        else level.sendParticles(viewer, type, false, at.x, at.y, at.z, count, spread, spread, spread, speed);
    }
}
