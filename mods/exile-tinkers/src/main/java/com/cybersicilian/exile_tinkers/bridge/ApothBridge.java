package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile_tinkers.modifier.TinkersModifiers;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Keeps a Tinkers tool and its Apotheosis components in step, in both directions:
 * <ul>
 *   <li>Apotheosis rarity (set by loot, reforging) becomes the matching Tinkers rarity modifier, which carries the
 *       extra modifier slots a rarer find deserves ({@link BridgeTables}).</li>
 *   <li>The Tinkers {@code socket} modifier (built at the Tinker Station from a Sigil of Socketing) becomes
 *       Apotheosis sockets on the stack, so gems fit it like any other gear.</li>
 * </ul>
 * Neither mod fires an event at the moment its side changes, so the sync runs where a tool reaches a player:
 * equipment change, pickup, crafting and closing any container (the Tinker Station, chests, the reforging table).
 * Server side only; components reach the client with the stack.
 *
 * <p>Coverage (#146, checked by {@code BridgeGameTest}): the Tinker Station's result is synced as it is taken, since
 * the station's {@code onCraft} fires {@code ItemCraftedEvent}. Accepted gap: an affixed tool that only ever moves
 * between containers, or is used by a dispenser or deployer, is not synced until a player holds it; its rarity
 * modifier only adds modifier slots, which matter only at the station, so nothing is lost meanwhile. Better hooks
 * would be a Tinkers volatile-data hook with stack access (sockets) or an Apotheosis rarity-change event, neither of
 * which exists upstream.
 */
public final class ApothBridge {
    private ApothBridge() {
    }

    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer) {
            sync(event.getTo());
        }
    }

    @SubscribeEvent
    public static void onPickup(ItemEntityPickupEvent.Pre event) {
        if (event.getPlayer() instanceof ServerPlayer) {
            sync(event.getItemEntity().getItem());
        }
    }

    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer) {
            sync(event.getCrafting());
        }
    }

    @SubscribeEvent
    public static void onContainerClose(PlayerContainerEvent.Close event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.getInventory().items.forEach(ApothBridge::sync);
            player.getInventory().offhand.forEach(ApothBridge::sync);
        }
    }

    /** Syncs one stack; returns whether anything changed. Safe on any stack. */
    public static boolean sync(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof IModifiable) || !ToolStack.isInitialized(stack)) {
            return false;
        }
        ToolStack tool = ToolStack.from(stack);
        boolean toolChanged = syncRarity(stack, tool);
        if (toolChanged) {
            tool.rebuildStats();
            tool.updateStack(stack);
        }
        boolean socketsChanged = syncSockets(stack, tool);
        return toolChanged || socketsChanged;
    }

    private static final List<String> RARITIES = List.of("common", "uncommon", "rare", "epic", "mythic");

    /** An item's Apotheosis rarity as a rank on its card, 0 for none (Exile Core's {@code ItemRank}). */
    public static int rank(ItemStack stack) {
        DynamicHolder<LootRarity> rarity = AffixHelper.getRarity(stack);
        return rarity.isBound() ? Math.max(0, RARITIES.indexOf(rarity.getId().getPath())) : 0;
    }

    /** Apotheosis rarity to Tinkers modifier. */
    static boolean syncRarity(ItemStack stack, ToolStack tool) {
        DynamicHolder<LootRarity> rarity = AffixHelper.getRarity(stack);
        @Nullable ModifierId wanted = rarity.isBound() ? BridgeTables.rarityModifier(rarity.getId()) : null;
        boolean changed = false;
        for (ModifierId id : BridgeTables.rarityModifiers()) {
            int level = tool.getUpgrades().getLevel(id);
            if (id.equals(wanted)) {
                if (level == 0) {
                    tool.addModifier(id, 1);
                    changed = true;
                }
            } else if (level > 0) {
                tool.removeModifier(id, level);
                changed = true;
            }
        }
        return changed;
    }

    /** Tinkers socket modifier to Apotheosis sockets. Never removes sockets Apotheosis gave on its own. */
    static boolean syncSockets(ItemStack stack, ToolStack tool) {
        int level = tool.getModifiers().getLevel(TinkersModifiers.SOCKET);
        if (level > SocketHelper.getSockets(stack)) {
            SocketHelper.setSockets(stack, level);
            return true;
        }
        return false;
    }
}
