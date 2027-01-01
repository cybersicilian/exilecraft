package com.cybersicilian.exile_core.teleporter;

import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.FormedBeams;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.Tags;

/**
 * The formed teleporter pad (#2345, docs/multiblocks.md § Mekanism and Industrial Foregoing, formed): Act 9, inspired
 * by Mekanism's teleporter and built natively. Its verb: send a body between two built pads at a high power cost. A
 * quartz pad under a ring held up by four glass coils ({@code exile/multiblocks/teleporter_pad.json}); its parts:
 *
 * <ul>
 *   <li><b>Key socket</b> (front-right foot): use any item on it to set the pad's key; an empty hand takes it back.
 *       Two pads in one world whose keys match ({@link #keyOf}: the same item and the same name) pair, through the
 *       world's {@link PadIndex}. A third pad on the same key crosses them: none of the three sends.</li>
 *   <li><b>Pad</b>: a use on it (any hand) sends every living body standing on it to the paired pad, where each lands
 *       at the same place on the far pad. Bosses never go.</li>
 *   <li><b>Port</b> (the controller, the back of the ring): an Enderic Laser aimed at it fills its beam charge
 *       ({@link FormedBeams}). Each pad needs its own feed: the sender pays {@link #SEND_BASE_FE} a body plus
 *       {@link #FE_PER_BLOCK} a block of the trip, the far pad pays {@link #CATCH_FE} a body to catch it. Efficiency
 *       upgrades lower both.</li>
 *   <li><b>Plate</b> (front-left foot): the control part, its charge, the sends it holds and the trip's length.</li>
 * </ul>
 * Pads pair only within one world, and there is no portable teleporter: roads, trains and airships stay the everyday
 * way to travel. Unformed, the key drops where the socket stood and the pad leaves the index.
 */
