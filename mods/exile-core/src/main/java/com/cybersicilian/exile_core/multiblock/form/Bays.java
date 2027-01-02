package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/** Repeatable, unreplaced structures in the host's pattern coordinates. No tickets or saved bonuses. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class Bays extends SimpleJsonResourceReloadListener {
    private static final Bays INSTANCE = new Bays();
    private static volatile Map<Key, Plan> plans = Map.of();
    private record Key(ResourceLocation host, String role) {}
    record Cell(BlockPos offset, BlockChoices choices) {
        ResourceLocation block() { return choices.options().getFirst(); }
    }
    record Plan(BlockPos step, int limit, List<Cell> cells) {}

    private Bays() { super(new Gson(), "exile/bays"); }
    @SubscribeEvent public static void register(AddReloadListenerEvent event) { event.addListener(INSTANCE); }

    private static BlockPos vector(JsonObject obj, String key) {
        var v = GsonHelper.getAsJsonArray(obj, key);
        if (v.size() != 3) throw new IllegalArgumentException(key);
        var p = new BlockPos(v.get(0).getAsInt(), v.get(1).getAsInt(), v.get(2).getAsInt());
        if (p.distManhattan(BlockPos.ZERO) > 32) throw new IllegalArgumentException(key);
        return p;
    }

    static Plan parse(JsonObject obj) {
        BlockPos start = vector(obj, "start"), step = vector(obj, "step");
        int limit = GsonHelper.getAsInt(obj, "limit");
        if (step.equals(BlockPos.ZERO) || limit < 1 || limit > 8) throw new IllegalArgumentException("Invalid bay run");
        var keys = GsonHelper.getAsJsonObject(obj, "keys");
        var cells = new ArrayList<Cell>();
        int width = 0, depth = 0, y = 0;
        for (var layer : GsonHelper.getAsJsonArray(obj, "layers")) {
            int z = 0;
            for (var row : layer.getAsJsonArray()) {
                String text = row.getAsString();
                if (width == 0) width = text.length();
                if (text.length() != width || width < 1 || width > 16) throw new IllegalArgumentException("Bay width");
                for (int x = 0; x < width; x++) {
                    if (text.charAt(x) == ' ') continue;
                    var id = BlockChoices.parse(keys.get(text.substring(x, x + 1)));
                    cells.add(new Cell(start.offset(x, y, z), id));
                }
                z++;
            }
            if (depth == 0) depth = z;
            if (depth != z || z > 16 || ++y > 16) throw new IllegalArgumentException("Bay dimensions");
        }
        if (cells.isEmpty() || cells.size() > 256) throw new IllegalArgumentException("Bay size");
        return new Plan(step, limit, List.copyOf(cells));
    }

    @Override protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        var out = new HashMap<Key, Plan>();
        try {
            for (var file : files.entrySet()) {
                for (var e : file.getValue().getAsJsonObject().entrySet()) {
                    out.put(new Key(file.getKey(), e.getKey()), parse(e.getValue().getAsJsonObject()));
                }
            }
            plans = Map.copyOf(out);
        } catch (RuntimeException e) {
            ExileCore.LOGGER.error("Keeping previous machine bays after invalid data", e);
        }
    }

    static BlockPos at(BlockPos origin, Direction front, BlockPos offset) {
        return origin.relative(front.getCounterClockWise(), offset.getX()).relative(front, offset.getZ()).above(offset.getY());
    }

    public static BlockPos at(FormedMachine m, int x, int y, int z) {
        return at(m.controllerPos(), front(m), new BlockPos(x, y, z));
    }

    private static Direction front(FormedMachine m) {
        return Direction.from2DDataValue(m.rotation());
    }

    @FunctionalInterface
    interface Grid {
        ResourceLocation block(BlockPos pos);
    }

    private static Grid loaded(Level level) {
        return p -> level.isLoaded(p) ? BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()) : null;
    }

    private static boolean matches(Grid grid, BlockPos origin, Direction front, Plan plan) {
        for (var cell : plan.cells()) {
            if (!cell.choices().accepts(grid.block(at(origin, front, cell.offset())))) return false;
        }
        return true;
    }

    /** Central layers follow the frame grades. The first layer also supports a
     * separate numbered run of side banks. A gap stops only its own run. */
    public record BankStack(int tier, int built, int limit) {}

    private static List<String> bankGrades(FormedMasterBlockEntity master) {
        var plan = FramePlans.get(master.definition(), master.spec());
        if (plan == null || master.frameOffsets().isEmpty()) return List.of();
        int ceiling = master.frameOffsets().stream()
                .map(master::originalAt)
                .mapToInt(state -> ((MachineFrame) state.getBlock()).grade)
                .min().orElse(0);
        return plan.grades().stream()
                .filter(grade -> InterfacePlan.GRADES.indexOf(grade) <= ceiling)
                .toList();
    }

    public static BankStack banks(FormedMasterBlockEntity master) {
        var grades = bankGrades(master);
        if (grades.isEmpty()) return new BankStack(1, 1, 1);
        int count = 1;
        for (String grade : grades) {
            if (count(master, grade) != 1) break;
            count++;
        }
        String first = grades.getFirst();
        int limit = 1 + grades.size() + sideBanks(master, first, false);
        if (count > 1) count += sideBanks(master, first, true);
        return new BankStack(grades.size(), count, limit);
    }

    /** The first bank uses the grade name. Its extensions use the same grade
     * followed by their ordinal, starting at two. */
    private static int sideBanks(FormedMasterBlockEntity master, String grade, boolean builtOnly) {
        int count = 0;
        for (int ordinal = 2; ; ordinal++) {
            var role = grade + "_" + ordinal;
            if (!plans.containsKey(new Key(master.definition(), role))) break;
            if (builtOnly && count(master, role) != 1) break;
            count++;
        }
        return count;
    }

    public static int count(FormedMachine m) { return count(m, "bay"); }

    public static int count(FormedMachine m, String role) {
        return count(m.level(), m.controllerPos(), front(m), m.definition(), role);
    }

    public static int count(Level level, BlockPos origin, Direction front, ResourceLocation host, String role) {
        var plan = plans.get(new Key(host, role));
        if (plan == null) return 0;
        return count(loaded(level), origin, front, plan);
    }

    static int count(Grid grid, BlockPos origin, Direction front, Plan plan) {
        int n = 0;
        while (n < plan.limit() && matches(grid, origin, front, plan)) {
            origin = at(origin, front, plan.step());
            n++;
        }
        return n;
    }

    /** A bridge belongs to the core on its low-X side. Each neighbour must be a real, aligned master. */
    public static List<FormedMachine> line(FormedMachine m) {
        var plan = plans.get(new Key(m.definition(), "bridge"));
        if (plan == null) return List.of(m);
        var peers = new ArrayList<FormedMachine>();
        peers.add(m);
        var level = m.level();
        var front = front(m);
        for (int sign : new int[]{-1, 1}) {
            var here = m.controllerPos();
            for (int n = 0; n < plan.limit(); n++) {
                var next = at(here, front, plan.step().multiply(sign));
                if (!matches(loaded(level), sign < 0 ? next : here, front, plan) || !level.isLoaded(next)
                        || !(level.getBlockEntity(next) instanceof FormedMasterBlockEntity other)
                        || other.isRemoved() || !m.definition().equals(other.definition()) || other.rotation() != m.rotation()) break;
                peers.add(other);
                here = next;
            }
        }
        return List.copyOf(peers);
    }
}
