package com.cybersicilian.exile_core.worktop;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Display;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Pieces on their way from the hand to a {@link Worktop}. A display only glides between two states a client has seen, so
 * a piece is born small at the hand's end of the way and told its place a moment later; the client draws the rest.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
final class Settling {
    /** Ticks the client gets to see where it starts, and that it then takes to arrive. */
    private static final int SEEN = 2, GLIDE = 5;
    static final float SMALL = 0.6F;

    private static final class Piece {
        final Display.ItemDisplay display;
        final Quaternionf rotation;
        final float scale;
        int left = SEEN;

        Piece(Display.ItemDisplay display, Quaternionf rotation, float scale) {
            this.display = display;
            this.rotation = rotation;
            this.scale = scale;
        }
    }

    private static final List<Piece> PIECES = new ArrayList<>();

    private Settling() {}

    /** Lets {@code display}, born {@link #SMALL} away from its place, glide there. */
    static void add(@Nullable Display.ItemDisplay display, Quaternionf rotation, float scale) {
        if (display != null) PIECES.add(new Piece(display, new Quaternionf(rotation), scale));
    }

    /** It has been moved since: leave it where it was put. */
    static void forget(Display.ItemDisplay display) { PIECES.removeIf(p -> p.display == display); }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post e) {
        PIECES.removeIf(p -> {
            if (--p.left > 0) return false;
            land(p);
            return true;
        });
    }

    /** Nothing is saved on its way. */
    @SubscribeEvent
    static void stopping(ServerStoppingEvent e) {
        PIECES.forEach(Settling::land);
        PIECES.clear();
    }

    private static void land(Piece p) {
        if (!p.display.isAlive()) return;
        CompoundTag nbt = p.display.saveWithoutId(new CompoundTag());
        Worktop.pose(nbt, new Vector3f(), p.rotation, new Vector3f(p.scale));
        nbt.putInt("start_interpolation", 0);
        nbt.putInt("interpolation_duration", GLIDE);
        p.display.load(nbt);
    }
}
