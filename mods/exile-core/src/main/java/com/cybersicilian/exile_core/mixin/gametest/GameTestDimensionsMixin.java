package com.cybersicilian.exile_core.mixin.gametest;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.WorldLoader;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Gives a GameTest server the datapacks' dimensions. Vanilla's {@code GameTestServer.create} bakes the flat preset's
 * dimensions against an empty, frozen {@code LEVEL_STEM} registry, so a dimension a mod's datapack adds (Exile
 * Legends' delves, {@code data/exile_legends/dimension/delves.json}) is never made, and a test that works in it
 * finds no level (exile-legends, 2026-12-13: four delve tests failed "no delves dimension"). The dedicated and
 * integrated servers bake against the datapack's stems; this passes the same registry here, so the preset's
 * overworld, nether and end stay as they were and the datapacks' own dimensions join them.
 */
@Mixin(GameTestServer.class)
public abstract class GameTestDimensionsMixin {
    @ModifyArg(method = "lambda$create$1", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/WorldDimensions;bake(Lnet/minecraft/core/Registry;)Lnet/minecraft/world/level/levelgen/WorldDimensions$Complete;"))
    private static Registry<LevelStem> exile$datapackDimensions(Registry<LevelStem> empty,
            @Local(argsOnly = true) WorldLoader.DataLoadContext context) {
        return context.datapackDimensions().registryOrThrow(Registries.LEVEL_STEM);
    }
}
