package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.purse.Purse;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shift-clicking beads out of a container (a chest, a backpack, a trade window's output) puts them in the purse
 * ({@link Purse#quickMove}), not in a slot, where vanilla would set them on the hotbar out of the sweep's reach.
 * Both sides cancel the vanilla move so the client doesn't flash the beads into a slot; the server takes them and
 * its slot sync clears the source.
 */
@Mixin(AbstractContainerMenu.class)
abstract class QuickMovePurseMixin {
    @Inject(method = "doClick", at = @At("HEAD"), cancellable = true)
    private void exile$beadsToPurse(int slotId, int button, ClickType type, Player player, CallbackInfo ci) {
        if (type != ClickType.QUICK_MOVE) return;
        AbstractContainerMenu self = (AbstractContainerMenu) (Object) this;
        if (slotId < 0 || slotId >= self.slots.size()) return;
        Slot slot = self.slots.get(slotId);
        if (!Purse.quickMovable(player, slot)) return;
        if (player instanceof ServerPlayer server) Purse.quickMove(server, slot);
        ci.cancel();
    }
}
