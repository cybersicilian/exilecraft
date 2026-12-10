package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The tensile draught (#2927): while it lasts, a key ({@code client/TensileKey}) flips the drinker's gravity so they
 * fall up and walk on the ceiling, and flips it back. The flip is a modifier on vanilla's gravity attribute, which
 * the game already syncs to every client, so the attribute is the one state: the drinker's own client moves by it,
 * other clients draw the drinker upside down by it ({@code mixin/TensileFlipMixin}), and both sides move the eye to
 * the head end of the flipped body ({@link #onSize}).
 * <ul>
 *   <li>A flip needs a ceiling: something solid within {@link #REACH} blocks over the drinker's head. Without one the
 *       key refuses (a dull click), and a drinker who walks out from under their ceiling drops back down, so nobody
 *       falls into the sky.</li>
 *   <li>On the ceiling the drinker walks as on a floor: their client counts a ceiling under the feet as ground
 *       ({@link #onTick}), so walking speed and friction are the floor's.</li>
 *   <li>Every drop back to normal gravity (the key again, the draught wearing off, leaving the ceiling) lands soft:
 *       the next landing within {@link #SAFE_TICKS} takes no fall damage. A fall already under way when the drinker
 *       flips is forgotten.</li>
 * </ul>
 * Choice: the camera is not rolled. The body hangs upside down for everyone who sees it and the eye sits at its
 * head, but the drinker's own view stays upright, so mouse and strafe keys keep their meaning and nobody gets sick.
 */
public final class Tensile {
    public static final String TENSILE = "tensile_draught";
    /** How far over the head a ceiling may be for the flip to take and hold. */
    static final double REACH = 32;
    /** Gravity times (1 + this): the drinker's own gravity, mirrored. */
    static final double MIRROR = -2;
    /** A drop back down lands soft if it lands within this long. */
    static final int SAFE_TICKS = 20 * 30;
    /** The ceiling is looked for this often while flipped. */
    static final int CHECK_TICKS = 4;
    static final ResourceLocation FLIP_ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tensile_flip");

    /** Players whose landings are soft, until the game tick. */
    private static final Map<UUID, Long> SAFE_UNTIL = new HashMap<>();
    /** Players whose size was last refreshed flipped, one set per side (the integrated server has its own thread). */
    private static final Set<Player> SHAPED_SERVER = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<Player> SHAPED_CLIENT = Collections.newSetFromMap(new WeakHashMap<>());

    private Tensile() {}

    /** Client to server: the flip key was pressed. */
    public record Flip() implements CustomPacketPayload {
        public static final Type<Flip> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tensile_flip"));
        public static final StreamCodec<FriendlyByteBuf, Flip> CODEC = StreamCodec.unit(new Flip());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Flip.TYPE, Flip.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) toggle(p);
                })));
        NeoForge.EVENT_BUS.addListener(Tensile::onTick);
        NeoForge.EVENT_BUS.addListener(Tensile::onSize);
        NeoForge.EVENT_BUS.addListener(Tensile::onFall);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SAFE_UNTIL.remove(e.getEntity().getUUID()));
    }

    /** Whether this player's gravity is flipped; true on every side that knows the player. */
    public static boolean flipped(Player p) {
        AttributeInstance g = p.getAttribute(Attributes.GRAVITY);
        return g != null && g.hasModifier(FLIP_ID);
    }

    /** The key: flip when the draught and a ceiling allow it, or drop back down. */
    static void toggle(ServerPlayer p) {
        if (flipped(p)) {
            set(p, false);
            return;
        }
        if (AlchemyEffects.level(p, TENSILE) <= 0 || !free(p) || !ceiling(p)) {
            p.playNotifySound(SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.5f, 1.6f);
            return;
        }
        set(p, true);
    }

    /** Neither riding, gliding nor watching: the states a flip would fight. */
    private static boolean free(Player p) {
        return p.isAlive() && !p.isPassenger() && !p.isFallFlying() && !p.isSpectator() && !p.getAbilities().flying;
    }

    /** Something solid within {@link #REACH} blocks over the player's head. */
    static boolean ceiling(Player p) {
        AABB box = p.getBoundingBox();
        double top = Math.min(box.maxY + REACH, p.level().getMaxBuildHeight());
        return top > box.maxY && !p.level().noCollision(p, new AABB(box.minX, box.maxY, box.minZ, box.maxX, top, box.maxZ));
    }

    private static void set(ServerPlayer p, boolean on) {
        AttributeInstance g = p.getAttribute(Attributes.GRAVITY);
        if (g == null) return;
        g.removeModifier(FLIP_ID);
        p.resetFallDistance();
        if (on) {
            // Permanent, so a drinker who logs out on the ceiling is still there when they come back.
            g.addPermanentModifier(new AttributeModifier(FLIP_ID, MIRROR, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            SAFE_UNTIL.remove(p.getUUID());
        } else {
            SAFE_UNTIL.put(p.getUUID(), p.serverLevel().getGameTime() + SAFE_TICKS);
        }
        p.serverLevel().playSound(null, p.blockPosition(), on ? SoundEvents.BREEZE_JUMP : SoundEvents.BREEZE_LAND,
                SoundSource.PLAYERS, 0.7f, on ? 0.6f : 0.8f);
    }

    private static void onTick(PlayerTickEvent.Pre e) {
        Player p = e.getEntity();
        boolean on = flipped(p);
        Set<Player> shaped = p.level().isClientSide ? SHAPED_CLIENT : SHAPED_SERVER;
        if (shaped.contains(p) != on) {   // the eye moves to the head end of the flipped body, and back
            if (on) shaped.add(p);
            else shaped.remove(p);
            p.refreshDimensions();
        }
        if (!on) return;
        if (p.isLocalPlayer() && p.verticalCollision && !p.verticalCollisionBelow) p.setOnGround(true);   // the ceiling is a floor
        if (!(p instanceof ServerPlayer sp)) return;
        sp.resetFallDistance();
        if (AlchemyEffects.level(sp, TENSILE) <= 0 || !free(sp) || sp.tickCount % CHECK_TICKS == 0 && !ceiling(sp)) set(sp, false);
    }

    private static void onSize(EntityEvent.Size e) {
        if (!(e.getEntity() instanceof Player p) || p.level() == null) return;
        if (!(p.level().isClientSide ? SHAPED_CLIENT : SHAPED_SERVER).contains(p)) return;
        EntityDimensions d = e.getNewSize();
        e.setNewSize(d.withEyeHeight(d.height() - d.eyeHeight()));
    }

    private static void onFall(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Long until = SAFE_UNTIL.remove(p.getUUID());
        if (until != null && until >= p.serverLevel().getGameTime()) e.setCanceled(true);
    }
}
