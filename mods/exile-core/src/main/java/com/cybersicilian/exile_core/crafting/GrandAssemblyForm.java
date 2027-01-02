package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.KeptUse;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;

/** Both heads run the kept grid's batch. The grid pays once per successful recipe, including worker orders. */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class GrandAssemblyForm implements FormedBehaviour, MachinePanelSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "grand_assembly");
    public static final String TABLE = "table", PRESS = "press", ARM = "arm";

    private static final String CHARGE = "charge";
    static final int CAPACITY = 100_000, STANDARD = 500, TIER_FOUR = 2_000;

    static FormedEnergyFaces.Charge battery(FormedMachine machine) {
        return new FormedEnergyFaces.Charge(machine, CHARGE, CAPACITY, CAPACITY);
    }

    static boolean pay(CraftingStumpBlockEntity table, CraftingRecipe recipe) {
        if (table.kind() != StationKind.GRAND_ASSEMBLY_TABLE) return true;
        var owner = KeptUse.owner(table).filter(m -> ID.equals(m.definition()));
        if (owner.isEmpty()) return table.tierRing() < 6;
        return FormedEnergyFaces.Charge.spend(owner.get(), CHARGE, cost(table, recipe));
    }

    private static int cost(CraftingStumpBlockEntity table, CraftingRecipe recipe) {
        return TierWork.rank(table, recipe) >= 4 ? TIER_FOUR : STANDARD;
    }

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        var form = new GrandAssemblyForm();
        FormBehaviours.register(ID, form);
        FormedEnergyFaces.register(form, (machine, level, part) -> PRESS.equals(part) ? battery(machine) : null);
    }

    @Override
    public ItemInteractionResult use(FormedMachine machine, String part, Player player, InteractionHand hand, ItemStack stack,
                                     BlockHitResult hit) {
        boolean strikes = (PRESS.equals(part) || ARM.equals(part)) && stack.isEmpty();
        if (!strikes || !(player instanceof ServerPlayer sp)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return KeptUse.pos(machine, TABLE)
                .map(at -> machine.level().getBlockEntity(at))
                .filter(CraftingStumpBlockEntity.class::isInstance)
                .map(CraftingStumpBlockEntity.class::cast)
                .map(table -> {
                    table.refreshTier();
                    table.craft(sp, true);
                    return ItemInteractionResult.SUCCESS;
                })
                .orElse(ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION);
    }

    @Override public boolean ticks() { return true; }

    private static Optional<CraftingStumpBlockEntity> grid(FormedMachine m) {
        return KeptUse.pos(m, TABLE).filter(m.level()::isLoaded).map(m.level()::getBlockEntity)
                .filter(CraftingStumpBlockEntity.class::isInstance).map(CraftingStumpBlockEntity.class::cast);
    }

    private static Optional<MachineHost> bench(FormedMachine m) {
        return grid(m).flatMap(CraftingStumpBlockEntity::machineHost);
    }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        var gauges = new java.util.ArrayList<MachinePanel.Gauge>();
        gauges.add(PanelReadings.gauge(Cue.Gauge.FUEL, Items.REDSTONE, battery(m).getEnergyStored(), CAPACITY, "fe", "power"));
        gauges.addAll(bench(m).map(MachineHost::gauges).orElse(List.of()));
        return gauges;
    }

    @Override public MachinePanel.State state(FormedMachine m) {
        int required = grid(m).map(table -> {
            var match = table.matchNow();
            return match == null ? STANDARD : cost(table, match.holder().value());
        }).orElse(STANDARD);
        if (battery(m).getEnergyStored() < required)
            return PanelReadings.need(m, PRESS, Items.REDSTONE, "power");
        return bench(m).map(MachineHost::state).orElseGet(() ->
                PanelReadings.state(MachinePanel.Kind.BLOCKED, "bench"));
    }

    @Override public MachinePanel.Recipe recipe(FormedMachine m) {
        return bench(m).map(MachineHost::recipe).orElse(MachinePanel.Recipe.NONE);
    }

    @Override public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return bench(m).map(h -> h.act(player, action, arg, value)).orElse(false);
    }
}
