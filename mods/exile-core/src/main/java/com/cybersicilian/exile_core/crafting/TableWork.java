package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.multiblock.form.ActivityNames;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.KeptUse;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.part.Turned;
import com.cybersicilian.exile_core.worktop.Worktop;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** The real kept grid owns idle contents. A receipt names the exact physical
 * cells in the order in which spend() visited them. No cropped-recipe index,
 * hidden inventory tag, fake ingredient, or inferred station is a paid cell. */
public final class TableWork {
    private static final String KEY = "table";
    public record Cell(int slot, String item, int count, String remainder, int returned, boolean kept) {}

    public static CompoundTag table(CompoundTag state) { return state.getCompound(KEY); }
    public static List<Cell> live(CompoundTag state) { return decode(table(state), "live"); }
    public static List<Cell> paid(CompoundTag state) { return decode(table(state), "paid"); }
    public static List<Cell> placed(CompoundTag state) { return decode(table(state), "placed"); }
    public static List<Cell> taken(CompoundTag state) { return decode(table(state), "taken"); }

    private static List<Cell> decode(CompoundTag t, String key) {
        int[] fields = t.getIntArray(key);
        int width = t.getInt("width");
        if (width <= 0 || width > 6 || fields.length % 3 != 0 || fields.length > 3 * 144) return List.of();
        var out = new ArrayList<Cell>();
        for (int i = 0; i < fields.length; i += 3) {
            int at = fields[i], count = fields[i + 1], back = fields[i + 2];
            String id = ActivityNames.get(t, key + "_item", i / 3);
            String returned = back == 0 ? "" : ActivityNames.get(t, key + "_back", i / 3);
            if (at < 0 || at >= width * width || count <= 0 || id.isEmpty()
                    || back == Integer.MIN_VALUE || back != 0 && returned.isEmpty()) return List.of();
            out.add(new Cell(at, id, count, returned, Math.abs(back), back > 0));
        }
        return List.copyOf(out);
    }

    private static void encode(CompoundTag t, String key, List<Cell> cells) {
        var names = new ActivityNames();
        var returns = new ActivityNames();
        int[] fields = new int[cells.size() * 3];
        int at = 0;
        for (var cell : cells) {
            fields[at++] = cell.slot;
            fields[at++] = cell.count;
            fields[at++] = cell.kept ? cell.returned : -cell.returned;
            names.add(cell.item);
            returns.add(cell.remainder);
        }
        t.putIntArray(key, fields);
        names.write(t, key + "_item");
        if ("paid".equals(key)) returns.write(t, key + "_back");
    }

    static boolean applies(CraftingStumpBlockEntity table) {
        return table.kind() == StationKind.GRAND_ASSEMBLY_TABLE || table.kind() == StationKind.HEARTBLOOD_ALTAR;
    }

