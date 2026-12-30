package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.HoardPerks;
import com.cybersicilian.exile_core.skills.OddJobsWaveNinePerks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shift-clicking beads out of a container (a chest, a backpack, a trade window's output) puts them in the purse
 * ({@link Purse#quickMove}), not in a slot, where vanilla would set them on the hotbar out of the sweep's reach.
 * Both sides cancel the vanilla move so the client doesn't flash the beads into a slot; the server takes them and
 * only the server credits the purse. Predict the empty source for a plain chest mirror, leaving trades and
 * other refilling slots to server sync.
 */
@Mixin(AbstractContainerMenu.class)
abstract class QuickMovePurseMixin {
    // Surround the complete operation, including both early returns below.
    @Inject(method = "clicked", at = @At("HEAD"))
    private void exile$beforeHoard(int slot, int button, ClickType type, Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer p) HoardPerks.before(p, (AbstractContainerMenu)(Object)this);
    }

    @Inject(method = "clicked", at = @At("RETURN"))
    private void exile$afterHoard(int slot, int button, ClickType type, Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer p) HoardPerks.after(p, (AbstractContainerMenu)(Object)this);
    }

    @Inject(method = "doClick", at = @At("HEAD"), cancellable = true)
    private void exile$beadsToPurse(int slotId, int button, ClickType type, Player player, CallbackInfo ci) {
        if (type != ClickType.QUICK_MOVE) return;
        AbstractContainerMenu self = (AbstractContainerMenu) (Object) this;
        if (slotId < 0 || slotId >= self.slots.size()) return;
        Slot slot = self.slots.get(slotId);
        // Limit the sweep to open storage slots. The menu handles partial moves and each slot’s pickup rules.
        if (player instanceof ServerPlayer p && !p.isSpectator() && p.containerMenu==self
                && self instanceof ChestMenu chest && chest.stillValid(p) && slot.container==chest.getContainer()
                && slot.hasItem() && slot.mayPickup(p) && ExileSkills.has(p,OddJobsWaveNinePerks.GRAB_BAG)) {
            for (int i=0;i<self.slots.size();i++) {
                var from=self.slots.get(i);
                if (from.container!=chest.getContainer() || !from.isActive() || !from.mayPickup(p)
                        || OddJobsWaveNinePerks.isRummageJunk(from.getItem())) continue;
                if (Purse.quickMovable(p,from)) Purse.quickMove(p,from);
                else chest.quickMoveStack(p,i);
            }
            ci.cancel();
            return;
        }
        if (!Purse.quickMovable(player, slot)) return;
        if (player instanceof ServerPlayer server) {
            Purse.quickMove(server, slot);
        } else if (player.level().isClientSide && self instanceof ChestMenu chest
                && slot.container == chest.getContainer() && slot.container.getClass() == SimpleContainer.class) {
            // Include the cleared slot in vanilla's click diff. A refused or partial take is corrected by menu sync.
            slot.set(ItemStack.EMPTY);
        }
        ci.cancel();
    }
}
