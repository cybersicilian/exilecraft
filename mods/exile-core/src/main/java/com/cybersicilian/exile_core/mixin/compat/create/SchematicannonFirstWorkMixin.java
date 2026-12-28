package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.MachineRuns;
import com.cybersicilian.exile_core.compat.JournalShot;
import com.cybersicilian.exile_core.multiblock.ConstructionOrders;
import com.simibubi.create.AllDataComponents;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A schematicannon's first work is its first block fired (#1378, {@link MachineRuns#worked}). */
@Mixin(value = SchematicannonBlockEntity.class, remap = false)
abstract class SchematicannonFirstWorkMixin {
    @Unique private boolean exile$worked;

    @Unique private String exile$builder() {
        var cannon = (SchematicannonBlockEntity) (Object) this;
        var sheet = cannon.inventory.getStackInSlot(0);
        String file = sheet.get(AllDataComponents.SCHEMATIC_FILE);
        if (file == null || !file.startsWith(ConstructionOrders.SHEET_PREFIX)) return null;
        return sheet.getOrDefault(AllDataComponents.SCHEMATIC_OWNER, "");
    }

    // The printer asks before extracting any stock. Preserve the native predicate for ordinary sheets.
    @Inject(method = "shouldPlace", at = @At("HEAD"), cancellable = true)
    private void exile$check(BlockPos target, BlockState desired, BlockEntity data, BlockState existing,
                             BlockState other, boolean solid, CallbackInfoReturnable<Boolean> ci) {
        var cannon = (SchematicannonBlockEntity) (Object) this;
        if (!(cannon.getLevel() instanceof ServerLevel server)) return;
        String builder = exile$builder();
        if (builder != null && (desired.isAir() || other != null || !ConstructionOrders.canFire(server, builder, target)))
            ci.setReturnValue(false);
    }

    @Inject(method = "launchBlock", at = @At("TAIL"))
    private void exile$track(BlockPos target, ItemStack icon, BlockState state, net.minecraft.nbt.CompoundTag tag, CallbackInfo ci) {
        String builder = exile$builder();
        if (builder == null) return;
        var cannon = (SchematicannonBlockEntity) (Object) this;
        ((JournalShot) cannon.flyingBlocks.getLast()).exile$builder(builder);
    }

    @Inject(method = "launchBlockOrBelt", at = @At("HEAD"))
    private void exile$firstWork(BlockPos target, ItemStack icon, BlockState state, BlockEntity data, CallbackInfo ci) {
        if (!exile$worked) exile$worked = MachineRuns.worked((BlockEntity) (Object) this);
    }
}
