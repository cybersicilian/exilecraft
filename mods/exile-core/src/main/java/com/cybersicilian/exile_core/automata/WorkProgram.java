package com.cybersicilian.exile_core.automata;

import com.cybersicilian.exile_core.automata.WorkOrders.Channel;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/** One vocabulary for discovery and server validation. Positions use absolute block coordinates.
 * A missing optional point selects the native work area. Never silently broaden a malformed filter. */
public record WorkProgram(Verb verb, BlockPos at, BlockPos from, int radius, ResourceLocation item,
                          int count, int target, int seconds) {
    public enum Role { BUILDERS, COURIERS, CARRY, PRESS, GUARD, SOLDIER }

    public enum Verb {
        BUILD("area", Role.BUILDERS), REPAIR("area", Role.BUILDERS), DISMANTLE("area", Role.BUILDERS),
        UPGRADE("area", Role.BUILDERS), MODULE("area", Role.BUILDERS),
        DELIVER("to from item count", Role.COURIERS), COLLECT("to item", Role.COURIERS),
        SERVE("", Role.COURIERS),
        MOVE("point", Role.CARRY, Role.PRESS, Role.GUARD, Role.SOLDIER),
        FOLLOW("", Role.CARRY, Role.PRESS, Role.GUARD, Role.SOLDIER),
        HOME("", Role.CARRY, Role.PRESS, Role.GUARD, Role.SOLDIER),
        GUARD("point radius", Role.GUARD, Role.SOLDIER), PATROL("point start radius", Role.GUARD, Role.SOLDIER),
        ATTACK("target", Role.GUARD, Role.SOLDIER), ESCORT("radius", Role.GUARD, Role.SOLDIER),
        GATHER("item radius", Role.CARRY), UNLOAD("", Role.CARRY),
        PRESS("point", Role.PRESS), PULSE("point", Role.PRESS),
        MOUNT("", Role.SOLDIER), DISMOUNT("", Role.SOLDIER), EQUIP("item", Role.SOLDIER);

        final Set<String> fields;
        final Set<Role> roles;
        Verb(String fields, Role... roles) {
            this.fields = Set.of(fields.split(" "));
            this.roles = Set.of(roles);
        }
        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    public static Role role(Channel channel, Object unit) {
        return switch (channel) {
            case CONSTRUCTION -> Role.BUILDERS;
            case LOGISTICS -> Role.COURIERS;
            case MOVEMENT -> Role.SOLDIER;
            case DUTY -> Role.valueOf(Automata.duty((Mob) unit).orElseThrow().name());
        };
    }

    public static List<String> commands(Role role) {
        return Arrays.stream(Verb.values()).filter(v -> v.roles.contains(role)).map(Verb::id).toList();
    }

    public static Verb find(Role role, String name) {
        for (Verb v : Verb.values()) if (v.roles.contains(role) && v.id().equals(name)) return v;
        return null;
    }

    private static int number(Map<?, ?> args, String key, int min, int max, int fallback) {
        if (!args.containsKey(key)) return fallback;
        if (args.get(key) instanceof Number n && n.doubleValue() == n.intValue()
                && n.intValue() >= min && n.intValue() <= max) return n.intValue();
        throw new IllegalArgumentException(key);
    }

    private static BlockPos point(Map<?, ?> args, boolean source, boolean required) {
        String x = source ? "fromX" : "x", y = source ? "fromY" : "y", z = source ? "fromZ" : "z";
        if (!required && !args.containsKey(x) && !args.containsKey(y) && !args.containsKey(z)) return null;
        if (!args.containsKey(x) || !args.containsKey(y) || !args.containsKey(z)) throw new IllegalArgumentException(x);
        return new BlockPos(number(args, x, -29999999, 29999999, 0), number(args, y, -2048, 2047, 0),
                number(args, z, -29999999, 29999999, 0));
    }

    public static WorkProgram parse(Verb verb, Map<?, ?> args) {
        var fields = verb.fields;
        for (Object key : args.keySet()) {
            if (!(key instanceof String k)) throw new IllegalArgumentException();
            boolean allowed = switch (k) {
                case "x", "y", "z" -> fields.contains("point") || fields.contains("area") || fields.contains("to");
                case "fromX", "fromY", "fromZ" -> fields.contains("start") || fields.contains("from");
                case "radius" -> fields.contains("radius") || fields.contains("area");
                case "item", "count", "target" -> fields.contains(k);
                case "seconds" -> true;
                default -> false;
            };
            if (!allowed) throw new IllegalArgumentException(k);
        }
        BlockPos at = point(args, false, fields.contains("point"));
        BlockPos from = point(args, true, fields.contains("start"));
        if (fields.contains("area") && at == null && args.containsKey("radius")) throw new IllegalArgumentException();
        ResourceLocation item = null;
        if (args.containsKey("item")) {
            if (!(args.get("item") instanceof String id) || id.length() > 128
                    || (item = ResourceLocation.tryParse(id)) == null || !BuiltInRegistries.ITEM.containsKey(item))
                throw new IllegalArgumentException("item");
        }
        if (verb == Verb.ATTACK && !args.containsKey("target")) throw new IllegalArgumentException("target");
        int radius = fields.contains("area") ? number(args, "radius", 0, 55, 0) : number(args, "radius", 1, 8, 8);
        return new WorkProgram(verb, at, from, radius, item, number(args, "count", 1, 4096, 4096),
                number(args, "target", 1, Integer.MAX_VALUE, 0), number(args, "seconds", 1, 60, 30));
    }

    public boolean matches(ItemStack stack) {
        return item == null || item.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public boolean includes(BlockPos pos) { return at == null || at.distSqr(pos) <= (double) radius * radius; }
}
