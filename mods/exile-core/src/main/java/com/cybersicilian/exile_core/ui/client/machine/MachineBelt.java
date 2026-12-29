package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.fit;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;

import com.cybersicilian.exile_core.storage.InventoryLock;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.ui.client.dusk.DuskSlots;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Cell;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;

/** The player's real belt and open pack rows. A machine still only receives the stack in the main hand. */
final class MachineBelt {
    private MachineBelt() {}

    /** Select a hotbar slot, or swap a pack stack with the selected hand through vanilla's validated player menu. */
    static void select(Minecraft mc, int index) {
        if (mc == null || mc.player == null || index < 0 || index >= 36) return;
        var player = mc.player;
        var inventory = player.getInventory();
        if (index < 9) {
            inventory.selected = index;
            // Deliver the selection before PUT even when both clicks land in the same tick.
            player.connection.send(new ServerboundSetCarriedItemPacket(index));
            return;
        }
        var menu = player.inventoryMenu;
        if (mc.gameMode == null || player.containerMenu != menu || !menu.getCarried().isEmpty()
                || player.isSpectator() || InventoryLock.isLocked(player, index)) return;
        for (var slot : menu.slots) {
            if (slot.container != inventory || slot.getContainerSlot() != index || !slot.isActive()) continue;
            if (!slot.mayPickup(player) || !player.getMainHandItem().isEmpty() && !slot.mayPlace(player.getMainHandItem())) return;
            mc.gameMode.handleInventoryMouseClick(menu.containerId, slot.index, inventory.selected, ClickType.SWAP, player);
            return;
        }
    }

    static Cell tile(Font font, Inventory inventory, int index, Minecraft mc) {
        var stack = inventory.getItem(index);
        var name = tr("hotbar", index + 1, stack.isEmpty() ? tr("empty") : stack.getHoverName());
        var hint = tr(index < 9 ? "action.select" : stack.isEmpty() ? "bag.place" : "bag.swap");
        return new Cell(DuskSlots.PITCH, name, hint, () -> select(mc, index), null, null,
                (g, x, y, lit) -> DuskSlots.stack(g, font, x + 1, y + 1, stack, inventory.selected == index, lit)).withItem(stack);
    }

    static Cell latch(Font font, int width, boolean extended, Runnable toggle) {
        var name = tr("bag");
        var label = font.width(name) <= width - 12 ? name : tr("bag.short");
        return new Cell(width, name, tr(extended ? "bag.hide" : "bag.open"), toggle, null, null, (g, x, y, lit) -> {
            int ink = DuskArt.opaque(lit ? Dusk.GILT_HI : Dusk.HEADING);
            g.drawString(font, fit(font, label, width - 12), x, y + 5, ink, false);
            MachineKit.caret(g, x + width - 6, y + 9, extended, ink);
        });
    }
}
