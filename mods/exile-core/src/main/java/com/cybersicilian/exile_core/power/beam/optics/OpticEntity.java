package com.cybersicilian.exile_core.power.beam.optics;

import com.cybersicilian.exile.rules.power.OpticalPulse;
import com.cybersicilian.exile.rules.units.ResonanceUnit;
import com.cybersicilian.exile_core.compat.resonance.ResonanceStore;
import com.cybersicilian.exile_core.power.thaumic.LensSpell;
import com.cybersicilian.exile_core.keep.KeepsState;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

final class OpticEntity extends BlockEntity implements KeepsState, ResonanceStore {
    final Optics.Kind kind;
    private int outputs = bit(Direction.NORTH) | bit(Direction.SOUTH);
    Direction outlet = Direction.EAST;
    Direction priority = Direction.WEST;
    private int clear = 10, opaque = 10;
    private int tank, rate = 10;
    private long start, last = Long.MIN_VALUE;
    private boolean reset, refresh = true;
    private CompoundTag pages = new CompoundTag();
    private final EnumMap<Direction, LensSpell> spells = new EnumMap<>(Direction.class);
    private record ChargeKey(String route, Direction face, CompoundTag engraving) {}
    private final Map<ChargeKey, Charge> charges = new HashMap<>();

    static final class Charge {
        int units;
        long ready, used;
    }

    OpticEntity(BlockPos pos, BlockState state) {
        super(Optics.TYPE.get(), pos, state);
        kind = ((OpticBlock)state.getBlock()).kind;
    }

    private static int bit(Direction face) { return 1 << face.get3DDataValue(); }

    List<Direction> exits(Direction entry) {
        List<Direction> faces = new ArrayList<>();
        for (Direction face : Direction.values())
            if (face != entry && (outputs & bit(face)) != 0) faces.add(face);
        return faces;
    }

    private void marks() {
        var state = getBlockState();
        for (var face : Direction.values()) {
            boolean mark = switch (kind) {
                case LENS -> pages.contains(face.getName());
                case REFRACTOR -> (outputs & bit(face)) != 0;
                case COMBINER -> face == outlet;
                default -> false;
            };
            state = state.setValue(OpticBlock.MARKS[face.get3DDataValue()], mark);
        }
        if (state != getBlockState()) level.setBlock(worldPosition, state, Block.UPDATE_CLIENTS);
        refresh = false;
    }

    void tick() {
        if (refresh) marks();
        long now = level.getGameTime();
        if (kind == Optics.Kind.PULSER) {
            boolean signal = level.hasNeighborSignal(worldPosition);
            if (signal && !reset) start = now;
            reset = signal;
        }
        if (last < now - 1) light(false, false);
        if (kind == Optics.Kind.LENS && now % 200 == 0) {
            spells.clear();
            if (charges.values().removeIf(c -> c.units == 0 && c.ready <= now && now - c.used > 1200)) setChanged();
        }
    }

    boolean receive(long now) {
        if (last < now - 1) start = now;
        last = now;
        boolean closed = kind == Optics.Kind.PULSER && !OpticalPulse.clear(now - start, clear, opaque);
        light(!closed, closed);
        return !closed;
    }

    private void light(boolean lit, boolean closed) {
        var state = getBlockState();
        if (state.getValue(LIT) != lit || state.getValue(POWERED) != closed)
            level.setBlock(worldPosition, state.setValue(LIT, lit).setValue(POWERED, closed), Block.UPDATE_CLIENTS);
    }

    boolean inscribed(Direction face) { return pages.contains(face.getName()); }

    LensSpell spell(Direction face) {
        if (!inscribed(face) || !(level instanceof net.minecraft.server.level.ServerLevel server)) return null;
        var page = pages.getCompound(face.getName());
        if (!page.hasUUID("Author") || server.getPlayerByUUID(page.getUUID("Author")) == null) {
            spells.remove(face);
            return null;
        }
        return spells.computeIfAbsent(face, f -> LensSpell.load(server, page));
    }

    Charge charge(BeamRouter.Route route, Direction face, long now) {
        var key = new ChargeKey(route.identity(), face, pages.getCompound(face.getName()).copy());
        if (!charges.containsKey(key) && charges.size() >= 128) return null;
        var charge = charges.computeIfAbsent(key, r -> new Charge());
        charge.used = now;
        return charge;
    }

