package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.world.rewrite.LootHolds;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A chest a code-built structure piece places is a find too (#3324, docs/loot-finds.md): {@code StructurePiece
 * .createChest} (vanilla's Nether fortress, and any mod's piece that calls it) sets a chest and its loot table in
 * code, which the structure rewrite never sees, so it used to reach Lootr as a chest that still took deposits. Once
 * the chest is down it is swapped for the find {@link LootHolds#forLoot} gives, with the same table. Soft
 * ({@code require = 0}): if the method is not found the chest stays Lootr's, as before.
 */
@Mixin(StructurePiece.class)
abstract class PieceChestFindMixin {
    @Inject(method = "createChest(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/level/levelgen/structure/BoundingBox;"
            + "Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;Lnet/minecraft/resources/ResourceKey;"
            + "Lnet/minecraft/world/level/block/state/BlockState;)Z", at = @At("RETURN"), require = 0)
    private void exile$asFind(ServerLevelAccessor level, BoundingBox box, RandomSource random, BlockPos pos,
                              ResourceKey<LootTable> table, @Nullable BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) return;
        BlockState placed = level.getBlockState(pos);
        BlockState find = LootHolds.forLoot(placed);
        if (find == placed) return;
        level.setBlock(pos, find, 2);
        RandomizableContainer.setBlockEntityLootTable(level, random, pos, table);
    }
}
