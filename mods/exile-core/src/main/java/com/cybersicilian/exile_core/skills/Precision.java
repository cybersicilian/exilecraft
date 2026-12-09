package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
 * <p>The Measure Twice branch (#2141):
 * <ul>
 *   <li><b>Rule of Thumb</b>: sneaking, the block you look at shows how many blocks away it is (client,
 *       {@code skills/client/RuleOfThumb}).</li>
 *   <li><b>Exact Change</b>: a merchant's price rounds your way, never theirs ({@link #exactChange}; Exile Commons'
 *       {@code Market} and {@code ShopLots}).</li>
 *   <li><b>Measure Twice</b>: each ingredient that goes into a brew, or into a chemist's batch, has a 10% chance not to
 *       be used up ({@link #spares}, {@link #spareBatch}).</li>
 *   <li><b>Dead Reckoning</b>: the instrument roll keeps your last fix for a minute after the sky closes (client,
 *       {@code survey/client/InstrumentRoll}, {@code Readings.keepsFix}).</li>
 *   <li><b>Hairline</b>: a hit that leaves a foe under 2% of its health finishes it.</li>
 * </ul>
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

    public static final String RULE_OF_THUMB = "precision.rule_of_thumb", EXACT_CHANGE = "precision.exact_change",
            MEASURE_TWICE = "precision.measure_twice", DEAD_RECKONING = "precision.dead_reckoning";
    /** Measure Twice: the chance an ingredient is not used up. */
    static final double SPARED = 0.1;
    /** The chemist's bench's workshop domain, whose batches Measure Twice spares. */
    static final String LAB = "lab";

    /** Exact Change: whether this customer's prices round their way. */
    public static boolean exactChange(Player p) {
        return p instanceof ServerPlayer sp && NicheActs.real(sp) && ExileSkills.has(sp, EXACT_CHANGE);
    }

    /** Measure Twice: whether the one ingredient this brewer just put in is spared (10% with the perk). */
    public static boolean spares(ServerPlayer p) {
        return NicheActs.real(p) && ExileSkills.has(p, MEASURE_TWICE) && p.getRandom().nextDouble() < SPARED;
    }

    /** Measure Twice at a chemist's bench: each unit a batch in {@code domain} took comes back to {@code back} at 10%. */
    public static void spareBatch(ServerPlayer p, String domain, List<ItemStack> taken, Consumer<ItemStack> back) {
        if (!LAB.equals(domain) || !NicheActs.real(p) || !ExileSkills.has(p, MEASURE_TWICE)) return;
        for (ItemStack s : taken) {
            int kept = 0;
            for (int i = 0; i < s.getCount(); i++) if (p.getRandom().nextDouble() < SPARED) kept++;
            if (kept > 0) back.accept(s.copyWithCount(kept));
        }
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
