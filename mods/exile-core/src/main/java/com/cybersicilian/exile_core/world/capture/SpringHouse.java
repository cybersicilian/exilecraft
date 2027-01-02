package com.cybersicilian.exile_core.world.capture;

import com.cybersicilian.exile_core.multiblock.form.FrameDelivery;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.service.ServiceWork;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.WaterCapture;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * The Spring House (#475 step 5, docs/irrigation-and-water.md): Act 1, the Brass Age. Its verb: draw endless water
 * from the ground, as fast as the place is wet. GregTech's primitive water pump, built from what the pack already has:
 * a Rain Cistern sunk in a stone curb, a Create fluid pipe through the front of the curb as its spout, four corner
 * posts and a 3x3 roof ({@code exile/multiblocks/spring_house.json}), struck with any hammer. The cistern is folded in,
 * not doubled: alone it only catches rain; formed, it becomes the house's basin.
 *
 * <p>Every {@link #PASS} ticks the basin gains {@link WaterCapture#springMbMinute} for the place: the outdoor humidity
 * ({@link RoomClimates#outdoor}: the biome's downfall, wetter in rain), water within 8 ({@link Catch#wetNeighbour}),
 * the season through the outdoor temperature (below freezing the basin skins over), and the rain its roof catches.
 * It draws on no aquifer, so it never runs dry: the pack's one endless water before Act 7 (README rule 5, by Ian's
 * call). The spout pours into whatever fluid handler stands in front of it (a Create tank, basin or pump), and a pump
 * or bucket may draw from the spout or basin too.
 *
 * <ul>
 *   <li><b>Basin</b> (the controller): an empty hand reads the water held; a bucket draws a bucketful.</li>
 *   <li><b>Spout</b> (the control part, front): the plate, the seep and the basin; it opens the panel. Hold, or the
 *       redstone rule, shuts the spout: the basin still fills, nothing pours.</li>
 *   <li><b>Curb, posts, roof</b>: the frame.</li>
 * </ul>
 * Unformed, the water in the basin soaks away; the cistern comes back with what it held before.
 */
public final class SpringHouse implements FormedBehaviour, MachinePanelSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "spring_house");
    static final String BASIN = "basin", SPOUT = "spout";
    static final String WATER = "water", REMAINDER = "seep_rem", RATE = "rate", FROZEN = "frozen";
    /** Ticks between passes. */
    static final int PASS = 100;
    /** The most the spout pours a pass, mB (50 mB a second). */
    static final int POUR_MB = 250;
    /** The fullest seep a dial shows: humidity 1 with water near. */
    static final int DIAL_MB_MINUTE = (int) Math.round(WaterCapture.SPRING_MB_MINUTE * WaterCapture.SPRING_WET);
    static final SpringHouse INSTANCE = new SpringHouse();
    static final String KEY = "exile_core.spring_house.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE);

    private SpringHouse() {}

    /** Registers itself and its fluid faces on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID, INSTANCE);
            FormedFluidFaces.register(INSTANCE, (m, level, part) -> BASIN.equals(part) || SPOUT.equals(part) ? SpringOutlet.face(m,part) : null);
        }
    }

    /** The basin: water only, filled by the seep, drained by pipes, pumps and buckets. */
    public static FormedFluidFaces.Tank tank(FormedMachine m) {
        return new FormedFluidFaces.Tank(m, WATER, WaterCapture.SPRING_TANK_MB, f -> f == Fluids.WATER, FormedFluidFaces.Way.OUT);
    }

    static int held(FormedMachine m) { return FormedFluidFaces.Tank.held(m, WATER).getAmount(); }

    /** The seep at {@code pos} now, mB a minute, and whether the basin there is frozen. */
    record Seep(int mbMinute, boolean frozen, int roof) {
        Seep(int rate,boolean frozen) { this(rate,frozen,0); }
    }

    static Seep seep(Level level, BlockPos pos) {
        return seep(level, pos, 0);
    }

    static Seep seep(Level level, BlockPos pos, int shafts) {
        return seep(level, pos, shafts, false);
    }

    private static Seep currentSeep(FormedMachine m) {
        return seep(m.level(), m.controllerPos(), Bays.count(m),
                m.data().getLong("thawed_until") > m.level().getGameTime());
    }

    public static boolean thaw(ServerLevel level, BlockPos hit) {
        var at = level.getBlockEntity(hit);
        var pos = at instanceof com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity part
                ? part.masterPos() : hit;
        if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof FormedMachine m)
                || !ID.equals(m.definition()) || !(hit.equals(pos) || spout(m).filter(hit::equals).isPresent())
                || !currentSeep(m).frozen()) return false;
        m.data().putLong("thawed_until", level.getGameTime() + 2400);
        m.data().putBoolean(FROZEN, false);
        m.data().putInt(RATE, (int)Math.round(currentSeep(m).mbMinute() * ServiceWork.rate(m)));
        m.changed();
        return true;
    }

    private static Seep seep(Level level, BlockPos pos, int shafts, boolean warmed) {
        RoomClimate.Outdoor out = RoomClimates.outdoor(level, pos);
        double temperature = warmed ? Math.max(0, out.tempC()) : out.tempC();
        boolean raining = Sky.precipitating(level, pos.above(2));
        boolean wet = Catch.wetNeighbour(level, pos);
        int mb = WaterCapture.springMbMinute(out.humidity(), wet, temperature, raining);
        // A dry site has only the guaranteed trickle. A saturated floodplain supports three shafts.
        int ground = WaterCapture.springMbMinute(out.humidity(), wet, temperature, false);
        int roof = Math.max(0, mb - ground);
        double recharge = Math.clamp(out.humidity(), 0d, 1d) * (wet ? 3 : 1.5);
        mb += (int) Math.round(ground * .5 * Math.min(shafts, recharge));
        return new Seep(mb, temperature < 0.0, roof);
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        BlockPos at = m.controllerPos();
        if (Math.floorMod(level.getGameTime() + at.asLong(), PASS) != 0) return;
        Seep s = currentSeep(m);
        double multiplier = ServiceWork.rate(m);
        int rate = (int) Math.round(s.mbMinute() * multiplier);
        int fromGround = (int) Math.round((s.mbMinute()-s.roof()) * multiplier);
        int runoff = Math.clamp(rate - fromGround,0,rate);
        m.data().putInt(RATE, rate);
        m.data().putBoolean(FROZEN, s.frozen());
        int gained = fill(m, rate * (double) PASS / WaterCapture.MINUTE_TICKS);
        if (gained > 0) {
            // Count is the single actual combined mB transfer; value distinguishes the
            // measured roof contribution to the rate, never a second deposit.
            MachineActivity.emit(m,"spring_gain",PASS,null,at,ItemStack.EMPTY,gained,-1,runoff);
            var work = new ProcessWork.Operation();
            work.output().fluid(new FluidStack(Fluids.WATER, gained), gained);
            ProcessWork.commit(m, PASS, work.input(), work.output(), ProcessWork.Destination.EFFECT);
        }
        boolean enabled = MachineSettings.running(m);
        int sent = enabled ? pour(m, level) : 0;
        var q = new net.minecraft.nbt.CompoundTag();
        q.putString("kind","spring");
        q.putLong("sampled",level.getGameTime());
        q.putInt("capacity",WaterCapture.SPRING_TANK_MB);
        q.putInt("period",PASS);
        q.putInt("ground",fromGround);
        q.putInt("roof",runoff);
        q.putBoolean("frozen",s.frozen());
        q.putBoolean("held",!enabled);
        q.putInt("gained",gained);
        q.putInt("sent",sent);
        q.putString("status",!enabled ? "held" : sent>0 ? "pouring" : held(m)>=WaterCapture.SPRING_TANK_MB ?
                "full" : s.frozen() ? "ice" : gained>0 ? "filling" : "waiting");
        MachineActivity.sample(m,q);
        m.changed();
    }

    /** Adds {@code mb} of seep, keeping the fraction for the next pass; returns the whole mB that went in. */
    static int fill(FormedMachine m, double mb) {
        double due = m.data().getDouble(REMAINDER) + Math.max(0, mb);
        int whole = (int) Math.floor(due);
        int put = whole <= 0 ? 0 : FormedFluidFaces.Tank.put(m, WATER, WaterCapture.SPRING_TANK_MB, new FluidStack(Fluids.WATER, whole));
        // A full basin spills the rest: no seep banks up behind it.
        m.data().putDouble(REMAINDER, put < whole ? 0 : due - whole);
        return put;
    }

    /** The spout pours into the fluid handler in front of it, up to {@link #POUR_MB}; returns what it poured. */
    static int pour(FormedMachine m, ServerLevel level) {
        Optional<BlockPos> spout = spout(m);
        int have = held(m);
        if (spout.isEmpty() || have <= 0) return 0;
        if (FrameDelivery.routed(m)) {
            int sent = FrameDelivery.liquid(tank(m), POUR_MB);
            if (sent > 0) {
                // Real fitted passages carry each destination. Do not invent a second spout.
                MachineRecord.add(m, sent);
                MachineActivity.emit(m,"spring_route",12,null,null,ItemStack.EMPTY,sent,-1,held(m));
                m.changed();
            }
            return sent;
        }
        Direction out = front(m, spout.get());
        BlockPos into = spout.get().relative(out);
        if (!level.hasChunkAt(into)) return 0;
        IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK, into, out.getOpposite());
        if (target == null) return 0;
        // Reserve before invoking another inventory. A dispatcher can pull back through the
        // same network during fill. It cannot spend this reservation a second time.
        int offered = Math.min(POUR_MB,have);
        var water = new FluidStack(Fluids.WATER,offered);
        int quoted = Math.clamp(target.fill(water.copy(),IFluidHandler.FluidAction.SIMULATE),0,offered);
        if (quoted<=0) return 0;
        var reserved = FormedFluidFaces.Tank.use(m,WATER,quoted);
        if (reserved.isEmpty()) return 0;
        int poured=0;
        try {
            poured=Math.clamp(target.fill(reserved.copy(),IFluidHandler.FluidAction.EXECUTE),0,reserved.getAmount());
        } finally {
            int refund = reserved.getAmount()-poured;
            if (refund>0) FormedFluidFaces.Tank.put(m,WATER,WaterCapture.SPRING_TANK_MB,reserved.copyWithAmount(refund));
        }
        if (poured<=0) return 0;
        MachineActivity.emit(m,"spring_out",12,spout.get(),into,ItemStack.EMPTY,poured,-1,held(m));
        MachineRecord.add(m,poured);
        m.changed();
        return poured;
    }

    /** The spout's cell in the world. */
    static Optional<BlockPos> spout(FormedMachine m) {
        return m.layout().cellsOf(SPOUT).stream().findFirst().map(m::worldPos);
    }

    /** Which way the spout faces: out from the basin through the curb, whatever way the house was built. */
    static Direction front(FormedMachine m, BlockPos spout) {
        BlockPos d = spout.subtract(m.controllerPos());
        return Direction.getNearest(d.getX(), 0, d.getZ());
    }

    static int rate(FormedMachine m) { return m.data().getInt(RATE); }

    static boolean frozen(FormedMachine m) { return m.data().getBoolean(FROZEN); }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!(BASIN.equals(part) || SPOUT.equals(part))) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel level)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        BlockPos at = hit.getBlockPos();
        if (stack.isEmpty()) {   // a look: the basin's water, or the seep at the spout
            if (sp != null) {
                if (BASIN.equals(part))
                    Cue.glance(sp, at, Cue.Gauge.WATER, held(m) / (double) WaterCapture.SPRING_TANK_MB, new ItemStack(Items.WATER_BUCKET));
                else
                    Cue.glance(sp, at, Cue.Gauge.WATER, rate(m) / (double) DIAL_MB_MINUTE, new ItemStack(frozen(m) ? Items.ICE : Items.WATER_BUCKET));
            }
            return ItemInteractionResult.CONSUME;
        }
        int before = held(m);
        if (FluidUtil.interactWithFluidHandler(player, hand, new SpringOutlet(tank(m),at,"spring_bucket"))) {
            if (sp != null && held(m) < before) com.cybersicilian.exile_core.progress.OperatorCredit.award(sp, m.definition().toString());
            level.playSound(null, at, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.8f, 1.0f);
        } else if (sp != null) {
            Cue.no(sp, at, Why.EMPTY, new ItemStack(Items.WATER_BUCKET));
        }
        return ItemInteractionResult.CONSUME;
    }

    /** Read at rest (cue/Tell, #2624): the basin shows its water, the spout the seep, as a click would. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (BASIN.equals(part))
            return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.WATER, held(m) / (double) WaterCapture.SPRING_TANK_MB, new ItemStack(Items.WATER_BUCKET)));
        if (SPOUT.equals(part))
            return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.WATER, rate(m) / (double) DIAL_MB_MINUTE,
                    new ItemStack(frozen(m) ? Items.ICE : Items.WATER_BUCKET)));
        return null;
    }

    @Override
    public void formed(FormedMachine m) {
        Seep s = currentSeep(m);
        m.data().putInt(RATE, s.mbMinute());
        m.data().putBoolean(FROZEN, s.frozen());
        m.data().putDouble(REMAINDER, 0);
    }

    @Override
    public void unforming(FormedMachine m) {
        m.data().remove(WATER);   // the basin's water soaks away; the cistern keeps what it held before
    }

    // ---- Panel and plate ---------------------------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        int water = held(m), rate = rate(m);
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.WATER, Items.WATER_BUCKET, water / (float) WaterCapture.SPRING_TANK_MB,
                        Integer.toString(water), KEY + "unit.mb", KEY + "gauge.basin"),
                new MachinePanel.Gauge(Cue.Gauge.WATER, frozen(m) ? Items.ICE : Items.CLAY_BALL,
                        Math.min(1f, rate / (float) DIAL_MB_MINUTE), Integer.toString(rate), KEY + "unit.mb_minute", KEY + "gauge.seep"));
    }

    @Override
    public MachinePanel.State state(FormedMachine m) {
        if (frozen(m)) return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("frozen", rate(m)));
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        if (held(m) >= WaterCapture.SPRING_TANK_MB)
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("full")).pointing(spout(m).orElse(m.controllerPos()), ItemStack.EMPTY);
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("seeping", rate(m)));
    }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) {
        int water = held(m);
        MachinePanel.Buffer basin = new MachinePanel.Buffer(new ItemStack(Items.WATER_BUCKET), water / (float) WaterCapture.SPRING_TANK_MB,
                Cue.Gauge.WATER.tint, false,
                Component.translatable(KEY + "flow.basin", water, WaterCapture.SPRING_TANK_MB));
        return new MachinePanel.Flow(List.of(), Math.min(1f, rate(m) / (float) DIAL_MB_MINUTE), List.of(basin));
    }

    @Override
    public List<MachineSettings.Def> settings() { return SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return Optional.empty(); }   // it seeps: no hands work it

    private static Component why(String id, Object... args) {
        return Component.translatable(KEY + "why." + id, args);
    }

    /** For tests: the spout's direction, by the layout. */
    static Optional<Direction> facing(FormedMachine m) { return spout(m).map(s -> front(m, s)); }
}
