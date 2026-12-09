package com.cybersicilian.exile_frontier.world;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Portal frames into the underground never light: Nether frames (fire) and Undergarden frames (the Catalyst). The
 * only ways into the underground are the Descent at the bottom of the Sunken Foundry, past the Foundry Keeper, and
 * the Rising at the south pole (#1576; {@code docs/globe.md} § The poles).
 *
 * <p>The Undergarden lights its frame only from {@code CatalystItem.useOn} (the Crumbling Catalyst inherits it; no
 * dispenser behaviour, fire or other path calls {@code UndergardenPortalShape.createPortalBlocks}, checked in the
 * 0.9.6 jar), and it fires no portal event. So the Catalysts' use on a block is denied, on both sides so the client
 * predicts no portal either, by item id: Frontier has no compile dependency on the Undergarden.
 */
public final class NetherPortalLockout {
    static final ResourceLocation CATALYST = ResourceLocation.fromNamespaceAndPath("undergarden", "catalyst");
    /** The Undergarden's portal keys: the Catalyst and the Crumbling Catalyst. */
    static final Set<ResourceLocation> CATALYSTS =
            Set.of(CATALYST, ResourceLocation.fromNamespaceAndPath("undergarden", "crumbling_catalyst"));

    private NetherPortalLockout() {
    }

    @SubscribeEvent
    public static void onPortalSpawn(BlockEvent.PortalSpawnEvent event) {
        event.setCanceled(true);
    }

    /** A Catalyst used on a block does nothing but the "no" cue; the block itself still opens as usual. */
    @SubscribeEvent
    public static void onCatalyst(PlayerInteractEvent.RightClickBlock event) {
        if (!isCatalyst(event.getItemStack())) {
            return;
        }
        event.setUseItem(TriState.FALSE);
        if (event.getEntity() instanceof ServerPlayer player) {
            Direction face = event.getFace();
            Cue.no(player, face == null ? event.getPos() : event.getPos().relative(face), Why.PLACE); // where the portal would be
        }
    }

    static boolean isCatalyst(ItemStack stack) {
        return !stack.isEmpty() && CATALYSTS.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }
}
