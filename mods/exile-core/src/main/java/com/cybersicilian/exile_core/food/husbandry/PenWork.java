package com.cybersicilian.exile_core.food.husbandry;

import com.cybersicilian.exile_core.multiblock.form.ActivityNames;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.TransferShelf;
import com.cybersicilian.exile_core.multiblock.form.WorkPass;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** Public station and successful action only. No animal identity, inventory
 * contents, health or player data. WorkPass alone accounts for delivered goods. */
public final class PenWork {
    public record Action(BlockPos at, String tool, String species, BlockPos toward, String implement) {}

    public static List<Action> actions(CompoundTag state) {
        var from = state.getLongArray("stations");
        var to = state.getLongArray("ends");
        if (from.length != to.length) return List.of();
        var result = new ArrayList<Action>();
        for (int i = 0; i < from.length; i++) {
            String tool = ActivityNames.get(state, "tools", i);
            if (!tool.isEmpty()) result.add(new Action(BlockPos.of(from[i]), tool,
                    ActivityNames.get(state, "species", i), BlockPos.of(to[i]), ActivityNames.get(state, "implements", i)));
        }
        return List.copyOf(result);
    }

    private final FormedMachine m;
    private final String kind;
    private final Optional<BlockPos> destination;
    private final WorkPass pass;
    private final TransferShelf shelf;
    private final List<Long> stations = new ArrayList<>(), ends = new ArrayList<>();
    private final ActivityNames tools = new ActivityNames(), species = new ActivityNames();
    private final ActivityNames implementsUsed = new ActivityNames();

    public PenWork(FormedMachine m, String kind, Optional<BlockPos> destination) {
        this.m = m;
        this.kind = kind;
        this.destination = destination;
        this.pass = new WorkPass(m);
        this.shelf = new TransferShelf(m);
    }

    public WorkPass pass() { return pass; }
    public TransferShelf shelf() { return shelf; }

    public void acted(BlockPos at, EntityType<?> type, String tool) { acted(at, type, tool, at); }

    public void acted(BlockPos at, EntityType<?> type, String tool, BlockPos toward) {
        acted(at, type, tool, toward, ItemStack.EMPTY);
    }

    public void acted(BlockPos at, EntityType<?> type, String tool, BlockPos toward, ItemStack held) {
        stations.add(MachineActivity.local(m, at).asLong());
        ends.add(MachineActivity.local(m, toward).asLong());
        tools.add(tool);
        species.add(type == EntityType.ITEM ? "" : BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
        implementsUsed.add(held.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(held.getItem()).toString());
    }

    /** A retry settles the old load only. Do not repeat tending, wear, or rewards. */
    public void deliver(IItemHandler bin) {
        int received = shelf.deliver(bin, pass);
        if (received > 0) pass.finish(m.data().getInt("period"));
        publish(TransferShelf.queued(m) ? "blocked" : "delivered");
    }

    public void publish(String status) {
        var q = new CompoundTag();
        q.putString("kind", kind);
        q.putString("status", TransferShelf.queued(m) && !"held".equals(status) ? "blocked" : status);
        q.putBoolean("running", MachineSettings.running(m));
        q.putLong("start", m.level().getGameTime());
        q.putInt("period", Math.max(1, m.data().getInt("period")));
        destination.ifPresent(p -> q.putLong("destination", MachineActivity.local(m, p).asLong()));
        q.putLongArray("stations", stations.stream().mapToLong(Long::longValue).toArray());
        q.putLongArray("ends", ends.stream().mapToLong(Long::longValue).toArray());
        tools.write(q, "tools");
        species.write(q, "species");
        implementsUsed.write(q, "implements");
        q.put("waiting", shelf.view());
        if (q.sizeInBytes() > 16384) {
            q.remove("waiting");
            q.putBoolean("omitted", true);
        }
        if (q.sizeInBytes() > 16384)
            for (var key : List.of("stations", "ends", "tools", "tools_index", "species", "species_index",
                    "implements", "implements_index")) q.remove(key);
        if (MachineActivity.sample(m, q)) m.changed();
    }

    /** Restore only standing goods on load. A held machine can still show an
     * already settled transfer until its original expiry, with no fresh action. */
    public static void refresh(FormedMachine m, String kind, Optional<BlockPos> destination) {
        var state = MachineActivity.state(m.data());
        boolean run = MachineSettings.running(m);
        if (state.isEmpty()) {
            new PenWork(m, kind, destination).publish(run ? "idle" : "held");
        } else if (state.getBoolean("running") != run) {
            var changed = state.copy();
            changed.putBoolean("running", run);
            if (MachineActivity.sample(m, changed)) m.changed();
        }
    }
}