public final class TeleporterPad implements FormedBehaviour, MachinePanelSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "teleporter_pad");
    static final String PORT = "port", PAD = "pad", SOCKET = "socket", KEY = "key";
    /** What a send costs the sender a body before distance: twenty seconds of one fully fed laser. */
    static final long SEND_BASE_FE = 400L * LaserPower.LASER_FE_PER_TICK;
    /** What each block of the trip adds a body: one tick of a fully fed laser (a 1,000-block trip, about 70 s of laser). */
    static final long FE_PER_BLOCK = LaserPower.LASER_FE_PER_TICK;
    /** What the far pad pays a body to catch it: five seconds of a fully fed laser. */
    static final long CATCH_FE = 100L * LaserPower.LASER_FE_PER_TICK;
    /** The charge the port holds: a day of one laser, enough for the longest trip on the globe and more. */
    static final long CHARGE_FE = LaserPower.SPATIAL_CHARGE_FE;
    static final TeleporterPad INSTANCE = new TeleporterPad();

    private TeleporterPad() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID, INSTANCE);
            FormedBeams.accept(ID, CHARGE_FE);   // laser power at the port (#2606: Act 9 runs on the laser grid)
        }
    }

    /** How a pad stands with the others on its key. */
    enum Pairing { NO_KEY, NO_PARTNER, CROSSED, PAIRED }

    /** A pad's pairing and, when paired, the far pad's controller. */
    record Link(Pairing pairing, @Nullable BlockPos partner) {
        static Link of(Pairing pairing) { return new Link(pairing, null); }
    }

    /** What a use of the pad did; anything but {@link #SENT} sent nobody. */
    enum Step { SENT, HELD, NO_BODIES, NO_KEY, NO_PARTNER, CROSSED, NO_BEAM, FAR_DARK, NO_ROOM }

    record Send(int sent, Step step) {}

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (SOCKET.equals(part)) return socket(m, player, stack, hit);
        if (!PAD.equals(part) || hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel level)) return ItemInteractionResult.SUCCESS;
        Send s = send(m, level);
        if (s.step() == Step.SENT && player instanceof ServerPlayer operator)
            com.cybersicilian.exile_core.progress.OperatorCredit.award(operator, ID.toString());
        if (s.step() != Step.SENT && player instanceof ServerPlayer sp) refuse(sp, m, hit.getBlockPos(), s.step());
        return ItemInteractionResult.CONSUME;
    }

    /** The key socket: an item sets the key (the old one comes back), an empty hand takes it. */
    private static ItemInteractionResult socket(FormedMachine m, Player player, ItemStack stack, BlockHitResult hit) {
        if (!(m.level() instanceof ServerLevel level)) return ItemInteractionResult.SUCCESS;
        ItemStack held = key(m);
        if (stack.isEmpty()) {
            if (held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            setKey(m, level, ItemStack.EMPTY);
            if (player instanceof ServerPlayer sp) MachinePanels.give(sp, held);
            return ItemInteractionResult.CONSUME;
        }
        setKey(m, level, stack.split(1));
        if (!held.isEmpty() && player instanceof ServerPlayer sp) MachinePanels.give(sp, held);
        level.playSound(null, hit.getBlockPos(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8f, 1.2f);
        return ItemInteractionResult.SUCCESS;
    }

    /** Sends every body on the pad to the paired pad, if both charges cover them all. */
    static Send send(FormedMachine m, ServerLevel level) {
        if (!MachineSettings.running(m)) return new Send(0, Step.HELD);
        AABB from = padBox(m);
        var bodies = cargo(level, from, Bays.count(m) > 0);
        if (bodies.isEmpty()) return new Send(0, Step.NO_BODIES);
        Link link = link(m, level, true);
        switch (link.pairing()) {
            case NO_KEY -> { return new Send(0, Step.NO_KEY); }
            case NO_PARTNER -> { return new Send(0, Step.NO_PARTNER); }
            case CROSSED -> { return new Send(0, Step.CROSSED); }
            case PAIRED -> {}
        }
        FormedMasterBlockEntity far = link.partner() == null ? null : pad(level, link.partner(), true).orElse(null);
        if (far == null) return new Send(0, Step.NO_PARTNER);
        if (!(m instanceof BlockEntity be)) return new Send(0, Step.NO_BEAM);
        int n = bodies.size();
        long mass = mass(bodies);
        long cost = mass * sendFe(m, distance(m.controllerPos(), far.controllerPos()));
        long caught = mass * catchFe(far);
        if (!BeamCharge.covers(be, cost)) return new Send(0, Step.NO_BEAM);
        if (!BeamCharge.covers(far, caught)) return new Send(0, Step.FAR_DARK);
        AABB to = padBox(far);
        var landings = destinations(level, m, far, bodies, to);
        if (landings.size() != n) return new Send(0, Step.NO_ROOM);
        BeamCharge.drain(be, cost);
        BeamCharge.drain(far, caught);
        for (int i = 0; i < n; i++) {
            Entity body = bodies.get(i);
            var target = landings.get(i);
            body.stopRiding();
            body.teleportTo(level, target.x, target.y, target.z, Set.<RelativeMovement>of(), body.getYRot(), body.getXRot());
            body.resetFallDistance();
        }
        flash(level, from);
        flash(level, to);
        MachineRecord.add(m, n);
        m.changed();
        far.changed();
        return new Send(n, Step.SENT);
    }

    static List<Entity> cargo(ServerLevel level, AABB box, boolean vehicles) {
        List<Entity> result = new ArrayList<>(bodies(level, box));
        if (vehicles) result.addAll(level.getEntities((Entity) null, box, e ->
                (e instanceof Boat || e instanceof AbstractMinecart) && e.isAlive() && !e.isVehicle()
                        && !e.isPassenger() && !e.getType().is(Tags.EntityTypes.BOSSES)));
        return result;
    }

    /** One unit for a player or pig. Large livestock pay by occupied volume, vehicles at least two. */
    static long mass(List<Entity> cargo) {
        long units = 0;
        for (var e : cargo) {
            double volume = e.getBbWidth() * e.getBbWidth() * e.getBbHeight();
            units += Math.max(e instanceof LivingEntity ? 1 : 2, (int) Math.ceil(volume));
        }
        return Math.max(1L, units);
    }

    /** Preserve every traveller's local offset when the receiving pad is rotated. Never squeeze a group. */
    static List<Vec3> destinations(ServerLevel level, FormedMachine from, FormedMachine to,
                                   List<Entity> cargo, AABB deck) {
        List<Vec3> out = new ArrayList<>();
        Vec3 start = Vec3.atBottomCenterOf(Bays.at(from, 0, -2, 2));
        Vec3 end = Vec3.atBottomCenterOf(Bays.at(to, 0, -2, 2));
        int turns = Math.floorMod(to.rotation() - from.rotation(), 4);
        for (Entity e : cargo) {
            if (!(e instanceof LivingEntity) && Bays.count(to) == 0) return List.of();
            double dx = e.getX() - start.x, dz = e.getZ() - start.z;
            for (int i = 0; i < turns; i++) {
                double x = dx;
                dx = -dz;
                dz = x;
            }
            Vec3 p = end.add(dx, 0, dz);
            var box = e.getBoundingBox().move(p.subtract(e.position())).deflate(1.e-5);
            if (box.minX < deck.minX || box.maxX > deck.maxX || box.minZ < deck.minZ || box.maxZ > deck.maxZ
                    || !level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                            BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                    || !level.getWorldBorder().isWithinBounds(box) || !level.noCollision(e, box)
                    || !level.getEntities(e, box, b -> b.isAlive() && !b.isSpectator()
                            && (b instanceof LivingEntity || b instanceof Boat || b instanceof AbstractMinecart)).isEmpty()) return List.of();
            out.add(p);
        }
        return out;
    }

    /** The living bodies standing on the pad; bosses and spectators stay. */
    static List<LivingEntity> bodies(ServerLevel level, AABB pad) {
        return level.getEntitiesOfClass(LivingEntity.class, pad,
                e -> e.isAlive() && !e.isSpectator() && !e.getType().is(Tags.EntityTypes.BOSSES));
    }

    /**
     * The pad's pairing. {@code load}: read the far pad even when its chunk is unloaded (a send does); without it, a far
     * pad nobody has loaded is trusted from the index (the panel's read). Entries found gone or rekeyed are dropped.
     */
    static Link link(FormedMachine m, ServerLevel level, boolean load) {
        String key = keyOf(key(m));
        if (key.isBlank()) return Link.of(Pairing.NO_KEY);
        PadIndex index = PadIndex.of(level);
        index.put(m.controllerPos(), key);
        List<BlockPos> live = new ArrayList<>();
        for (BlockPos at : index.others(m.controllerPos(), key)) {
            if (!load && !level.isLoaded(at)) {
                live.add(at);
                continue;
            }
            if (pad(level, at, load).filter(p -> key.equals(keyOf(key(p)))).isPresent()) live.add(at);
            else index.remove(at);
        }
        if (live.isEmpty()) return Link.of(Pairing.NO_PARTNER);
        if (live.size() > 1) return Link.of(Pairing.CROSSED);
        return new Link(Pairing.PAIRED, live.get(0));
    }

    /** The formed teleporter pad whose controller is {@code at}; loads its chunk when {@code load}. */
    static Optional<FormedMasterBlockEntity> pad(ServerLevel level, BlockPos at, boolean load) {
        if (!load && !level.isLoaded(at)) return Optional.empty();
        if (load) level.getChunkAt(at);
        return level.getBlockEntity(at) instanceof FormedMasterBlockEntity m && ID.equals(m.definition()) ? Optional.of(m) : Optional.empty();
    }

    /** A send's cost to the sender, one body over {@code distance} blocks, after its efficiency upgrades. */
    static long sendFe(FormedMachine m, double distance) {
        return (long) Math.ceil((SEND_BASE_FE + Math.max(0, distance) * FE_PER_BLOCK) * MachinePanels.upgrades(m).stats().fuel());
    }

    /** The catch's cost to the far pad, one body, after its own efficiency upgrades. */
    static long catchFe(FormedMachine far) {
        return (long) Math.ceil(CATCH_FE * MachinePanels.upgrades(far).stats().fuel());
    }

    static double distance(BlockPos a, BlockPos b) { return Math.sqrt(a.distSqr(b)); }

    /** The air over the pad where bodies stand: the machine's interior cells. */
    static AABB padBox(FormedMachine m) {
        List<MultiblockPattern.Cell> in = m.layout().interior();
        BlockPos o = m.controllerPos();
        if (in.isEmpty()) return new AABB(o);
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE;
        int x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (MultiblockPattern.Cell c : in) {
            x0 = Math.min(x0, c.dx()); y0 = Math.min(y0, c.dy()); z0 = Math.min(z0, c.dz());
            x1 = Math.max(x1, c.dx()); y1 = Math.max(y1, c.dy()); z1 = Math.max(z1, c.dz());
        }
        AABB base = new AABB(o.getX() + x0, o.getY() + y0, o.getZ() + z0, o.getX() + x1 + 1, o.getY() + y1 + 1, o.getZ() + z1 + 1);
        int decks = Bays.count(m);
        if (decks == 0) return base;
        return base.minmax(AABB.encapsulatingFullBlocks(Bays.at(m, 3, -2, 1), Bays.at(m, 2 + 3 * decks, -1, 3)));
    }

    private static void flash(ServerLevel level, AABB box) {
        Vec3 c = box.getCenter();
        level.sendParticles(ParticleTypes.PORTAL, c.x, box.minY + 0.6, c.z, 48, box.getXsize() / 3, 0.6, box.getZsize() / 3, 0.4);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 0.8f, 0.7f);
    }

    private static void refuse(ServerPlayer sp, FormedMachine m, BlockPos at, Step step) {
        switch (step) {
            case NO_KEY, NO_PARTNER, CROSSED -> Cue.no(sp, cell(m, SOCKET).orElse(at), Why.CHOOSE);
            case NO_BEAM -> Cue.no(sp, m.controllerPos(), Why.EMPTY);
            case NO_ROOM -> Cue.no(sp, at, Why.FULL);
            case FAR_DARK -> Cue.no(sp, at, Why.EMPTY);
            case HELD -> Cue.no(sp, at, Why.TIME);
            default -> Cue.no(sp, at, Why.EMPTY);   // nobody on the pad
        }
    }

    // ---- The key ------------------------------------------------------------------------------------------------

    static ItemStack key(FormedMachine m) {
        CompoundTag t = m.data().getCompound(KEY);
        return t.isEmpty() ? ItemStack.EMPTY : ItemStack.parseOptional(m.level().registryAccess(), t);
    }

    /** Sets or clears the key and files the pad under it in its world's index. */
    static void setKey(FormedMachine m, ServerLevel level, ItemStack stack) {
        if (stack.isEmpty()) m.data().remove(KEY);
        else m.data().put(KEY, stack.save(level.registryAccess()));
        PadIndex.of(level).put(m.controllerPos(), keyOf(stack));
        m.changed();
    }

    /** What two keys must share to pair: the item, and its name when it has one (renamed on an anvil). Blank for none. */
    static String keyOf(ItemStack stack) {
        if (stack.isEmpty()) return "";
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return stack.has(DataComponents.CUSTOM_NAME) ? id + "|" + stack.getHoverName().getString() : id;
    }

    static long charge(FormedMachine m) { return m instanceof BlockEntity be ? BeamCharge.get(be) : 0L; }

    static Optional<BlockPos> cell(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos);
    }

    /** Read at rest while a player looks (#2624): the socket shows its key, the pad and port the charge. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (SOCKET.equals(part)) {
            ItemStack k = key(m);
            return Tell.Reading.of(k.isEmpty() ? Tell.Dial.of(Cue.Gauge.FILL, 0) : Tell.Dial.of(Cue.Gauge.FILL, 1, k));
        }
        if (PAD.equals(part) || PORT.equals(part)) return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FUEL, PadPanel.chargeShare(m)));
        return null;
    }

    /** The key drops where the socket stood; the pad leaves the index. */
    @Override
    public void unforming(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        PadIndex.of(level).remove(m.controllerPos());
        ItemStack held = key(m);
        if (held.isEmpty()) return;
        Block.popResource(level, cell(m, SOCKET).orElse(m.controllerPos()), held);
        m.data().remove(KEY);
    }

    // ---- Panel and plate (PadPanel) -----------------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return PadPanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) { return PadPanel.state(m); }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return PadPanel.flow(m); }

    @Override
    public List<MachineSettings.Def> settings() { return PadPanel.SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return Optional.empty(); }   // nobody works it but the one who steps on

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return PadPanel.act(m, player, action);
    }
}
