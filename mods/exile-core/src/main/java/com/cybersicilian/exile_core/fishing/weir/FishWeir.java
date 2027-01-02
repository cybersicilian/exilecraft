package com.cybersicilian.exile_core.fishing.weir;

import com.cybersicilian.exile_core.multiblock.form.WorkPass;
import com.cybersicilian.exile.rules.FishingRules;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.cif.TrapWater;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.fishing.NightLines;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.Fittings;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedItemFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.form.FormedTableFace;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.skills.Fishing;
import com.cybersicilian.exile_core.world.RunningWater;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * The formed fish weir (#2354, docs/multiblocks.md § Mekanism and Industrial Foregoing, formed): Act 2, the Hearth era.
 * Its verb: trap what swims through a river. A V of stakes set across running water funnels fish into a trap basket at
 * its point ({@code exile/multiblocks/fish_weir.json}); the water cells are kept, so the river runs on through it.
 *
 * <p>Every {@link #CYCLE_TICKS} (shortened by speed upgrades) the weir rolls one catch from Tide's tables at its water
 * ({@link NightLines#roll}: Tide's fish by the biome and the local season, fork change 13; with no rod, a trap's roll,
 * fork change 14, so no bait is needed), as a Fishing 1 hand would catch it, keeps only river fish ({@link Fishing#waterOf}), and takes each fish from the chunk's trap stock
 * ({@link TrapWater}, shared with Fish Traps and Night Lines), so a weir thins its reach of river like any trap. A
 * yield upgrade may bring a second fish. The weir traps only in running water ({@link #running}: a stream or river of
 * the drainage plan, or a flowing cell) and only while its basket has room. Its stakes keep the water they stood in
 * while formed ({@code FormedBlock#WATERLOGGED}), so the river doesn't drain around them. Without Tide it catches nothing, as Night Lines do. A weir is a trap: it trains no one.
 *
 * <ul>
 *   <li><b>Basket</b> (the controller): an empty hand lifts out the catch.</li>
 *   <li><b>Stakes</b>: an empty hand reads the river's stock.</li>
 *   <li><b>Post</b> (over the basket): the plate, basket, stock and the next lift; it opens the panel ({@link WeirPanel}).
 *       Hold, or the redstone rule, lifts the basket out of the water: no catches.</li>
 * </ul>
 * Unformed, the catch drops at the basket.
 */
public final class FishWeir implements FormedBehaviour, MachinePanelSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "fish_weir");
    static final String BASKET = "basket", STAKES = "stakes", POST = "post", WATER = "water";
    /** Base ticks between catches: two minutes, before upgrades. */
    static final int CYCLE_TICKS = 2400;
    /** How often the master looks at its clock. */
    static final int CHECK_TICKS = 20;
    static final String NEXT = "next", PERIOD = "period";
    static final FishWeir INSTANCE = new FishWeir();

    private FishWeir() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID, INSTANCE);
            FormedItemFaces.register(INSTANCE, (m, level, part) -> !BASKET.equals(part) ? null :
                    new FormedTableFace(() -> {
                        var basket = WeirBasket.read(m.data(), level.registryAccess());
                        return new FormedTableFace.Table(basket.stacks(), () -> save(m, level, basket));
                    }, WeirBasket.SLOTS));
        }
    }

    /** Read at rest while a player looks (cue/Tell, #2624): the stakes show the reach's fish stock and a basket with a catch asks to be lifted, as a click shows. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (!(m.level() instanceof ServerLevel level)) return null;
        if (STAKES.equals(part))
            return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.LIFE, stock(m, level) / (double) FishingRules.TRAP_STOCK, new ItemStack(Items.COD)));
        if (!BASKET.equals(part)) return null;
        WeirBasket basket = WeirBasket.read(m.data(), level.registryAccess());
        return basket.isEmpty() ? null : Tell.Reading.of(null, new com.cybersicilian.exile_core.work.Step.Take(basket.stacks().get(0).copy()));
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!stack.isEmpty() || !(BASKET.equals(part) || STAKES.equals(part))) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel level)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        BlockPos at = hit.getBlockPos();
        if (STAKES.equals(part)) {   // how many fish this reach of river still has for traps
            if (sp != null) Cue.glance(sp, at, Cue.Gauge.LIFE, stock(m, level) / (double) FishingRules.TRAP_STOCK, new ItemStack(Items.COD));
            return ItemInteractionResult.CONSUME;
        }
        WeirBasket basket = WeirBasket.read(m.data(), level.registryAccess());
        if (basket.isEmpty()) {
            if (sp != null) Cue.no(sp, at, Why.EMPTY);
            return ItemInteractionResult.CONSUME;
        }
        for (ItemStack s : basket.lift(-1)) if (!player.getInventory().add(s)) player.drop(s, false);
        save(m, level, basket);
        level.playSound(null, at, SoundEvents.BUCKET_EMPTY_FISH, SoundSource.BLOCKS, 0.8f, 1.0f);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (!WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS)) return;
        UpgradeStats ups = MachinePanels.upgrades(m).stats();
        int period = ups.ticks(CYCLE_TICKS);
        m.data().putLong(NEXT, now + period);
        m.data().putInt(PERIOD, period);
        boolean enabled=MachineSettings.running(m);
        boolean open=running(m,level);
        int caught=enabled ? cycle(m, level, NightLines::roll, open, ups.yield()) : 0;
        var at=water(m,level);
        var basket=WeirBasket.read(m.data(),level.registryAccess());
        var sample=new net.minecraft.nbt.CompoundTag();
        sample.putString("kind","weir");
        sample.putLong("sampled",now);
        sample.putInt("period",period);
        sample.putBoolean("flowing",open);
        at.ifPresent(p -> sample.putLong("water",MachineActivity.local(m,p).asLong()));
        String result=!enabled ? "held" : at.isEmpty() ? "dry" : !open ? "still" :
                release(m).isPresent() ? "bypass" : caught>0 ? "caught" : basket.full() ? "full" :
                TrapWater.stock(level,at.get())<=0 ? "depleted" : "miss";
        sample.putString("status",result);
        sample.putInt("caught",caught);
        MachineActivity.sample(m,sample);
        m.changed();
    }

    static Optional<BlockPos> release(FormedMachine m) {
        return Fittings.fitted(m, "release").map(Fittings.Site::at)
                .filter(at -> m.level().getBlockState(at).getOptionalValue(
                        net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN).orElse(false));
    }

    /**
     * One lift of the trap: in running water with room in the basket and fish in the stock, rolls with {@code roll}
     * and keeps the river fish, one from the stock each; {@code yield} is the chance of a second roll. Returns how many
     * fish went in. GameTests pass their own roll and water.
     */
    static int cycle(FormedMachine m, ServerLevel level, Function<LootParams, List<ItemStack>> roll, boolean running, double yield) {
        Optional<BlockPos> water = water(m, level);
        if (!running || water.isEmpty()) return 0;
        // Open sluice bypasses the trap before any roll or stock debit. Existing catches stay in the basket.
        if (release(m).isPresent()) {
            var at = water.get();
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SPLASH, at.getX() + .5,
                    at.getY() + 1, at.getZ() + .5, 4, .15, .04, .15, .01);
            return 0;
        }
        WeirBasket basket = WeirBasket.read(m.data(), level.registryAccess());
        var pass = new WorkPass(m);
        int caught = 0;
        int rolls = 1 + (level.random.nextDouble() < yield ? 1 : 0);
        int wings = Bays.count(m);
        for (int i = 0; i < wings; i++) {
            BlockPos channel = Bays.at(m, 3 + 4 * i, 0, -2);
            if (!level.hasChunkAt(channel) || !level.getFluidState(channel).is(FluidTags.WATER)) continue;
            var plan = RunningWater.at(level, channel);
            if (plan == RunningWater.Answer.RUNNING
                    || plan == RunningWater.Answer.UNKNOWN && level.getBiome(channel).is(BiomeTags.IS_RIVER)
                    || !level.getFluidState(channel).isSource()) rolls++;
        }
        for (int i = 0; i < rolls && !basket.full(); i++) {
            if (TrapWater.stock(level, water.get()) <= 0) break;
            for (ItemStack fish : riverFish(rolled(roll, level, water.get()))) {
                int accepted = 0;
                while (accepted < fish.getCount() && !basket.full() && TrapWater.take(level, water.get()))
                    accepted += basket.add(fish.copyWithCount(1));
                if (accepted<=0) continue;
                MachineActivity.emit(m,"weir_catch",24,water.get(),catchCell(m),fish,accepted,-1,basket.items());
                pass.leg(water.get(), true, fish, accepted);
                caught += accepted;
            }
        }
        if (caught == 0) return 0;
        pass.finish(m.data().getInt(PERIOD));
        MachineRecord.add(m, caught);
        save(m, level, basket);
        level.playSound(null, m.controllerPos(), SoundEvents.FISH_SWIM, SoundSource.BLOCKS, 0.6f, 1.0f);
        return caught;
    }

    /** One roll; a roller that fails on an unattended angler catches nothing rather than stopping the server tick. */
    private static List<ItemStack> rolled(Function<LootParams, List<ItemStack>> roll, ServerLevel level, BlockPos water) {
        try {
            return roll.apply(params(level, water));
        } catch (RuntimeException ex) {
            ExileCore.LOGGER.warn("Fish weir at {}: the catch roll failed: {}", water, ex.toString());
            return List.of();
        }
    }

    /**
     * A catch as a Fishing 1 hand would make it at {@code water}: Tide's gates hold the fake angler to the easy waters.
     * No {@code TOOL}: Tide reads that as a trap's roll (fork change 14), with no bait to need or use; a bare rod would
     * be a line without bait, which catches nothing.
     */
    static LootParams params(ServerLevel level, BlockPos water) {
        ServerPlayer angler = FakePlayerFactory.getMinecraft(level);
        angler.setPos(Vec3.atCenterOf(water.above()));
        // built by hand: the fishing set requires a tool, so the builder's create() refuses a roll with no rod and the
        // weir caught nothing in play (#3625)
        return new LootParams(level, java.util.Map.of(LootContextParams.ORIGIN, Vec3.atCenterOf(water),
                LootContextParams.THIS_ENTITY, angler), java.util.Map.of(), 0f);
    }

    /** Only fish of the river: no crates, junk or fish of harder waters, whatever the roll gave. */
    static List<ItemStack> riverFish(List<ItemStack> rolled) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : rolled) {
            if (s.isEmpty() || Fishing.kindOf(s) != FishingRules.Catch.FISH) continue;
            if (Fishing.waterOf(s.getItemHolder()) == FishingRules.Water.RIVER) out.add(s);
        }
        return out;
    }

    /** The weir's water: its kept water cell nearest the basket that still holds water. */
    static Optional<BlockPos> water(FormedMachine m, Level level) {
        return m.layout().cellsOf(WATER).stream().map(m::worldPos)
                .filter(level::hasChunkAt).filter(p -> level.getFluidState(p).is(FluidTags.WATER))
                .min(Comparator.comparingDouble((BlockPos p) -> p.distSqr(m.controllerPos())));
    }

    /**
     * Running water. Rivers stand as still sources in Minecraft, so the block alone can't say: the drainage plan does
     * ({@link RunningWater}, #1578): a planned stream or river at the basket runs, a lake or the sea doesn't. Where no
     * plan can say (no planner, another dimension, the plan still being worked out) a river biome counts instead. A
     * flowing cell in the weir runs either way: a channel the player cut runs as surely as a planned one.
     */
    static boolean running(FormedMachine m, Level level) {
        RunningWater.Answer plan = level instanceof ServerLevel server ? RunningWater.at(server, m.controllerPos()) : RunningWater.Answer.UNKNOWN;
        if (plan == RunningWater.Answer.RUNNING) return true;
        if (plan == RunningWater.Answer.UNKNOWN && level.getBiome(m.controllerPos()).is(BiomeTags.IS_RIVER)) return true;
        for (var cell : m.layout().cellsOf(WATER)) {
            BlockPos p = m.worldPos(cell);
            if (!level.hasChunkAt(p)) continue;
            FluidState f = level.getFluidState(p);
            if (f.is(FluidTags.WATER) && (!f.isSource() || f.getFlow(level, p).lengthSqr() > 0)) return true;
        }
        return false;
    }

    static int stock(FormedMachine m, ServerLevel level) {
        return water(m, level).map(p -> TrapWater.stock(level, p)).orElse(0);
    }

    private static BlockPos catchCell(FormedMachine m) {
        var cells=m.layout().cellsOf(BASKET);
        return cells.size()==1 ? m.worldPos(cells.getFirst()) : null;
    }

    static void save(FormedMachine m, Level level, WeirBasket basket) {
        var before=m.data().getList(WeirBasket.TAG,net.minecraft.nbt.Tag.TAG_COMPOUND);
        basket.write(m.data(), level.registryAccess());
        com.cybersicilian.exile_core.multiblock.form.StockMotion.removed(m,before,basket.stacks(),"weir_lift",BASKET);
        m.changed();
    }

    @Override
    public void formed(FormedMachine m) {
        long now = m.level().getGameTime();
        m.data().putLong(NEXT, now + CYCLE_TICKS);
        m.data().putInt(PERIOD, CYCLE_TICKS);
        new WeirBasket().write(m.data(), m.level().registryAccess());
    }

    @Override
    public void unforming(FormedMachine m) {
        Level level = m.level();
        BlockPos at = m.controllerPos();
        for (ItemStack s : WeirBasket.read(m.data(), level.registryAccess()).lift(-1))
            Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, s);
        m.data().remove(WeirBasket.TAG);
    }

    // ---- Panel and plate (WeirPanel) ----------------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return WeirPanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) { return WeirPanel.state(m); }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return WeirPanel.flow(m); }

    @Override
    public List<MachineSettings.Def> settings() { return WeirPanel.SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return Optional.empty(); }   // a trap: no hands work it

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return WeirPanel.act(m, player, action, arg, value);
    }
}
