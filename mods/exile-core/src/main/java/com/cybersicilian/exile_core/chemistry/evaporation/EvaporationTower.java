package com.cybersicilian.exile_core.chemistry.evaporation;

import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile.rules.work.Evaporation;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.Brine;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.CycleRemainder;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.work.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.fluids.FluidUtil;

/**
 * The formed evaporation tower (#2341; docs/multiblocks.md § Mekanism and Industrial Foregoing, formed): Act 5, lithium's
 * first act. Its verb is distilling brine up a heated tower ({@link Evaporation}): the taller the tower and the hotter
 * its hearth, the more brine boils off a cycle, leaving a salt a bucket and a lithium dust every four. A 3x3 tower in
 * {@link Evaporation#HEIGHTS} sizes ({@code exile/multiblocks/evaporation_tower_<h>.json}, written by
 * {@code tools/multiblocks/evaporation_tower.py}): an industrial-iron base round a kept hearth (a blaze burner, Exile's
 * electric heater, a campfire or magma), glass stages over it, an iron cap.
 *
 * <ul>
 *   <li><b>Inlet</b> (the controller, the copper valve in the base): pipes, pumps and buckets fill it with brine
 *       ({@link FormedFluidFaces}); an empty hand reads the brine held.</li>
 *   <li><b>Hearth</b>: kept, so it stays the real burner or heater; its heat sets the pace ({@link TowerHeat}).</li>
 *   <li><b>Outlet</b> (the copper valve in the cap): an empty hand takes the salt and lithium; funnels take them too.</li>
 *   <li><b>Plate</b> (the first stage's front): brine, heat and outlet; it opens the panel ({@link TowerPanel}).</li>
 * </ul>
 * Unformed, the outlet's crystals drop at the inlet; the brine left in the tower boils away.
 */
