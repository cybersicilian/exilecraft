package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.sky.CelestialEvents;
import com.cybersicilian.exile.rules.sky.Dir;
import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.sky.SkySight;
import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/** A sheet stays in the selected hand until an uninterrupted, local exposure ends.
 * The plate never reserves stock, a saved player identity or a remote target. */
final class SkyPlate {
    private SkyPlate() {}
    private static final Map<FormedMachine, Exposure> ACTIVE = new WeakHashMap<>();
    private static final int DEFAULT_PERIOD = 40;

    enum Mode {
        SIGHT, NAVIGATION, CALENDAR, ALIGNMENT;
        String id() { return name().toLowerCase(Locale.ROOT); }
        static Mode at(String part, boolean crouching) {
            if (part.equals(Observatory.ORRERY)) return crouching ? ALIGNMENT : CALENDAR;
            return crouching ? NAVIGATION : SIGHT;
        }
    }

    record Reading(String target, Dir ray, Sky.View view, boolean night, int phase) {}
    private record Exposure(UUID reader, InteractionHand hand, ItemStack sheet, BlockPos at, Mode mode,
                            String target, int phase, long start, int ticks, long checked, long skyTime, long housing) {
        Exposure checkedAt(long now, long time) {
            return new Exposure(reader, hand, sheet, at, mode, target, phase, start, ticks, now, time, housing);
        }
    }

    private static long housing(FormedMachine m) {
        return m instanceof FormedMasterBlockEntity master ? master.housingRevision() : 0;
    }

    static JsonObject rules() {
        return MultiblockTable.INSTANCE.get(Observatory.ID).map(d -> d.properties().get("observatory"))
                .filter(v -> v.isJsonObject()).map(v -> v.getAsJsonObject()).orElseGet(JsonObject::new);
    }

    static int duration(JsonObject rules) {
        var n = rules.get("exposure_ticks");
        if (n != null && n.isJsonPrimitive() && n.getAsJsonPrimitive().isNumber()) {
            try {
                int ticks = n.getAsBigDecimal().intValueExact();
                if (ticks >= 5 && ticks <= 400) return ticks;
            } catch (ArithmeticException | NumberFormatException invalid) { return DEFAULT_PERIOD; }
        }
        return DEFAULT_PERIOD;
    }

    static Reading sight(Sky.View v, boolean night, int phase, Mode mode) {
        if (mode != Mode.NAVIGATION && night && v.moon().y() > 0)
            return new Reading("moon", v.moon(), v, true, phase);
        if (mode != Mode.NAVIGATION && !night && v.sun().y() > 0)
            return new Reading("sun", v.sun(), v, false, phase);
        boolean north = v.pole().y() >= 0;
        return new Reading(north ? "north_pole" : "south_pole", north ? v.pole() : v.pole().scale(-1), v, night, phase);
    }

    private static @Nullable Reading read(ServerLevel level, BlockPos eye, Mode mode) {
        if (!LocalSky.drawsOverworldSky(level) || !level.isLoaded(eye) || !level.canSeeSky(eye.above())) return null;
        return sight(SkySight.at(level, eye), LocalSky.nightAt(level, eye), level.getMoonPhase(), mode);
    }

    static boolean blank(ItemStack sheet) {
        return sheet.is(Items.PAPER) && ItemStack.isSameItemSameComponents(sheet, new ItemStack(Items.PAPER));
    }

    private static boolean allowed(FormedMachine m, ServerPlayer player, BlockPos at) {
        var level = player.serverLevel();
        return player.isAlive() && !player.isSpectator() && level == m.level() && player.canInteractWithBlock(at, 1)
                && level.mayInteract(player, at) && level.mayInteract(player, m.controllerPos())
                && FormedParts.loadedMaster(level, m.controllerPos()).orElse(null) == m
                && FormedParts.loadedMaster(level, at).orElse(null) == m;
    }

