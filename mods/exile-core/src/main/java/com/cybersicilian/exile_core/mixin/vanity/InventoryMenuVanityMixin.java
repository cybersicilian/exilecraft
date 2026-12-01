package com.cybersicilian.exile_core.mixin.vanity;

import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityContainer.VanitySlot;
import com.cybersicilian.exile_core.vanity.dye.DyeSlot;
import com.cybersicilian.exile_core.vanity.dye.Dyes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The inventory menu gets the five vanity slots and then the five dye slots after vanilla's 46 (so no vanilla index
 * moves), and the offhand moves below the crafting grid to make room for the vanity column. Shift-click out of a vanity
 * or dye slot goes to the bag; a vanity-only cosmetic shift-clicked from the bag goes to its vanity place, and a dye to
 * the first empty dye slot.
 */
@Mixin(InventoryMenu.class)
public abstract class InventoryMenuVanityMixin extends AbstractContainerMenu {
    protected InventoryMenuVanityMixin(MenuType<?> type, int id) { super(type, id); }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void exile$vanitySlots(Inventory inventory, boolean active, Player owner, CallbackInfo ci) {
        for (Slot s : Vanity.slots(owner)) this.addSlot(s);
        SlotAccessor offhand = (SlotAccessor) this.slots.get(Vanity.OFFHAND_INDEX);
        offhand.exile$setX(Vanity.OFFHAND_X);
        offhand.exile$setY(Vanity.BOTTOM_Y);
    }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void exile$vanityShiftClick(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return;
        ItemStack stack = slot.getItem();
        int first = Vanity.OFFHAND_INDEX + 1;
        if (slot instanceof VanitySlot || slot instanceof DyeSlot) {
            ItemStack before = stack.copy();
            if (!this.moveItemStackTo(stack, 9, 45, false)) { cir.setReturnValue(ItemStack.EMPTY); return; }
            slot.setByPlayer(ItemStack.EMPTY, before);
            cir.setReturnValue(before);
        } else if (index >= 9 && index < 45 && (stack.is(Vanity.VANITY_ONLY) || Dyes.fits(stack))) {
            boolean dye = !stack.is(Vanity.VANITY_ONLY);
            for (int i = first; i < this.slots.size(); i++) {
                Slot v = this.slots.get(i);
                if ((dye ? v instanceof DyeSlot : v instanceof VanitySlot) && !v.hasItem() && v.mayPlace(stack)) {
                    v.setByPlayer(stack.split(1), ItemStack.EMPTY);
                    slot.setChanged();
                    cir.setReturnValue(ItemStack.EMPTY);   // one per click: an empty return ends the menu's shift-click loop
                    return;
                }
            }
        }
    }
}
