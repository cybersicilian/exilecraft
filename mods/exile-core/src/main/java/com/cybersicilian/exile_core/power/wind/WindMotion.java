package com.cybersicilian.exile_core.power.wind;

import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;

/** An angle anchor outlives a chunk unload, but is never a source of shaft power. */
final class WindMotion {
    private WindMotion() {}
    private static final String ANCHOR = "sail_pose";

    static boolean sample(FormedMachine m, WindMill.Reading read) {
        var level = m.level();
        long now = level.getGameTime();
        var pivot = WindMill.shaft(m).orElse(null);
        float actual = pivot != null && read.halt() == null ? WindShafts.measured(level, pivot) : 0;
        var pose = m.data().getCompound(ANCHOR);
        String status = read.halt() != null ? read.halt().name().toLowerCase(Locale.ROOT)
                : actual == 0 ? "stalled" : "turning";
        boolean haltNow = read.halt() == WindMill.Halt.SWEEP || read.halt() == WindMill.Halt.SHAFT;
        if (pose.isEmpty() || pose.getFloat("rpm") != actual || !status.equals(pose.getString("status"))
                || pose.getLong("start") > now) {
            long elapsed = Math.max(0, now - pose.getLong("start"));
            double angle = position(pose, elapsed);
            float from = haltNow ? 0f : velocity(pose, elapsed);
            int ramp = from == actual ? 0 : read.halt() == WindMill.Halt.BRAKE ? 6 : 14;
            pose = new CompoundTag();
            pose.putLong("start", now);
            pose.putDouble("angle", angle);
            pose.putFloat("from_rpm", from);
            pose.putFloat("rpm", actual);
            pose.putInt("ramp", ramp);
            pose.putString("status", status);
            m.data().put(ANCHOR, pose);
        }
        var state = pose.copy();
        state.putInt("cloth", MachineSettings.get(m, WindMill.CLOTH));
        state.putInt("sails", Bays.count(m));
        state.putInt("tower", Bays.count(m, "tower"));
        state.putFloat("wind", read.wind());
        state.putFloat("generated", read.rpm());
        if (pivot != null) state.putLong("shaft", MachineActivity.local(m, pivot).asLong());
        if (read.at() != null) state.putLong("at", MachineActivity.local(m, read.at()).asLong());
        return MachineActivity.sample(m, state);
    }

    private static float velocity(CompoundTag pose, long age) {
        int n = pose.getInt("ramp");
        if (age >= n) return pose.getFloat("rpm");
        float a = pose.getFloat("from_rpm");
        return a + (pose.getFloat("rpm") - a) * age / n;
    }

    static double position(CompoundTag pose, long age) {
        long accel = Math.min(Math.max(0, pose.getInt("ramp")), age);
        double turns = .5 * (pose.getFloat("from_rpm") + velocity(pose, accel)) * accel
                + (double) pose.getFloat("rpm") * (age - accel);
        // A 20:16 bevel returns both shafts to their original marks after four turns.
        double angle = (pose.getDouble("angle") + .3 * turns) % 1440;
        return angle < 0 ? angle + 1440 : angle;
    }
}
