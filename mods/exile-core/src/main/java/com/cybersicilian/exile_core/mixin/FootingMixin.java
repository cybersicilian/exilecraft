package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.phys.shapes.*;
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class FootingMixin {
    @org.spongepowered.asm.mixin.Unique
    private static boolean exile$plant(BlockState s) {
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return id.endsWith("_hedge") || id.equals("hedge") || id.endsWith("_vines")
                || id.endsWith("_vine") || id.endsWith("_vines_plant");
    }

    @Inject(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/"
                     + "minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("HEAD"), cancellable = true)
    private void
    exile$footing(BlockGetter l, BlockPos b, CollisionContext ctx, CallbackInfoReturnable<VoxelShape> result) {
        if (!(ctx instanceof EntityCollisionContext ec) || !(ec.getEntity() instanceof Player p))
            return;
        BlockState s = (BlockState) (Object) this;
        if (!p.isSprinting() && Characters.has(p, "thicket_slip")
                && (s.is(BlockTags.LEAVES) || s.is(Blocks.VINE) || exile$plant(s)))
            result.setReturnValue(Shapes.empty());
        else if (!p.isShiftKeyDown() && p.getY() >= b.getY() + .85
                && (s.is(Blocks.POWDER_SNOW) && Characters.has(p, "snowshoe")
                        || s.is(Blocks.MUD) && p.getDeltaMovement().horizontalDistanceSqr() > .001
                                && Characters.has(p, "bog_foot")
                        || Characters.has(p, "rope_walker") && (s.is(BlockTags.FENCES) || s.is(Blocks.CHAIN)
                                || net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().contains("rope"))
                        || s.is(Blocks.SCAFFOLDING) && Characters.has(p, "beam_walker")))
            result.setReturnValue(Shapes.block());
    }
}
