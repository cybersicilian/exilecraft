package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.storage.InventoryLock;
import com.cybersicilian.exile_core.vanity.Vanity;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Bodies some armour doesn't fit (docs/characters.md): a species with the verb {@code bare_chest} (and so on) can't
 * wear anything in that slot. The slots themselves refuse it (inventory.BodySlots, mixin.elytra.ArmorSlotElytraMixin);
 * a piece put on any other way comes off again within a second and goes back in the pack. The vanity place over that
 * slot is barred the same way (Vanity.barred): not offered, drawn as nothing, and emptied back into the pack.
 */
public final class BareBody {
    private static final Map<EquipmentSlot, String> VERBS = Map.of(EquipmentSlot.HEAD, "bare_head",
            EquipmentSlot.CHEST, "bare_chest", EquipmentSlot.LEGS, "bare_legs", EquipmentSlot.FEET, "bare_feet");

    private BareBody() {}

    /** Whether the player's body takes nothing in this slot; read on both sides. */
    public static boolean refuses(Player p, EquipmentSlot slot) {
        String verb = VERBS.get(slot);
        return verb != null && Characters.has(p, verb);
    }

    static void tick(ServerPlayer p) {
        Vanity.shed(p);
        if (p.isCreative()) return;
        boolean off = false;
        for (EquipmentSlot slot : VERBS.keySet()) {
            ItemStack worn = p.getItemBySlot(slot);
            if (worn.isEmpty() || !refuses(p, slot)) continue;
            p.setItemSlot(slot, ItemStack.EMPTY);
            if (!p.getInventory().add(worn) && !worn.isEmpty()) p.drop(worn, false);
            off = true;
        }
        if (!off) return;
        InventoryLock.evict(p);
        Cue.no(p, Why.TURNED);
    }
}
