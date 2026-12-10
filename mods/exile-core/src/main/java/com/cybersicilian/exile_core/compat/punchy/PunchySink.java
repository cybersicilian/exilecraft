package com.cybersicilian.exile_core.compat.punchy;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.anim.Moves;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import punchy.api.PunchyApi;

/**
 * {@link Moves.Sink} over Punchy!'s public API (wiki.punchymod.com/punchy/api, API version 3, Punchy! 3.2).
 *
 * <ul>
 *   <li>A moment is {@code PunchyApi.moment("exile:<system>/<beat>")}: compat {@code triggerable} entries
 *       ({@code "on"}) and rule-file {@code moments}/{@code camera_kicks} hear it.</li>
 *   <li>A condition is pushed with {@code PunchyApi.setCondition(owner, "exile:<system>/<state>", on)}: rules and
 *       compat entries read it in {@code when}/{@code unless}.</li>
 *   <li>A clip is {@code PunchyApi.playClip(owner, ClipRequest.named(name))}, first person. The clip for
 *       {@code exile:hands/ledger_shut} is named {@code exile.hands.ledger_shut} ({@link #clipName}).</li>
 * </ul>
 *
 * <p>Third person: Punchy!'s {@code playThirdPersonClip} plays only Punchy!'s own {@code player_3_p} clips, and
 * Punchy! Moves' only API ({@code punchymoves.api.client.AnimationIntent}) asks it to yield and plays no clips, so
 * third-person clips come from Moves' compat files (held item, use, Better Combat attacks) or, for work beats, from
 * our own {@code WorkPose} while {@link MovesYield} has Moves step aside; never from here. Moves is computed on each client; see docs/animation.md, "Who sees what".
 *
 * <p>Moments and clip requests may come from any thread (Punchy! queues them to the next tick); conditions are handed
 * to the client thread. A refused call logs once and never throws into the caller.
 */
final class PunchySink implements Moves.Sink {
    /** Our registration id with Punchy!; {@code PunchyApi.remove(OWNER)} would take back everything we started. */
    static final String OWNER = ExileCore.MODID;
    /** The API calls used here (moment, setCondition, playClip with ClipRequest) are all in version 3. */
    private static final int NEEDS_API = 3;

    private static volatile boolean warned;

    private PunchySink() {}

    static void install() {
        int version;
        try {
            version = PunchyApi.version();
        } catch (LinkageError e) {   // Punchy! 3.1 and older have no version(): API 1
            version = 1;
        }
        if (version < NEEDS_API) {
            ExileCore.LOGGER.warn("Punchy! API {} is older than {}: body animation stays off", version, NEEDS_API);
            return;
        }
        Moves.install(new PunchySink());
        ExileCore.LOGGER.info("Punchy! API {}: Exile moves go to Punchy!", version);
    }

    /** {@code exile:hands/ledger_shut} → {@code exile.hands.ledger_shut}: clip names are global text in Punchy! */
    static String clipName(ResourceLocation clip) {
        return clip.getNamespace() + "." + clip.getPath().replace('/', '.');
    }

    @Override
    public void moment(ResourceLocation id) {
        try {
            PunchyApi.moment(id.toString());
        } catch (RuntimeException | LinkageError e) {
            refused("moment " + id, e);
        }
    }

    @Override
    public void play(ResourceLocation clip) {
        try {
            PunchyApi.playClip(OWNER, PunchyApi.ClipRequest.named(clipName(clip)));
        } catch (RuntimeException | LinkageError e) {
            refused("clip " + clip, e);
        }
    }

    @Override
    public void condition(ResourceLocation id, boolean on) {
        String name = id.toString();
        Minecraft.getInstance().execute(() -> {
            try {
                PunchyApi.setCondition(OWNER, name, on);
            } catch (RuntimeException | LinkageError e) {
                refused("condition " + name, e);
            }
        });
    }

    private static void refused(String what, Throwable e) {
        if (warned) return;
        warned = true;   // once: a broken call at every beat would flood the log
        ExileCore.LOGGER.warn("Punchy! refused {} ({}); later refusals are not logged", what, e.toString());
    }
}
