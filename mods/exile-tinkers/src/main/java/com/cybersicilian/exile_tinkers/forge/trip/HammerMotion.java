package com.cybersicilian.exile_tinkers.forge.trip;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.ForgeTable;
import com.cybersicilian.exile_tinkers.forge.Heat;
import com.cybersicilian.exile_tinkers.forge.WorkpieceBlock;
import com.cybersicilian.exile_tinkers.forge.WorkpieceBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * The anvil owns its pixels. The cam owns its phase. Neither proves that a blow
 * landed. Publish only the point chosen by the smith or cam after blow returns.
 */
public final class HammerMotion {
    private HammerMotion() {}

    /** A loose anvil can serve more than one forge. Don't guess which one. */
    public static @Nullable FormedMachine owner(Level level, BlockPos seat, @Nullable BlockPos hub) {
        FormedMachine found = null;
        for (var side : Direction.Plane.HORIZONTAL) {
            var p = seat.relative(side);
            if ((hub != null && !p.equals(hub)) || !level.isLoaded(p)) continue;
            if (level.getBlockEntity(p) instanceof FormedMachine m && TripHammerForge.ID.equals(m.definition())
                    && TripHammerForge.anvil(m).equals(seat)) {
                if (found != null) return null;
                found = m;
            }
        }
        return found;
    }

    public static void impact(@Nullable FormedMachine m, ItemStack stock, WorkpieceBlockEntity.Strike result,
                              int x, int y, Direction facing, boolean cam) {
        if (m == null || result == WorkpieceBlockEntity.Strike.NONE || stock.isEmpty()
                || x < 0 || x >= PixelMask.SIZE || y < 0 || y >= PixelMask.SIZE) return;
        var seat = TripHammerForge.anvil(m);
        String event = (cam ? "hammer_" : "hand_") + (result == WorkpieceBlockEntity.Strike.DONE ? "done" : "strike");
        MachineActivity.emit(m, event, WorkpieceBlockEntity.STRIKE_TICKS, seat, seat, stock,
                stock.getCount(), y * PixelMask.SIZE + x, facing.get2DDataValue());
        if (!cam) {
            sample(m, TripHammerForge.speed(m));
            m.changed();
        }
    }

    public static void product(@Nullable FormedMachine m, ItemStack part, boolean caught) {
        if (m == null || part.isEmpty()) return;
        MachineActivity.emit(m, "forge_product", 12, TripHammerForge.anvil(m), null, part, part.getCount(), -1, caught ? 1 : 0);
    }

    static void transferred(FormedMachine m, String dest, BlockPos from, BlockPos to, ItemStack item, int moved, long heat) {
        if (moved > 0) MachineActivity.emit(m, "forge_" + dest, 10, from, to, item, moved, -1, heat);
    }

    static void heat(FormedMachine m, BlockPos at, ItemStack stock, double temperature) {
        MachineActivity.emit(m, "forge_heat", TripHammerForge.HEAT_STEP, null, at, stock, stock.getCount(),
                -1, Math.round(temperature));
        m.changed();
    }

    private static void item(CompoundTag display, ItemStack stock, long now) {
        display.putString("item", BuiltInRegistries.ITEM.getKey(stock.getItem()).toString());
        display.putInt("count", stock.getCount());
        display.putInt("heat", (int) Math.round(Heat.of(stock, now)));
    }

    static boolean sample(FormedMachine m, float speed) {
        var state = new CompoundTag();
        var level = m.level();
        long now = level.getGameTime();
        var anvil = TripHammerForge.anvil(m);
        state.putLong("anvil", MachineActivity.local(m, anvil).asLong());
        state.putLong("drive", MachineActivity.local(m, TripHammerForge.drive(m)).asLong());
        state.putLong("hearth", MachineActivity.local(m, TripHammerForge.hearthPos(m)).asLong());
        state.putFloat("rpm", speed);
        var fire = TripHammerForge.hearth(m);
        state.putInt("fire", (int) fire.celsius());
        state.putBoolean("bellows", fire == HeatLevel.HOT);
        var loads = new ListTag();
        for (var job : SmithyHub.jobs(m)) {
            if (!job.at(SmithyJob.HEARTH) || job.piece.isEmpty()) continue;
            var load = new CompoundTag();
            item(load, job.piece, now);
            loads.add(load);
        }
        if (!loads.isEmpty()) state.put("heating", loads);
        boolean loaded = level.isLoaded(anvil);
        var piece = loaded ? SmithyHub.anvilPiece(m) : null;
        ItemStack metal = piece == null ? ItemStack.EMPTY : piece.piece();
        String stop = null;
        if (piece == null || metal.isEmpty()) {
            stop = loaded ? "empty" : "unloaded";
        } else {
            item(state, metal, now);
            state.putInt("smith_facing", WorkpieceBlock.smithFacing(piece.getBlockState()).get2DDataValue());
            var work = metal.get(Forge.WORK.get());
            var kind = ForgeTable.metalFor(metal);
            if (work != null) {
                state.putString("die", work.part().toString());
                state.putString("material", work.material());
                state.putString("result", work.result().toString());
                state.putInt("blows", work.draw().blows());
            }
            if (work == null || kind.isEmpty()) stop = "select";
            else if (!TripHammerForge.workable(metal, kind.get(), now)) stop = "cold";
            else if (work.draw().done() && work.slag().equals(PixelMask.EMPTY)) stop = "finished";
            else if (!SmithyHub.smithAtAnvil(m)) stop = "no_smith";
        }
        if (stop != null) state.putString("piece", stop);
        state.putString("status", !MachineSettings.running(m) ? "held" : speed <= 0 ? "drive"
                : stop == null ? "ready" : stop);
        return MachineActivity.sample(m, state);
    }
}