public final class EvaporationTower implements FormedBehaviour, MachinePanelSource {
    static final String INLET = "inlet", OUTLET = "outlet", HEARTH = "hearth";
    static final String BRINE = "brine", STOCK = "outlet", BOILED = "boiled", NEXT = "next", PERIOD = "period";
    static final int OUTLET_SLOTS = 4;
    static final TagKey<Item> SALT = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "dusts/salt"));
    static final TagKey<Item> LITHIUM = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "dusts/lithium"));
    static final EvaporationTower INSTANCE = new EvaporationTower();

    private EvaporationTower() {}

    static ResourceLocation id(int height) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "evaporation_tower_" + height);
    }

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            for (int h : Evaporation.HEIGHTS) FormBehaviours.register(id(h), INSTANCE);
            TowerFaces.register();
        }
    }

    /** The tower's whole height, from the template that formed: {@code evaporation_tower_6} is 6. */
    static int height(FormedMachine m) {
        String path = m.definition().getPath();
        try {
            return Integer.parseInt(path.substring(path.lastIndexOf('_') + 1));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static int stages(FormedMachine m) { return Evaporation.stages(height(m)); }

    static int tankCap(FormedMachine m) { return MachinePanels.upgrades(m).stats().scaled(Evaporation.TANK_MB); }

    static FormedFluidFaces.Tank tank(FormedMachine m) {
        return new FormedFluidFaces.Tank(m, BRINE, tankCap(m), f -> f.isSame(Brine.SOURCE.get()), FormedFluidFaces.Way.IN);
    }

    static int brine(FormedMachine m) { return FormedFluidFaces.Tank.held(m, BRINE).getAmount(); }

    static FormedStock stock(FormedMachine m) {
        return FormedStock.read(m.data(), STOCK, OUTLET_SLOTS, m.level().registryAccess());
    }

    static void save(FormedMachine m, FormedStock s) {
        s.write(m, STOCK, "", OUTLET);
        m.changed();
    }

    static Optional<BlockPos> cell(FormedMachine m, String part) {
        List<FormLayout.PartCell> cells = m.layout().cellsOf(part);
        return cells.isEmpty() ? Optional.empty() : Optional.of(m.worldPos(cells.get(0)));
    }

    /** Heat rungs at the hearth now (0 when cold or missing). */
    static int rungs(FormedMachine m) {
        return cell(m, HEARTH).map(p -> Evaporation.rungs(TowerHeat.at(m.level(), p).orElse(null))).orElse(0);
    }

    /** Brine a cycle boils off now, before the tank runs short. */
    static int rate(FormedMachine m) { return Evaporation.rate(stages(m), rungs(m)); }

    @Override
    public Tell tell(FormedMachine m, String part) {
        if (INLET.equals(part)) return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, brine(m) / (double) Math.max(1, tankCap(m)), new ItemStack(Brine.BUCKET.get())));
        if (!OUTLET.equals(part)) return null;
        List<ItemStack> table = stock(m).table();
        return table.isEmpty() ? null : Tell.Reading.of(null, new Step.Take(table.get(0).copy()));
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        boolean inlet = INLET.equals(part), outlet = OUTLET.equals(part);
        if (!inlet && !(outlet && stack.isEmpty())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        BlockPos at = hit.getBlockPos();
        if (outlet) {
            FormedStock s = stock(m);
            List<ItemStack> lifted = s.lift(-1);
            if (lifted.isEmpty()) {
                if (sp != null) Cue.no(sp, at, Why.EMPTY);
                return ItemInteractionResult.CONSUME;
            }
            for (ItemStack i : lifted) if (!player.getInventory().add(i)) player.drop(i, false);
            save(m, s);
            return ItemInteractionResult.CONSUME;
        }
        if (stack.isEmpty()) {   // a look at the inlet: how much brine
            if (sp != null) Cue.glance(sp, at, Cue.Gauge.FILL, brine(m) / (double) Math.max(1, tankCap(m)), new ItemStack(Brine.BUCKET.get()));
            return ItemInteractionResult.CONSUME;
        }
        if (!FluidUtil.interactWithFluidHandler(player, hand, tank(m)) && sp != null) {
            Cue.no(sp, at, brine(m) >= tankCap(m) ? Why.FULL : Why.WRONG_TOOL, new ItemStack(Brine.BUCKET.get()));
        }
        return ItemInteractionResult.CONSUME;
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (now < m.data().getLong(NEXT)) return;
        UpgradeStats ups = MachinePanels.upgrades(m).stats();
        int period = CycleRemainder.take(m.data(), Evaporation.CYCLE_TICKS * ups.workTime());
        m.data().putLong(NEXT, now + period);
        m.data().putInt(PERIOD, period);
        if (MachineSettings.running(m)) boil(m, level, 1);
        m.changed();
    }

    /**
     * Runs {@code cycles} cycles: each boils off up to {@link #rate} of the brine held, and the salt and lithium it leaves
     * go to the outlet; a cycle whose crystals the outlet can't take boils nothing. Returns the brine boiled off.
     * GameTests call it directly.
     */
    static int boil(FormedMachine m, ServerLevel level, int cycles) {
        int rate = rate(m), total = 0;
        if (rate <= 0) return 0;
        FormedStock s = stock(m);
        int boiled = m.data().getInt(BOILED);
        var input=new ProcessWork.Batch();
        var output=new ProcessWork.Batch();
        for (int i = 0; i < cycles; i++) {
            int mb = Math.min(rate, brine(m));
            if (mb <= 0) break;
            Evaporation.Boil b = Evaporation.boil(boiled, mb);
            List<ItemStack> made = crystals(b);
            if (!canStore(b, made, s)) break;
            input.fluid(FormedFluidFaces.Tank.use(m, BRINE, mb),mb);
            output.addAll(made);
            for (ItemStack p : made) s.lay(p.copy());
            boiled = b.boiled();
            total += mb;
            if (!made.isEmpty()) MachineRecord.add(m, made.stream().mapToInt(ItemStack::getCount).sum());
        }
        if (total == 0) return 0;
        ProcessWork.commit(m,m.data().getInt(PERIOD),input,output);
        m.data().putInt(BOILED, boiled);
        save(m, s);
        if (level.random.nextInt(4) == 0) level.playSound(null, m.controllerPos(), SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.5f, 0.7f);
        return total;
    }

    /** The panel and execution must agree on the products of this exact cycle. */
    static boolean canStore(Evaporation.Boil boil, List<ItemStack> made, FormedStock stock) {
        return made.stream().mapToInt(ItemStack::getCount).sum() == boil.salt() + boil.lithium()
                && stock.fits(made);
    }

    /** The salt and lithium of one boil, as the pack's own items ({@code #c:dusts/salt}, {@code #c:dusts/lithium}). */
    static List<ItemStack> crystals(Evaporation.Boil b) {
        List<ItemStack> out = new ArrayList<>(2);
        if (b.salt() > 0) first(SALT, b.salt()).ifPresent(out::add);
        if (b.lithium() > 0) first(LITHIUM, b.lithium()).ifPresent(out::add);
        return out;
    }

    static Optional<ItemStack> first(TagKey<Item> tag, int n) {
        return BuiltInRegistries.ITEM.getTag(tag).flatMap(t -> t.stream().findFirst()).map(h -> new ItemStack(h.value(), n));
    }

    @Override
    public void formed(FormedMachine m) {
        save(m, FormedStock.empty(OUTLET_SLOTS));
        m.data().putLong(NEXT, m.level().getGameTime() + Evaporation.CYCLE_TICKS);
        m.data().putInt(PERIOD, Evaporation.CYCLE_TICKS);
    }

    @Override
    public void unforming(FormedMachine m) {
        Level level = m.level();
        BlockPos at = m.controllerPos();
        for (ItemStack i : stock(m).lift(-1)) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, i);
        m.data().remove(STOCK);
        m.data().remove(BRINE);
        m.data().remove(BOILED);
    }

    // ---- Panel and plate (TowerPanel) ----------------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return TowerPanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) { return TowerPanel.state(m); }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return TowerPanel.flow(m); }

    @Override
    public List<MachineSettings.Def> settings() { return TowerPanel.SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return Optional.empty(); }   // heated, not worked by hands

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return TowerPanel.act(m, player, action, arg, value);
    }
}
