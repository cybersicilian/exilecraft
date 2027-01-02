package com.cybersicilian.exile_core.food.husbandry.parlour;

import com.cybersicilian.exile_core.multiblock.form.TransferShelf;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.HusbandryStations;
import com.cybersicilian.exile_core.food.husbandry.Livestock;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The milking parlour's panel and plate (#2350): on the plate, the pails in the rack, the herd fed today and the next
 * round. Flow: pails and shears in (a right-click puts the main hand in the rack), milk, wool and eggs out (a click takes
 * them all). Settings are the shared Run/Hold and redstone rule. The rack is a real barrel, so hoppers and hands reach it
 * too. Server side.
 */
final class ParlourPanel {
    static final String KEY = "exile_core.milking_parlour.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE);
    private static final ResourceLocation TROUGH = ResourceLocation.fromNamespaceAndPath("animal_feeding_trough", "feeding_trough");
    private static final Predicate<ItemStack> MILK = s -> s.is(Tags.Items.BUCKETS_MILK) || s.is(Items.MILK_BUCKET);
    private static final Predicate<ItemStack> WOOL = s -> s.is(ItemTags.WOOL);
    private static final Predicate<ItemStack> EGGS = s -> s.is(Tags.Items.EGGS);
    private static final Predicate<ItemStack> PRODUCE = MILK.or(WOOL).or(EGGS).or(s -> s.is(Items.MUSHROOM_STEW));

    private ParlourPanel() {}

    /** The feeding trough's item, for icons (hay without the mod). */
    static ItemStack trough() {
        Item t = BuiltInRegistries.ITEM.getOptional(TROUGH).orElse(Items.HAY_BLOCK);
        return new ItemStack(t);
    }

    static float progress(FormedMachine m) {
        int period = Math.max(1, m.data().getInt(MilkingParlour.PERIOD));
        long left = m.data().getLong(MilkingParlour.NEXT) - m.level().getGameTime();
        return Math.max(0f, Math.min(1f, 1f - left / (float) period));
    }

    /** How many of what {@code want} matches the rack holds. */
    static int count(FormedMachine m, Predicate<ItemStack> want) {
        IItemHandler rack = HusbandryStations.combined(m,MilkingParlour.rack(m, m.level()));
        if (rack == null) return 0;
        int n = 0;
        for (int i = 0; i < rack.getSlots(); i++) if (want.test(rack.getStackInSlot(i))) n += rack.getStackInSlot(i).getCount();
        return n;
    }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        int pails = count(m, s -> s.is(Livestock.PAILS));
        int herd = m.data().getInt(MilkingParlour.HERD), fed = m.data().getInt(MilkingParlour.FED);
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.BUCKET, Math.min(1f, pails / 16f), Integer.toString(pails), "", KEY + "gauge.pails"),
                new MachinePanel.Gauge(Cue.Gauge.LIFE, trough().getItem(), herd == 0 ? 0f : fed / (float) herd, fed + "/" + herd, "", KEY + "gauge.fed"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.CLOCK, progress(m), Math.round(progress(m) * 100) + "%", "", KEY + "gauge.next"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        IItemHandler rack = HusbandryStations.combined(m,MilkingParlour.rack(m, m.level()));
        if (rack == null) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("no_rack")).pointing(at(m, MilkingParlour.RACK), new ItemStack(Items.BARREL));
        if (TransferShelf.queued(m))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("rack_full")).pointing(at(m, MilkingParlour.RACK), ItemStack.EMPTY);
        if (m.data().getInt(MilkingParlour.HERD) == 0)
            return MachinePanel.State.of(MachinePanel.Kind.IDLE, why("empty_stalls")).pointing(at(m, MilkingParlour.GATE), ItemStack.EMPTY);
        if (m.data().getInt(MilkingParlour.FED) == 0)
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("none_fed")).pointing(at(m, MilkingParlour.TROUGH), new ItemStack(Items.WHEAT));
        if (!MilkingParlour.hasRoom(rack))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("rack_full")).pointing(at(m, MilkingParlour.RACK), ItemStack.EMPTY);
        if (count(m, s -> s.is(Livestock.PAILS) || s.is(Items.BOWL) || s.is(Tags.Items.TOOLS_SHEAR)) == 0)
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_pails")).pointing(at(m, MilkingParlour.RACK), new ItemStack(Items.BUCKET));
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("milking"));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        int pails = count(m, s -> s.is(Livestock.PAILS)), shears = count(m, s -> s.is(Tags.Items.TOOLS_SHEAR));
        int milk = count(m, MILK), wool = count(m, WOOL), eggs = count(m, EGGS);
        return new MachinePanel.Flow(
                List.of(buffer(Items.BUCKET, pails, Cue.Gauge.FILL, "flow.pails"), buffer(Items.SHEARS, shears, Cue.Gauge.WEAR, "flow.shears")),
                progress(m),
                List.of(buffer(Items.MILK_BUCKET, milk, Cue.Gauge.WATER, "flow.milk"), buffer(Items.WHITE_WOOL, wool, Cue.Gauge.FILL, "flow.wool"),
                        buffer(Items.EGG, eggs, Cue.Gauge.FILL, "flow.eggs")))
                .controls(MachinePanel.Buffer.PUT, MachinePanel.Buffer.TAKE);
    }

    private static MachinePanel.Buffer buffer(Item icon, int n, Cue.Gauge tint, String key) {
        return new MachinePanel.Buffer(new ItemStack(icon, Math.max(1, Math.min(99, n))), Math.min(1f, n / 16f), tint.tint, false,
                Component.translatable(KEY + key, n));
    }

    /** Put: the main hand goes in the rack. Take: everything the herd gave comes out to the player. */
    static boolean act(FormedMachine m, ServerPlayer player, String action) {
        if (!(m.level() instanceof ServerLevel level)) return false;
        IItemHandler rack = HusbandryStations.combined(m,MilkingParlour.rack(m, level));
        if (rack == null) return false;
        return switch (action) {
            case MachinePanels.PUT -> {
                ItemStack hand = player.getMainHandItem();
                if (hand.isEmpty()) yield false;
                ItemStack left = ItemHandlerHelper.insertItemStacked(rack, hand.copy(), false);
                boolean moved = left.getCount() < hand.getCount();
                player.setItemInHand(InteractionHand.MAIN_HAND, left);
                yield moved;
            }
            case MachinePanels.TAKE -> {
                boolean took = false;
                for (int i = 0; i < rack.getSlots(); i++) {
                    if (!PRODUCE.test(rack.getStackInSlot(i))) continue;
                    ItemStack out = rack.extractItem(i, rack.getStackInSlot(i).getCount(), false);
                    MachinePanels.give(player, out);
                    took |= !out.isEmpty();
                }
                yield took;
            }
            default -> false;
        };
    }

    private static BlockPos at(FormedMachine m, String part) {
        return MilkingParlour.cell(m, part).orElse(m.controllerPos());
    }

    private static Component why(String id) { return Component.translatable(KEY + "why." + id); }
}
