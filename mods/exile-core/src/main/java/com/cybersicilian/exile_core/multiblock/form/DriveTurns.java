package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.DriveConversion;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** One physical drive can advance the same member in any one tick. The partial revolution
 * belongs to the machine across refits and chunk unload, never to an item in a player's hand. */
final class DriveTurns {
    private DriveTurns() {}
    private static final String TURN = HandProcess.ROTATION;
    private static final String TICK = "shaft_at", DRIVE = "shaft_drive", SPEED = "shaft_step";
    private static final String FROM = "shaft_from", TO = "shaft_to";
    private static final String MOTOR = "motor_fe", BEAM = "beam_fe", SHOT = "beam_incident";
    private static final String[] FIELDS = {TICK, DRIVE, SPEED, FROM, TO, MOTOR, BEAM, SHOT, TURN};

    static boolean full(FormedMachine m) {
        return DriveConversion.remaining(m.data().getInt(TURN)) == 0;
    }

    static boolean open(FormedMachine m) {
        return !full(m) && (!m.data().contains(TICK) || m.data().getLong(TICK) != m.level().getGameTime());
    }

    static String driver(FormedMachine m) {
        return switch (m.data().getString(DRIVE)) {
            case "motor" -> "motor";
            case "beam" -> "beam";
            default -> "shaft";
        };
    }

    static int motor(FormedMasterBlockEntity m, FramePort port, BlockPos at, boolean optical, int packet) {
        return step(m, port, at, DriveConversion.MOTOR_RPM, optical ? "beam" : "motor", packet);
    }

    static int shaft(FormedMasterBlockEntity m, FramePort port, BlockPos at, int rpm) {
        return step(m, port, at, rpm, "shaft", 0);
    }

    private static int step(FormedMasterBlockEntity m, FramePort port, BlockPos at, int rpm, String drive, int packet) {
        if (!open(m) || port.link().master() != m || !port.open()) return 0;
        var data = m.data();
        int previous = Math.max(0, data.getInt(TURN));
        int n = DriveConversion.turn(previous, rpm);
        if (n <= 0) return 0;
        long now = m.level().getGameTime();
        long from = MachineActivity.local(m, at).asLong();
        boolean first = previous == 0 || !drive.equals(data.getString(DRIVE))
                || data.getLong(TICK) != now - 1 || data.getLong(FROM) != from;
        data.putString(DRIVE, drive);
        data.putInt(TURN, previous + n);
        data.putInt(SPEED, n);
        data.putLong(TICK, now);
        data.putLong(FROM, from);
        data.putLong(TO, MachineActivity.local(m, port.link().pos()).asLong());
        if (!drive.equals("shaft")) {
            add(data, MOTOR, DriveConversion.MOTOR_FE);
            if (drive.equals("beam")) {
                add(data, BEAM, DriveConversion.incident(DriveConversion.MOTOR_FE));
                add(data, SHOT, packet);
            }
        }
        // Slow shafts keep every paid tick. Only send a new display sample every other tick.
        if (first || (now & 1) == 0 || full(m)) m.changed();
        else m.setChanged();
        return n;
    }

    private static void add(CompoundTag data, String name, int n) {
        data.putLong(name, Math.max(0L, data.getLong(name)) + n);
    }

    static void settled(FormedMachine m, CompoundTag receipt) {
        for (String key : FIELDS) {
            var value = m.data().get(key);
            if (value == null) continue;
            receipt.put(key, value.copy());
            m.data().remove(key);
        }
    }
}
