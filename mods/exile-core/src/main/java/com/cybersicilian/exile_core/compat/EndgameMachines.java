package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.world.CleanRooms;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Draconic Evolution's and Re:Avaritia's machines worked by hand and fed into the pack's own systems
 * (docs/progression/design-calls-endgame-1211.md § 5; Ian, 2026-12-11: "move them into our diegetics ... I also mean
 * the existing systems"). The mixins under {@code mixin/compat/draconicevolution} and {@code mixin/compat/avaritia}
 * name only vanilla types and call in here; everything of the two mods is read by name, reflectively, so Exile Core
 * needs neither on its compile path and a renamed member leaves the machine as its mod made it (never a crash).
 *
 * <p>What the hand does (no screen unless sneaking, as every Exile machine; the mods' screens stay a sneak away for
 * the settings no hand reaches: injector modes, side config, the reactor's console):
 * <ul>
 *   <li><b>Fusion Crafting Core</b>: an item in hand is laid on it as the catalyst; an empty hand takes a finished
 *       product, else starts the fusion, else glances at its charge and progress. A fusion that will not start knocks
 *       ({@link Cue#no}) with the reason DE gave: no recipe (a ghost of nothing: the injectors' load is wrong),
 *       injectors too weak, too close, or the output blocked. Products in {@code #exile_core:clean_room_products}
 *       (the Starseed, the chaotic core) fuse only in a clean room, as AE2's processors are pressed.</li>
 *   <li><b>Energy Core</b>: an empty hand on a sound structure lights it; on a lit one, a fill glance. A broken frame
 *       knocks and switches DE's build guide on, so the missing blocks show as ghosts in the world.</li>
 *   <li><b>Neutronium Compressor</b>: a fill glance of the batch with the metal in the dial's face; empty, a knock.</li>
 *   <li><b>Neutron Collector</b>: a time glance of the next pile.</li>
 * </ul>
 * Every machine's owner is paid its first run ({@link MachineRuns}): a fusion recipe each, the compressor's first
 * singularity, the collector's first pile, the core's first lighting, the reactor's first run. Working machines hum
 * to sculk ({@link MachineHum}).
 */
public final class EndgameMachines {
    private EndgameMachines() {}

    // ---- Draconic Evolution: fusion crafting core ----

    /**
     * An empty or full hand on the fusion core, not sneaking. Returns true when the hand did something (so DE's screen
     * stays shut), false to let DE open it.
     */
    public static boolean fusionHand(BlockEntity core, Player player, @Nullable String lastStatus) {
        if (!(player instanceof ServerPlayer sp) || !(core.getLevel() instanceof ServerLevel level)) return false;
        ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
        ItemStack output = (ItemStack) call(core, "getOutputStack");
        ItemStack catalyst = (ItemStack) call(core, "getCatalystStack");
        if (output == null || catalyst == null) return false;
        boolean crafting = Boolean.TRUE.equals(call(core, "isCrafting"));
        if (!held.isEmpty()) {
            if (crafting || !catalyst.isEmpty()) { Cue.no(sp, core.getBlockPos(), Why.FULL); return true; }
            call(core, "setCatalystStack", new Class<?>[] {ItemStack.class}, held.split(held.getCount()));
            Cue.took(level, core.getBlockPos());
            return true;
        }
        if (!output.isEmpty()) {
            if (!player.addItem(output.copy())) player.drop(output.copy(), false);
            call(core, "setOutputStack", new Class<?>[] {ItemStack.class}, ItemStack.EMPTY);
            Cue.took(level, core.getBlockPos());
            return true;
        }
        if (crafting) {
            Cue.glance(sp, core.getBlockPos(), Cue.Gauge.PROGRESS, managedFloat(core, "progress"), catalyst);
            return true;
        }
        if (catalyst.isEmpty()) { Cue.no(sp, core.getBlockPos(), Why.EMPTY); return true; }
        call(core, "startCraft");
        if (Boolean.TRUE.equals(call(core, "isCrafting"))) {
            Cue.done(level, core.getBlockPos());
            return true;
        }
        Cue.no(sp, core.getBlockPos(), why(lastStatus));
        return true;
    }

    /** DE's fusion status, as the cue kit's reason. */
    static Why why(@Nullable String status) {
        if (status == null) return Why.MISSING;
        if (status.endsWith("output_obstructed")) return Why.FULL;
        if (status.endsWith("tier_low") || status.endsWith("injector_close")) return Why.WRONG_TOOL;
        return Why.MISSING;
    }

    /** A fusion started: one whose product needs a clean room is cancelled outside one (CleanRooms shows the lack). */
    public static void fusionStarted(BlockEntity core) {
        if (!(core.getLevel() instanceof ServerLevel level)) return;
        if (!Boolean.TRUE.equals(call(core, "isCrafting"))) return;
        if (!(call(core, "getActiveRecipe") instanceof RecipeHolder<?> holder)) return;
        ItemStack product = holder.value().getResultItem(level.registryAccess());
        if (!CleanRooms.allows(level, core.getBlockPos(), product)) call(core, "cancelCraft");
    }

    /** A fusion completed: its owner's first run of that recipe pays. Called before DE clears the recipe. */
    public static void fusionDone(BlockEntity core) {
        if (call(core, "getActiveRecipe") instanceof RecipeHolder<?> holder) {
            MachineRuns.ranHolder(core, holder);
            com.cybersicilian.exile_core.progress.OperatorCredit.completed(core);
        }
    }

    /** The core's tick: hums while it fuses. */
    public static void fusionTick(BlockEntity core) {
        EndgamePanels.tick(core);
        if (core.getLevel() == null || !MachineHum.due(core.getLevel(), core.getBlockPos())) return;
        if (Boolean.TRUE.equals(call(core, "isCrafting"))) MachineHum.hum(core.getLevel(), core.getBlockPos(), core.getBlockState());
    }

    // ---- Draconic Evolution: energy core and reactor ----

    /** An empty hand on the Energy Core, not sneaking: light it, glance at it, or show what its frame lacks. */
    public static boolean energyCoreHand(BlockEntity core, Player player) {
        if (!(player instanceof ServerPlayer sp) || !(core.getLevel() instanceof ServerLevel level)) return false;
        if (!player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()) return false;
        if (managedBool(core, "active")) {
            Cue.glance(sp, core.getBlockPos(), Cue.Gauge.FILL, managedFloat(core, "fillPercent"));
            return true;
        }
        if (Boolean.TRUE.equals(call(core, "validateStructure"))) {
            call(core, "toggleActivation");
            Cue.done(level, core.getBlockPos());
            MachineRuns.worked(core);
            return true;
        }
        setManagedBool(core, "buildGuide", true);
        Cue.no(sp, core.getBlockPos(), Why.MISSING);
        return true;
    }

    /** The core's tick: a lit core hums. */
    public static void energyCoreTick(BlockEntity core) {
        EndgamePanels.tick(core);
        if (core.getLevel() == null || !MachineHum.due(core.getLevel(), core.getBlockPos())) return;
        if (managedBool(core, "active")) MachineHum.hum(core.getLevel(), core.getBlockPos(), core.getBlockState());
    }

    /** The reactor's tick: running, it hums, and its owner's first run pays (returns whether that is settled). */
    public static boolean reactorTick(BlockEntity reactor, boolean paid) {
        EndgamePanels.tick(reactor);
        if (reactor.getLevel() == null || !MachineHum.due(reactor.getLevel(), reactor.getBlockPos())) return paid;
        Object state = managed(reactor, "reactorState");
        if (!(state instanceof Enum<?> e) || !"RUNNING".equals(e.name())) return paid;
        com.cybersicilian.exile_core.progress.OperatorCredit.completed(reactor);
        MachineHum.hum(reactor.getLevel(), reactor.getBlockPos(), reactor.getBlockState());
        return paid || MachineRuns.worked(reactor);
    }

    // ---- Re:Avaritia ----

    /** An empty hand on the compressor, not sneaking: how full the batch is, its metal in the dial. */
    public static boolean compressorHand(@Nullable BlockEntity tile, Player player) {
        if (tile == null || !(player instanceof ServerPlayer sp) || player.isShiftKeyDown()) return false;
        if (!player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()) return false;
        Object count = call(tile, "getMaterialCount"), need = call(tile, "getMaterialsRequired");
        Object material = call(tile, "getMaterialStack");
        if (!(count instanceof Integer c) || !(need instanceof Integer n)) return false;
        if (c <= 0 || n <= 0 || !(material instanceof ItemStack m)) { Cue.no(sp, tile.getBlockPos(), Why.EMPTY); return true; }
        Cue.glance(sp, tile.getBlockPos(), Cue.Gauge.FILL, Math.min(1.0, c / (double) n), m);
        return true;
    }

    /** An empty hand on a collector, not sneaking: how near the next pile is. */
    public static boolean collectorHand(@Nullable BlockEntity tile, Player player) {
        if (tile == null || !(player instanceof ServerPlayer sp) || player.isShiftKeyDown()) return false;
        if (!player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()) return false;
        Object total = call(tile, "getProductionTicks");
        Object made = call(tile, "getProduction");
        Integer progress = intField(tile, "progress");
        if (!(total instanceof Integer t) || t <= 0 || progress == null) return false;
        Cue.glance(sp, tile.getBlockPos(), Cue.Gauge.TIME, Math.min(1.0, progress / (double) t),
                made instanceof ItemStack s ? s : ItemStack.EMPTY);
        return true;
    }

    /** A compressor finished a singularity: the owner's first one pays; it hums while it presses. */
    public static void compressorMade(BlockEntity tile) {
        MachineRuns.worked(tile);
        EndgamePanels.of(tile).ifPresent(com.cybersicilian.exile_core.multiblock.panel.MachineHost::refreshPlate);
    }

    /** A collector at work: it hums, and the owner's first pile pays (returns whether that is settled). */
    public static boolean collectorWorking(BlockEntity tile, boolean paid) {
        EndgamePanels.tick(tile);
        if (tile.getLevel() == null || !MachineHum.due(tile.getLevel(), tile.getBlockPos())) return paid;
        MachineHum.hum(tile.getLevel(), tile.getBlockPos(), tile.getBlockState());
        return paid || MachineRuns.worked(tile);
    }

    // ---- reflection ----

    @Nullable
    static Object call(Object target, String name) { return call(target, name, new Class<?>[0]); }

    @Nullable
    static Object call(Object target, String name, Class<?>[] types, Object... args) {
        try {
            Method m = find(target.getClass(), name, types);
            if (m == null) return null;
            m.setAccessible(true);
            return m.invoke(target, args);
        } catch (ReflectiveOperationException | RuntimeException broken) {
            return null;
        }
    }

    @Nullable
    private static Method find(Class<?> type, String name, Class<?>[] types) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try { return c.getDeclaredMethod(name, types); } catch (NoSuchMethodException next) { /* up */ }
        }
        return null;
    }

    @Nullable
    private static Field field(Class<?> type, String name) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try { Field f = c.getDeclaredField(name); f.setAccessible(true); return f; }
            catch (NoSuchFieldException next) { /* up */ }
        }
        return null;
    }

    /** The value inside one of Brandon's Core's {@code Managed*} fields ({@code get()}), or null. */
    @Nullable
    static Object managed(Object target, String name) {
        try {
            Field f = field(target.getClass(), name);
            Object holder = f == null ? null : f.get(target);
            return holder == null ? null : call(holder, "get");
        } catch (ReflectiveOperationException | RuntimeException broken) {
            return null;
        }
    }

    static double managedFloat(Object target, String name) {
        return managed(target, name) instanceof Number n ? Math.max(0, Math.min(1, n.doubleValue())) : 0;
    }

    static boolean managedBool(Object target, String name) {
        return Boolean.TRUE.equals(managed(target, name));
    }

    static void setManagedBool(Object target, String name, boolean value) {
        try {
            Field f = field(target.getClass(), name);
            Object holder = f == null ? null : f.get(target);
            if (holder != null) call(holder, "set", new Class<?>[] {boolean.class}, value);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // the guide stays as it was
        }
    }

    /** A field's value, searched up the class tree, or null. */
    @Nullable
    static Object fieldValue(Object target, String name) {
        try {
            Field f = field(target.getClass(), name);
            return f == null ? null : f.get(target);
        } catch (ReflectiveOperationException | RuntimeException broken) {
            return null;
        }
    }

    /** A static field's value, or null. */
    @Nullable
    static Object staticValue(Class<?> type, String name) {
        try {
            Field f = field(type, name);
            return f == null ? null : f.get(null);
        } catch (ReflectiveOperationException | RuntimeException broken) {
            return null;
        }
    }

    @Nullable
    static Integer intField(Object target, String name) {
        try {
            Field f = field(target.getClass(), name);
            return f == null ? null : f.getInt(target);
        } catch (ReflectiveOperationException | RuntimeException broken) {
            return null;
        }
    }
}
