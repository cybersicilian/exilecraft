package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.form.KeptUse;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.multiblock.service.ServiceWork;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * The formed great cauldron (#2302, {@code exile/multiblocks/great_cauldron.json}): the apothecary's tier 4, Act 6. An
 * iron Cauldron walled in brick over a brick firebox round a campfire, under a gantry with a chain ladle. The vat and the
 * hearth are kept cells, so the brew map, its steps and the heat are the cauldron's own; formed, the vat bottles
 * {@link #batch} times the vials ({@code properties.great_cauldron.batch}, 3), and the Alchemy bench against it stands at
 * tier 4 (apothecary.json's {@code "formed"}). An item on the firebox goes to the hearth; an empty hand on the ladle
 * ladles the vat, as the ladle does. Unformed, the vat is a plain iron Cauldron again.
 */
public final class GreatCauldron implements FormedBehaviour, MachinePanelSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "great_cauldron");
    public static final String VAT = "vat", HEARTH = "hearth", FIREBOX = "firebox", LADLE = "ladle";
    static final GreatCauldron INSTANCE = new GreatCauldron();

    private GreatCauldron() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID, INSTANCE);
            FormedFluidFaces.register(INSTANCE, (m, level, part) -> FIREBOX.equals(part) ? WaterSupply.tank(m) : null);
        }
    }

    /**
     * How many batches the cauldron at {@code pos} bottles: the definition's batch when it is the vat of a formed great
     * cauldron (its master is a block away, corners too), else 1.
     */
    public static int batch(Level level, BlockPos pos) {
        return machineOf(level, pos).map(m -> batchSize() + Math.min(3,
                ServiceWork.stats(m).jobs() - 1)).orElse(1);
    }

    /** The definition's {@code properties.great_cauldron.batch}, 3 when unset; 1 at least. */
    static int batchSize() {
        return Math.max(1, MultiblockTable.INSTANCE.get(ID)
                .map(d -> GsonHelper.getAsJsonObject(d.properties(), "great_cauldron", new JsonObject()))
                .map(o -> GsonHelper.getAsInt(o, "batch", 3)).orElse(3));
    }

    /** The formed great cauldron whose vat is the cauldron at {@code pos}, if any. */
    static Optional<FormedMachine> machineOf(Level level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            Optional<FormedMachine> m = FormedParts.master(level, p).<FormedMachine>map(x -> x)
                    .filter(x -> ID.equals(x.definition()))
                    .filter(x -> KeptUse.pos(x, VAT).filter(pos::equals).isPresent());
            if (m.isPresent()) return m;
        }
        return Optional.empty();
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (FIREBOX.equals(part) && !stack.isEmpty()) return KeptUse.item(m, HEARTH, player, hand, stack, hit);
        if (!LADLE.equals(part) || !stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        Optional<BlockPos> vat = KeptUse.pos(m, VAT);
        if (vat.isEmpty() || !(m.level().getBlockEntity(vat.get()) instanceof AlchemistCauldronBlockEntity be))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(player instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        Component msg = be.ladle(sp);
        m.level().playSound(null, vat.get(), SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.6f, 1f);
        if (msg != null) AlchemistCauldronBlock.react(sp, vat.get(), msg);
        return ItemInteractionResult.CONSUME;
    }

    @Override public boolean ticks() { return true; }

    @Override public void serverTick(FormedMachine m) {
        if (Math.floorMod(m.level().getGameTime() + m.controllerPos().asLong(), 5) != 0) return;
        var vessel = vat(m).orElse(null);
        if (vessel != null && !vessel.hasLiquid() && WaterSupply.ready(m) && ServiceWork.refillDue(m))
            WaterSupply.refill(m, vessel.getBlockPos());
        CauldronWork.refresh(m, vessel);
    }

    @Override public List<MachineSettings.Def> settings() { return List.of(MachineSettings.TRANSFER); }

    private static Optional<AlchemistCauldronBlockEntity> vat(FormedMachine m) {
        return KeptUse.pos(m, VAT).filter(m.level()::isLoaded).map(m.level()::getBlockEntity)
                .filter(AlchemistCauldronBlockEntity.class::isInstance).map(AlchemistCauldronBlockEntity.class::cast);
    }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        int batch = batchSize() + Math.min(3, ServiceWork.stats(m).jobs() - 1);
        int water = vat(m).filter(AlchemistCauldronBlockEntity::plainWater)
                .map(AlchemistCauldronBlockEntity::waterLevels).orElse(0);
        return List.of(PanelReadings.gauge(Cue.Gauge.PROGRESS, Items.GLASS_BOTTLE, batch, batchSize() + 3, "", "batch"),
                PanelReadings.count(Items.WATER_BUCKET, water, 3, "water"),
                WaterSupply.gauge(m));
    }

    @Override public MachinePanel.State state(FormedMachine m) {
        var pot = vat(m).orElse(null);
        if (pot == null) return PanelReadings.state(MachinePanel.Kind.BLOCKED, "vat");
        if (!pot.hasLiquid()) return PanelReadings.need(m, VAT, Items.WATER_BUCKET, "fill");
        if (pot.bottling()) return PanelReadings.need(m, VAT, Items.GLASS_BOTTLE, "bottle");
        if (pot.dial() != null) return PanelReadings.need(m, HEARTH, Items.CAMPFIRE, "fire");
        if (pot.fresh()) return PanelReadings.state(MachinePanel.Kind.IDLE, "ingredient")
                .pointing(PanelReadings.at(m, VAT), ItemStack.EMPTY);
        return PanelReadings.state(MachinePanel.Kind.IDLE, "ladle").pointing(PanelReadings.at(m, LADLE), ItemStack.EMPTY);
    }
}
