package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.KeptUse;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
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
 * its operating surface. The arm lays the last recipe's materials onto an empty grid; the press works one set already
 * on that grid. The table retains its ordinary manual controls and owns all laid materials until they are worked or
 * returned. The optional paired drives prepay individual mechanical operations using real shaft work.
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
        boolean operates = (PRESS.equals(part) || ARM.equals(part)) && stack.isEmpty();
        if (!operates || !(player instanceof ServerPlayer sp)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return KeptUse.pos(machine, TABLE)
                .filter(at -> machine.level().isLoaded(at) && machine.level().mayInteract(sp, at))
                .map(at -> machine.level().getBlockEntity(at))
                .filter(CraftingStumpBlockEntity.class::isInstance)
                .map(CraftingStumpBlockEntity.class::cast)
                .map(table -> {
                    table.refreshTier();
                    if (AssemblyDrives.powered(machine)) {
                        AssemblyDrives.at(machine).use(machine,sp,table,ARM.equals(part));
                    } else if (ARM.equals(part)) {
                        if (table.gridEmpty() && table.last() != null) {
                            if (RecipeRack.layOut(sp, table, table.last(), RecipeRack.MAX_SETS) == 0)
                                Cue.no(sp, table.getBlockPos(), Why.MISSING);
                        } else {
                            Cue.no(sp, table.getBlockPos(), Why.MISSING);
                        }
                    } else if (!table.gridEmpty()) {
                        // A single craft never invokes craft's automatic batch refill: the arm owns supply.
                        table.craft(sp, false);
                    } else {
                        Cue.no(sp, table.getBlockPos(), Why.MISSING);
                    }
                    return ItemInteractionResult.SUCCESS;
                })
                .orElse(ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION);
    }

    @Override public boolean ticks() { return true; }
    @Override public void serverTick(FormedMachine m) {
        if (com.cybersicilian.exile_core.multiblock.form.PanelControl.modular(m)) AssemblyDrives.at(m).tick(m);
        if (Math.floorMod(m.level().getGameTime() + m.controllerPos().asLong(), 20) == 0)
            KeptUse.pos(m, TABLE).ifPresent(p -> TableWork.restore(m, p));
    }
    @Override public void unloaded(FormedMachine m) { AssemblyDrives.at(m).disconnect(m); }
    @Override public void unforming(FormedMachine m) { unloaded(m); }
    @Override public List<MachineSettings.Def> settings() {
        return List.of(AssemblyDrives.MODE,MachineSettings.RUN,MachineSettings.REDSTONE);
    }


    private static Optional<MachineHost> bench(FormedMachine m) {
        return KeptUse.pos(m, TABLE).filter(m.level()::isLoaded).map(m.level()::getBlockEntity)
                .filter(CraftingStumpBlockEntity.class::isInstance).map(CraftingStumpBlockEntity.class::cast)
                .flatMap(CraftingStumpBlockEntity::machineHost);
    }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        var base=bench(m).map(MachineHost::gauges).orElse(List.of());
        return AssemblyDrives.powered(m)?AssemblyDrives.at(m).gauges(m,base):base;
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
