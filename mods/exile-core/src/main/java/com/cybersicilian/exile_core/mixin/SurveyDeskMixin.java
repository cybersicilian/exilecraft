package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.world.SurveySheets;
import com.cybersicilian.exile_core.world.TableSides;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A cartography menu opened at a desk's side (the survey desk, {@code world.TableSides}, #2414) stays open there, in
 * reach. Its second slot also takes a filled map: two sheets of one square merge into one keeping the finer pixel of
 * each ({@link SurveySheets}, #2973).
 */
@Mixin(CartographyTableMenu.class)
abstract class SurveyDeskMixin {
    @Shadow
    @Final
    private ContainerLevelAccess access;

    @Shadow
    @Final
    private ResultContainer resultContainer;

    @Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
    private void exile$atSurveyDesk(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (TableSides.valid(TableSides.MAP, access, player)) cir.setReturnValue(true);
    }

    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
            at = @At("TAIL"))
    private void exile$secondSheet(CallbackInfo ci) {
        AbstractContainerMenu self = (AbstractContainerMenu) (Object) this;
        self.slots.set(1, SurveySheets.secondSlot(self.slots.get(1)));
    }

    @Inject(method = "setupResultSlot", at = @At("HEAD"), cancellable = true)
    private void exile$mergeSheets(ItemStack map, ItemStack second, ItemStack result, CallbackInfo ci) {
        if (!second.is(Items.FILLED_MAP)) return;
        ci.cancel();
        AbstractContainerMenu self = (AbstractContainerMenu) (Object) this;
        access.execute((level, pos) -> {
            ItemStack out = SurveySheets.offer(level, map, second);
            if (out.isEmpty()) resultContainer.removeItemNoUpdate(2);
            else if (!ItemStack.matches(out, result)) resultContainer.setItem(2, out);
            self.broadcastChanges();
        });
    }
}
