package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile.rules.ProcessJob;

import com.cybersicilian.exile_core.api.CrewAccess;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * One machine panel as the client draws it (#2552, docs/multiblock-look-and-panels.md § The machine panel): every band
 * of the one kit, filled from the machine's definition and its {@link MachinePanelSource}. Built on the server by
 * {@link MachinePanels#build}, sent whole ({@link MachinePanelCodec}) when the panel opens and while it stays open.
 *
 * @param at      the machine's controller cell, which every act names
 * @param name    the machine's name
 * @param era     its era, for the plate's material and the panel's trim
 * @param state   the State band
 * @param gauges  the State band's figures, the same the plate shows in the world
 * @param flow    the Flow band
 * @param recipe  the Recipe band
 * @param settings the Settings band, each toggled in one click
 * @param upgrades the Upgrades band
 * @param crew    the Crew band: who works it ({@link CrewAccess.Hand#on}), then free hands nearby (#2583)
 * @param worked  whether the machine has a cell hands work ({@link MachinePanels#workCell}) and a mod gives hands
 * @param record  the Record band: output per minute over the last {@link MachineRecord#MINUTES}, oldest first
 * @param jobs    the Jobs band (#2669, docs/process-command-centers.md): a process hub's jobs as rows of stage chips,
 *                stopped first; empty for a machine that runs no jobs, and the band is not drawn
 * @param opens   true when this opens the panel; false for a refresh of one already open
 */
public record MachinePanel(BlockPos at, Component name, Era era, State state, List<Gauge> gauges, Flow flow,
                           Recipe recipe, List<Setting> settings, Upgrades upgrades,
                           List<CrewAccess.Hand> crew, boolean worked, List<Integer> record, List<Job> jobs,
                           boolean opens) {

    /** The four looks of docs/multiblock-look-and-panels.md § The four eras, by the act a machine belongs to. */
    public enum Era {
        HEARTH, MILL, FOUNDRY, STAR;

        public static Era ofAct(int act) {
            return act <= 2 ? HEARTH : act <= 5 ? MILL : act <= 7 ? FOUNDRY : STAR;
        }

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /** The State band's big icon. */
    public enum Kind {
        WORKING, STARVED, BLOCKED, HOT, IDLE;

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /**
     * What the machine is doing and why. {@code at} and {@code wanted} are where the why-mark's ghost goes and what it
     * shows (none: a plain knock at {@code at}); {@code at} null, the why-mark has nothing to point at.
     */
    public record State(Kind kind, Component why, @Nullable BlockPos at, ItemStack wanted) {
        public static State of(Kind kind, Component why) { return new State(kind, why, null, ItemStack.EMPTY); }

        public State pointing(BlockPos where, ItemStack what) { return new State(kind, why, where, what); }
    }

    /**
     * One reading, on the plate and in the State band: what it measures (its tint), an icon, how full the dial is
     * (0 to 1), the figure as written, its unit's translation key ("" for none) and its name's (shown on hover).
     */
    public record Gauge(Cue.Gauge kind, Item icon, float share, String figure, String unit, String label) {
        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("kind", kind.name());
            t.putString("icon", BuiltInRegistries.ITEM.getKey(icon).toString());
            t.putFloat("share", share);
            t.putString("figure", figure);
            t.putString("unit", unit);
            t.putString("label", label);
            return t;
        }

        public static Gauge load(CompoundTag t) {
            Cue.Gauge kind;
            try {
                kind = Cue.Gauge.valueOf(t.getString("kind"));
            } catch (IllegalArgumentException ex) {
                kind = Cue.Gauge.PROGRESS;
            }
            ResourceLocation icon = ResourceLocation.tryParse(t.getString("icon"));
            Item item = icon == null ? Items.AIR : BuiltInRegistries.ITEM.get(icon);
            return new Gauge(kind, item, t.getFloat("share"), t.getString("figure"), t.getString("unit"), t.getString("label"));
        }
    }

    /** A buffer in the Flow band: what it holds, how full it is (0 to 1, drawn in {@code tint}), locked to its item. */
    public record Buffer(ItemStack stack, float fill, int tint, boolean locked, Component hover) {}

    /** Inputs, the process's live progress (0 to 1), outputs. */
    public record Flow(List<Buffer> in, float progress, List<Buffer> out) {
        public static final Flow NONE = new Flow(List.of(), 0f, List.of());
    }

    /** What it makes now (first) and the queue after it; {@code locked} when the recipe is held. */
    public record Recipe(List<ItemStack> queue, boolean locked) {
        public static final Recipe NONE = new Recipe(List.of(), false);
    }

    /** A setting: its id (for the act), icon, name (on hover), its options' names and the one chosen. */
    public record Setting(String id, ItemStack icon, Component label, List<Component> options, int chosen) {}

    /** An upgrade that counts: the block standing there, its figure ("+50%") and its kind (on hover). */
    public record Fitted(ItemStack block, String figure, Component kind) {}

    /**
     * One stage of a job on the Jobs band (#2669): its icon (what is carried, the station, the product), what kind of
     * stage, where it stands, the time left as written ("" when there is none to show) and why it is stopped (empty while
     * it runs).
     */
    public record Chip(ItemStack icon, ProcessJob.Kind kind, ProcessJob.Status status, String figure, Component why) {}

    /** One job on the Jobs band: what it makes, a chip per stage, and the station it stands at now (null: none to show). */
    public record Job(ItemStack product, List<Chip> chips, @Nullable BlockPos at) {
        public boolean stopped() { return chips.stream().anyMatch(c -> c.status() == ProcessJob.Status.STOPPED); }
    }

    /** The slots the machine reads, what fills them, the empty ones left and the machine's core grade. */
    public record Upgrades(List<Fitted> fitted, int open, int slots, int grade) {
        public static final Upgrades NONE = new Upgrades(List.of(), 0, 0, 0);
    }
}
