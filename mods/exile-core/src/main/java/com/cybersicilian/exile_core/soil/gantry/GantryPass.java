package com.cybersicilian.exile_core.soil.gantry;

import com.cybersicilian.exile_core.event.HarvestEvents;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import com.cybersicilian.exile_core.multiblock.form.ActivityNames;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Tool positions use the same inverse turn as WorkPass. The plot is sorted
 * in world space, so a row ordinal alone is not a physical address. */
public final class GantryPass {
    private final FormedMachine m;
    private final int first;
    private final float rpm;
    private final List<Long> sites = new ArrayList<>();
    private final List<Integer> rows = new ArrayList<>();
    private final ActivityNames tools = new ActivityNames(), crops = new ActivityNames();

    public record Target(BlockPos at, String tool, String crop, int row) {}

    public static List<Target> targets(CompoundTag state) {
        var positions = state.getLongArray("targets");
        var lines = state.getIntArray("rows");
        if (positions.length != lines.length || !"gantry".equals(state.getString("kind"))) return List.of();
        var result = new ArrayList<Target>();
        for (int i = 0; i < positions.length; i++) {
            String tool = ActivityNames.get(state, "tools", i);
            String crop = ActivityNames.get(state, "crops", i);
            if (tool.isEmpty() || crop.isEmpty() || lines[i] < 0) continue;
            result.add(new Target(BlockPos.of(positions[i]), tool, crop, lines[i]));
        }
        return List.copyOf(result);
    }

    GantryPass(FormedMachine m, float rpm) {
        this.m = m;
        this.first = m.data().getInt(FieldGantry.ROW);
        this.rpm = Float.isFinite(rpm) ? rpm : 0;
    }

    void action(int row, BlockPos at, BlockState before, BlockState after, boolean fruit) {
        rows.add(row);
        sites.add(MachineActivity.local(m, at).asLong());
        String tool = fruit ? "fruit" : before.isAir() ? "sow" : before.is(HarvestEvents.ON_USE)
                ? "pick" : after.isAir() ? "cut" : "replant";
        tools.add(tool);
        var block = (before.isAir() ? after : before).getBlock();
        crops.add(BuiltInRegistries.BLOCK.getKey(block).toString());
    }

    static BlockPos crop(BlockPos at, BlockState plant) {
        return plant.getBlock() instanceof AttachedStemBlock
                ? at.relative(plant.getValue(AttachedStemBlock.FACING)) : at;
    }

    void publish(String status) {
        var state = new CompoundTag();
        state.putString("kind", "gantry");
        state.putString("status", status);
        state.putFloat("rpm", rpm);
        state.putLong("start", m.level().getGameTime());
        state.putInt("period", Math.max(1, m.data().getInt(FieldGantry.PERIOD)));
        state.putInt("first", first);
        state.putInt("next", m.data().getInt(FieldGantry.ROW));
        FieldGantry.cell(m, FieldGantry.BIN).ifPresent(p -> state.putLong("bin", MachineActivity.local(m, p).asLong()));
        FieldGantry.cell(m, FieldGantry.DRIVE).ifPresent(p -> state.putLong("drive", MachineActivity.local(m, p).asLong()));
        state.putLongArray("targets", sites.stream().mapToLong(Long::longValue).toArray());
        state.putIntArray("rows", rows.stream().mapToInt(Integer::intValue).toArray());
        tools.write(state, "tools");
        crops.write(state, "crops");
        state.put("waiting", new GantryLoad(m).view());
        if (!MachineActivity.sample(m, state) && !state.equals(MachineActivity.state(m.data()))) {
            // A pack may use exceptionally long registry identifiers. Fail closed
            // instead of displaying a previous row or an incomplete address.
            for (var key : List.of("targets", "rows", "tools", "tools_index", "crops", "crops_index"))
                state.remove(key);
            state.putBoolean("omitted", true);
            if (state.sizeInBytes() > 16384) state.remove("waiting");
            MachineActivity.sample(m, state);
        }
    }
}
