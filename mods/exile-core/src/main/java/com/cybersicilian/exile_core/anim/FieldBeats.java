package com.cybersicilian.exile_core.anim;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Shearable;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BushBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Work beats for the field and the herd, whose verbs are vanilla's own uses (docs/animation.md § Work and crafting,
 * #2884): a hoe tills, a seed or sapling is set, shears work a flank, a bucket milks. Heard from the game's events, so
 * every mod's hoe, crop and shearable animal joins without a line of its own. Server side; the beat travels by
 * {@link Beats}.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class FieldBeats {
    private FieldBeats() {}

    @SubscribeEvent
    public static void tilled(BlockEvent.BlockToolModificationEvent e) {
        if (e.isSimulated() || e.getItemAbility() != ItemAbilities.HOE_TILL) return;
        if (e.getPlayer() instanceof ServerPlayer p && e.getFinalState() != null && e.getFinalState() != e.getState()) {
            Beats.beat(p, WorkBeat.TILL, "farm");
        }
    }

    @SubscribeEvent
    public static void sown(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getPlacedBlock().getBlock() instanceof BushBlock) {
            Beats.beat(p, WorkBeat.SOW, "farm");
        }
    }

    @SubscribeEvent
    public static void tended(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack held = e.getItemStack();
        if (held.is(Tags.Items.TOOLS_SHEAR) && e.getTarget() instanceof Shearable s && s.readyForShearing()) {
            Beats.beat(p, WorkBeat.SHEAR, "husbandry");
        } else if ((held.is(Items.BUCKET) || held.is(com.cybersicilian.exile_core.food.husbandry.Livestock.PAILS)) && (e.getTarget() instanceof Cow || e.getTarget() instanceof Goat)
                && !(e.getTarget() instanceof net.minecraft.world.entity.AgeableMob baby && baby.isBaby())) {
            Beats.beat(p, WorkBeat.MILK, "husbandry");
        }
    }
}
