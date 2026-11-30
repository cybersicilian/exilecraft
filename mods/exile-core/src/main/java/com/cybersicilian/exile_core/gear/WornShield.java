package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile_core.ExileCore;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The worn shield (exile-rules {@link com.cybersicilian.exile.rules.WornShield}; Ian, 2026-11-30): a shield in the
 * shield slot blocks as if held. When the player holds use with an empty off hand and the main hand doesn't take the
 * use, the client draws the shield into the off hand ({@code client/WornShieldClient}) and tells the server, which moves
 * it there before the use arrives; once the player stops blocking it goes back to the slot. Durability, cooldowns and
 * disabling by axes are the held shield's own, since it is the same stack.
 *
 * <p>Where the slot lives is a {@link Store}: the pack's is Curios' {@code shield} slot type ({@code compat/curios}).
 */
public final class WornShield {
    /** Where a player's worn shield lives. */
    public interface Store {
        /** The worn shield, or empty. Either side. */
        ItemStack worn(Player player);

        /** Puts {@code stack} in the shield slot (empty to clear it). Server only. */
        void wear(Player player, ItemStack stack);
    }

    /** Client to server: draw the worn shield into the empty off hand. */
    public record Draw() implements CustomPacketPayload {
        public static final Type<Draw> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "worn_shield_draw"));
        public static final StreamCodec<FriendlyByteBuf, Draw> CODEC = StreamCodec.unit(new Draw());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static Store store;
    /** Players blocking with a drawn shield, and the game tick it was drawn. Server only. */
    private static final Map<UUID, Long> DRAWN = new HashMap<>();

    private WornShield() {}

    /** Installs the store (once, from compat) and starts listening. */
    public static void install(Store s, IEventBus modBus) {
        if (store != null) throw new IllegalStateException("worn shield store already installed");
        store = s;
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Draw.TYPE, Draw.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) draw(player);
                })));
        NeoForge.EVENT_BUS.addListener(WornShield::tick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) putBack(p);
        });
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent e) -> DRAWN.remove(e.getEntity().getUUID()));
    }

    /** Whether a shield fits the slot: anything that can block as a shield (vanilla's, Tinkers', any mod's). */
    public static boolean isShield(ItemStack stack) {
        return !stack.isEmpty() && stack.canPerformAction(ItemAbilities.SHIELD_BLOCK);
    }

    /** The worn shield, or empty without a store. Either side. */
    public static ItemStack worn(Player player) {
        return store == null ? ItemStack.EMPTY : store.worn(player);
    }

    /** Whether a use with this player's hands draws the worn shield. Either side. */
    public static boolean draws(Player player) {
        return com.cybersicilian.exile.rules.WornShield.draws(player.getOffhandItem().isEmpty(), isShield(worn(player)));
    }

    static void draw(ServerPlayer player) {
        if (!draws(player)) return;
        ItemStack shield = worn(player);
        store.wear(player, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, shield);
        DRAWN.put(player.getUUID(), player.level().getGameTime());
    }

    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Long drawnAt = DRAWN.get(player.getUUID());
        if (drawnAt == null) return;
        boolean blocking = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.OFF_HAND;
        if (com.cybersicilian.exile.rules.WornShield.returns(player.level().getGameTime(), drawnAt, blocking)) putBack(player);
    }

    /** The drawn shield back into its slot, if it is still in the off hand and the slot is still free. */
    static void putBack(ServerPlayer player) {
        if (DRAWN.remove(player.getUUID()) == null) return;
        ItemStack off = player.getOffhandItem();
        if (!isShield(off) || !worn(player).isEmpty()) return;
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        store.wear(player, off);
    }
}
