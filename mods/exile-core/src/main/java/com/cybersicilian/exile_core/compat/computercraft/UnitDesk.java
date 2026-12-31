package com.cybersicilian.exile_core.compat.computercraft;

import com.cybersicilian.exile_core.automata.Automata;
import com.cybersicilian.exile_core.automata.CellSlot;
import com.cybersicilian.exile_core.automata.RouteRemote;
import com.cybersicilian.exile_core.automata.WorkOrders;
import com.cybersicilian.exile_core.automata.WorkOrders.Channel;
import com.cybersicilian.exile_core.automata.WorkOrders.Fleet;
import com.cybersicilian.exile_core.combat.Warband;
import dan200.computercraft.api.lua.IComputerSystem;
import dan200.computercraft.api.lua.ILuaAPI;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.shared.computer.blocks.AbstractComputerBlockEntity;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/** Server half of exile.orders. Lua can name a nearby worker but never supplies a player,
 * entity id, dimension or arbitrary coordinates. Keep a live binding, never retarget by name. */
public final class UnitDesk implements ILuaAPI {
    private static final int RANGE = 16;
    private final IComputerSystem system;
    private final Map<String, Binding> bindings = new ConcurrentHashMap<>();
    private record Binding(UUID owner, WeakReference<BlockEntity> computer, WeakReference<Object> unit,
                           Channel channel) {}

    UnitDesk(IComputerSystem system) { this.system = system; }

    @Override public String[] getNames() { return new String[]{"exileUnits"}; }
    @Override public void shutdown() { bindings.clear(); }

    private static Map<String, Object> error(String code) { return Map.of("error", code); }

    private BlockEntity terminal(ServerPlayer player) {
        ServerLevel level = system.getLevel();
        BlockPos at = system.getPosition();
        if (player == null || player.level() != level || !TurtleLinks.access(player, level, at)
                || !(level.getBlockEntity(at) instanceof AbstractComputerBlockEntity computer)
                || computer.getComputerID() != system.getID()) return null;
        var running = computer.getServerComputer();
        return running != null && running.isOn() ? computer : null;
    }

    private static boolean eligible(ServerPlayer player, Mob mob, Channel channel) {
        if (!mob.isAlive() || mob.level() != player.level()) return false;
        if (mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null
                && !player.getUUID().equals(pet.getOwnerUUID())) return false;
        return switch (channel) {
            case MOVEMENT -> mob.getType().is(Warband.MEMBERS) && mob instanceof OwnableEntity soldier
                    && player.getUUID().equals(soldier.getOwnerUUID());
            case DUTY -> Automata.duty(mob).isPresent() && !Automata.cell(mob).isEmpty()
                    && CellSlot.operates(mob, player);
            default -> false;
        };
    }

    private static boolean access(ServerPlayer player, BlockEntity computer, Object unit, Channel channel) {
        var level = player.serverLevel();
        var at = computer.getBlockPos();
        if (unit instanceof Mob mob) {
            return eligible(player, mob, channel) && mob.distanceToSqr(at.getCenter()) <= RANGE * RANGE
                    && TurtleLinks.access(player, level, mob.blockPosition());
        }
        return unit instanceof BlockEntity port && unit instanceof Fleet && port.getLevel() == level
                && !port.isRemoved() && at.distManhattan(port.getBlockPos()) == 1
                && TurtleLinks.access(player, level, port.getBlockPos())
                && level.getBlockEntity(port.getBlockPos()) == port;
    }

    private static boolean coordinate(double value) {
        return Math.abs(value) < 30_000_000 && value == Math.floor(value);
    }

