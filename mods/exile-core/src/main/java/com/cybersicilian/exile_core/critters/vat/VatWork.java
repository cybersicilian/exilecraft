package com.cybersicilian.exile_core.critters.vat;

import com.cybersicilian.exile_core.multiblock.form.BeamWork;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Only the real, spawned animal walks out through the kept door. No clone
 * of the reader's entity data is sent as a model or a second output. */
final class VatWork {
    private VatWork() {}

    static void reader(FormedMachine m) {
        publish(m, new CompoundTag(), true);
    }

    static void refresh(FormedMachine m) {
        var q = MachineActivity.state(m.data()).copy();
        publish(m, q, q.isEmpty());
    }

    static CloningVat.Step record(FormedMachine m, CloningVat.Step step, boolean fed) {
        boolean born = step == CloningVat.Step.BORN;
        boolean paid = born || step == CloningVat.Step.GREW;
        var q = BeamWork.outcome(m, step.name().toLowerCase(Locale.ROOT), paid ? CloningVat.STEP_FE : 0L, paid);
        q.putInt("feed_used", fed ? CloningVat.FEED_PER_CLONE : 0);
        if (paid) {
            var vat = CloningVat.vat(m).orElseThrow();
            int index = born ? CloningVat.STEPS : m.data().getInt(CloningVat.GROWN);
            int ticks = BeamWork.transfer(m);
            if (fed) MachineActivity.emit(m, "vat_feed", ticks,
                    CloningVat.cell(m, CloningVat.FEED_PART).orElse(null), vat,
                    ItemStack.EMPTY, CloningVat.FEED_PER_CLONE, -1, 0);
            MachineActivity.emit(m, born ? "vat_born" : "vat_step", ticks,
                    CloningVat.cell(m, CloningVat.READER).orElse(null), vat,
                    ItemStack.EMPTY, 1, index - 1, CloningVat.STEP_FE);
        }
        publish(m, q, true);
        return step;
    }

    private static void publish(FormedMachine m, CompoundTag q, boolean reader) {
        var vat = CloningVat.vat(m);
        if (reader) {
            var held = CloningVat.sample(m);
            q.putString("sample", BeamWork.item(held));
            q.putString("species", Genomes.genome(held).flatMap(EntityType::by)
                    .map(t -> BuiltInRegistries.ENTITY_TYPE.getKey(t).toString()).orElse(""));
            for (String key : new String[]{CloningVat.PORT, CloningVat.DOOR, CloningVat.FEED_PART, CloningVat.READER})
                BeamWork.cell(m, q, key, CloningVat.cell(m, key));
            BeamWork.cell(m, q, "vat", vat);
            q.putInt("steps", CloningVat.STEPS);
        }
        q.putInt("grown", m.data().getInt(CloningVat.GROWN));
        q.remove("occupied");
        vat.filter(m.level()::isLoaded).ifPresent(p -> q.putBoolean("occupied", CloningVat.occupied(m.level(), p)));
        q.remove("door_open");
        CloningVat.cell(m, CloningVat.DOOR).filter(m.level()::isLoaded).ifPresent(p -> {
            var state = m.level().getBlockState(p);
            if (state.hasProperty(BlockStateProperties.OPEN))
                q.putBoolean("door_open", state.getValue(BlockStateProperties.OPEN));
        });
        BeamWork.publish(m, q, "vat", CloningVat.CHARGE_FE);
    }
}