    static void begin(FormedMachine m, ServerPlayer player, InteractionHand hand, String part, BlockPos at) {
        if (!allowed(m, player, at)) return;
        if (ACTIVE.containsKey(m) || !MachineSettings.running(m)) {
            Cue.no(player, at, Why.BUSY);
            return;
        }
        var sheet = player.getItemInHand(hand);
        if (!blank(sheet)) {
            Cue.no(player, at, Why.WRONG_TOOL);
            return;
        }
        var level = player.serverLevel();
        var mode = Mode.at(part, player.isShiftKeyDown());
        var eye = Observatory.telescope(m).orElse(null);
        var reading = eye == null ? null : read(level, eye, mode);
        if (reading == null || (mode == Mode.NAVIGATION && !reading.night())) {
            Cue.no(player, at, reading == null ? Why.MISSING : Why.TIME);
            return;
        }
        if (sheet.getCount() > 1 && player.getInventory().getFreeSlot() < 0) {
            Cue.no(player, at, Why.FULL);
            return;
        }
        var job = new Exposure(player.getUUID(), hand, sheet, at.immutable(), mode, reading.target(), reading.phase(),
                level.getGameTime(), duration(rules()), level.getGameTime(), level.getDayTime(), housing(m));
        ACTIVE.put(m, job);
        publish(m, reading, job);
    }

    static void clear(FormedMachine m) { ACTIVE.remove(m); }

    static void tick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        var job = ACTIVE.get(m);
        long now = level.getGameTime();
        if (job == null && !MachineActivity.state(m.data()).isEmpty()
                && Math.floorMod(now + m.controllerPos().asLong(), 20) != 0) return;
        var eye = Observatory.telescope(m).orElse(null);
        var reading = eye == null ? null : read(level, eye, job == null ? Mode.SIGHT : job.mode());
        if (job != null) {
            var player = level.getServer().getPlayerList().getPlayer(job.reader());
            long elapsed = now - job.start();
            if (now == job.checked()) return;
            long step = level.getDayTime() - job.skyTime();
            if (now - job.checked() != 1 || step < 0 || step > 1 || job.housing() != housing(m)
                    || reading == null || elapsed < 0 || elapsed > job.ticks() || !MachineSettings.running(m)
                    || player == null || !allowed(m, player, job.at()) || player.getItemInHand(job.hand()) != job.sheet()
                    || !blank(job.sheet()) || job.phase() != reading.phase() || !reading.target().equals(job.target())
                    || (job.mode() == Mode.NAVIGATION && !reading.night())) {
                clear(m);
                if (player != null && player.level() == level && player.canInteractWithBlock(job.at(), 1))
                    Cue.no(player, job.at(), reading == null ? Why.MISSING : Why.TIME);
            } else if (elapsed == job.ticks()) {
                clear(m);
                finish(m, level, player, eye, reading, job);
            } else {
                ACTIVE.put(m, job.checkedAt(now, level.getDayTime()));
                if (elapsed % 5 != 0) return;
            }
        }
        if (job != null && !ACTIVE.containsKey(m) && eye != null) reading = read(level, eye, Mode.SIGHT);
        publish(m, reading, ACTIVE.get(m));
    }

    private static void finish(FormedMachine m, ServerLevel level, ServerPlayer player, BlockPos eye,
                               Reading reading, Exposure job) {
        var inventory = player.getInventory();
        int slot = inventory.getFreeSlot();
        if (job.sheet().getCount() > 1 && slot < 0) {
            Cue.no(player, job.at(), Why.FULL);
            return;
        }
        var chart = SkyRecord.create(level, eye, reading, job.mode(), rules());
        if (job.sheet().getCount() == 1) {
            player.setItemInHand(job.hand(), chart);
        } else {
            job.sheet().shrink(1);
            inventory.setItem(slot, chart);
        }
        inventory.setChanged();
        MachineActivity.emit(m, "sky_record", 16, eye, job.at(), chart, 1, job.mode().ordinal(), reading.phase());
        MachineRecord.observe(m, 1);
        Cue.done(level, job.at());
        m.changed();
    }

    private static void publish(FormedMachine m, @Nullable Reading r, @Nullable Exposure job) {
        var state = new CompoundTag();
        String status = !MachineSettings.running(m) ? "held" : r == null ? "blocked"
                : job != null ? "exposing" : r.night() ? "night" : "day";
        state.putString("status", status);
        if (r != null) {
            state.putBoolean("night", r.night());
            state.putInt("phase", r.phase());
            SkySight.target(state, r.target(), r.ray(), m.rotation());
            state.putFloat("sun_altitude", (float) r.view().sunAltitude());
            state.putFloat("moon_altitude", (float) r.view().moon().altitude());
            state.putFloat("obscured", (float) CelestialEvents.obscured(r.view().sun(), r.view().moon()));
            float focus = (float) Math.hypot(r.ray().x(), r.ray().z());
            state.putFloat("focus", focus);
        }
        if (job != null) {
            state.putLong("start", job.start());
            state.putInt("period", job.ticks());
            state.putString("mode", job.mode().id());
        }
        if (MachineActivity.sample(m, state)) m.changed();
    }
}
