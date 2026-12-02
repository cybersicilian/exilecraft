package com.cybersicilian.exile_core.mixin.vanity;

import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityContainer;
import com.cybersicilian.exile_core.vanity.VanityLayout;
import java.util.List;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The inventory menu gets the five vanity slots and then the five dye slots after vanilla's 46 (so no vanilla index
 * moves), and the offhand moves below the crafting grid to make room for the vanity column. Shift-click follows
 * {@link Vanity#quickMove}, with your rows and hotbar as the bag; a double-click gathering a stack leaves them alone.
 */
@Mixin(InventoryMenu.class)
public abstract class InventoryMenuVanityMixin extends AbstractContainerMenu {
    @Unique
    private List<Slot> exile$vanity;

    protected InventoryMenuVanityMixin(MenuType<?> type, int id) { super(type, id); }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void exile$vanitySlots(Inventory inventory, boolean active, Player owner, CallbackInfo ci) {
        exile$vanity = Vanity.slots(owner, VanityLayout.VANILLA);
        for (Slot s : exile$vanity) this.addSlot(s);
        SlotAccessor offhand = (SlotAccessor) this.slots.get(Vanity.OFFHAND_INDEX);
        offhand.exile$setX(Vanity.OFFHAND_X);
        offhand.exile$setY(Vanity.BOTTOM_Y);
    }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void exile$vanityShiftClick(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        ItemStack moved = Vanity.quickMove(this.slots.get(index), index >= 9 && index < 45, exile$vanity,
                s -> this.moveItemStackTo(s, 9, 45, false));
        if (moved != null) cir.setReturnValue(moved);
    }

    @Inject(method = "canTakeItemForPickAll", at = @At("HEAD"), cancellable = true)
    private void exile$keepVanity(ItemStack stack, Slot slot, CallbackInfoReturnable<Boolean> cir) {
        if (slot.container instanceof VanityContainer) cir.setReturnValue(false);
    }
}
