package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Tinkers tools do Immersive Weathering's tool verbs (#649). IW's right-click handlers test the item's class
 * ({@code AxeItem} scrapes rust and wax and peels bark, {@code ShearsItem} shears moss and ivy, {@code PickaxeItem}
 * cracks bricks), so the pack's Tinkers tools, which are none of those, could do none of it. For a tool in one of the
 * item tags below, this runs IW's own handlers again with the vanilla class standing in as the item and the real
 * Tinkers stack as the stack, so IW does the verb, its drops and sounds, and wears the Tinkers tool. The tags are data:
 * {@code #exile_tinkers:weathering/axes}, {@code /shears}, {@code /pickaxes}. Reflection, because IW is only in the
 * pack, not in this mod's build; if IW's handler list moves, this logs once and does nothing.
 */
public final class WeatheringTools {
    private static final String IW = "immersive_weathering";
    private static final Map<TagKey<Item>, Item> STAND_INS = Map.of(
            tag("axes"), Items.IRON_AXE, tag("shears"), Items.SHEARS, tag("pickaxes"), Items.IRON_PICKAXE);
    private static List<?> handlers;
    private static Method run;

    private WeatheringTools() {
    }

    private static TagKey<Item> tag(String name) {
        return TagKey.create(Registries.ITEM, ExileTinkers.id("weathering/" + name));
    }

    public static void register(IEventBus game) {
        if (ModList.get().isLoaded(IW)) game.addListener(EventPriority.LOW, WeatheringTools::onRightClick);
    }

    /** IW's handler list, found on first use (its class is not touched while mods load); false if it moved. */
    private static boolean resolved() {
        if (run != null) return true;
        if (handlers != null) return false;
        handlers = List.of();
        try {
            Class<?> events = Class.forName("com.ordana.immersive_weathering.events.ModEvents");
            Field list = events.getDeclaredField("EVENTS");
            list.setAccessible(true);
            handlers = (List<?>) list.get(null);
            run = Arrays.stream(Class.forName("com.ordana.immersive_weathering.events.ModEvents$InteractionEvent")
                    .getMethods()).filter(m -> m.getName().equals("run")).findFirst().orElseThrow();
            run.setAccessible(true);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            ExileTinkers.LOGGER.warn("Immersive Weathering's handlers not found; Tinkers tools won't do its verbs", e);
            return false;
        }
    }

    private static void onRightClick(PlayerInteractEvent.RightClickBlock e) {
        ItemStack stack = e.getItemStack();
        if (stack.isEmpty() || STAND_INS.keySet().stream().noneMatch(stack::is) || !resolved()) return;
        for (Map.Entry<TagKey<Item>, Item> standIn : STAND_INS.entrySet()) {
            if (!stack.is(standIn.getKey())) continue;
            InteractionResult result = runAs(standIn.getValue(), stack, e);
            if (result != InteractionResult.PASS) {
                e.setCanceled(true);
                e.setCancellationResult(result);
                return;
            }
        }
    }

    private static InteractionResult runAs(Item item, ItemStack stack, PlayerInteractEvent.RightClickBlock e) {
        var state = e.getLevel().getBlockState(e.getPos());
        try {
            for (Object handler : handlers) {
                Object r = run.invoke(handler, item, stack, e.getPos(), state, e.getEntity(), e.getLevel(), e.getHand(),
                        e.getHitVec());
                if (r instanceof InteractionResult result && result != InteractionResult.PASS) return result;
            }
        } catch (ReflectiveOperationException ex) {
            ExileTinkers.LOGGER.warn("Immersive Weathering handler failed for {}", stack, ex);
        }
        return InteractionResult.PASS;
    }
}
