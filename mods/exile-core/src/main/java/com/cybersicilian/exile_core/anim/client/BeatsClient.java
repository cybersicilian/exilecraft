package com.cybersicilian.exile_core.anim.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.Moves;
import com.cybersicilian.exile_core.anim.WorkBeat;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * The client's end of {@link Beats} (docs/animation.md § Work and crafting, #2884).
 *
 * <ul>
 *   <li>Your own beat becomes the moment {@code exile:work/<verb>} and plays its first-person clip ({@link Moves}), and the family's held condition
 *       {@code exile:work/at_<family>} turns on, off again after {@link #IDLE} ticks with no beat.</li>
 *   <li>Everyone's last beat is kept by entity id with the tick it landed, for {@link WorkPose} to play on townsfolk and other players.</li>
 * </ul>
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class BeatsClient {
    /** Ticks after the last beat before the station condition clears: a slow stroke pace stays "at the station". */
    public static final int IDLE = 60;

    /** A beat seen: the verb and the entity's {@code tickCount} when it landed. */
    public record Seen(WorkBeat verb, int at) {}

    private static final Int2ObjectOpenHashMap<Seen> SEEN = new Int2ObjectOpenHashMap<>();
    private static String heldFamily = "";
    private static int heldUntil;
    private static int clock;

    private BeatsClient() {}

    /** The last beat {@code entity} worked, or null. Client thread only. */
    public static Seen recent(int entity) {
        return SEEN.get(entity);
    }

    static void accept(Beats.Beat beat) {
        Minecraft mc = Minecraft.getInstance();
        WorkBeat verb = beat.beat();
        if (verb == null || mc.level == null) return;
        Entity e = mc.level.getEntity(beat.entity());
        if (e == null) return;
        SEEN.put(beat.entity(), new Seen(verb, e.tickCount));
        if (e != mc.player) return;
        Moves.moment(verb.moment());   // rules and camera kicks hear it
        Moves.play(verb.moment());   // its first-person clip, exile.work.<verb> (PunchySink.clipName)
        String family = beat.family();
        if (!family.equals(heldFamily)) {
            if (!heldFamily.isEmpty()) Moves.condition("work/at_" + heldFamily, false);
            if (!family.isEmpty()) Moves.condition("work/at_" + family, true);
            heldFamily = family;
        }
        heldUntil = clock + IDLE;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        clock++;
        if (!heldFamily.isEmpty() && clock > heldUntil) {
            Moves.condition("work/at_" + heldFamily, false);
            heldFamily = "";
        }
        if ((clock & 255) == 0 && !SEEN.isEmpty()) {
            // drop beats long played out, and those of entities gone
            Minecraft mc = Minecraft.getInstance();
            SEEN.int2ObjectEntrySet().removeIf(en -> {
                Entity ent = mc.level == null ? null : mc.level.getEntity(en.getIntKey());
                return ent == null || ent.tickCount - en.getValue().at() > 200;
            });
        }
    }

    /** Mod-bus wiring: the packet's client hook and the clip reader. */
    @EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        private Setup() {}

        @SubscribeEvent
        public static void setup(FMLClientSetupEvent e) {
            Beats.onBeat = BeatsClient::accept;
        }

        @SubscribeEvent
        public static void reloaders(RegisterClientReloadListenersEvent e) {
            e.registerReloadListener(new Clips());
        }
    }
}
