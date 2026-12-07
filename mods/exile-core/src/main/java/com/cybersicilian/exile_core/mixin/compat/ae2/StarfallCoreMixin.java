package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.worldgen.meteorite.MeteoriteBlockPutter;
import appeng.worldgen.meteorite.MeteoritePlacer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * One meteorite (#2490 M16, Ian: "combine them both to serve the same role"): Exile Frontier's Starfall crater is
 * AE2's meteorite structure under our own placement ({@code exile_frontier:starfall_crater}), and AE2's own placement is
 * off (its {@code #ae2:has_meteorites} is emptied). So the crater keeps what AE2's meteorite gives, sky stone and the
 * mysterious cube with the inscriber presses, and this mixin swaps its quartz core for the Starfall materials: each core
 * cell is drawn from {@code #exile_frontier:starfall_core} (Starglass and the other fallen materials, #948, #1122), or is
 * sky stone while that tag is empty. No budding certus and no quartz buds (storage.md call 7: certus grows from Act 7).
 * AE2 19.2.20 {@code placeMeteoriteSkyStone}: put ordinal 0 is the core cell, 1 the bud on it, 2 the sky stone shell.
 * Applied only with AE2 ({@code CompatMixinPlugin}); {@code require = 0} so an AE2 update loses the swap, not the game.
 */
@Mixin(value = MeteoritePlacer.class, remap = false)
abstract class StarfallCoreMixin {
    private static final TagKey<Block> STARFALL_CORE =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("exile_frontier", "starfall_core"));

    @Shadow @Final private BlockState skyStone;
    @Shadow @Final private RandomSource random;

    @WrapOperation(method = "placeMeteoriteSkyStone", require = 0, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lappeng/worldgen/meteorite/MeteoriteBlockPutter;put(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean exile$starfallCore(MeteoriteBlockPutter putter, LevelAccessor level, BlockPos pos, BlockState quartz,
                                       Operation<Boolean> put) {
        BlockState core = BuiltInRegistries.BLOCK.getTag(STARFALL_CORE)
                .flatMap(set -> set.getRandomElement(random))
                .map(Holder::value).map(Block::defaultBlockState)
                .orElse(skyStone);
        put.call(putter, level, pos, core);
        return false;   // no quartz bud grows on a Starfall core
    }

    @WrapOperation(method = "placeMeteoriteSkyStone", require = 0, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lappeng/worldgen/meteorite/MeteoriteBlockPutter;put(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean exile$noBuds(MeteoriteBlockPutter putter, LevelAccessor level, BlockPos pos, BlockState bud,
                                 Operation<Boolean> put) {
        return false;
    }
}
