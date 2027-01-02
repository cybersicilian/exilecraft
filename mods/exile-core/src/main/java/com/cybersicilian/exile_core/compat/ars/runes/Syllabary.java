package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.units.ResonanceUnit;
import com.cybersicilian.exile_core.compat.resonance.ResonanceStore;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A binding refers to live sockets. Only the drawing, identity, layout and upkeep survive a save. */
@com.cybersicilian.exile_core.keep.KeepsState.Exempt("The platform's binding and reserve belong to this location.")
final class Syllabary extends BlockEntity implements ResonanceStore {
    static final int SIZE = 32, BYTES = 128;
    static final String KEY = "Syllabary";
    static final int CAPACITY = 4000;
    UUID owner, revision;
    byte[] pixels = new byte[BYTES];
    int tier, charge, debt, ink;
    private String layout = "";
    private final UUID instance = UUID.randomUUID();
    private int epoch;
    private boolean running;
    private long lastCheck = Long.MIN_VALUE;
    private String fault;

    Syllabary(BlockPos at, BlockState state) {
        super(Runes.DESK_TYPE.get(), at, state);
    }

    UUID editVersion() { return revision == null ? instance : revision; }
    int radius() { return 16 << tier; }
    int rate() { return 1 << tier; }
    Direction forward() { return getBlockState().getValue(SyllabaryBlock.FACING); }
    BlockPos center() { return worldPosition.relative(forward(), 3).above(); }

    static int price(byte[] image) {
        int count = 0;
        for (byte value : image) count += Integer.bitCount(value & 255);
        return count == 0 ? 0 : 1 + (count + 63) / 64;
    }

    static boolean pixel(byte[] image, int i) {
        return (image[i >> 3] & (1 << (i & 7))) != 0;
    }

    static CompoundTag sign(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(KEY);
    }

    ItemStack copy() {
        var sheet = new ItemStack(Runes.SIGN.get());
        var ref = new CompoundTag();
        ref.putUUID("Revision", revision);
        ref.putLong("Desk", worldPosition.asLong());
        ref.putString("World", level.dimension().location().toString());
        ref.putByteArray("Drawing", pixels);
        CustomData.update(DataComponents.CUSTOM_DATA, sheet, tag -> tag.put(KEY, ref));
        return sheet;
    }

    static Syllabary source(ServerLevel world, RuneEntity rune) {
        var ref = sign(rune.parchment);
        if (!ref.hasUUID("Revision") || !world.dimension().location().toString().equals(ref.getString("World"))) return null;
        var pos = BlockPos.of(ref.getLong("Desk"));
        if (!world.hasChunkAt(pos) || !(world.getBlockEntity(pos) instanceof Syllabary desk)) return null;
        return !desk.isRemoved() && ref.getUUID("Revision").equals(desk.revision) && Objects.equals(rune.owner, desk.owner)
            && Arrays.equals(ref.getByteArray("Drawing"), desk.pixels)
            && pos.distSqr(rune.getBlockPos()) <= desk.radius() * desk.radius() ? desk : null;
    }

    record Route(RuneEntity entry, RuneEntity exit, String layout, String problem) {
        static Route invalid(String problem) { return new Route(null, null, "", problem); }
    }

    private Route scan(ServerLevel world, boolean powered, Set<BlockPos> visiting, int[] budget) {
        if (!visiting.add(worldPosition)) return Route.invalid("Circular binding");
        try {
            return inspect(world, powered, visiting, budget);
        } finally {
            visiting.remove(worldPosition);
        }
    }

