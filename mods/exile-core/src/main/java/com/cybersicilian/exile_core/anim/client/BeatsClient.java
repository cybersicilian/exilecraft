package com.cybersicilian.exile_core.anim.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.Moves;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.cue.client.HandedRenderer;
import java.util.IdentityHashMap;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * The client's end of {@link Beats} (docs/animation.md § Work and crafting, #2884).
 *
 * <ul>
 *   <li>Your own beat becomes the moment {@code exile:work/<verb>} and plays its first-person clip ({@link Moves}), and the family's held condition
 *       {@code exile:work/at_<family>} turns on, off again after {@link #IDLE} ticks with no beat.</li>
 *   <li>Everyone's last beat is kept by entity identity with the tick it landed, for {@link WorkPose} to play on townsfolk and other players.</li>
 * </ul>
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class BeatsClient {
    /** Ticks after the last beat before the station condition clears: a slow stroke pace stays "at the station". */
    public static final int IDLE = 60;

    /** A beat seen: the verb and the entity's {@code tickCount} when it landed. */
    public record Seen(WorkBeat verb, int at, HeldTool tool) {}

    private static final IdentityHashMap<Entity, Seen> SEEN = new IdentityHashMap<>();
    private static String heldFamily = "";
    private static int heldUntil;
    private static int clock;

    private BeatsClient() {}

    /** The last beat {@code entity} worked, or null. Client thread only. */
    public static Seen recent(Entity entity) {
        Seen seen = SEEN.get(entity);
        if (seen != null && interrupted(entity)) {
            SEEN.remove(entity);
            return null;
        }
        return seen;
    }

    private static boolean interrupted(Entity entity) {
        return entity.isRemoved() || !entity.isAlive() || CombatPose.busy(entity);
    }

    static void accept(Beats.Beat beat) {
        if (!WorkBeat.animationsEnabled()) return;
        Minecraft mc = Minecraft.getInstance();
        WorkBeat verb = beat.beat();
        if (verb == null || mc.level == null) return;
        Entity e = mc.level.getEntity(beat.entity());
        if (e == null) return;
        if (interrupted(e)) {
            SEEN.remove(e);
            return;
        }
        Seen seen = new Seen(verb, e.tickCount, HeldTool.capture(e, verb));
        SEEN.put(e, seen);
        if ((verb == WorkBeat.CLAMP || verb == WorkBeat.TIP_IN) && e instanceof net.minecraft.world.entity.player.Player player) {
            HandedRenderer.rememberOffhand(player, seen);
        }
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
    public static void hands(RenderHandEvent event) {
        TwoHandedTool.first(event);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        clock++;
        Minecraft mc = Minecraft.getInstance();
        if (!heldFamily.isEmpty() && (clock > heldUntil || mc.player == null || interrupted(mc.player))) {
            clearFamily();
        }
        // Combat can begin and end while a player is off camera. Never resume the old stroke afterwards.
        if (!SEEN.isEmpty()) {
            SEEN.entrySet().removeIf(entry -> {
                Entity entity = entry.getKey();
                Seen seen = entry.getValue();
                Clips.Clip clip = Clips.get(seen.verb().clip());
                return entity.level() != mc.level || clip == null
                        || entity.tickCount - seen.at() > clip.length() * 20 || interrupted(entity);
            });
        }
    }

    private static void clearFamily() {
        if (!heldFamily.isEmpty()) Moves.condition("work/at_" + heldFamily, false);
        heldFamily = "";
    }

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        SEEN.clear();
        clearFamily();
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
