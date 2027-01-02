package com.cybersicilian.exile_tinkers.infinity;

import com.cybersicilian.exile_tinkers.modifier.TinkersModifiers;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** One choice per Endless tool. A stored form is a real surrendered tool, never a copy of a recipe. */
public final class InfinityTools {
    enum Mode {
        RETURNING("folded_space"), AFTERIMAGE("recorded_matter_pattern"), CONTINUITY("gravitational_bearing"),
        REVERSAL("quantum_regulator"), OMNIFORM("prismium_field_coil");

        final ResourceLocation catalyst;
        Mode(String item) { catalyst = ResourceLocation.fromNamespaceAndPath("exile_core", item); }
        String label() { return "exile_tinkers.infinity." + name().toLowerCase(Locale.ROOT); }
    }

    private static final String MODE = "exileInfinityMode";
    private static final String FORMS = "exileInfinityForms";
    private static final int LIMIT = 3;

    private InfinityTools() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(InfinityTools::configure);
        NeoForge.EVENT_BUS.addListener(InfinityTools::activate);
        NeoForge.EVENT_BUS.addListener(InfinityTools::tooltip);
        InfinityCombat.register();
        Continuity.register();
    }

    static CompoundTag data(ItemStack tool) {
        return tool.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    private static boolean eligible(ItemStack tool) {
        return tool.getCount() == 1 && tool.getItem() instanceof IModifiable && ToolStack.isInitialized(tool)
                && ToolStack.from(tool).getModifierLevel(TinkersModifiers.ENDLESS) > 0 && !ToolStack.from(tool).isBroken();
    }

    static Mode mode(ItemStack tool) {
        String name = data(tool).getString(MODE);
        if (name.isEmpty() || !eligible(tool)) return null;
        for (Mode mode : Mode.values()) if (mode.name().equals(name)) return mode;
        return null;
    }

    public static boolean returning(ItemStack tool) { return mode(tool) == Mode.RETURNING; }

    private static void tooltip(ItemTooltipEvent event) {
        Mode mode = mode(event.getItemStack());
        if (mode != null) event.getToolTip().add(Component.translatable(mode.label()));
    }

    private static void configure(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer
                || event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()) return;
        var tool = player.getMainHandItem();
        if (!eligible(tool)) return;
        var pos = event.getPos();
        var level = player.serverLevel();
        if (!level.mayInteract(player, pos)) return;
        var off = player.getOffhandItem();
        boolean handled = false;
        if (level.getBlockState(pos).is(Blocks.LODESTONE)) handled = install(player, tool, off);
        else if (level.getBlockState(pos).is(Blocks.BARREL) && mode(tool) == Mode.CONTINUITY)
            handled = Continuity.bind(player, tool, pos);
        if (!handled) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static boolean install(ServerPlayer player, ItemStack tool, ItemStack off) {
        if (mode(tool) == Mode.OMNIFORM) {
            var forms = data(tool).getList(FORMS, Tag.TAG_COMPOUND);
            if (off.isEmpty() && !forms.isEmpty()) {
                var recovered = ItemStack.parseOptional(player.registryAccess(), forms.getCompound(0));
                if (!eligible(recovered)) return false;
                forms.remove(0);
                store(tool, forms);
                player.getInventory().placeItemBackInInventory(recovered);
                return true;
            }
            if (forms.size() >= LIMIT || !eligible(off) || data(off).contains(MODE) || data(off).contains(FORMS)) return false;
            forms.add(off.save(player.registryAccess()));
            store(tool, forms);
            off.shrink(1);
            return true;
        }
        if (data(tool).contains(MODE) || off.isEmpty()) return false;
        for (Mode mode : Mode.values()) {
            if (!BuiltInRegistries.ITEM.getKey(off.getItem()).equals(mode.catalyst)) continue;
            CustomData.update(DataComponents.CUSTOM_DATA, tool, tag -> tag.putString(MODE, mode.name()));
            off.shrink(1);
            player.displayClientMessage(Component.translatable(mode.label()), true);
            return true;
        }
        return false;
    }

    private static void store(ItemStack tool, ListTag forms) {
        CustomData.update(DataComponents.CUSTOM_DATA, tool, tag -> {
            if (forms.isEmpty()) tag.remove(FORMS);
            else tag.put(FORMS, forms);
        });
    }

    private static void activate(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer
                || event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()
                || !player.getOffhandItem().isEmpty()) return;
        var tool = player.getMainHandItem();
        var mode = mode(tool);
        if (mode == null || mode != Mode.REVERSAL && mode != Mode.OMNIFORM) return;
        if (mode == Mode.REVERSAL) InfinityCombat.rewind(player);
        else cycle(player, tool);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static void cycle(ServerPlayer player, ItemStack tool) {
        var forms = data(tool).getList(FORMS, Tag.TAG_COMPOUND);
        if (forms.isEmpty() || forms.size() > LIMIT) return;
        var next = ItemStack.parseOptional(player.registryAccess(), forms.getCompound(0));
        if (!eligible(next) || data(next).contains(MODE) || data(next).contains(FORMS)) return;
        var previous = tool.copy();
        CustomData.update(DataComponents.CUSTOM_DATA, previous, tag -> {
            tag.remove(MODE);
            tag.remove(FORMS);
        });
        forms.remove(0);
        forms.add(previous.save(player.registryAccess()));
        CustomData.update(DataComponents.CUSTOM_DATA, next, tag -> tag.putString(MODE, Mode.OMNIFORM.name()));
        store(next, forms);
        player.setItemInHand(InteractionHand.MAIN_HAND, next);
    }
}
