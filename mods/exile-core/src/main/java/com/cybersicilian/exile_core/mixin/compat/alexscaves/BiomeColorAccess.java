package com.cybersicilian.exile_core.mixin.compat.alexscaves;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Invoke the installed color function without a hard dependency on Alex's Caves. */
@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.server.level.biome.BiomeSampler$Vec3Fetcher", remap = false)
public interface BiomeColorAccess {
    @Invoker("fetch") Vec3 exile$color(Holder<Biome> biome);
}
