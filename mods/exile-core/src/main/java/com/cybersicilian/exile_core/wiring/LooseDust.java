package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Wiring S5 (#3427; design "Wiring instead of redstone"): redstone dust is no longer laid as wire. Used on a block, the
 * dust's own use (placing {@code minecraft:redstone_wire}) is denied, while the block's own use still runs, so a machine
 * or depot that takes dust still does. Where the block would not have taken it, the player is shown the red signal wire
 * that does the job. Dust stays the wire and electronics material; wire already in the world still works.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class LooseDust {
    private LooseDust() {}

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!e.getItemStack().is(Items.REDSTONE)) return;
        e.setUseItem(TriState.FALSE);
        if (e.getEntity() instanceof ServerPlayer sp && !e.getLevel().getBlockState(e.getPos()).hasBlockEntity()) {
            Cue.no(sp, e.getPos().relative(e.getFace() == null ? net.minecraft.core.Direction.UP : e.getFace()), Why.WRONG_TOOL,
                    new ItemStack(Wiring.wire(WireColour.RED, true)));
        }
    }
}
