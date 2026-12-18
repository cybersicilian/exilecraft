package com.cybersicilian.exile_core.gadget;

import com.cybersicilian.exile.rules.gadget.Hooks;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.phys.Vec3;

/**
 * The lines a client knows of, by their holder's entity id ({@link Lines.Sync}): plain data with no client classes,
 * so the payload's handler can name it on a server too. {@code client/LineClient} draws them and moves the local
 * player along their own.
 */
public final class ClientLines {
    /** A line as a client holds it; {@code length} changes as the local player's winch winds. */
    public static final class Held {
        public final Hooks.Hook hook;
        public final Vec3 anchor;
        public final int target;
        public final double reach;
        public final boolean draws;
        public double length;

        Held(Hooks.Hook hook, Vec3 anchor, int target, double length, double reach, boolean draws) {
            this.hook = hook;
            this.anchor = anchor;
            this.target = target;
            this.length = length;
            this.reach = reach;
            this.draws = draws;
        }
    }

    public static final Map<Integer, Held> HELD = new ConcurrentHashMap<>();

    private ClientLines() {}

    static void set(Lines.Sync msg) {
        Hooks.Hook hook = Hooks.byId(msg.hook());
        if (hook == null) HELD.remove(msg.holder());
        else HELD.put(msg.holder(), new Held(hook, msg.anchor(), msg.target(), msg.length(), msg.reach(), msg.draws()));
    }
}