    /** Unlike work permits, steering requires the pilot at the keyboard with the actual remote. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> route(String expected, String action, double x, double z) {
        var level = system.getLevel();
        var player = CcPrograms.editor(level.getServer(), system.getID());
        var computer = terminal(player);
        if (computer == null || !player.blockPosition().closerThan(computer.getBlockPos(), 8)) return error("denied");
        var hand = player.getMainHandItem();
        if (!(hand.getItem() instanceof RouteRemote)) hand = player.getOffhandItem();
        if (!(hand.getItem() instanceof RouteRemote remote)) return error("missing");
        if (action.equals("move") || action.equals("waypoint")) {
            if (!coordinate(x) || !coordinate(z)) return error("invalid");
            BlockPos to = new BlockPos((int) x, player.getBlockY(), (int) z);
            if (!TurtleLinks.access(player, level, to)) return error("denied");
        } else if (!action.equals("bind") && !action.equals("status")) return error("unsupported");
        return remote.exile$route(player, hand, expected, action, (int) x, (int) z);
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> bind(String kind, String selector) {
        Channel channel = switch (kind) {
            case "golem" -> Channel.DUTY;
            case "clayfolk" -> Channel.MOVEMENT;
            case "construction" -> Channel.CONSTRUCTION;
            case "logistics" -> Channel.LOGISTICS;
            default -> null;
        };
        if (channel == null || selector.length() > 64) return error("invalid");
        var level = system.getLevel();
        var player = CcPrograms.editor(level.getServer(), system.getID());
        var computer = terminal(player);
        if (computer == null || !player.blockPosition().closerThan(computer.getBlockPos(), 8)) return error("denied");
        var at = computer.getBlockPos();
        Object unit;
        if (channel == Channel.DUTY || channel == Channel.MOVEMENT) {
            var matches = level.getEntitiesOfClass(Mob.class, new AABB(at).inflate(RANGE),
                    mob -> (selector.isEmpty() || mob.hasCustomName() && selector.equals(mob.getName().getString()))
                            && access(player, computer, mob, channel));
            if (matches.size() != 1) return error(matches.isEmpty() ? "missing" : "ambiguous");
            unit = matches.getFirst();
        } else {
            Direction side = Direction.byName(selector);
            if (side == null) return error("invalid");
            BlockPos pos = at.relative(side);
            if (!TurtleLinks.access(player, level, pos)) return error("denied");
            unit = level.getBlockEntity(pos);
            if (!access(player, computer, unit, channel)) return error("missing");
        }
        bindings.values().removeIf(b -> b.unit.get() == null || b.computer.get() != computer);
        for (var entry : bindings.entrySet()) {
            var b = entry.getValue();
            if (b.unit.get() == unit && b.channel == channel && b.owner.equals(player.getUUID()))
                return Map.of("key", entry.getKey());
        }
        if (bindings.size() >= 64) return error("busy");
        String key = UUID.randomUUID().toString();
        bindings.put(key, new Binding(player.getUUID(), new WeakReference<>(computer), new WeakReference<>(unit), channel));
        return Map.of("key", key);
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> order(String key, String action, double seconds) {
        if (key.length() != 36) return error("invalid");
        Binding binding = bindings.get(key);
        if (binding == null) return error("missing");
        var level = system.getLevel();
        var player = level.getServer().getPlayerList().getPlayer(binding.owner);
        var computer = terminal(player);
        var unit = binding.unit.get();
        Channel channel = binding.channel;
        if (computer == null || computer != binding.computer.get() || !access(player, computer, unit, channel)) {
            bindings.remove(key);
            return error("denied");
        }
        long now = level.getGameTime();
        if (!action.equals("status")) {
            if (action.equals("resume")) seconds = 0;
            else if (!action.equals("hold")) return error("unsupported");
            else if (!(seconds >= 1 && seconds <= 60 && seconds == Math.floor(seconds))) return error("invalid");
            if (!WorkOrders.set(unit, channel, binding.owner, now, (int) seconds)) return error("busy");
        }
        var result = new HashMap<String, Object>();
        int left = WorkOrders.remaining(unit, channel, now);
        result.put("held", left > 0);
        result.put("remaining", left / 20.0);
        if (unit instanceof Fleet port) result.put("docked", port.exile$docked(channel));
        if (unit instanceof Mob mob) {
            result.put("health", mob.getHealth());
            if (channel == Channel.DUTY) {
                result.put("charge", Automata.charge(Automata.cell(mob)));
                result.put("duty", Automata.duty(mob).orElseThrow().name().toLowerCase(Locale.ROOT));
            }
        }
        return result;
    }
}
