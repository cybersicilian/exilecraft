package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.FormedStress;
import com.cybersicilian.exile_core.compat.KineticSpeed;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.form.MachineFrame;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.StockMachine;
import com.cybersicilian.exile_core.multiblock.form.StockPort;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * The formed power loom (#2300, {@code exile/multiblocks/power_loom.json}): the textile room's tier 4, Act 6. A warp
 * beam and a cloth beam either side of a casing frame under fence heddles, driven by Create rotation through a kept
 * shaft behind the frame. The loom table standing against it counts it as its top tier (textile.json's
 * {@code "formed"}); unformed, the room works as tier 3.
 *
 * <ul>
 *   <li><b>Warp</b>: yarn loads on it, one kind at a time; what the loom can't weave knocks with {@link Why#WRONG_TOOL}.</li>
 *   <li><b>Heddles</b> and <b>shaft</b>: an empty hand reads the drive's speed.</li>
 *   <li><b>Cloth</b>: an empty hand takes the woven cloth.</li>
 * </ul>
 * With the drive at {@link #MIN_RPM} or more, each pass weaves up to {@link #BOLTS} bolts (times the jobs upgrades
 * give) every {@link #passTicks} ticks. What a bolt takes and makes is the definition's
 * {@code properties.power_loom.weaves}: yarn id to {@code in} (yarn a bolt) and {@code out} (and {@code count}). While it
 * has work the drive carries {@link #STRESS} su per RPM ({@link FormedStress}). Unformed, the warp and the cloth drop.
 */
public final class PowerLoom implements StockMachine, QueuedProcessor {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "power_loom");
    public static final String WARP = "warp", HEDDLES = "heddles", CLOTH = "cloth", SHAFT = "shaft";
    /** Slowest drive that throws the shuttle. */
    public static final float MIN_RPM = 16f;
    /** Ticks a pass takes at 64 RPM, before upgrades. */
    static final int BASE_TICKS = 200;
    /** Bolts one pass weaves, before jobs upgrades. */
    public static final int BOLTS = 2;
    static final int CHECK_TICKS = 10;
    /** Yarn the warp holds before capacity upgrades. */
    static final int WARP_CAP = 256;
    /** Stacks of cloth the cloth beam holds before the loom stops. */
    static final int CLOTH_SLOTS = 6;
    /** Create stress the loom draws through its shaft while it has work, units per RPM. */
    public static final float STRESS = 4f;
    static final String TAG = "loom", NEXT = "next";
    public static final PowerLoom INSTANCE = new PowerLoom();

    /** One weave: {@code in} yarn make {@code out}. */
    public record Weave(int in, ItemStack out) {}

    private PowerLoom() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) { FormBehaviours.register(ID, INSTANCE); }
    }

    /** What a bolt of {@code yarn} takes and makes, from the definition; empty when the loom doesn't weave it. */
    public static Optional<Weave> weave(ItemStack yarn) {
        if (yarn.isEmpty()) return Optional.empty();
        String id = BuiltInRegistries.ITEM.getKey(yarn.getItem()).toString();
        return MultiblockTable.INSTANCE.get(ID)
                .map(d -> GsonHelper.getAsJsonObject(d.properties(), "power_loom", new JsonObject()))
                .map(o -> GsonHelper.getAsJsonObject(o, "weaves", new JsonObject()))
                .flatMap(weaves -> {
                    for (Map.Entry<String, JsonElement> e : weaves.entrySet()) {
                        if (!e.getKey().equals(id) || !e.getValue().isJsonObject()) continue;
                        JsonObject w = e.getValue().getAsJsonObject();
                        Item out = BuiltInRegistries.ITEM.get(ResourceLocation.parse(GsonHelper.getAsString(w, "out", "minecraft:air")));
                        if (out == Items.AIR) return Optional.empty();
                        return Optional.of(new Weave(Math.max(1, GsonHelper.getAsInt(w, "in", 1)),
                                new ItemStack(out, Math.max(1, GsonHelper.getAsInt(w, "count", 1)))));
                    }
                    return Optional.empty();
                });
    }

    public static FormedStock stock(FormedMachine m) {
        return FormedStock.read(m.data(), TAG, CLOTH_SLOTS, m.level().registryAccess());
    }

    static void save(FormedMachine m, FormedStock s) {
        s.write(m, TAG, WARP, CLOTH);
        m.changed();
    }

    @Override
    public Tell tell(FormedMachine m, String part) {
        if (HEDDLES.equals(part) || SHAFT.equals(part))
            return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, Math.min(1.0, speed(m) / 256.0), new ItemStack(Items.WHITE_WOOL)));
        if (!CLOTH.equals(part)) return null;
        List<ItemStack> cloth = stock(m).table();
        return cloth.isEmpty() ? null : Tell.Reading.of(null, new com.cybersicilian.exile_core.work.Step.Take(cloth.get(0).copy()));
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        boolean warp = WARP.equals(part);
        if (warp == stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;   // yarn on the warp, empty hands elsewhere
        if (!(m.level() instanceof ServerLevel level)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        BlockPos at = hit.getBlockPos();
        if (warp) {
            FormedStock s = stock(m);
            if (load(m, s, stack) == 0 && sp != null) {
                if (weave(stack).isEmpty()) Cue.no(sp, at, Why.WRONG_TOOL);
                else if (!s.bedTakes(stack)) Cue.no(sp, at, Why.WRONG_TOOL, s.kind().copyWithCount(1));   // another yarn is on the warp
                else Cue.no(sp, at, Why.FULL);
            }
            return ItemInteractionResult.CONSUME;
        }
        if (CLOTH.equals(part)) {
            FormedStock s = stock(m);
            List<ItemStack> lifted = s.lift(-1);
            if (lifted.isEmpty()) {
                if (sp != null) Cue.no(sp, at, Why.EMPTY);
                return ItemInteractionResult.CONSUME;
            }
            for (ItemStack c : lifted) if (!player.getInventory().add(c)) player.drop(c, false);
            save(m, s);
            return ItemInteractionResult.CONSUME;
        }
        if (sp != null) Cue.glance(sp, at, Cue.Gauge.PROGRESS, Math.min(1.0, speed(m) / 256.0), new ItemStack(Items.WHITE_WOOL));
        return ItemInteractionResult.CONSUME;
    }

    /** Loads what of {@code stack} the warp takes (only yarn the loom weaves); how many went on. */
    public static int load(FormedMachine m, FormedStock s, ItemStack stack) {
        int moved = INSTANCE.ports(m).load(s, stack, false);
        if (moved > 0) m.level().playSound(null, m.controllerPos(), SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
        return moved;
    }

    @Override public StockPort ports(FormedMachine m) {
        return new StockPort(WARP, CLOTH, CLOTH_SLOTS, () -> stock(m), s -> save(m, s),
                item -> weave(item).isPresent(), () -> MachinePanels.upgrades(m).stats().scaled(WARP_CAP));
    }

    @Override public float progress(FormedMachine m) {
        return PanelReadings.progress(m, NEXT, BASE_TICKS);
    }

    @Override public QueuedProcessor.Line production(FormedMachine m) { return new LoomLine(m); }

    @Override public int maxPanelLanes() { return 8; }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (!WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS)) return;
        float rpm = speed(m);
        UpgradeStats ups = MachinePanels.upgrades(m).stats();
        PanelReadings.schedule(m, NEXT, now, passTicks(rpm, ups));
        boolean run = MachineSettings.running(m);
        if (OrderBook.enabled(m)) OrderBook.run(m, 1);
        else if (run) pass(m, rpm, ups.jobs());
        shaft(m).ifPresent(p -> FormedStress.set(level, p, run && hasWork(m) ? STRESS : 0f));
        m.changed();
    }

    /** Ticks a pass takes at {@code rpm}: {@link #BASE_TICKS} at 64 RPM, halved at 128, under the speed upgrades. */
    static int passTicks(float rpm, UpgradeStats ups) {
        return ups.ticks(Math.max(20, Math.round(BASE_TICKS * 64f / Math.max(MIN_RPM, rpm))));
    }

    /** Yarn on the warp enough for a bolt, and room on the cloth beam for it. */
    static boolean hasWork(FormedMachine m) {
        FormedStock s = stock(m);
        return mountedBolts(m) > 0 && weave(s.kind()).filter(w -> s.count() >= w.in() && s.fits(List.of(w.out().copy()))).isPresent();
    }

    /**
     * One pass: with the drive at {@link #MIN_RPM} or more, weaves up to {@code jobs} x {@link #BOLTS} bolts from the
     * warp onto the cloth beam. Returns the bolts woven. GameTests pass their own speed.
     */
    public static int pass(FormedMachine m, float rpm, int jobs) {
        int mounted = mountedBolts(m);
        if (rpm < MIN_RPM || mounted == 0) return 0;
        FormedStock s = stock(m);
        Optional<Weave> w = weave(s.kind());
        if (w.isEmpty()) return 0;
        var yarn=s.kind();
        int bolts = 0;
        for (int i = 0; i < Math.max(1, jobs) * mounted && s.count() >= w.get().in(); i++) {
            if (!s.fits(List.of(w.get().out().copy()))) break;
            s.use(w.get().in());
            s.lay(w.get().out().copy());
            bolts++;
        }
        if (bolts == 0) return 0;
        ProcessWork.commit(m,PanelReadings.period(m,BASE_TICKS),new ProcessWork.Batch().add(yarn,bolts*w.get().in()),
                new ProcessWork.Batch().add(w.get().out(),bolts*w.get().out().getCount()));
        MachineRecord.add(m, bolts);
        save(m, s);
        m.level().playSound(null, m.controllerPos(), SoundEvents.UI_LOOM_SELECT_PATTERN, SoundSource.BLOCKS, 0.8f, 0.8f);
        return bolts;
    }

    /** Framed looms use their mounted transport and three individually chosen heddles.
     * Each tuned heddle adds one bolt per pass; unframed looms retain their original capacity.
     * The original states are already saved by formation and restored on unforming.
     */
    static int mountedBolts(FormedMachine m) {
        if (!(m instanceof FormedMasterBlockEntity master)) return BOLTS;
        boolean framed = master.originals().values().stream().anyMatch(s -> s.getBlock() instanceof MachineFrame);
        if (!framed) return BOLTS;
        var shafts = m.layout().cellsOf(SHAFT);
        if (shafts.size() != 1 || !BuiltInRegistries.BLOCK.getKey(
                m.level().getBlockState(m.worldPos(shafts.get(0))).getBlock()).toString().equals("create:shaft")) return 0;
        int heddles = 0, tuned = 0, warp = 0, cloth = 0;
        for (var cell : m.layout().cells()) {
            BlockPos at = m.worldPos(cell);
            var original = master.originalAt(at.subtract(m.controllerPos()));
            if (cell.key() == 'F' || cell.key() == 'W' || cell.key() == 'C') {
                // A missing/replaced part is not a mounted part, even if its saved original remains.
                if (FormedParts.master(m.level(), at).orElse(null) != master) return 0;
                if (cell.key() == 'W' || cell.key() == 'C') {
                    if (!original.is(BlockTags.LOGS)) return 0;
                    if (cell.key() == 'W') warp++;
                    else cloth++;
                } else {
                    String id = BuiltInRegistries.BLOCK.getKey(original.getBlock()).toString();
                    if (id.equals("exile_core:tuned_loom_heddle")) tuned++;
                    else if (!id.equals("exile_core:loom_heddle")) return 0;
                    heddles++;
                }
            }
        }
        return warp == 1 && cloth == 1 && heddles == 3 ? BOLTS + tuned : 0;
    }

    /** The drive's speed at the kept shaft (RPM, unsigned). */
    public static float speed(FormedMachine m) {
        return shaft(m).map(p -> KineticSpeed.at(m.level(), p)).orElse(0f);
    }

    static Optional<BlockPos> shaft(FormedMachine m) {
        return m.layout().cellsOf(SHAFT).stream().findFirst().map(m::worldPos);
    }

    @Override
    public void formed(FormedMachine m) {
        save(m, FormedStock.empty(CLOTH_SLOTS));
        PanelReadings.schedule(m, NEXT, m.level().getGameTime(), BASE_TICKS);
    }

    @Override
    public void unforming(FormedMachine m) {
        Level level = m.level();
        shaft(m).ifPresent(p -> FormedStress.set(level, p, 0f));
        FormedStock s = stock(m);
        BlockPos at = m.controllerPos();
        for (ItemStack y : s.clearBed()) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, y);
        for (ItemStack c : s.lift(-1)) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, c);
        m.data().remove(TAG);
    }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        return List.of(PanelReadings.gauge(Cue.Gauge.PROGRESS, Items.STRING, Math.round(speed(m)), (long) MIN_RPM, "rpm", "drive"));
    }

    @Override public MachinePanel.State state(FormedMachine m) {
        if (OrderBook.enabled(m)) return OrderBook.state(m);
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        var stock = stock(m);
        var job = weave(stock.kind()).orElse(null);
        if (job == null) return PanelReadings.need(m, WARP, Items.STRING, "yarn");
        if (stock.count() < job.in()) return PanelReadings.need(m, WARP, stock.kind().getItem(),
                "short", job.in() - stock.count(), stock.kind().getHoverName());
        if (!stock.fits(List.of(job.out()))) return PanelReadings.full(m, CLOTH);
        if (speed(m) < MIN_RPM) return PanelReadings.need(m, SHAFT, Items.AIR, "drive_low", (int) MIN_RPM);
        if (mountedBolts(m) == 0) return MachinePanel.State.of(MachinePanel.Kind.STARVED,
                net.minecraft.network.chat.Component.translatable("exile_core.machine.reading.loom_parts_missing"));
        return PanelReadings.making(job.out());
    }

    @Override public MachinePanel.Recipe recipe(FormedMachine m) {
        var input = stock(m).kind();
        return weave(input).map(job -> PanelReadings.batch(input.copyWithCount(job.in()), job.out(),
                PanelReadings.period(m, BASE_TICKS), PanelReadings.stats(m).jobs(), 0, 0, ""))
                .orElse(MachinePanel.Recipe.NONE);
    }
}
