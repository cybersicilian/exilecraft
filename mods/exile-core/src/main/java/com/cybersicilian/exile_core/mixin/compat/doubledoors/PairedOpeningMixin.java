package com.cybersicilian.exile_core.mixin.compat.doubledoors;

import com.cybersicilian.exile_core.lockpick.PairedOpenings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Double Doors 7.5 normalizes upper halves before this search and handles the actual toggle afterwards. */
@Pseudo
@Mixin(targets = "com.serilum.doubledoors_common_neoforge.util.Util", remap = false)
abstract class PairedOpeningMixin {
    @Redirect(method = "processDoor", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lcom/serilum/doubledoors_common_neoforge/util/Util;recursivelyOpenDoors("
                    + "Ljava/util/List;Ljava/util/List;Lnet/minecraft/world/level/Level;"
                    + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/level/block/Block;I)Ljava/util/List;"))
    private static List<BlockPos> exile$pair(List<BlockPos> found, List<BlockPos> visited, Level level,
            BlockPos origin, BlockPos current, Block block, int height,
            Player player, Level source, BlockPos clicked, BlockState state, Boolean open) {
        return PairedOpenings.find(level, origin, player);
    }
}
