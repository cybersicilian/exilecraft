package com.cybersicilian.exile_core.compat.computercraft;

import com.cybersicilian.exile_core.automata.Automata;
import com.cybersicilian.exile_core.automata.CellSlot;
import com.cybersicilian.exile_core.automata.GolemBody;
import com.cybersicilian.exile_core.automata.WorkerGoal;
import com.cybersicilian.exile_core.automata.WorkProgram;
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
import java.util.function.Predicate;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/** Server half of exile.orders. Lua can name a nearby worker but never supplies a player,
 * dimension or access rights. Recheck every target against the live binding. */
public final class UnitDesk implements ILuaAPI {
    private static final int RANGE = 16;
    private final IComputerSystem system;
    private long nextScan;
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
                return handle(entry.getKey(), unit, channel);
        }
        if (bindings.size() >= 64) return error("busy");
        String key = UUID.randomUUID().toString();
        bindings.put(key, new Binding(player.getUUID(), new WeakReference<>(computer), new WeakReference<>(unit), channel));
        return handle(key, unit, channel);
    }

    private static Map<String, Object> handle(String key, Object unit, Channel channel) {
        var role = WorkProgram.role(channel, unit);
        var commands = WorkProgram.commands(role);
        if (channel == Channel.MOVEMENT && !WorkerGoal.clay((Mob) unit))
            commands = commands.stream().filter(v -> !v.equals("mount") && !v.equals("equip") && !v.equals("dismount")).toList();
        return Map.of("key", key, "commands", commands);
    }

    private boolean permitted(Binding binding) {
        var level = system.getLevel();
        var player = level.getServer().getPlayerList().getPlayer(binding.owner);
        var computer = terminal(player);
        return computer != null && computer == binding.computer.get()
                && access(player, computer, binding.unit.get(), binding.channel);
    }

    // Never let the task in a weak-key map retain its own unit or its computer through the API.
    private static Predicate<BlockPos> permit(WeakReference<UnitDesk> source, String key, Binding binding) {
        // Fleet scans can check many sites per tick. Validate the controller once, each site separately.
        return new Predicate<>() {
            private long checked = Long.MIN_VALUE;
            private boolean valid;

            @Override public boolean test(BlockPos pos) {
                var desk = source.get();
                if (desk == null || desk.bindings.get(key) != binding) return false;
                var level = desk.system.getLevel();
                if (checked != level.getGameTime()) {
                    checked = level.getGameTime();
                    valid = desk.permitted(binding);
                }
                if (!valid || pos == null) return valid;
                var player = level.getServer().getPlayerList().getPlayer(binding.owner);
                return player != null && (binding.unit.get() instanceof Fleet
                        || pos.distSqr(desk.system.getPosition()) <= RANGE * RANGE)
                        && TurtleLinks.access(player, level, pos);
            }
        };
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> order(String key, String action, double seconds) {
        if (!action.equals("status") && !action.equals("resume") && !action.equals("hold")) return error("unsupported");
        return program(key, action, Map.of("seconds", seconds));
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> program(String key, String action, Map<?, ?> args) {
        if (key.length() != 36 || action.length() > 24 || args.size() > 12) return error("invalid");
        Binding binding = bindings.get(key);
        if (binding == null) return error("missing");
        var level = system.getLevel();
        var player = level.getServer().getPlayerList().getPlayer(binding.owner);
        Object unit = binding.unit.get();
        Channel channel = binding.channel;
        var allowed = permit(new WeakReference<>(this), key, binding);
        if (unit == null || player == null || !allowed.test(null)) {
            bindings.remove(key);
            return error("denied");
        }
        long now = level.getGameTime();
        if (action.equals("scan")) {
            if (now < nextScan) return error("busy");
            nextScan = now + 2;
            if (unit instanceof Mob mob) {
                if (!args.isEmpty()) return error("invalid");
                return WorkerGoal.scan(mob, allowed);
            }
            BlockPos center = ((BlockEntity) unit).getBlockPos();
            if (!args.isEmpty()) {
                if (args.size() != 3) return error("invalid");
                try { center = WorkProgram.parse(WorkProgram.Verb.MOVE, args).at(); }
                catch (IllegalArgumentException invalid) { return error("invalid"); }
            }
            var fleet = (Fleet) unit;
            if (!allowed.test(center) || !fleet.exile$within(channel, center)) return error("denied");
            return fleet.exile$scan(channel, allowed, center);
        }
        if (action.equals("hold") || action.equals("resume") || action.equals("auto")) {
            int seconds = 0;
            if (action.equals("hold")) {
                if (!(args.get("seconds") instanceof Number n) || !(n.doubleValue() >= 1 && n.doubleValue() <= 60)
                        || n.intValue() != n.doubleValue()) return error("invalid");
                seconds = n.intValue();
            }
            if (!WorkOrders.set(unit, channel, binding.owner, now, seconds)) return error("busy");
        } else if (!action.equals("status")) {
            var verb = WorkProgram.find(WorkProgram.role(channel, unit), action);
            if (verb == null) return error("unsupported");
            WorkProgram program;
            try { program = WorkProgram.parse(verb, args); }
            catch (IllegalArgumentException invalid) { return error("invalid"); }
            for (BlockPos pos : new BlockPos[]{program.at(), program.from()}) {
                if (pos == null) continue;
                if (!allowed.test(pos) || unit instanceof Fleet port && !port.exile$within(channel, pos))
                    return error("denied");
            }
            if (unit instanceof Mob mob) {
                if (channel == Channel.DUTY && (Automata.charge(Automata.cell(mob)) <= 0
                        || !GolemBody.of(mob).awake(mob))) return error("blocked");
                if ((verb == WorkProgram.Verb.PRESS || verb == WorkProgram.Verb.PULSE)
                        && !(level.getBlockState(program.at()).getBlock() instanceof ButtonBlock)) return error("invalid");
                if (verb == WorkProgram.Verb.ATTACK && !WorkerGoal.canAttack(mob, level.getEntity(program.target()), allowed))
                    return error("denied");
                if ((verb == WorkProgram.Verb.MOUNT || verb == WorkProgram.Verb.EQUIP
                        || verb == WorkProgram.Verb.DISMOUNT) && !WorkerGoal.clay(mob))
                    return error("unsupported");
            }
            var home = channel == Channel.DUTY ? CellSlot.post((Mob) unit) : system.getPosition().immutable();
            if (verb == WorkProgram.Verb.HOME && !allowed.test(home)) return error("denied");
            var task = new WorkOrders.Task(binding.owner, now + program.seconds() * 20L, program, home, allowed);
            if (!WorkOrders.assign(unit, channel, now, task)) return error("busy");
        }
        var result = new HashMap<String, Object>();
        var active = WorkOrders.current(unit, channel, now);
        result.put("mode", active == null ? "auto" : active.mode());
        result.put("held", active != null && active.held());
        result.put("remaining", active == null ? 0 : (active.until() - now) / 20.0);
        BlockPos pos = unit instanceof Mob m ? m.blockPosition() : ((BlockEntity) unit).getBlockPos();
        result.put("x", pos.getX());
        result.put("y", pos.getY());
        result.put("z", pos.getZ());
        if (unit instanceof Fleet port) result.put("docked", port.exile$docked(channel));
        if (unit instanceof Mob mob) {
            result.put("health", mob.getHealth());
            result.put("mounted", mob.isPassenger());
            result.put("moving", !mob.getNavigation().isDone());
            result.put("target", mob.getTarget() == null ? 0 : mob.getTarget().getId());
            if (channel == Channel.DUTY) {
                result.put("charge", Automata.charge(Automata.cell(mob)));
                result.put("awake", GolemBody.of(mob).awake(mob));
                result.put("carrying", WorkerGoal.carrying(mob));
                result.put("duty", Automata.duty(mob).orElseThrow().name().toLowerCase(Locale.ROOT));
            }
        }
        return result;
    }
}
