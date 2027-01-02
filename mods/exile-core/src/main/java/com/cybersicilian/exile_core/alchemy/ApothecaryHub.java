package com.cybersicilian.exile_core.alchemy;

import net.minecraft.core.HolderLookup;
import javax.annotation.Nullable;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile.rules.alchemy.AlchemyBrew;
import com.cybersicilian.exile.rules.alchemy.AlchemyCauldron;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.process.hub.Carry;
import com.cybersicilian.exile_core.process.hub.HubBoard;
import com.cybersicilian.exile_core.process.hub.HubStores;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The apothecary as a process hub (#2675, docs/process-command-centers.md): the Alchemy bench runs the room's
 * cauldrons through the hand's own steps. Its courier ({@link Carry}) fills an empty cauldron with water (a water
 * bucket off the shelves, or a bucket's worth from a tank touching the bench or a cauldron), and bottles a finished brew
 * one vessel at a time with glass or flask bodies off the shelves, each filled vial carried to a shelf. A turning Create
 * fan whose air reaches a cauldron pumps its bellows at the hand's fastest stroke ({@link #PUMP_TICKS}). Heat is only
 * read: a cold pot stops with its why-mark. The brew map stays the hand's: a pot is steered by hand or repeated from a
 * remembered brew picked at the bench ({@link ApothecaryBench}).
 *
 * <p>Every cauldron of the room is a row on the Jobs band, a chip per step: water, heat, brew, bellows, bottle, out.
 * Every step calls the cauldron's own method, so nothing is faster than by hand; only the carries add time. State lives
 * in the bench's panel data under {@link #TAG}; server side.
 */
final class ApothecaryHub {
    static final String TAG = "apothecary";
    /** The hand's fastest bellows stroke: a held use repeats every four ticks. A fan pumps no faster. */
    static final int PUMP_TICKS = 4;
    /** How often the courier looks at the room again. */
    static final int DECIDE_EVERY = 20;
    /** Why a cauldron waits (keys under {@code exile_core.hub.why.}); the last two are shared with other hubs. */
    static final String COLD = "cold", PICK = "pick", STEER = "steer", BELLOWS = "bellows", FIRST_VIAL = "first_vial",
            AWAY = "away", VESSELS = "vessels", WATER = "water", CURDLED = "curdled", CHESTS_FULL = "chests_full", BY_HAND = "by_hand";
    /** The steps, in route order: the chips' ids. */
    static final String S_WATER = "water", S_HEAT = "heat", S_BREW = "brew", S_BELLOWS = "bellows", S_BOTTLE = "bottle", S_OUT = "out";
    private static final String CARRY = "carry", IDLE = "idle", PUMP = "pump", FANS = "fans", MEMO = "memo",
            BUCKET = "bucket", TANK = "tank", GLASS = "glass", OUT = "out";
    /** What the courier last saw in a pot: brewing or plain, finished, or tipped out by hand (then left for its base). */
    private static final String FULL = "full", READY = "ready", TIPPED = "tipped";
    private static final String REFUND_SOURCE = "water_return";

    private ApothecaryHub() {}

    static boolean isProduct(Carry load) { return OUT.equals(load.kind()); }

    /** A cauldron's row: where it is, what it makes (or the pot itself), and the vessel it bottles into. */
    record Pot(BlockPos at, ItemStack product, Item vessel) {}

    // --- the room ----------------------------------------------------------------------------------------------

    /** The room's cauldrons and shelves, read once per look. */
    record Room(List<AlchemistCauldronBlockEntity> pots, List<HubStores.Bin> shelves) {}

    static Room room(ServerLevel level, BlockPos bench) {
        Workshop.Layout layout = Apothecary.room(level, bench);
        List<HubStores.Bin> shelves = new ArrayList<>();
        for (Map.Entry<Pos, Set<String>> e : layout.blocks().entrySet()) {
            if (!e.getValue().contains(WorkshopScanner.STORAGE)) continue;
            BlockPos at = new BlockPos(e.getKey().x(), e.getKey().y(), e.getKey().z());
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
            if (h != null) shelves.add(new HubStores.Bin(at, h));
        }
        return new Room(ApothecaryBench.pots(level, layout), shelves);
    }

    /** A water bucket on the shelves (a whole one, not a part measure). */
    private static boolean waterBucket(ItemStack s) {
        return CauldronBuckets.water(s) && !com.cybersicilian.exile_core.measure.Measure.part(s);
    }

    /** A tank or barrel touching the bench or a cauldron that holds a bucket of water. */
    private static Optional<BlockPos> tank(ServerLevel level, BlockPos bench, Room room, CompoundTag hub) {
        if (CourierWater.ready(hub)) return Optional.of(bench);
        Set<BlockPos> near = new LinkedHashSet<>();
        for (BlockPos at : around(bench, room)) for (Direction d : Direction.values()) near.add(at.relative(d));
        for (BlockPos p : near) {
            if (!level.hasChunkAt(p) || level.getBlockEntity(p) instanceof AlchemistCauldronBlockEntity) continue;
            IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, p, null);
            if (CourierWater.offers(hub, h)) return Optional.of(p);
        }
        return Optional.empty();
    }

    private static List<BlockPos> around(BlockPos bench, Room room) {
        List<BlockPos> out = new ArrayList<>(List.of(bench));
        for (AlchemistCauldronBlockEntity p : room.pots()) out.add(p.getBlockPos());
        return out;
    }

    /** Whether water is in reach: a bucket on the shelves or a tank. */
    private static boolean water(ServerLevel level, BlockPos bench, Room room, CompoundTag hub) {
        return HubStores.count(room.shelves(), ApothecaryHub::waterBucket) > 0 || tank(level, bench, room, hub).isPresent();
    }

    // --- a pot's state, read from the pot ----------------------------------------------------------------------

    /** The bellows are wanted: the marker sits in a field, for a first effect or one a pump has begun. */
    static boolean wantsBellows(AlchemistCauldronBlockEntity pot) {
        AlchemyCauldron c = pot.cauldron();
        return c != null && !c.isSludge() && !pot.bottling() && c.catching().isPresent()
                && (c.result().isEmpty() || c.heatingNode() != null);
    }

    /**
     * The courier bottles a brew that is finished: repeated from a card, already being bottled, or holding all the
     * effects it can. A hand-steered brew with room for more waits for its first vial by hand.
     */
    static boolean courierBottles(AlchemistCauldronBlockEntity pot) {
        AlchemyCauldron c = pot.cauldron();
        if (c == null || c.isSludge() || pot.brewKind() == null) return false;
        return pot.bottling() || pot.fromCard() || c.landings().size() >= c.brewer().maxEffects(AlchemyEffects.CFG);
    }

    private static Item vessel(AlchemistCauldronBlockEntity pot) {
        return pot.brewKind() == BrewKind.FLASK ? AlchemyRegistry.FLASK_BODY.get() : Items.GLASS_BOTTLE;
    }

    /** The brewer the courier bottles for, if on line. */
    private static ServerPlayer brewer(ServerLevel level, AlchemistCauldronBlockEntity pot) {
        return pot.steersman() == null ? null : level.getServer().getPlayerList().getPlayer(pot.steersman());
    }

    private static String key(BlockPos p) { return Long.toString(p.asLong()); }

    // --- the courier --------------------------------------------------------------------------------------------

    /** One tick of the apothecary. True when its state changed (save the bench). */
    static boolean tick(ServerLevel level, BlockPos bench, CompoundTag data) {
        CompoundTag hub = data.getCompound(TAG);
        boolean changed = false;
        Optional<Carry> carry = Carry.read(hub, CARRY, level.registryAccess());
        if (carry.isPresent()) {
            Optional<Carry> on = carry.get().step(level);
            if (on.isPresent()) on.get().write(hub, CARRY, level.registryAccess());
            else {
                hub.remove(CARRY);
                arrive(level, bench, hub, carry.get());
                changed = true;
            }
        }
        int idle = hub.getInt(IDLE);   // its own clocks, so a GameTest can tick it in a loop
        if (idle > 0) hub.putInt(IDLE, idle - 1);
        else {
            Room room = room(level, bench);
            changed |= survey(level, hub, room);
            if (CourierWater.rejected(hub) && !hub.contains(REFUND_SOURCE))
                changed |= recoverMoved(level, bench, hub);
            if (CourierWater.rejected(hub) && hub.contains(REFUND_SOURCE)) {
                var source = BlockPos.of(hub.getLong(REFUND_SOURCE));
                if (level.hasChunkAt(source)) {
                    changed |= CourierWater.recover(hub, level.getCapability(Capabilities.FluidHandler.BLOCK,
                            source, null), level.registryAccess());
                    if (!CourierWater.rejected(hub)) hub.remove(REFUND_SOURCE);
                }
            }
            if (VialDelivery.waiting(hub)) {
                if (carry.isEmpty()) changed |= VialDelivery.retry(level, hub, room.shelves());
            } else if (!hub.contains(CARRY)) {
                int held = CourierWater.held(hub);
                boolean rejected = CourierWater.rejected(hub);
                plan(level, bench, hub, room);
                changed |= hub.contains(CARRY) || held != CourierWater.held(hub) || VialDelivery.waiting(hub)
                        || rejected != CourierWater.rejected(hub);
            }
            hub.putInt(IDLE, DECIDE_EVERY);
        }
        int pump = hub.getInt(PUMP);
        if (pump > 0) hub.putInt(PUMP, pump - 1);
        else {
            for (long at : hub.getLongArray(FANS)) changed |= fanPump(level, BlockPos.of(at));
            hub.putInt(PUMP, PUMP_TICKS - 1);
        }
        data.put(TAG, hub);
        return changed;
    }

    /** Notes the pots a fan blows on, and what each pot held last. */
    private static boolean survey(ServerLevel level, CompoundTag hub, Room room) {
        CompoundTag was = hub.getCompound(MEMO), memo = new CompoundTag();
        List<Long> fans = new ArrayList<>();
        for (AlchemistCauldronBlockEntity pot : room.pots()) {
            BlockPos at = pot.getBlockPos();
            if (ModList.get().isLoaded("create") && CreateFan.blows(level, at)) fans.add(at.asLong());
            String k = key(at), seen = was.getString(k);
            AlchemyCauldron c = pot.cauldron();
            if (pot.hasLiquid()) memo.putString(k, pot.bottling() || c != null && (c.isSludge() || c.result().isPresent()) ? READY : FULL);
            else if (FULL.equals(seen) || TIPPED.equals(seen)) memo.putString(k, TIPPED);   // tipped by hand: left for its base
        }
        return updateSurvey(hub, memo, fans);
    }

    static boolean updateSurvey(CompoundTag hub, CompoundTag memo, List<Long> fans) {
        long[] positions = fans.stream().mapToLong(Long::longValue).toArray();
        boolean changed = !hub.getCompound(MEMO).equals(memo);
        if (changed) hub.put(MEMO, memo);
        if (!java.util.Arrays.equals(hub.getLongArray(FANS), positions)) {
            hub.putLongArray(FANS, positions);
            changed = true;
        }
        return changed;
    }

    // A moved bench has no valid old address. Recover an unexpected return
    // only into the exact same liquid in a tank touching its new position.
    private static boolean recoverMoved(ServerLevel level, BlockPos bench, CompoundTag hub) {
        for (var side : Direction.values()) {
            var pos = bench.relative(side);
            if (!level.hasChunkAt(pos)) continue;
            var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
            if (CourierWater.compatible(hub, tank, level.registryAccess())
                    && CourierWater.recover(hub, tank, level.registryAccess())) return true;
        }
        return false;
    }

    /** Starts the next carry, with an empty vessel before the next water delivery. */
    private static void plan(ServerLevel level, BlockPos bench, CompoundTag hub, Room room) {
        boolean shelfRoom = HubStores.roomFor(room.shelves(), new ItemStack(AlchemyRegistry.DRAUGHT.get())).isPresent();
        for (AlchemistCauldronBlockEntity pot : shelfRoom ? room.pots() : List.<AlchemistCauldronBlockEntity>of()) {
            if (!courierBottles(pot) || brewer(level, pot) == null) continue;
            Item vessel = vessel(pot);
            Optional<HubStores.Taken> got = VialDelivery.take(level, hub, room.shelves(), s -> s.is(vessel));
            if (VialDelivery.waiting(hub)) return;
            if (got.isPresent()) {
                go(level, hub, GLASS, got.get().stack(), got.get().from().at(), pot.getBlockPos());
                return;
            }
        }
        CompoundTag memo = hub.getCompound(MEMO);
        for (AlchemistCauldronBlockEntity pot : room.pots()) {
            if (pot.hasLiquid() || memo.contains(key(pot.getBlockPos()))) continue;
            if (CourierWater.ready(hub) && CourierWater.reserve(hub, null, level.registryAccess())) {
                go(level, hub, TANK, new ItemStack(Items.WATER_BUCKET), bench, pot.getBlockPos());
                return;
            }
            Optional<HubStores.Taken> bucket = VialDelivery.take(level, hub, room.shelves(), ApothecaryHub::waterBucket);
            if (VialDelivery.waiting(hub)) return;
            if (bucket.isPresent()) {
                go(level, hub, BUCKET, bucket.get().stack(), bucket.get().from().at(), pot.getBlockPos());
                return;
            }
            var tank = tank(level, bench, room, hub);
            if (tank.isEmpty()) continue;
            var source = tank.get();
            var handler = level.getCapability(Capabilities.FluidHandler.BLOCK, source, null);
            if (CourierWater.reserve(hub, handler, level.registryAccess()))
                go(level, hub, TANK, new ItemStack(Items.WATER_BUCKET), source, pot.getBlockPos());
            else if (CourierWater.rejected(hub)) hub.putLong(REFUND_SOURCE, source.asLong());
            return;
        }
    }

    private static void go(ServerLevel level, CompoundTag hub, String kind, ItemStack item, BlockPos from, BlockPos to) {
        Carry.start(kind, item, from, to).write(hub, CARRY, level.registryAccess());
    }

    /** The carry is set down: water poured in, a vessel filled and its vial carried out, a vial shelved. */
    private static void arrive(ServerLevel level, BlockPos bench, CompoundTag hub, Carry c) {
        List<HubStores.Bin> shelves = room(level, bench).shelves();
        AlchemistCauldronBlockEntity pot = level.hasChunkAt(c.to())
                && level.getBlockEntity(c.to()) instanceof AlchemistCauldronBlockEntity p ? p : null;
        ItemStack item = c.item();
        switch (c.kind()) {
            case BUCKET -> {
                boolean poured = item.getCount() == 1 && waterBucket(item) && pot != null && pot.fillWater();
                if (poured) level.playSound(null, c.to(), SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1f, 1f);
                ItemStack back = !poured ? item : item.getItem() instanceof BucketItem ? new ItemStack(Items.BUCKET) : item.getCraftingRemainingItem();
                VialDelivery.giveBack(level, hub, shelves, c.from(), back);
            }
            case TANK -> {
                if (pot != null && pot.fillWater()) level.playSound(null, c.to(), SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1f, 1f);
                else {
                    IFluidHandler h = c.from().equals(bench) || !level.hasChunkAt(c.from()) ? null
                            : level.getCapability(Capabilities.FluidHandler.BLOCK, c.from(), null);
                    CourierWater.refused(hub, h);
                }
            }
            case GLASS -> {
                ServerPlayer brewer = pot == null ? null : brewer(level, pot);
                ItemStack vial = item.getCount() == 1 && brewer != null && courierBottles(pot) && item.is(vessel(pot)) ? pot.bottle(brewer) : ItemStack.EMPTY;
                if (vial.isEmpty()) {
                    VialDelivery.giveBack(level, hub, shelves, c.from(), item);
                    return;
                }
                level.playSound(null, c.to(), SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1f, 1f);
                BlockPos to = HubStores.roomFor(shelves, vial).map(HubStores.Bin::at).orElse(c.from());
                go(level, hub, OUT, vial, c.to(), to);
                CauldronWork.issue(pot, "vat_carry", vial);
            }
            case OUT -> VialDelivery.arrive(level, hub, shelves, c);
            default -> VialDelivery.giveBack(level, hub, shelves, c.to(), item);
        }
    }

    /**
     * A fan's pump at {@code at} when its pot wants the bellows; true when it pumped. The fan is read again here, so
     * one stopped since the last survey pumps no more (#2741).
     */
    private static boolean fanPump(ServerLevel level, BlockPos at) {
        if (!(level.getBlockEntity(at) instanceof AlchemistCauldronBlockEntity pot) || !wantsBellows(pot) || !CreateFan.blows(level, at)) return false;
        AlchemyCauldron.HeatResult r = pot.pump();
        if (r == null) return false;
        level.playSound(null, at, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.2f, 1.5f);
        if (r.outcome() == AlchemyCauldron.HeatOutcome.BREWED) Cue.done(level, at);
        return true;
    }

    @Nullable
    static CompoundTag travelling(CompoundTag data, HolderLookup.Provider access) {
        var hub = data.getCompound(TAG);
        boolean water = Carry.read(hub, CARRY, access).filter(c -> TANK.equals(c.kind())).isPresent();
        return VialDelivery.pack(hub, access, CourierWater.pack(hub, water));
    }

    /** The bench is broken: what the courier carries is set down where it stood. */
    static void spill(ServerLevel level, BlockPos bench, CompoundTag data) {
        CompoundTag hub = data.getCompound(TAG);
        Carry.read(hub, CARRY, level.registryAccess()).ifPresent(c -> {
            if (!TANK.equals(c.kind())) Block.popResource(level, c.from(), c.item());
        });
        hub.remove(CARRY);
    }

    // --- the board ----------------------------------------------------------------------------------------------

    /** Every cauldron of the room as a job: water, heat, brew, bellows, bottle, out. */
    static List<StageBoard.Entry<Pot>> entries(ServerLevel level, BlockPos bench, CompoundTag data, boolean running) {
        CompoundTag hub = data.getCompound(TAG), memo = hub.getCompound(MEMO);
        Optional<Carry> carry = Carry.read(hub, CARRY, level.registryAccess());
        Room room = room(level, bench);
        boolean water = water(level, bench, room, hub);
        var pending = VialDelivery.pending(hub, level.registryAccess()).filter(ApothecaryHub::isProduct);
        boolean fullShelves = VialDelivery.waiting(hub) || HubStores.roomFor(room.shelves(), new ItemStack(AlchemyRegistry.DRAUGHT.get())).isEmpty();
        List<StageBoard.Entry<Pot>> out = new ArrayList<>();
        for (AlchemistCauldronBlockEntity pot : room.pots()) {
            BlockPos at = pot.getBlockPos();
            AlchemyCauldron c = pot.cauldron();
            Optional<AlchemyBrew> brew = c == null ? Optional.empty() : c.result();
            ItemStack product = brew.filter(b -> !b.sludge())
                    .map(b -> AlchemistCauldronBlockEntity.vessel(b, pot.mapId(), 0, 0)).orElseGet(() -> new ItemStack(level.getBlockState(at).getBlock().asItem()));
            var blocked = pending.filter(k -> k.from().equals(at));
            var outgoing = carry.filter(k -> isProduct(k) && k.from().equals(at));
            product = blocked.or(() -> outgoing).map(Carry::item).orElse(product);
            Pot key = new Pot(at, product, pot.brewKind() == null ? Items.GLASS_BOTTLE : vessel(pot));
            int pumps = AlchemyEffects.CFG.heatPumps();
            List<ProcessJob.Stage> stages = List.of(new ProcessJob.Stage(ProcessJob.Kind.CARRY, S_WATER, carryTicks(carry, BUCKET, TANK, at)),
                    ProcessJob.Stage.work(S_HEAT, 1), ProcessJob.Stage.work(S_BREW, 1), ProcessJob.Stage.work(S_BELLOWS, pumps * PUMP_TICKS),
                    new ProcessJob.Stage(ProcessJob.Kind.CARRY, S_BOTTLE, carryTicks(carry, GLASS, GLASS, at)),
                    new ProcessJob.Stage(ProcessJob.Kind.CARRY, S_OUT, blocked.or(() -> outgoing).map(Carry::total).orElse(ProcessJob.MIN_CARRY_TICKS)));
            String hold = running ? null : BY_HAND;
            int index, left = 1;
            String why;
            Optional<Carry> mine = carry.filter(k -> OUT.equals(k.kind()) ? k.from().equals(at) : k.to().equals(at));
            if (blocked.isPresent()) {
                index = 5;
                why = CHESTS_FULL;
            } else if (mine.isPresent()) {
                index = switch (mine.get().kind()) { case GLASS -> 4; case OUT -> 5; default -> 0; };
                left = mine.get().left();
                why = null;
            } else if (!pot.hasLiquid()) {
                index = 0;
                left = ProcessJob.MIN_CARRY_TICKS;
                why = memo.contains(key(at)) ? BY_HAND : !water ? WATER : hold;
            } else if (c != null && c.isSludge()) {
                index = 2;
                why = CURDLED;
            } else if (pot.bottling() || brew.isPresent() && !wantsBellows(pot)) {
                index = 4;
                left = ProcessJob.MIN_CARRY_TICKS;
                why = !courierBottles(pot) ? FIRST_VIAL : brewer(level, pot) == null ? AWAY
                        : HubStores.count(room.shelves(), s -> s.is(key.vessel())) == 0 ? VESSELS : fullShelves ? CHESTS_FULL : hold;
            } else if (!AlchemistCauldronBlock.heated(level, at)) {
                index = 1;
                why = COLD;   // a cold pot shows before its bellows
            } else if (wantsBellows(pot)) {
                index = 3;
                left = Math.max(1, pumps - (c.heatingNode() == null ? 0 : c.heatProgress())) * PUMP_TICKS;
                why = longs(hub.getLongArray(FANS)).contains(at.asLong()) && running ? null : BELLOWS;
            } else {
                index = 2;
                why = pot.fresh() ? PICK : STEER;
            }
            out.add(new StageBoard.Entry<>(key, ProcessJob.restore(stages, index, left, why)));
        }
        return out;
    }

    /** The whole of the carry of {@code a} or {@code b} under way to {@code at}, else the shortest. */
    private static int carryTicks(Optional<Carry> carry, String a, String b, BlockPos at) {
        return carry.filter(k -> (a.equals(k.kind()) || b.equals(k.kind())) && k.to().equals(at)).map(Carry::total).orElse(ProcessJob.MIN_CARRY_TICKS);
    }

    private static List<Long> longs(long[] a) { return java.util.Arrays.stream(a).boxed().toList(); }

    /** A carry chip shows what is carried; work chips the tool or fire it waits on. */
    private static ItemStack icon(Pot p, StageBoard.Chip chip) {
        return new ItemStack(switch (chip.what()) {
            case S_WATER -> Items.WATER_BUCKET;
            case S_HEAT -> Items.CAMPFIRE;
            case S_BREW -> AlchemyRegistry.PADDLE.get();
            case S_BELLOWS -> AlchemyRegistry.BELLOWS.get();
            case S_BOTTLE -> p.vessel();
            default -> Items.CHEST;
        });
    }

    static HubBoard.Lookups<Pot> lookups() {
        return new HubBoard.Lookups<>(Pot::product, Pot::at, ApothecaryHub::icon);
    }

    /**
     * Create's side, loaded only with Create: a turning fan whose air reaches the pot, as the electric heater reads one.
     * The air stops at the pot's solid wall, short of its centre, so it reaches the pot when it enters the pot's block
     * (#2741); a box beside the air's row only touches it, which is no entry.
     */
    private static final class CreateFan {
        static boolean blows(ServerLevel level, BlockPos pot) {
            net.minecraft.world.phys.AABB at = new net.minecraft.world.phys.AABB(pot);
            for (Direction d : Direction.values()) {
                for (int i = 1; i <= com.cybersicilian.exile.rules.units.ElectricHeat.FAN_REACH; i++) {
                    BlockPos p = pot.relative(d, i);
                    if (!level.isLoaded(p)) break;
                    if (level.getBlockEntity(p) instanceof com.simibubi.create.content.kinetics.fan.IAirCurrentSource fan) {
                        com.simibubi.create.content.kinetics.fan.AirCurrent air = fan.getAirCurrent();
                        if (fan.getSpeed() != 0 && air != null && air.bounds.intersects(at)) return true;
                        break;
                    }
                }
            }
            return false;
        }
    }
}
