package com.cybersicilian.exile.compat.mixin.electricity;

import de.nightstudio.light_bulb_addon_create_crafts_and__addions.client.BlockTextureSampler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Advanced Electricity's own per-face texture sampler and deflater, for {@code electricity.CameraTextureSampler}. */
@Mixin(value = BlockTextureSampler.class, remap = false)
public interface BlockTextureSamplerAccess {
    @Invoker("face")
    static int[] exile_compat$face(Minecraft mc, BakedModel model, BlockState state, Direction face, RandomSource random) {
        throw new AssertionError();
    }

    @Invoker("deflate")
    static byte[] exile_compat$deflate(byte[] raw) {
        throw new AssertionError();
    }
}
