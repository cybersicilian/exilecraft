package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Seasoning at the smokehouse (#1402; Ian on #1373, "Spiced at smokehouse"). Spice mix used on a smoking station rubs
 * the meat or sausage it holds: the whole batch in the food slot (or, when that is empty, the smoked batch resting in
 * the result slot) is marked {@link ExileFood#SPICED}. One spice mix seasons one batch. The station's smoking copies
 * the input, so a batch rubbed before it smokes comes out a spiced smoked meat; the unspiced sausages and smoked meats
 * stay as they are. A spiced ingredient flavours the dish it goes into like a savoury one ({@link Cooking#withFlavor}).
 *
 * <p>Which blocks season is a block tag ({@link #STATIONS}); each keeps its food in slot {@value #FOOD_SLOT} and its
 * result in slot {@value #RESULT_SLOT}, as Let's Do Smoker's smoking station does. Which items take the rub is an item
 * tag ({@link #SPICEABLE}): meats and sausages.
 */
public final class Spicing {
    /** Smoking stations spice mix is rubbed in at. */
    public static final TagKey<Block> STATIONS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "spice_smokers"));
    /** Meats and sausages that take a rub of spice mix. */
    public static final TagKey<Item> SPICEABLE = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "spiceable_meats"));

    /** The smoking station's result and food slots (Let's Do Smoker's {@code ImprovedSmokerBlockEntity}). */
    static final int RESULT_SLOT = 0, FOOD_SLOT = 1;

    @SubscribeEvent
    public void onUse(PlayerInteractEvent.RightClickBlock event) {
        ItemStack held = event.getItemStack();
        if (!held.is(ExileFood.SPICE_MIX.get())) return;
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        if (!level.getBlockState(pos).is(STATIONS)) return;
        if (!(level.getBlockEntity(pos) instanceof Container station) || station.getContainerSize() <= FOOD_SLOT) return;
        // the rub is the use: the station's menu does not open under a handful of spice
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        int slot = takesRub(station.getItem(FOOD_SLOT)) ? FOOD_SLOT
                : takesRub(station.getItem(RESULT_SLOT)) ? RESULT_SLOT : -1;
        if (slot < 0) {
            Cue.no(player, pos, Why.EMPTY);
            return;
        }
        ItemStack batch = station.getItem(slot).copy();
        batch.set(ExileFood.SPICED.get(), Unit.INSTANCE);
        station.setItem(slot, batch);
        station.setChanged();
        if (!player.getAbilities().instabuild) held.shrink(1);
        level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.6f, 1.4f);
    }

    /** True for a batch of meat or sausage not yet spiced. */
    public static boolean takesRub(ItemStack stack) {
        return !stack.isEmpty() && stack.is(SPICEABLE) && !stack.has(ExileFood.SPICED.get());
    }
}