    void use(ServerPlayer player, Direction face) {
        boolean reverse = player.isShiftKeyDown();
        int delta = reverse ? -1 : 1;
        Component message;
        switch (kind) {
            case REFRACTOR -> {
                int next = outputs ^ bit(face);
                if (Integer.bitCount(next) <= 3 && Integer.bitCount(next) >= 1) outputs = next;
                List<String> selected = new ArrayList<>();
                for (Direction side : Direction.values()) if ((outputs & bit(side)) != 0) selected.add(side.getName());
                message = Component.translatable("exile_core.optics.outputs", String.join(" · ", selected));
            }
            case COMBINER -> {
                if (reverse && face != outlet) priority = face;
                if (!reverse) {
                    if (face == priority) priority = outlet;
                    outlet = face;
                }
                message = Component.translatable("exile_core.optics.ports", outlet.getName(), priority.getName());
            }
            case PULSER -> {
                int step = face.getAxis().isVertical() ? 1 : 10;
                if (face == Direction.UP || face == Direction.NORTH || face == Direction.SOUTH)
                    clear = OpticalPulse.duration(clear + delta * step);
                else opaque = OpticalPulse.duration(opaque + delta * step);
                start = level.getGameTime();
                message = Component.translatable("exile_core.optics.clock", clear, opaque);
            }
            case INJECTOR -> {
                rate = Math.clamp(rate + delta * (face.getAxis().isVertical() ? 1 : 10), 1, 100);
                message = Component.translatable("exile_core.optics.feed", tank, capacity(), rate);
            }
            case LENS -> message = LensBench.label(pages, face);
            default -> throw new IllegalStateException(kind.id);
        }
        marks();
        setChanged();
        player.displayClientMessage(message, true);
    }

    @Override public ResonanceUnit unit() { return ResonanceUnit.LIQUID; }
    @Override public long stored() { return tank; }
    @Override public long capacity() { return 4000; }
    @Override public long maxOut() { return 0; }
    @Override public void add(long amount) {
        tank = (int)Math.clamp(tank + amount, 0, capacity());
        setChanged();
    }

    int reserve() {
        int amount = Math.min(rate, tank);
        if (amount > 0) add(-amount);
        return amount;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        switch (kind) {
            case LENS -> {
                tag.put("Faces", pages.copy());
                var list = new ListTag();
                charges.forEach((key, charge) -> {
                    var saved = new CompoundTag();
                    saved.putString("Route", key.route());
                    saved.putInt("Face", key.face().get3DDataValue());
                    saved.put("Engraving", key.engraving().copy());
                    saved.putInt("Units", charge.units);
                    saved.putLong("Ready", charge.ready);
                    saved.putLong("Used", charge.used);
                    list.add(saved);
                });
                tag.put("Charges", list);
            }
            case PULSER -> {
                tag.putInt("Clear", clear);
                tag.putInt("Opaque", opaque);
            }
            case COMBINER -> {
                tag.putInt("Output", outlet.get3DDataValue());
                tag.putInt("Priority", priority.get3DDataValue());
            }
            case REFRACTOR -> tag.putInt("Outputs", outputs);
            case INJECTOR -> {
                tag.putInt("Tank", tank);
                tag.putInt("Rate", rate);
            }
        }
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        refresh = true;
        switch (kind) {
            case LENS -> {
                pages = tag.getCompound("Faces").copy();
                spells.clear();
                charges.clear();
                var list = tag.getList("Charges", Tag.TAG_COMPOUND);
                for (int i = 0; i < list.size(); i++) {
                    var saved = list.getCompound(i);
                    if (!saved.contains("Route", Tag.TAG_STRING) || !saved.contains("Engraving", Tag.TAG_COMPOUND)) continue;
                    int face = saved.getInt("Face");
                    if (face < 0 || face >= Direction.values().length) continue;
                    var key = new ChargeKey(saved.getString("Route"), Direction.from3DDataValue(face), saved.getCompound("Engraving").copy());
                    var charge = new Charge();
                    charge.units = Math.max(0, saved.getInt("Units"));
                    charge.ready = saved.getLong("Ready");
                    charge.used = saved.getLong("Used");
                    charges.put(key, charge);
                }
            }
            case PULSER -> {
                if (tag.contains("Clear")) clear = OpticalPulse.duration(tag.getInt("Clear"));
                if (tag.contains("Opaque")) opaque = OpticalPulse.duration(tag.getInt("Opaque"));
            }
            case COMBINER -> {
                if (tag.contains("Output")) outlet = Direction.from3DDataValue(tag.getInt("Output"));
                if (tag.contains("Priority")) priority = Direction.from3DDataValue(tag.getInt("Priority"));
                if (priority == outlet) priority = outlet.getOpposite();
            }
            case REFRACTOR -> {
                int mask = tag.getInt("Outputs") & 63;
                if (tag.contains("Outputs") && Integer.bitCount(mask) >= 1 && Integer.bitCount(mask) <= 3) outputs = mask;
            }
            case INJECTOR -> {
                tank = Math.clamp(tag.getInt("Tank"), 0, (int)capacity());
                if (tag.contains("Rate")) rate = Math.clamp(tag.getInt("Rate"), 1, 100);
            }
        }
    }
}
