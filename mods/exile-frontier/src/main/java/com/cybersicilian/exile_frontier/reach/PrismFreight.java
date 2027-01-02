package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import static com.cybersicilian.exile_frontier.reach.ReachWorks.*;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.*;

/** A route holds addresses, never block entities. Validate both ends and the window on every departure. */
final class PrismFreight {
    static final int COST = 10_000;
    private PrismFreight() {}

    static boolean survey(ServerPlayer player, FormedMasterBlockEntity veil, CompoundTag pending,
                          FormedMasterBlockEntity target, GlobalPos pos, Direction face) {
        var routes = state(veil).getList("routes", Tag.TAG_COMPOUND);
        if (routes.size() >= VEIL.tier(veil)) {
            tell(player, "Fit another prism socket for a free aperture.");
            return false;
        }
        var level = player.serverLevel();
        if (target != null && target.definition().equals(RiftStabilizer.ID) && !pending.contains("from")) {
            if (!owned(player, target) || level.dimension() != Level.OVERWORLD || !open(target, level)) {
                tell(player, "Choose a charged Overworld Rift Stabilizer with a stable window.");
                return false;
            }
            String key = pending.contains("gate") ? "second_gate" : "gate";
            locate(pending, key, at(target));
            tell(player, "Window selected. Choose a second window or the source barrel or tank.");
            return false;
        }
        if (target != null || face == null) return false;
        boolean barrel = level.getBlockEntity(pos.pos()) instanceof BarrelBlockEntity;
        if (!barrel && tank(level, pos, face) == null) {
            tell(player, "Choose a barrel or a fluid port.");
            return false;
        }
        if (!pending.contains("from")) {
            locate(pending, "from", pos);
            pending.putString("in", face.getName());
            pending.putBoolean("fluid", !barrel);
            tell(player, "Choose the destination. Keep the Prismium ingot in hand.");
            return false;
        }
        var from = location(pending, "from");
        if (from == null || from.equals(pos) || barrel == pending.getBoolean("fluid")) {
            tell(player, "Choose a different destination of the same kind.");
            return false;
        }
        var route = pending.copy();
        route.remove("tool");
        route.remove("id");
        route.remove("at");
        locate(route, "to", pos);
        route.putString("out", face.getName());
        if (!ready(player.server.getLevel(from.dimension()), from) || !connected(player.server, route, from, pos)) {
            tell(player, "Check the source and the charged window to that Reach.");
            return false;
        }
        for (int i = 0; i < routes.size(); i++) {
            var existing = routes.getCompound(i);
            if (from.equals(location(existing, "from")) || pos.equals(location(existing, "from"))
                    || from.equals(location(existing, "to"))) {
                tell(player, "That port already has a conflicting link.");
                return false;
            }
        }
        player.getMainHandItem().consume(1, player);
        routes.add(route);
        state(veil).put("routes", routes);
        veil.changed();
        return true;
    }

    private static boolean open(FormedMasterBlockEntity gate, ServerLevel level) {
        return gate.knownLayout().isPresent() && MachineSettings.running(gate)
                && BeamCharge.covers(gate, RiftStabilizer.CROSS_FE) && RiftStabilizer.rift(gate, level).isPresent();
    }

    private static Reach window(ServerLevel home, CompoundTag route, String key) {
        var pos = location(route, key);
        if (!ready(home, pos) || !pos.dimension().equals(Level.OVERWORLD)) return null;
        var gate = FormedParts.loadedMaster(home, pos.pos()).orElse(null);
        if (gate == null || !gate.definition().equals(RiftStabilizer.ID) || !open(gate, home)) return null;
        return RiftStabilizer.rift(gate, home).orElse(null);
    }

    private static boolean connected(MinecraftServer server, CompoundTag route, GlobalPos from, GlobalPos to) {
        if (from.dimension().equals(to.dimension())) return true;
        var first = window(server.overworld(), route, "gate");
        if (first == null) return false;
        var second = window(server.overworld(), route, "second_gate");
        var other = second == null ? Level.OVERWORLD : second.dimension;
        return from.dimension().equals(other) && to.dimension().equals(first.dimension)
                || to.dimension().equals(other) && from.dimension().equals(first.dimension);
    }


