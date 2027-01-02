package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Quantity;
import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

/** Only a settled stroke writes the active sample. Never dispense a trace. */
final class StrokeTrace {
    private StrokeTrace() {}
    static final String PAID = "stroke_input", MADE = "stroke_output", FREE = "stroke_free";

    static void clear(FormedMachine m) {
        m.data().remove(PAID);
        m.data().remove(MADE);
        m.data().remove(FREE);
    }

    static void commit(FormedMachine m, HandProcess job, ItemStack paid, boolean free, int period,
                       ProcessWork.Destination destination, String drive) {
        var reg = m.level().registryAccess();
        var result = job.result();
        clear(m);
        m.data().putBoolean(FREE, free);
        m.data().put(PAID, paid.save(reg));
        if (!result.display().isEmpty()) m.data().put(MADE, result.display().save(reg));
        var input = new ProcessWork.Batch();
        if (!free) input.add(paid);
        if (job.rinse()) {
            StrokeScreen.spendRinse(m);
            input.fluid(new FluidStack(Fluids.WATER, FluidType.BUCKET_VOLUME), FluidType.BUCKET_VOLUME);
        }
        ProcessWork.commit(m, period, input, new ProcessWork.Batch().addAll(result.products()),
                result instanceof HandProcess.Treatment ? ProcessWork.Destination.EFFECT : destination);
        var tag = m.data().getCompound(ProcessWork.JOB);
        tag.putString("drive", drive);
        tag.putBoolean("free", free);
        tag.putBoolean("wash", job.rinse());
        if (drive.equals("crank")) tag.putInt("assisted_rpm_ticks", m.data().getInt(HandProcess.ROTATION));
        DriveTurns.settled(m, tag);
        if (result instanceof HandProcess.Treatment t) {
            tag.putString("effect", BuiltInRegistries.MOB_EFFECT.getKey(t.effect().value()).toString());
            tag.putInt("seconds", t.seconds());
        }
    }

    @Nullable static HandProcess shown(FormedMachine m, int recovery) {
        var paid = StrokeScreen.stored(m, PAID);
        if (paid.isEmpty()) return null;
        var made = StrokeScreen.stored(m, MADE);
        var tag = m.data().getCompound(ProcessWork.JOB);
        HandProcess.Result result;
        if (!made.isEmpty()) {
            var extra = new ArrayList<HandProcess.Catch>();
            for (var good : ProcessWork.Job.goods(tag, "output", m.level().registryAccess()))
                if (!good.matches(made)) extra.add(new HandProcess.Catch(good.sample().getItem(), good.units()));
            result = new HandProcess.Product(made.getItem(), made.getCount(), List.copyOf(extra));
        } else {
            var key = ResourceLocation.tryParse(tag.getString("effect"));
            if (key == null) return null;
            var effect = BuiltInRegistries.MOB_EFFECT.getHolder(key).orElse(null);
            if (effect == null || tag.getInt("seconds") <= 0) return null;
            result = new HandProcess.Treatment(effect, tag.getInt("seconds"));
        }
        return new HandProcess(paid.getItem(), paid.getCount(), result, recovery, List.of(), List.of(), tag.getBoolean("wash"));
    }

    static List<PanelResource> contents(FormedMachine m, boolean active) {
        var rows = new ArrayList<PanelResource>();
        if (active && !m.data().getBoolean(FREE)) add(rows, "stroke.input", StrokeScreen.stored(m, PAID));
        add(rows, "stroke.screen", StrokeScreen.stored(m, StrokeScreen.INSERT));
        add(rows, "stroke.rinse", StrokeScreen.stored(m, StrokeScreen.VESSEL));
        return List.copyOf(rows);
    }

    private static void add(List<PanelResource> rows, String key, ItemStack stack) {
        if (!stack.isEmpty()) rows.add(PanelResource.item(key, -1, 0, stack, stack.getCount(), stack.getCount()));
    }

    static MachinePanel.Recipe recipe(FormedMachine m, HandProcess job, int ticks) {
        var active = job.progress(m) < 1;
        var sample = active ? StrokeScreen.stored(m, PAID) : HandProcess.stock(m).kind();
        var material = sample.is(job.input()) ? sample.copyWithCount(job.cost()) : new ItemStack(job.input(), job.cost());
        var costs = new ArrayList<Quantity>();
        if (!active || !m.data().getBoolean(FREE)) costs.add(Quantity.items(material));
        var made = new ArrayList<Quantity>();
        var products = job.result().products();
        for (var product : products) made.add(Quantity.items(product));
        if (job.rinse()) {
            costs.add(Quantity.items(new ItemStack(Items.WATER_BUCKET)));
            made.add(new Quantity(new ItemStack(Items.BUCKET), Component.literal("×1"),
                    Component.translatable("exile_core.hand_process.screen.returned"), "items", 1));
        }
        if (job.result() instanceof HandProcess.Treatment dose)
            made.add(new Quantity(new ItemStack(Items.POTION), dose.label(), dose.effect().value().getDisplayName()));
        return new MachinePanel.Recipe(products, false, false,
                new MachinePanel.Batch(List.copyOf(costs), List.copyOf(made), ticks, 1));
    }
}
