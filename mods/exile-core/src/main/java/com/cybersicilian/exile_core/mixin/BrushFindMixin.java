package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.data.SkillXpTable;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Brushing a find out of suspicious sand or gravel pays its work (#1478): when the last stroke frees the find, the
 * player is paid the block's picking award from the skill table ({@code exile/skill_xp}: the entry whose {@code use}
 * names the fully dusted state, Exploration). Breaking the block pays nothing and loses the find, as in vanilla, and
 * the picking path ({@code WorkEvents.onUse}) leaves brushable blocks to this mixin, so a click on a half-dusted
 * block never pays. Soft ({@code require = 0}): if the method is not found the find still comes out, unpaid.
 */
@Mixin(BrushableBlockEntity.class)
abstract class BrushFindMixin extends BlockEntity {
    private BrushFindMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    /** A completed brush keeps the entire rolled stack and all its original components. */
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "dropContent",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;split(I)Lnet/minecraft/world/item/ItemStack;"))
    private net.minecraft.world.item.ItemStack exile$intact(net.minecraft.world.item.ItemStack find, int count,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<net.minecraft.world.item.ItemStack> split,
            @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Player player) {
        if (player instanceof ServerPlayer p && com.cybersicilian.exile_core.skills.ExileSkills.has(p,
                com.cybersicilian.exile_core.skills.GemcuttingPerks.FOSSIL_HUNTER)) count = find.getCount();
        return split.call(find, count);
    }

    @Inject(method = "brushingCompleted", at = @At("HEAD"), require = 0)
    private void exile$found(Player player, CallbackInfo ci) {
        if (level == null || level.isClientSide || !(player instanceof ServerPlayer worker) || worker.isCreative()) return;
        BlockState state = getBlockState();
        if (!state.hasProperty(BlockStateProperties.DUSTED)) return;
        SkillXpTable.Use use = SkillXpTable.INSTANCE.forUse(state.setValue(BlockStateProperties.DUSTED, 3));
        if (use == null) return;
        ExileXp.of(worker).calories().drain(use.award().calories());
        use.award().pay(worker);
    }
}
