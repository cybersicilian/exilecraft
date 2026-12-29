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

/**
 * The formed grand assembly table (#2301, {@code exile/multiblocks/grand_assembly.json}): the joinery's tier 4. The
 * table is a kept cell, so its grid, shelf and card rack work as before; formed, it stands at tier 4 (a 6x6 grid,
 * joinery.json's {@code "formed"} tier), and unformed it falls back to tier 3. The press and the arm (the deployer) are
 * its verb: an empty hand on either works the grid's whole batch at once, as a sneaking hand on the table does, so a
 * big bill is struck in one go. The table ends are frame.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class GrandAssemblyForm implements FormedBehaviour, MachinePanelSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "grand_assembly");
    public static final String TABLE = "table", PRESS = "press", ARM = "arm";

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) { FormBehaviours.register(ID, new GrandAssemblyForm()); }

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

    private static Optional<MachineHost> bench(FormedMachine m) {
        return KeptUse.pos(m, TABLE).filter(m.level()::isLoaded).map(m.level()::getBlockEntity)
                .filter(CraftingStumpBlockEntity.class::isInstance).map(CraftingStumpBlockEntity.class::cast)
                .flatMap(CraftingStumpBlockEntity::machineHost);
    }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        return bench(m).map(MachineHost::gauges).orElse(List.of());
    }

    @Override public MachinePanel.State state(FormedMachine m) {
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
