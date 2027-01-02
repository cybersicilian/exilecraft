package com.cybersicilian.exile_core.power.fusion;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.StockMachine;
import com.cybersicilian.exile_core.multiblock.form.StockPort;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.sky.SkySight;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * The formed daylight breeder (#2342, {@code exile/multiblocks/daylight_breeder.json}): Act 9, the fusion reactor's fuel.
 * A lithium blanket under glass collectors. Lithium loads on the blanket; while the local sun is up over the collectors
 * ({@link LocalSky#nightAt}: the place's own sun, so latitude and season set the rate) and the sky over each is open,
 * one lithium becomes one unit of tritium every {@code breed_ticks}. The tritium is held here, up to
 * {@code tritium_cap}, until a {@link FusionReactor} whose fuel port this breeder touches draws it ({@link #draw}).
 *
 * <ul>
 *   <li><b>Blanket</b> (the controller): lithium loads; an empty hand reads the tritium held.</li>
 *   <li><b>Collector</b>: an empty hand says whether the sun breeds now, a {@link Why#TIME} mark by night and a
 *       {@link Why#MISSING} mark under a shut sky.</li>
 * </ul>
 * Unformed, the blanket's lithium drops; the tritium is lost.
 */
public final class DaylightBreeder implements StockMachine {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "daylight_breeder");
    public static final String BLANKET = "blanket", COLLECTOR = "collector";
    static final TagKey<Item> LITHIUM_DUST = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "dusts/lithium"));
    static final TagKey<Item> LITHIUM_INGOT = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ingots/lithium"));
    static final String STOCK = "blanket", TRITIUM = "tritium", NEXT = "next";
    static final int BLANKET_CAP = 64, CHECK_TICKS = 20;
    public static final DaylightBreeder INSTANCE = new DaylightBreeder();

    private DaylightBreeder() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) { FormBehaviours.register(ID, INSTANCE); }
    }

    static JsonObject spec() {
        return MultiblockTable.INSTANCE.get(ID)
                .map(d -> GsonHelper.getAsJsonObject(d.properties(), "daylight_breeder", new JsonObject()))
                .orElseGet(JsonObject::new);
    }

    public static int breedTicks() { return Math.max(20, GsonHelper.getAsInt(spec(), "breed_ticks", 1200)); }

    public static int tritiumCap() { return Math.max(1, GsonHelper.getAsInt(spec(), "tritium_cap", 64)); }

    public static boolean lithium(ItemStack stack) { return stack.is(LITHIUM_DUST) || stack.is(LITHIUM_INGOT); }

    public static FormedStock stock(FormedMachine m) {
        return FormedStock.read(m.data(), STOCK, 1, m.level().registryAccess());
    }

    static void save(FormedMachine m, FormedStock s) {
        s.write(m, STOCK, BLANKET, "");
        m.changed();
    }

    public static int tritium(FormedMachine m) { return m.data().getInt(TRITIUM); }

    /** Takes up to {@code n} units of tritium out; how many it gave. */
    public static int draw(FormedMachine m, int n) {
        int got = Math.min(Math.max(0, n), tritium(m));
        if (got > 0) {
            m.data().putInt(TRITIUM, tritium(m) - got);
            MachineActivity.emit(m, "tritium_out", 10, m.controllerPos(), null, ItemStack.EMPTY, got, -1, tritium(m));
            if (m.level() instanceof ServerLevel server) observe(m, server);
            m.changed();
        }
        return got;
    }

    /** The formed breeder touching {@code port} face to face, if any. */
    public static Optional<FormedMachine> beside(Level level, BlockPos port) {
        for (Direction d : Direction.values()) {
            Optional<FormedMachine> m = FormedParts.loadedMaster(level, port.relative(d)).<FormedMachine>map(x -> x)
                    .filter(x -> ID.equals(x.definition()));
            if (m.isPresent()) return m;
        }
        return Optional.empty();
    }

    /** Why the sun doesn't breed now, or empty when it does: a shut sky over a collector, or night over the breeder. */
    public static Optional<Why> shaded(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return Optional.of(Why.MISSING);
        List<BlockPos> collectors = m.layout().cellsOf(COLLECTOR).stream().map(m::worldPos).toList();
        if (collectors.isEmpty()) return Optional.of(Why.MISSING);
        for (BlockPos c : collectors) if (!level.isLoaded(c) || !level.canSeeSky(c.above())) return Optional.of(Why.MISSING);
        return LocalSky.nightAt(level, collectors.get(0)) ? Optional.of(Why.TIME) : Optional.empty();
    }

    @Override
    public Tell tell(FormedMachine m, String part) {
        return BLANKET.equals(part)
                ? Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, tritium(m) / (double) tritiumCap(), new ItemStack(Items.GLASS_BOTTLE)))
                : null;
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!(m.level() instanceof ServerLevel)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        BlockPos at = hit.getBlockPos();
        if (COLLECTOR.equals(part) && stack.isEmpty()) {
            Optional<Why> why = shaded(m);
            if (sp != null) {
                if (why.isPresent()) Cue.no(sp, at, why.get());
                else Cue.glance(sp, at, Cue.Gauge.TIME, 1.0, new ItemStack(Items.SUNFLOWER));
            }
            return ItemInteractionResult.CONSUME;
        }
        if (!BLANKET.equals(part)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (stack.isEmpty()) {
            if (sp != null) Cue.glance(sp, at, Cue.Gauge.FILL, tritium(m) / (double) tritiumCap(), new ItemStack(Items.GLASS_BOTTLE));
            return ItemInteractionResult.CONSUME;
        }
        FormedStock s = stock(m);
        if (load(m, s, stack) == 0 && sp != null) Cue.no(sp, at, lithium(stack) ? Why.FULL : Why.WRONG_TOOL);
        return ItemInteractionResult.CONSUME;
    }

    /** Loads what of {@code stack} the blanket takes (lithium only); how many went on. */
    public static int load(FormedMachine m, FormedStock s, ItemStack stack) {
        int moved = INSTANCE.ports(m).load(s, stack, false);
        return moved;
    }

    @Override public StockPort ports(FormedMachine m) {
        return new StockPort(BLANKET, "", 1, () -> stock(m), s -> save(m, s),
                item -> lithium(item), () -> MachinePanels.upgrades(m).stats().scaled(BLANKET_CAP));
    }

    @Override public float progress(FormedMachine m) {
        return PanelReadings.progress(m, NEXT, breedTicks());
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        boolean due = WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS);
        if (due) {
            PanelReadings.schedule(m, NEXT, now, MachinePanels.upgrades(m).stats().ticks(breedTicks()));
            if (MachineSettings.running(m) && !LocalSky.nightAt(level, m.controllerPos())) {
                boolean space = shaded(m).isPresent() || breed(m, 0);
                int rows = Bays.count(m);
                for (int row = 1; space && row <= rows; row++)
                    if (clearRow(m, level, row)) space = breed(m, row);
            }
        }
        if (due || Math.floorMod(now + m.controllerPos().asLong(), 20) == 0 || MachineActivity.state(m.data()).isEmpty())
            if (observe(m, level)) m.changed();
    }

    private static boolean observe(FormedMachine m, ServerLevel level) {
        var state = new net.minecraft.nbt.CompoundTag();
        var at = m.controllerPos();
        int rows = Bays.count(m), mask = shaded(m).isEmpty() ? 1 : 0;
        boolean night = LocalSky.nightAt(level, at);
        for (int row = 1; row <= rows; row++)
            if (clearRow(m, level, row)) mask |= 1 << row;
        state.putInt("rows", rows);
        state.putInt("clear_rows", mask);
        state.putInt("tritium", tritium(m));
        state.putInt("limit", tritiumCap());
        state.putBoolean("night", night);
        String status = !MachineSettings.running(m) ? "held" : night ? "night" : mask == 0 ? "shaded"
                : tritium(m) >= tritiumCap() ? "full" : stock(m).count() == 0 ? "empty" : "collecting";
        state.putString("status", status);
        if (!night && mask != 0) SkySight.target(state, "sun", SkySight.at(level, at).sun(), m.rotation());
        return MachineActivity.sample(m, state);
    }

    /** Direct calls refer to the original blanket. A numbered row pays only when clear. */
    public static boolean breed(FormedMachine m) { return breed(m, 0); }

    private static boolean breed(FormedMachine m, int row) {
        FormedStock s = stock(m);
        if (s.count() == 0 || tritium(m) >= tritiumCap()) return false;
        var lithium=new ProcessWork.Batch().add(s.kind(),1);
        var paid = s.kind().copyWithCount(1);
        s.use(1);
        // Collector rows work on the same tick. Combine only their paid lithium.
        var previous=ProcessWork.Job.read(m.data(),m.level().registryAccess());
        if (previous.start()==m.level().getGameTime())
            for (var g:previous.inputs()) lithium.add(g.sample(),g.units());
        ProcessWork.commit(m,PanelReadings.period(m,breedTicks()),lithium,new ProcessWork.Batch());
        m.data().putInt(TRITIUM, tritium(m) + 1);
        MachineActivity.emit(m, "breed", Math.min(60, PanelReadings.period(m, breedTicks())),
                m.controllerPos(), row == 0 ? null : Bays.at(m, 0, 2, row), paid, 1, row, tritium(m));
        MachineRecord.add(m, 1);
        save(m, s);
        return true;
    }

    @Override
    public void formed(FormedMachine m) {
        save(m, FormedStock.empty(1));
        m.data().putInt(TRITIUM, 0);
        PanelReadings.schedule(m, NEXT, m.level().getGameTime(), breedTicks());
    }

    @Override
    public void unforming(FormedMachine m) {
        Level level = m.level();
        BlockPos at = m.controllerPos();
        for (ItemStack l : stock(m).clearBed()) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, l);
        m.data().remove(STOCK);
        m.data().remove(TRITIUM);
    }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        return List.of(PanelReadings.count(Items.GLASS_BOTTLE, tritium(m), tritiumCap(), "tritium"));
    }

    @Override public MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        if (tritium(m) >= tritiumCap()) return PanelReadings.state(MachinePanel.Kind.BLOCKED, "breeder_full");
        if (stock(m).count() == 0) return PanelReadings.need(m, BLANKET, Items.AIR, "lithium");
        if (!(m.level() instanceof ServerLevel level) || LocalSky.nightAt(level, m.controllerPos()))
            return PanelReadings.state(MachinePanel.Kind.IDLE, "sunrise");
        if (shaded(m).isPresent()) {
            int rows = Bays.count(m);
            for (int row = 1; row <= rows; row++) {
                if (clearRow(m, level, row)) return PanelReadings.state(MachinePanel.Kind.WORKING, "breeding");
            }
            return PanelReadings.state(MachinePanel.Kind.BLOCKED, "roof")
                    .pointing(PanelReadings.at(m, COLLECTOR).above(), ItemStack.EMPTY);
        }
        return PanelReadings.state(MachinePanel.Kind.WORKING, "breeding");
    }

    private static boolean clearRow(FormedMachine m, ServerLevel level, int row) {
        for (int x = -1; x <= 1; x++) {
            var at = Bays.at(m, x, 2, row);
            if (!level.isLoaded(at) || !level.canSeeSky(at)) return false;
        }
        return true;
    }

    @Override public MachinePanel.Recipe recipe(FormedMachine m) {
        var lithium = stock(m).kind();
        if (lithium.isEmpty()) return MachinePanel.Recipe.NONE;
        var batch = new MachinePanel.Batch(List.of(MachinePanel.Quantity.items(lithium)),
                List.of(PanelReadings.measure(Items.GLASS_BOTTLE, 1, "", "tritium")),
                PanelReadings.period(m, breedTicks()), 1 + Bays.count(m));
        return new MachinePanel.Recipe(List.of(), false, false, batch);
    }
}