    static String id(ItemStack stack) {
        return stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static Cell cell(int slot, String item, int count) {
        return new Cell(slot, item, count, "", 0, false);
    }

    private record Pick(int slot, String item, String remainder, boolean kept) {}
    private final CraftingStumpBlockEntity bench;
    private final ProcessWork.Operation work = new ProcessWork.Operation();
    private final Map<Pick, Cell> ordered = new LinkedHashMap<>();
    private String recipe;
    private int sets, failed;
    private boolean mixed, omitted;

    TableWork(CraftingStumpBlockEntity bench) { this.bench = bench; }

    void add(ResourceLocation recipeId, CraftingStumpBlockEntity.Spent step, ItemStack out, ItemStack extra) {
        if (step.used() <= 0) return;
        if (recipe == null) recipe = recipeId.toString();
        else if (!recipe.equals(recipeId.toString())) mixed = true;
        if (out.isEmpty()) failed++;
        else sets++;
        work.input().addAll(step.consumed());
        work.output().add(out).add(extra);
        for (var p : step.picks()) {
            var key = new Pick(p.slot, p.item, p.remainder, p.kept);
            if (ordered.size() >= 144 && !ordered.containsKey(key)) { omitted = true; continue; }
            ordered.merge(key, p, (a, b) -> new Cell(a.slot, a.item, a.count + b.count, a.remainder,
                    Math.clamp((long) a.returned + b.returned, 0, Integer.MAX_VALUE), a.kept));
        }
    }

    /** Destination reflects what was really handed out. A worker set-down is
     * still on the worktop. Only a successful take removes that waiting stock. */
    void finish(String destination) {
        if (sets + failed == 0) return;
        KeptUse.owner(bench).ifPresent(m -> {
            var q = state(m);
            var t = new CompoundTag();
            standing(m, bench, t);
            t.putString("recipe", mixed ? "" : recipe);
            t.putBoolean("mixed", mixed);
            t.putInt("sets", sets);
            t.putInt("failed", failed);
            t.putLong("start", m.level().getGameTime());
            t.putInt("period", 30);
            t.putString("destination", sets == 0 ? "spent" : destination);
            if (!omitted) encode(t, "paid", List.copyOf(ordered.values()));
            else t.putBoolean("omitted", true);
            publish(m, q, t);
            var delivery = sets == 0 ? ProcessWork.Destination.EFFECT :
                    "worktop".equals(destination) ? ProcessWork.Destination.CHUTE : ProcessWork.Destination.PLAYER;
            if (!work.input().empty() || !work.output().empty()) work.publish(m, 30, delivery);
            else m.changed();
        });
    }

    private static CompoundTag state(FormedMachine m) {
        var q = MachineActivity.state(m.data()).copy();
        q.putString("kind", GrandAssemblyForm.ID.equals(m.definition()) ? "assembly" : "heartblood");
        return q;
    }

    private static void standing(FormedMachine m, CraftingStumpBlockEntity bench, CompoundTag t) {
        int width = bench.size();
        t.putInt("width", width);
        t.putString("front", Turned.facing(bench.getBlockState()).getSerializedName());
        t.putLong("at", MachineActivity.local(m, bench.getBlockPos()).asLong());
        var slots = new ArrayList<Cell>();
        long enabled = 0;
        for (int row = 0; row < width; row++) for (int col = 0; col < width; col++) {
            int i = row * width + col;
            var stack = bench.item(row, col);
            if (bench.owns(row, col)) enabled |= 1L << i;
            if (!stack.isEmpty()) slots.add(cell(i, id(stack), stack.getCount()));
        }
        t.putLong("enabled", enabled);
        encode(t, "live", slots);
        var made = Worktop.get((ServerLevel) m.level(), bench.getBlockPos(), StumpWork.MADE);
        t.putString("waiting", id(made));
        t.putInt("waiting_count", made.getCount());
    }

    private static boolean publish(FormedMachine m, CompoundTag q, CompoundTag t) {
        q.put(KEY, t);
        if (q.sizeInBytes() > 14336) {
            var summary = new CompoundTag();
            for (String key : List.of("width", "front", "at", "start", "period", "sets", "failed", "destination"))
                if (t.contains(key)) summary.put(key, t.get(key).copy());
            summary.putBoolean("omitted", true);
            q.put(KEY, summary);
        }
        return MachineActivity.sample(m, q);
    }

    /** Difference only between measured snapshots of the same standing grid.
     * A reload restores live positions without re-enacting a placement. */
    private static List<Cell> gained(List<Cell> was, List<Cell> now) {
        var amounts = new LinkedHashMap<Integer, Cell>();
        was.forEach(c -> amounts.put(c.slot, c));
        var result = new ArrayList<Cell>();
        for (var c : now) {
            var prior = amounts.get(c.slot);
            int count = c.count - (prior != null && c.item.equals(prior.item) ? prior.count : 0);
            if (count > 0) result.add(cell(c.slot, c.item, count));
        }
        return result;
    }

    private static void refresh(FormedMachine m, CraftingStumpBlockEntity bench, boolean changes) {
        var q = state(m);
        var t = table(q).copy();
        var was = decode(t, "live");
        boolean compare = changes && !t.getBoolean("omitted") && t.getInt("width") == bench.size();
        standing(m, bench, t);
        var now = decode(t, "live");
        if (compare && !now.equals(was)) {
            t.putLong("moved", m.level().getGameTime());
            encode(t, "placed", gained(was, now));
            encode(t, "taken", gained(now, was));
        }
        if (publish(m, q, t)) m.changed();
    }

    static void changed(CraftingStumpBlockEntity bench) {
        if (applies(bench)) KeptUse.owner(bench).ifPresent(m -> refresh(m, bench, true));
    }

    static void taken(CraftingStumpBlockEntity bench, ItemStack out, boolean player) {
        if (out.isEmpty() || !applies(bench)) return;
        KeptUse.owner(bench).ifPresent(m -> {
            MachineActivity.emit(m, player ? "table_take" : "table_collect", 10,
                    bench.getBlockPos(), null, out, out.getCount(), -1, 0);
            refresh(m, bench, false);
            m.changed();
        });
    }

    static void restore(FormedMachine m, BlockPos at) {
        if (!(m.level() instanceof ServerLevel level) || !level.isLoaded(at)) return;
        var state = MachineActivity.state(m.data());
        if (state.contains(KEY) && table(state).getInt("waiting_count") == 0) return;
        if (state.contains(KEY)) {
            var held = Worktop.get(level, at, StumpWork.MADE);
            if (held.getCount() == table(state).getInt("waiting_count")
                    && id(held).equals(table(state).getString("waiting"))) return;
        }
        if (level.getBlockEntity(at) instanceof CraftingStumpBlockEntity bench && applies(bench))
            refresh(m, bench, false);
    }
}
