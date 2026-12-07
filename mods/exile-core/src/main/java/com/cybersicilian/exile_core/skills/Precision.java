package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Precision, the Sense skill for figures (docs/progression/skills-niche-13.md). The rules are in
 * {@link com.cybersicilian.exile.rules.sense.Figures} and the client's rounding in {@code skills/client/PreciseCards};
 * the level reaches the client with the other Sense levels ({@link Senses#precision}). This pays {@link #READ_FIGURES}
 * when the client reports a card with figures read for an item the player carries, once per kind of item per in-game
 * day, and adds the flat bonus to critical hits.
 */
public final class Precision {
    public static final ResourceLocation READ_FIGURES = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "read_figures");
    /** The flat bonus's stat: more damage on a critical hit. */
    public static final String CRIT_DAMAGE = Senses.PRECISION + ".critical_hit_damage";
    /** Game ticks before the same kind of item teaches again: one in-game day. */
    static final long AGAIN_AFTER = 24_000;

    /** Client to server: a card with figures was read for this item. */
    public record Read(ResourceLocation item) implements CustomPacketPayload {
        public static final Type<Read> TYPE = new Type<>(READ_FIGURES);
        public static final StreamCodec<FriendlyByteBuf, Read> CODEC =
                StreamCodec.of((buf, r) -> buf.writeResourceLocation(r.item), buf -> new Read(buf.readResourceLocation()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** When each player last learned from each kind of item, in game ticks. Kept for the session only. */
    private static final Map<UUID, Map<ResourceLocation, Long>> LAST = new ConcurrentHashMap<>();

    private Precision() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Read.TYPE, Read.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) read(p, msg.item());
                })));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, Precision::onCrit);
        NeoForge.EVENT_BUS.addListener(Precision::onHairline);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> LAST.remove(e.getEntity().getUUID()));
    }

    /** Pays the act when the item is carried and its kind has not taught this player today. */
    static void read(ServerPlayer p, ResourceLocation id) {
        if (!NicheActs.real(p)) return;
        Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        if (item == null || !p.getInventory().hasAnyMatching(s -> s.is(item))) return;
        long now = p.level().getGameTime();
        Map<ResourceLocation, Long> mine = LAST.computeIfAbsent(p.getUUID(), u -> new HashMap<>());
        Long last = mine.get(id);
        if (last != null && now - last < AGAIN_AFTER) return;
        mine.put(id, now);
        ActXpTable.award(p, READ_FIGURES, null, 0);
    }

    /** The flat bonus: a critical hit lands harder by the bonus's share. */
    private static void onCrit(CriticalHitEvent e) {
        if (!e.isCriticalHit() || !(e.getEntity() instanceof ServerPlayer p)) return;
        double bonus = ExileSkills.bonus(p, CRIT_DAMAGE);
        if (bonus > 0) e.setDamageMultiplier((float) (e.getDamageMultiplier() * (1 + bonus)));
    }

    /** Hairline (#2421): a hit that would leave a foe alive with under this share of its health finishes it. */
    public static final String HAIRLINE = "precision.hairline";
    static final float HAIRLINE_SHARE = 0.02F;

    private static void onHairline(LivingDamageEvent.Pre e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p) return;
        LivingEntity hit = e.getEntity();
        float left = hit.getHealth() - e.getNewDamage();
        if (left <= 0 || left >= HAIRLINE_SHARE * hit.getMaxHealth() || !NicheActs.real(p) || !ExileSkills.has(p, HAIRLINE)) return;
        e.setNewDamage(hit.getHealth());
    }
}
