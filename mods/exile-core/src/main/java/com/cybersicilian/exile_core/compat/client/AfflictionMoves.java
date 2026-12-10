package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.anim.HeldCondition;
import com.cybersicilian.exile_core.anim.Moves;
import com.cybersicilian.exile_core.anim.client.SoundMoves;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Vampirism and Werewolves as afflictions on the body (docs/animation.md, lane 3, #2885; afflictions on any species,
 * #2881): the werewolf turn ({@code combat/werewolf_transform}), the form held ({@code combat/werewolf_form}) and the
 * turn back ({@code combat/werewolf_revert}); the howl ({@code combat/howl}); a bite ({@code combat/feed_bite}) and a
 * vampire's feeding held ({@code combat/feeding}). The clips bend the player's own species body, so a bitten Runehand
 * hunches as a Runehand.
 *
 * <p>Neither mod is compiled against: the form and the feed are read by name (Werewolves'
 * {@code WerewolfPlayer.get(p).getForm().isTransformed()}, Vampirism's {@code VampirePlayer.get(p).getFeedProgress()}),
 * a few times a second, and the howl and bites by their sounds. A read that fails turns its part off, once, with a log
 * line; the rest goes on.
 */
public final class AfflictionMoves {
    static final ResourceLocation HOWL = ResourceLocation.fromNamespaceAndPath("werewolves", "entity.werewolf.howl"),
            WOLF_BITE = ResourceLocation.fromNamespaceAndPath("werewolves", "entity.werewolf.bite"),
            VAMPIRE_BITE = ResourceLocation.fromNamespaceAndPath("vampirism", "entity.vampire_bite");
    static final String WEREWOLF_PLAYER = "de.teamlapen.werewolves.entities.player.werewolf.WerewolfPlayer",
            VAMPIRE_PLAYER = "de.teamlapen.vampirism.entity.player.vampire.VampirePlayer";
    /** Ticks between reads of the form and the feed. */
    static final int EVERY = 4;

    private static final HeldCondition FORM = new HeldCondition("combat/werewolf_form"), FEEDING = new HeldCondition("combat/feeding");
    private static Method wolfGet, wolfForm, formTransformed, vampireGet, feedProgress;
    private static int tick;

    private AfflictionMoves() {}

    public static void init(boolean vampirism, boolean werewolves) {
        if (werewolves) {
            SoundMoves.on(HOWL, "combat/howl");
            SoundMoves.on(WOLF_BITE, "combat/feed_bite");
            try {
                Class<?> player = Class.forName(WEREWOLF_PLAYER);
                wolfGet = player.getMethod("get", Player.class);
                wolfForm = player.getMethod("getForm");
                formTransformed = wolfForm.getReturnType().getMethod("isTransformed");
            } catch (ReflectiveOperationException | LinkageError ex) {
                off("Werewolves' form", ex);
            }
        }
        if (vampirism) {
            SoundMoves.on(VAMPIRE_BITE, "combat/feed_bite");
            try {
                Class<?> player = Class.forName(VAMPIRE_PLAYER);
                vampireGet = player.getMethod("get", Player.class);
                feedProgress = player.getMethod("getFeedProgress");
            } catch (ReflectiveOperationException | LinkageError ex) {
                off("Vampirism's feeding", ex);
            }
        }
        NeoForge.EVENT_BUS.addListener(AfflictionMoves::onTick);
    }

    private static void onTick(ClientTickEvent.Post e) {
        if (++tick % EVERY != 0) return;
        LocalPlayer p = Minecraft.getInstance().player;
        boolean form = p != null && transformed(p);
        if (FORM.set(form)) Moves.moment(form ? "combat/werewolf_transform" : "combat/werewolf_revert");
        FEEDING.set(p != null && feeding(p));
    }

    private static boolean transformed(LocalPlayer p) {
        if (formTransformed == null) return false;
        try {
            Object form = wolfForm.invoke(wolfGet.invoke(null, p));
            return form != null && (Boolean) formTransformed.invoke(form);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            formTransformed = null;
            off("Werewolves' form", ex);
            return false;
        }
    }

    private static boolean feeding(LocalPlayer p) {
        if (feedProgress == null) return false;
        try {
            return ((Number) feedProgress.invoke(vampireGet.invoke(null, p))).floatValue() > 0;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            feedProgress = null;
            off("Vampirism's feeding", ex);
            return false;
        }
    }

    private static void off(String what, Throwable why) {
        ExileCore.LOGGER.warn("Body animation: {} is not readable, so it is not animated ({})", what, why.toString());
    }
}