    private static IFluidHandler tank(ServerLevel level, GlobalPos pos, Direction side) {
        if (side == null || !ready(level, pos) || FormedParts.isFormed(level.getBlockState(pos.pos()))) return null;
        return level.getCapability(Capabilities.FluidHandler.BLOCK, pos.pos(), side);
    }

    static void run(FormedMasterBlockEntity veil, ServerLevel level) {
        var data = state(veil);
        var routes = data.getList("routes", Tag.TAG_COMPOUND);
        if (routes.isEmpty()) return;
        int count = 0;
        for (int i = 0; i < routes.size() && data.getInt("fe") >= COST; i++) {
            var route = routes.getCompound(i);
            var from = location(route, "from");
            var to = location(route, "to");
            if (from == null || to == null || from.equals(to)) continue;
            var source = level.getServer().getLevel(from.dimension());
            var sink = level.getServer().getLevel(to.dimension());
            if (!ready(source, from) || !ready(sink, to) || !connected(level.getServer(), route, from, to)) continue;
            boolean moved;
            if (route.getBoolean("fluid")) {
                var input = tank(source, from, Direction.byName(route.getString("in")));
                var output = tank(sink, to, Direction.byName(route.getString("out")));
                moved = input != null && output != null && moveFluid(input, output, route, level);
            } else {
                moved = source.getBlockEntity(from.pos()) instanceof BarrelBlockEntity input
                        && sink.getBlockEntity(to.pos()) instanceof BarrelBlockEntity output
                        && ReachBatches.ship(input, output);
            }
            if (!moved) continue;
            data.putInt("fe", data.getInt("fe") - COST);
            count++;
            veil.setChanged();
        }
        data.putString("status", count > 0 ? count + " shipments" : data.getInt("fe") < COST ? "Waiting for sunlight" : "Waiting for cargo or window");
    }

    static void recover(FormedMasterBlockEntity veil) {
        var routes = state(veil).getList("routes", Tag.TAG_COMPOUND);
        for (int i = 0; i < routes.size(); i++) {
            var route = routes.getCompound(i);
            if (route.contains("pending")) {
                var cargo = FluidStack.parseOptional(veil.level().registryAccess(), route.getCompound("pending"));
                if (!cargo.isEmpty()) FreightRecovery.save(veil, route);
            }
        }
    }

    private static boolean moveFluid(IFluidHandler input, IFluidHandler output, CompoundTag route, ServerLevel level) {
        if (input == output) return false;
        if (route.contains("pending")) {
            var cargo = FluidStack.parseOptional(level.registryAccess(), route.getCompound("pending"));
            if (cargo.isEmpty() || output.fill(cargo, SIMULATE) < cargo.getAmount()) return false;
            int moved = Math.clamp(output.fill(cargo, EXECUTE), 0, cargo.getAmount());
            if (moved == 0) return false;
            cargo.shrink(moved);
            if (cargo.isEmpty()) route.remove("pending");
            else route.put("pending", cargo.save(level.registryAccess()));
            return true;
        }
        var offered = input.drain(4_000, SIMULATE);
        if (offered.isEmpty() || output.fill(offered, SIMULATE) != offered.getAmount()) return false;
        var actual = input.drain(offered, EXECUTE);
        if (actual.isEmpty()) return false;
        int delivered = Math.clamp(output.fill(actual, EXECUTE), 0, actual.getAmount());
        if (delivered < actual.getAmount()) {
            var remainder = actual.copyWithAmount(actual.getAmount() - delivered);
            int restored = input.fill(remainder, EXECUTE);
            if (restored < remainder.getAmount()) {
                remainder.shrink(restored);
                route.put("pending", remainder.save(level.registryAccess()));
                return true;
            }
        }
        return delivered > 0;
    }
}
