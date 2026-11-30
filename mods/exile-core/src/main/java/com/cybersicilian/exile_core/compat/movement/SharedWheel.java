package com.cybersicilian.exile_core.compat.movement;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.stamina.Stamina;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The one stamina wheel (Ian, 2026-11-29: "Paraglider early, cut glider"). Exile Core's {@link Stamina} meter is the
 * wheel; Paraglider ({@link ParagliderStamina}) and ParCool ({@link ParCoolStamina}) read it and spend from it, so a
 * glide, a wall-run and a sprint all draw on one bar and Agility's discount applies to all of them.
 * <p>Both mods count in larger units than Exile's 100-point bar (Paraglider: 1000 per wheel; ParCool: 2000 by default),
 * so their amounts are scaled by {@link #SCALE} on the way in and out.
 */
public final class SharedWheel {
    /** One Paraglider or ParCool point is a tenth of an Exile point: a full Paraglider wheel is Exile's whole bar. */
    public static final double SCALE = 0.1;

    private SharedWheel() {}

    /** The reading this side can see: the server's meter, or the local player's last sync on the client. */
    public static double value(Player player) {
        return enabled(player) ? Stamina.get(player) / SCALE : max(player);
    }

    public static double max(Player player) {
        return Stamina.max(player) / SCALE;
    }

    /** Off when the gamerule is off or the player is exempt; then neither mod ever runs dry. */
    public static boolean enabled(Player player) {
        if (player.isCreative() || player.isSpectator()) return false;
        return !player.level().isClientSide || Stamina.ClientState.get().enabled();
    }

    /** Spend in the other mod's units. On the server it spends now; on the client it asks the server to. */
    public static void spend(Player player, double amount) {
        if (!(amount > 0.0) || !Double.isFinite(amount)) return;
        float cost = (float) (amount * SCALE);
        if (player instanceof ServerPlayer sp) Stamina.spend(sp, cost);
        else if (player.level().isClientSide && player.isLocalPlayer()) PacketDistributor.sendToServer(new Spend(cost));
    }

    /**
     * Run-dry latch, as Paraglider has always worked: empty at zero, and still empty until the bar is full again, so a
     * glider at zero drops instead of stuttering on each second of regen. Server and client see the same endpoints
     * because Exile's sync always sends zero and full.
     */
    public static final class Latch {
        private boolean depleted;

        public boolean update(Player player) {
            if (!enabled(player)) return depleted = false;
            double value = value(player);
            if (value <= 0.0) depleted = true;
            else if (value >= max(player)) depleted = false;
            return depleted;
        }

        public boolean depleted() { return depleted; }
    }

    /** Client to server: a ParCool action's cost, in Exile points. The server clamps it to the bar. */
    public record Spend(float amount) implements CustomPacketPayload {
        public static final Type<Spend> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "shared_wheel_spend"));
        public static final StreamCodec<FriendlyByteBuf, Spend> CODEC =
                StreamCodec.of((buf, s) -> buf.writeFloat(s.amount), buf -> new Spend(buf.readFloat()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void registerPayload(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional()
                .playToServer(Spend.TYPE, Spend.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer player) || !Float.isFinite(msg.amount())) return;
                    Stamina.spend(player, Math.clamp(msg.amount(), 0.0F, Stamina.max(player)));
                })));
    }
}