    private Route inspect(ServerLevel world, boolean powered, Set<BlockPos> visiting, int[] budget) {
        var nodes = new LinkedHashMap<BlockPos, RuneEntity>();
        var signature = new StringBuilder();
        var origin = center();
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            BlockPos at = origin.offset(x, 0, z);
            if (!world.hasChunkAt(at)) return Route.invalid("Platform unloaded");
            if (Math.abs(x) == 3 || Math.abs(z) == 3) {
                if (!at.below().equals(worldPosition) && !world.getBlockState(at.below()).is(Blocks.POLISHED_BLACKSTONE))
                    return Route.invalid("Complete the polished blackstone frame");
                continue;
            }
            if (RuneGround.site(world, at, false) != com.cybersicilian.exile.rules.spellcraft.RuneFootprint.Issue.CLEAR)
                return Route.invalid("Clear the 5 × 5 floor");
            if (world.getBlockEntity(at) instanceof RuneEntity rune) {
                if (!Objects.equals(owner, rune.owner) || rune.circuit.mark() == Mark.BLANK)
                    return Route.invalid("Use your own inscribed Runes");
                if (--budget[0] < 0) return Route.invalid("Circuit exceeds 96 steps");
                nodes.put(at, rune);
                signature.append(x).append(',').append(z).append(':').append(rune.circuit.mark())
                    .append('/').append(rune.face).append('/').append(rune.parchment.save(world.registryAccess())).append(';');
            }
        }
        var incoming = new HashSet<BlockPos>();
        RuneEntity exit = null;
        for (var rune : nodes.values()) {
            var mark = rune.circuit.mark();
            int ports = Circuit.ports(mark, rune.face);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if ((ports & Circuit.bit(d)) == 0) continue;
                var next = rune.getBlockPos().relative(d);
                if (nodes.containsKey(next)) {
                    var target = nodes.get(next);
                    if (target.circuit.mark() == Mark.JOIN && d.getAxis() == target.face.getAxis())
                        return Route.invalid("Feed the Join from both sides");
                    incoming.add(next);
                }
                else if (mark == Mark.JOIN && exit == null && !(world.getBlockEntity(next) instanceof RuneEntity)) exit = rune;
                else return Route.invalid("Connect every arrow to one Join");
            }
        }
        if (exit != null) {
            var join = exit;
            if (!nodes.values().stream().anyMatch(r -> r.getBlockPos().relative(r.face).equals(join.getBlockPos())
                        && r.face == join.face.getClockWise())
                || !nodes.values().stream().anyMatch(r -> r.getBlockPos().relative(r.face).equals(join.getBlockPos())
                        && r.face == join.face.getCounterClockWise())) return Route.invalid("Feed the Join from both sides");
        }
        var roots = nodes.values().stream().filter(r -> !incoming.contains(r.getBlockPos())).toList();
        if (roots.size() != 1 || roots.getFirst().circuit.mark() != Mark.FORK || exit == null)
            return Route.invalid("Build one Fork → Join circle");
        var entry = roots.getFirst();
        if (!entry.circuit.closed(world) || !entry.clearSite()) return Route.invalid("Clear the circle and its supports");
        var reachable = new HashSet<BlockPos>();
        var queue = new ArrayDeque<RuneEntity>();
        queue.add(entry);
        while (!queue.isEmpty()) {
            RuneEntity rune = queue.remove();
            if (!reachable.add(rune.getBlockPos())) continue;
            if (powered && !rune.live()) return Route.invalid("Dormant Rune at " + rune.getBlockPos().toShortString());
            if (rune.circuit.mark() == Mark.SYLLABLE) {
                Syllabary nested = source(world, rune);
                if (nested == null) return Route.invalid("Check binding or range at " + rune.getBlockPos().toShortString());
                var inner = nested.scan(world, powered, visiting, budget);
                if (inner.problem != null) return inner;
                if (!inner.layout.equals(nested.layout)) return Route.invalid("Inner circle changed");
                if (powered && !nested.running) return Route.invalid("Unpowered desk at " + nested.worldPosition.toShortString());
            }
            int ports = Circuit.ports(rune.circuit.mark(), rune.face);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if ((ports & Circuit.bit(d)) == 0) continue;
                var dest = nodes.get(rune.getBlockPos().relative(d));
                if (dest != null) queue.add(dest);
            }
        }
        if (reachable.size() != nodes.size()) return Route.invalid("Connect all Runes to the Fork");
        return new Route(entry, exit, UUID.nameUUIDFromBytes(signature.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString(), null);
    }

    Route route(ServerLevel world, boolean powered) {
        var result = scan(world, powered, new HashSet<>(), new int[]{96});
        if (powered && result.problem == null) {
            if (!layout.equals(result.layout)) return Route.invalid("Circle changed");
            if (!running) return Route.invalid("Supply Resonance at " + worldPosition.toShortString());
        }
        return result;
    }

    record Binding(boolean canBind, boolean changed, String status) {}

    Binding binding(ServerLevel world) {
        var route = route(world, false);
        if (route.problem != null) return new Binding(false, false, route.problem);
        if (revision == null) return new Binding(true, false, "Ready to encode");
        if (!layout.equals(route.layout)) return new Binding(true, true, "Circle changed");
        var live = route(world, true);
        return new Binding(true, false, live.problem == null ? "Active" : live.problem);
    }

    String status(ServerLevel world) { return binding(world).status(); }

    boolean encode(ServerLevel world, byte[] image) {
        if (image.length != BYTES || owner == null) return false;
        int cost = price(image);
        if (cost == 0 || cost > ink) return false;
        var route = route(world, false);
        if (route.problem != null) return false;
        if (Arrays.equals(pixels, image) && layout.equals(route.layout)) return false;
        ink -= cost;
        pixels = image.clone();
        layout = route.layout;
        revision = UUID.randomUUID();
        running = false;
        epoch++;
        lastCheck = Long.MIN_VALUE;
        setChanged();
        return true;
    }

    void tick(ServerLevel world) {
        if (revision == null) return;
        if (lastCheck == Long.MIN_VALUE || world.getGameTime() - lastCheck >= 10) {
            var route = route(world, false);
            fault = route.problem != null ? route.problem : layout.equals(route.layout) ? null : "Circle changed";
            lastCheck = world.getGameTime();
        }
        boolean next = fault == null && charge > 0;
        if (next) {
            debt += rate();
            if (debt >= 200) {
                debt -= 200;
                charge--;
            }
            world.blockEntityChanged(worldPosition);
        }
        if (next != running) {
            running = next;
            epoch++;
        }
    }

    int epoch() { return epoch; }
    boolean running() { return running; }
    @Override public ResonanceUnit unit() { return ResonanceUnit.LIQUID; }
    @Override public long stored() { return charge; }
    @Override public long capacity() { return CAPACITY; }
    @Override public long maxOut() { return charge; }
    @Override public long maxIn() { return CAPACITY - charge; }
    @Override public void add(long delta) {
        charge = (int)Math.clamp(charge + delta, 0, CAPACITY);
        if (charge == 0 && running) {
            running = false;
            epoch++;
        }
        setChanged();
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        if (owner != null) tag.putUUID("Owner", owner);
        if (revision != null) tag.putUUID("Revision", revision);
        tag.putByteArray("Drawing", pixels);
        tag.putString("Layout", layout);
        tag.putInt("Tier", tier);
        tag.putInt("Resonance", charge);
        tag.putInt("Debt", debt);
        tag.putInt("Ink", ink);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        pixels = tag.getByteArray("Drawing");
        if (pixels.length != BYTES) pixels = new byte[BYTES];
        revision = tag.hasUUID("Revision") && price(pixels) > 0 ? tag.getUUID("Revision") : null;
        layout = tag.getString("Layout");
        tier = Math.clamp(tag.getInt("Tier"), 0, 2);
        charge = Math.clamp(tag.getInt("Resonance"), 0, CAPACITY);
        debt = Math.clamp(tag.getInt("Debt"), 0, 199);
        ink = Math.clamp(tag.getInt("Ink"), 0, 64);
        running = false;
        epoch++;
        lastCheck = Long.MIN_VALUE;
    }
}
