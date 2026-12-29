package com.cybersicilian.exile_tinkers.forge.trip;

import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile.rules.forging.DrawGrid;
import com.cybersicilian.exile.rules.forging.ForgeHeat;
import com.cybersicilian.exile.rules.pottery.BlastRules;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.process.hub.Courier;
import com.cybersicilian.exile_core.process.hub.HubBoard;
import com.cybersicilian.exile_core.smelting.BlastFurnaceBlockEntity;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.cybersicilian.exile_tinkers.assembly.AssemblyBlockEntity;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.ForgeEvents;
import com.cybersicilian.exile_tinkers.forge.ForgeTable;
import com.cybersicilian.exile_tinkers.forge.Heat;
import com.cybersicilian.exile_tinkers.forge.Smith;
import com.cybersicilian.exile_tinkers.forge.Work;
import com.cybersicilian.exile_tinkers.forge.WorkpieceBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The smithy's process hub at the trip-hammer forge (#2674, docs/process-command-centers.md § Smithy): the forge's
 * panel picks a part (the Recipe band lists every part the room's metal makes, from ingots in its chests and barrels
 * or from ore when a bloomery stands in the room), and the hub's courier carries the piece from station to station:
 * ore to the bloomery, its metal to the hearth, the hot piece to the anvil under the arm, the part to the quench bath
 * and on to the assembly bench, where seating stays the hand's.
 *
 * <p>Timing is the stations' own, never faster than by hand: the bloomery smelts on its own clock and the job waits for
 * its metal; the hearth heats the piece tick by tick at its own heat, the same rule as holding it there
 * ({@link ForgeEvents#heat}); the arm strikes the hand's best blow once per cam turn, and each blow is a stroke off the
 * anvil stage; a piece that cools below working heat goes back to the hearth, as a hand would take it; the quench sets
 * the temper the piece's heat gives. The arm still needs a smith within reach ({@link TripHammerForge#SMITH_REACH}), and
 * the blows, grade and XP are that smith's. Every job is a row on the panel's Jobs band ({@link HubBoard}).
 *
 * <p>Jobs live in the forge's data under {@link #JOBS}, cached per machine while it is loaded. Server side.
 */
public final class SmithyHub {
    static final String JOBS = "smithy_jobs";
    /** The room round the forge's shaft: this many blocks each way across, and up and down. */
    static final int ROOM_XZ = 6, ROOM_Y = 3;
    static final int MAX_JOBS = 4, MAX_PICKS = 16;
    static final int ROOM_TICKS = 40;
    /** The longest the arm's best blows may run for one part, as a guard on a malformed pattern. */
    static final int MAX_BLOWS = 4096;

    private static final Map<FormedMachine, List<SmithyJob>> JOBS_OF = new WeakHashMap<>();
    private static final Map<FormedMachine, SmithyRoom> ROOM_OF = new WeakHashMap<>();
    private static final HubBoard.Lookups<SmithyJob> LOOKUPS = new HubBoard.Lookups<>(SmithyHub::product, j -> j.from, SmithyHub::icon);

    private SmithyHub() {}

    /** A part the hub can start: of this metal, from ingots in a store or from ore through the bloomery. */
    record Pick(ForgeTable.Metal metal, ForgeTable.Part part, boolean fromOre) {
        ItemStack icon() { return TinkersParts.part(part.result(), metal.material()); }
    }

    // ---- jobs in the forge's data ----------------------------------------------------------------------------

    static List<SmithyJob> jobs(FormedMachine m) {
        return JOBS_OF.computeIfAbsent(m, k -> {
            List<SmithyJob> out = new ArrayList<>();
            for (Tag t : m.data().getList(JOBS, Tag.TAG_COMPOUND)) {
                SmithyJob j = SmithyJob.load((net.minecraft.nbt.CompoundTag) t, m.level().registryAccess());
                if (j != null) out.add(j);
            }
            return out;
        });
    }

    static void save(FormedMachine m) {
        ListTag list = new ListTag();
        for (SmithyJob j : jobs(m)) list.add(j.save(m.level().registryAccess()));
        m.data().put(JOBS, list);
        m.changed();
    }

    static SmithyRoom room(FormedMachine m) {
        SmithyRoom r = ROOM_OF.get(m);
        long now = m.level().getGameTime();
        if (r == null || now - r.scanned() >= ROOM_TICKS) {
            r = SmithyRoom.scan(m, now);
            ROOM_OF.put(m, r);
        }
        return r;
    }

    // ---- the pick ---------------------------------------------------------------------------------------------

    /**
     * Every straight part the room's metal makes: plain ingots in its stores first, then ore its bloomery can smelt. A
     * profile is a smith's choice at the anvil (#2912), so the hub's cards offer none.
     */
    static List<Pick> picks(FormedMachine m) {
        SmithyRoom room = room(m);
        List<Pick> out = new ArrayList<>();
        List<ForgeTable.Metal> seen = new ArrayList<>();
        for (boolean ore : new boolean[]{false, true}) {
            if (ore && room.bloomery() == null) break;
            for (BlockPos at : room.stores()) {
                IItemHandler h = room.handler(m.level(), at);
                for (int i = 0; h != null && i < h.getSlots(); i++) {
                    Optional<ForgeTable.Metal> metal = ore ? oreMetal(m.level(), h.getStackInSlot(i)) : ingotMetal(h.getStackInSlot(i));
                    if (metal.isEmpty() || seen.contains(metal.get())) continue;
                    seen.add(metal.get());
                    for (ForgeTable.Part p : ForgeTable.plainPartsFor(metal.get())) if (out.size() < MAX_PICKS) out.add(new Pick(metal.get(), p, ore));
                }
            }
        }
        return out;
    }

    /** The Recipe band: one card a pick. */
    static MachinePanel.Recipe recipe(FormedMachine m) {
        List<ItemStack> cards = picks(m).stream().map(Pick::icon).filter(s -> !s.isEmpty()).toList();
        return cards.isEmpty() ? MachinePanel.Recipe.NONE : new MachinePanel.Recipe(cards, false, true);
    }

    /** A plain ingot's metal: no work, no forging on it. */
    static Optional<ForgeTable.Metal> ingotMetal(ItemStack s) {
        if (s.isEmpty() || s.has(Forge.WORK.get()) || s.has(Forge.FORGED.get())) return Optional.empty();
        return ForgeTable.metalFor(s);
    }

    /** The metal an ore smelts to in the bloomery, or empty when it is no ore. */
    static Optional<ForgeTable.Metal> oreMetal(Level level, ItemStack s) {
        if (s.isEmpty() || ingotMetal(s).isPresent()) return Optional.empty();
        ItemStack out = com.cybersicilian.exile_core.pottery.KilnRecipes.metal(level, s);
        return out.isEmpty() ? Optional.empty() : ingotMetal(out);
    }

    /** The smith picks card {@code index}: the job starts, its metal taken from the store; false with a why-mark when it can't. */
    static boolean pick(FormedMachine m, ServerPlayer smith, int index) {
        List<Pick> picks = picks(m);
        if (index < 0 || index >= picks.size()) return false;
        Pick pick = picks.get(index);
        List<SmithyJob> jobs = jobs(m);
        SmithyRoom room = room(m);
        BlockPos hearth = TripHammerForge.hearthPos(m), anvil = TripHammerForge.anvil(m);
        if (jobs.size() >= MAX_JOBS) {
            Cue.no(smith, m.controllerPos(), Why.FULL);
            return false;
        }
        boolean quench = pick.metal().treatment() == ForgeTable.Treatment.QUENCH;
        BlockPos missing = room.bench() == null ? m.controllerPos() : quench && room.bath() == null ? m.controllerPos()
                : ForgeTable.anvilAt(m.level(), anvil.below()).isEmpty() ? anvil.below() : null;
        if (missing != null) {
            Cue.no(smith, missing, Why.MISSING);
            return false;
        }
        double fire = TripHammerForge.hearth(m).celsius();
        if (!pick.metal().coldWork() && ForgeHeat.ticksToHeat(ForgeHeat.AMBIENT, fire, pick.metal().workTemp()) < 0) {
            Cue.no(smith, hearth, Why.HEAT);
            return false;
        }
        int ingots = Smith.ingots(smith, pick.part());
        Taken taken = take(m, room, pick, ingots);
        if (taken == null) {
            Cue.no(smith, m.controllerPos(), Why.EMPTY);
            return false;
        }
        int blows = blows(pick.part());
        List<ProcessJob.Stage> stages = new ArrayList<>();
        BlockPos at = taken.from();
        if (pick.fromOre()) {
            BlastFurnaceBlockEntity b = room.bloomeryAt(m.level());
            int per = b == null ? BlastRules.SMELT_TICKS : b.upgrades().ticks(BlastRules.SMELT_TICKS);
            int parallel = b == null ? 1 : Math.max(1, BlastRules.parallel(b.height()));
            stages.add(ProcessJob.Stage.carry(Courier.ticks(at, room.bloomery())));
            stages.add(ProcessJob.Stage.work(SmithyJob.BLOOMERY, (int) Math.ceil(per * (double) taken.stack().getCount() / parallel)));
            at = room.bloomery();
        }
        double from = pick.fromOre() ? ForgeHeat.AMBIENT : Heat.of(taken.stack(), m.level().getGameTime());
        stages.addAll(forging(m, room, at, pick.metal(), from, blows));
        stages.addAll(tail(m, room, quench));
        jobs.add(new SmithyJob(stages, taken.stack(), pick.part().id(), pick.metal().id(), smith.getUUID(), taken.from(), blows,
                pick.fromOre() ? ingots : 0));
        save(m);
        return true;
    }

    /**
     * From {@code at} to the hearth (unless the metal works cold), its heat to {@link SmithyRun#target} (the time the
     * heat rule gives, as held there by hand), to the anvil, the blows.
     */
    static List<ProcessJob.Stage> forging(FormedMachine m, SmithyRoom room, BlockPos at, ForgeTable.Metal metal, double from, int blows) {
        BlockPos hearth = TripHammerForge.hearthPos(m), anvil = TripHammerForge.anvil(m);
        List<ProcessJob.Stage> out = new ArrayList<>();
        if (!metal.coldWork()) {
            double fire = TripHammerForge.hearth(m).celsius();
            double heat = ForgeHeat.ticksToHeat(from, fire, SmithyRun.target(metal, fire));
            out.add(ProcessJob.Stage.carry(Courier.ticks(at, hearth)));
            out.add(ProcessJob.Stage.work(SmithyJob.HEARTH, (int) Math.ceil(Math.max(1, heat))));
            at = hearth;
        }
        out.add(ProcessJob.Stage.carry(Courier.ticks(at, anvil)));
        out.add(ProcessJob.Stage.work(SmithyJob.ANVIL, blows * period(m)));
        return out;
    }

    /** After the anvil: the quench (for a metal that takes one), the bench, the collect. */
    static List<ProcessJob.Stage> tail(FormedMachine m, SmithyRoom room, boolean quench) {
        BlockPos at = TripHammerForge.anvil(m);
        List<ProcessJob.Stage> out = new ArrayList<>();
        if (quench) {
            out.add(ProcessJob.Stage.carry(Courier.ticks(at, room.bath())));
            out.add(ProcessJob.Stage.work(SmithyJob.QUENCH, 1));
            at = room.bath();
        }
        out.add(ProcessJob.Stage.carry(Courier.ticks(at, room.bench())));
        out.add(ProcessJob.Stage.collect());
        return out;
    }

    /** Ticks between the arm's blows now; a still drive counts the shortest, so the stage shows its blows. */
    static int period(FormedMachine m) {
        return Math.max(WorkpieceBlockEntity.STRIKE_TICKS, m.data().getInt(TripHammerForge.PERIOD));
    }

    /** The blows a part takes when every one is the best blow (the arm's, and a hand's at its best). */
    static int blows(ForgeTable.Part part) {
        return blowsLeft(DrawGrid.Work.lay(part.pattern(), part.rootX(), part.rootY()));
    }

    static int blowsLeft(DrawGrid.Work w) {
        int n = 0;
        while (!w.done() && n < MAX_BLOWS) {
            int[] at = DrawGrid.bestBlow(w);
            if (at == null) break;
            w = DrawGrid.blow(w, at[0], at[1], DrawGrid.Temp.WORKING).work();
            n++;
        }
        return Math.max(1, n);
    }

    record Taken(ItemStack stack, BlockPos from) {}

    /** Takes the pick's metal (or its ore) from one store: {@code ingots} of it, or ore enough to smelt them. */
    @Nullable
    static Taken take(FormedMachine m, SmithyRoom room, Pick pick, int ingots) {
        for (BlockPos at : room.stores()) {
            IItemHandler h = room.handler(m.level(), at);
            if (h == null) continue;
            int have = 0;
            for (int i = 0; i < h.getSlots(); i++) if (fits(m.level(), pick, h.getStackInSlot(i))) have += h.getStackInSlot(i).getCount();
            int need = ingots;
            if (pick.fromOre()) {
                ItemStack sample = ItemStack.EMPTY;
                for (int i = 0; i < h.getSlots() && sample.isEmpty(); i++) if (fits(m.level(), pick, h.getStackInSlot(i))) sample = h.getStackInSlot(i);
                int per = sample.isEmpty() ? 1 : Math.max(1, com.cybersicilian.exile_core.pottery.KilnRecipes.metal(m.level(), sample).getCount());
                need = (ingots + per - 1) / per;
            }
            if (have < need) continue;
            ItemStack out = ItemStack.EMPTY;
            for (int i = 0; i < h.getSlots() && need > 0; i++) {
                if (!fits(m.level(), pick, h.getStackInSlot(i))) continue;
                if (!out.isEmpty() && !ItemStack.isSameItemSameComponents(out, h.getStackInSlot(i))) continue;
                ItemStack got = h.extractItem(i, need, false);
                need -= got.getCount();
                if (out.isEmpty()) out = got;
                else out.grow(got.getCount());
            }
            if (!out.isEmpty()) return new Taken(out, at);
        }
        return null;
    }

    private static boolean fits(Level level, Pick pick, ItemStack s) {
        return (pick.fromOre() ? oreMetal(level, s) : ingotMetal(s)).filter(pick.metal()::equals).isPresent();
    }

    // ---- the run: one tick of every job -----------------------------------------------------------------------

    static void tick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        List<SmithyJob> jobs = jobs(m);
        if (jobs.isEmpty()) return;
        boolean changed = false;
        for (SmithyJob j : List.copyOf(jobs)) {
            changed |= SmithyRun.step(m, level, j);
            if (j.job.finished()) {
                jobs.remove(j);
                changed = true;
            }
        }
        if (changed || level.getGameTime() % 20 == 0) save(m);
    }

    /** The arm struck the job's piece: a blow off the anvil stage, as a hand stroke takes time off a station's work. */
    static void struck(FormedMachine m) {
        for (SmithyJob j : jobs(m)) {
            if (j.at(SmithyJob.ANVIL) && j.made.isEmpty()) {
                j.job.stroke(1.0 / j.blows);
                return;
            }
        }
    }

    /**
     * The anvil finished a hub-laid piece ({@link WorkpieceBlockEntity#layForHub}): the part goes on with its job, the
     * metal left over back to a store (or onto the ground by the anvil). False when no hub there wants it, so the part
     * goes to the smith as by hand.
     */
    public static boolean caught(Level level, BlockPos hub, ItemStack made, ItemStack rest) {
        if (!(level.getBlockEntity(hub) instanceof FormedMachine m) || !TripHammerForge.ID.equals(m.definition())) return false;
        for (SmithyJob j : jobs(m)) {
            if (j.at(SmithyJob.ANVIL) && j.made.isEmpty()) {
                j.made = made.copy();
                j.piece = made.copy();
                if (!rest.isEmpty()) store(m, rest, TripHammerForge.anvil(m));
                save(m);
                return true;
            }
        }
        return false;
    }

    /** Puts {@code stack} in the room's first store with room, else pops it out at {@code at}. */
    static void store(FormedMachine m, ItemStack stack, BlockPos at) {
        ItemStack left = stack.copy();
        SmithyRoom room = room(m);
        for (BlockPos s : room.stores()) {
            IItemHandler h = room.handler(m.level(), s);
            if (h != null) left = net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(h, left, false);
            if (left.isEmpty()) return;
        }
        Block.popResource(m.level(), at, left);
    }

    /** Unformed: every piece the hub holds is set down by the shaft. */
    static void unforming(FormedMachine m) {
        for (SmithyJob j : jobs(m)) {
            if (!j.piece.isEmpty() && !j.at(SmithyJob.ANVIL)) Block.popResource(m.level(), m.controllerPos(), j.piece);
        }
        jobs(m).clear();
        m.data().remove(JOBS);
        JOBS_OF.remove(m);
        ROOM_OF.remove(m);
    }

    // ---- the board --------------------------------------------------------------------------------------------

    static List<StageBoard.Entry<SmithyJob>> entries(FormedMachine m) {
        return jobs(m).stream().map(j -> new StageBoard.Entry<>(j, j.job)).toList();
    }

    static List<MachinePanel.Job> board(FormedMachine m) {
        return HubBoard.jobs(entries(m), LOOKUPS);
    }

    static MachinePanel.Gauge gauge(FormedMachine m) {
        return HubBoard.gauge(entries(m));
    }

    /** The state band's line while a job is stopped: its why, pointing at where it stands. */
    static Optional<MachinePanel.State> stopped(FormedMachine m) {
        StageBoard.Row<SmithyJob> row = HubBoard.firstStopped(entries(m));
        if (row == null) return Optional.empty();
        return Optional.of(MachinePanel.State.of(MachinePanel.Kind.STARVED, HubBoard.why(row)).pointing(row.key().from, product(row.key())));
    }

    static ItemStack product(SmithyJob j) {
        if (!j.made.isEmpty()) return j.made.copyWithCount(1);
        return ForgeTable.part(j.part).flatMap(p -> ForgeTable.metal(j.metal).map(metal -> TinkersParts.part(p.result(), metal.material())))
                .orElse(ItemStack.EMPTY);
    }

    /** A chip's icon: the piece while it is carried, the station's block at work, the part when it waits to be seated. */
    static ItemStack icon(SmithyJob j, StageBoard.Chip c) {
        return switch (c.kind()) {
            case CARRY -> j.piece.isEmpty() ? product(j) : j.piece.copyWithCount(1);
            case COLLECT -> product(j);
            case WORK -> switch (c.what()) {
                case SmithyJob.BLOOMERY -> new ItemStack(Items.BLAST_FURNACE);
                case SmithyJob.HEARTH -> new ItemStack(Items.CAMPFIRE);
                case SmithyJob.ANVIL -> new ItemStack(Items.ANVIL);
                case SmithyJob.QUENCH -> new ItemStack(Items.WATER_BUCKET);
                default -> product(j);
            };
        };
    }

    /** The smith who picked the job, if on line and in the room. */
    @Nullable
    static ServerPlayer smith(FormedMachine m, SmithyJob j) {
        if (j.smith == null || m.level().getServer() == null) return null;
        ServerPlayer p = m.level().getServer().getPlayerList().getPlayer(j.smith);
        return p != null && p.level() == m.level() && p.blockPosition().closerThan(m.controllerPos(), ROOM_XZ + 4) ? p : null;
    }

    /** Whether a smith stands within the arm's reach of the anvil. */
    static boolean smithAtAnvil(FormedMachine m) {
        BlockPos a = TripHammerForge.anvil(m);
        return m.level().getNearestPlayer(a.getX() + 0.5, a.getY() + 0.5, a.getZ() + 0.5, TripHammerForge.SMITH_REACH,
                EntitySelector.NO_SPECTATORS) != null;
    }

    /** The way the piece lies on the anvil: across the smith's view, as {@code ForgeEvents.lay} sets it. */
    static Direction facing(FormedMachine m) {
        BlockPos d = TripHammerForge.turned(0, 1, m.rotation());
        return Direction.fromDelta(d.getX(), 0, d.getZ()) == null ? Direction.EAST
                : Direction.fromDelta(d.getX(), 0, d.getZ()).getClockWise();
    }

    /** Remaining best blows on a piece under way. */
    static int blowsLeft(ItemStack piece) {
        Work work = piece.get(Forge.WORK.get());
        return work == null ? 1 : blowsLeft(work.draw());
    }

    @Nullable
    static WorkpieceBlockEntity anvilPiece(FormedMachine m) {
        return m.level().getBlockEntity(TripHammerForge.anvil(m)) instanceof WorkpieceBlockEntity w ? w : null;
    }

    @Nullable
    static AssemblyBlockEntity bench(FormedMachine m) {
        BlockPos at = room(m).bench();
        return at != null && m.level().getBlockEntity(at) instanceof AssemblyBlockEntity b ? b : null;
    }
}
