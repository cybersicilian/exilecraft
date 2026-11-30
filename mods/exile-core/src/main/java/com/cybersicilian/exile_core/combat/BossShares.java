package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.IdSet;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Boss drops shared out per player (#889, DESIGN-CALLS bosses 6 and 9). A file in
 * {@code data/<ns>/exile/boss_shares/*.json} names a boss and what each player present at its kill is owed:
 * <pre>{ "boss": "exile_frontier:gale_orrery", "core": "exile_frontier:orrery_gimbal",
 *   "per_player": "exile_core:boss_shares/example" }</pre>
 * <ul>
 *   <li>{@code core}: paid once per player, ever. The boss's own loot table may list it (loot viewers then show it);
 *   that copy is taken out, and each player present who has not had this boss's core gets one, marked as theirs
 *   to pick up. A refight pays only the rest of the table, its repeat table.</li>
 *   <li>{@code per_player}: a loot table rolled once for each player present (gems, a share of coins), as that
 *   player's kill.</li>
 * </ul>
 * Players present are those in the boss's level within {@link PartyScaling#RADIUS} blocks, plus its killer. Machine
 * fake players are never in the level's player list, so they get nothing. Drops another rule cancels (the
 * Recurrence's rush) pay nothing here either. Cores taken are saved on the player ({@link #CORES}), kept through death.
 */
public final class BossShares extends SimpleJsonResourceReloadListener {
    public static final BossShares INSTANCE = new BossShares();

    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    /** The bosses (entity type ids) whose core this player has had. */
    public static final Supplier<AttachmentType<IdSet>> CORES =
            ATTACHMENTS.register("boss_cores", () -> AttachmentType.serializable(IdSet::new).copyOnDeath().build());

    /** One boss's shares, as read from data. */
    public record Share(ResourceLocation boss, Optional<ResourceLocation> core,
                        Optional<ResourceKey<LootTable>> perPlayer) {
        static final Codec<Share> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("boss").forGetter(Share::boss),
                ResourceLocation.CODEC.optionalFieldOf("core").forGetter(Share::core),
                ResourceKey.codec(Registries.LOOT_TABLE).optionalFieldOf("per_player").forGetter(Share::perPlayer)
        ).apply(i, Share::new));
    }

    private volatile Map<ResourceLocation, Share> shares = Map.of();

    private BossShares() { super(new Gson(), "exile/boss_shares"); }

    static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        // Low, after rules that cancel drops outright (the Recurrence) and with FiniteWorld's farm filter.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, INSTANCE::onDrops);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, Share> loaded = new HashMap<>();
        files.forEach((file, json) -> Share.CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(err -> ExileCore.LOGGER.error("Bad boss share {}: {}", file, err))
                .ifPresent(share -> {
                    if (loaded.put(share.boss(), share) != null) {
                        ExileCore.LOGGER.warn("Boss share {} names {} again; the later file wins", file, share.boss());
                    }
                }));
        shares = Map.copyOf(loaded);
        ExileCore.LOGGER.info("Exile Core: {} boss shares", shares.size());
    }

    /** The share for a boss type, if data names one. */
    public Optional<Share> shareFor(LivingEntity boss) {
        return Optional.ofNullable(shares.get(BuiltInRegistries.ENTITY_TYPE.getKey(boss.getType())));
    }

    /** Whether this player has had the core of the boss type {@code boss}. */
    public static boolean coreTaken(ServerPlayer player, ResourceLocation boss) {
        return player.getData(CORES).has(boss.toString());
    }

    private void onDrops(LivingDropsEvent event) {
        LivingEntity boss = event.getEntity();
        if (!(boss.level() instanceof ServerLevel level)) return;
        Optional<Share> found = shareFor(boss);
        if (found.isEmpty()) return;
        Share share = found.get();
        Optional<Item> core = share.core().flatMap(BuiltInRegistries.ITEM::getOptional);
        core.ifPresent(item -> event.getDrops().removeIf(drop -> drop.getItem().is(item)));
        for (ServerPlayer player : present(level, boss, event.getSource())) {
            if (core.isPresent()) {
                IdSet taken = player.getData(CORES);
                if (!taken.has(share.boss().toString())) {
                    event.getDrops().add(drop(level, boss, player, new ItemStack(core.get())));
                    taken.add(share.boss().toString());
                    player.setData(CORES, taken);
                }
            }
            share.perPlayer().ifPresent(key -> roll(level, key, boss, event.getSource(), player)
                    .forEach(stack -> event.getDrops().add(drop(level, boss, player, stack))));
        }
    }

    /** The players present at a kill: in the level and within the party radius, and the killer wherever they are. */
    static List<ServerPlayer> present(ServerLevel level, LivingEntity boss, DamageSource source) {
        double r2 = PartyScaling.RADIUS * PartyScaling.RADIUS;
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            if (p.distanceToSqr(boss) <= r2 || p == source.getEntity()) out.add(p);
        }
        return out;
    }

    private static List<ItemStack> roll(ServerLevel level, ResourceKey<LootTable> key, LivingEntity boss,
                                        DamageSource source, ServerPlayer player) {
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, boss)
                .withParameter(LootContextParams.ORIGIN, boss.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, source)
                .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, source.getEntity())
                .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, source.getDirectEntity())
                .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, player)
                .withLuck(player.getLuck())
                .create(LootContextParamSets.ENTITY);
        return level.getServer().reloadableRegistries().getLootTable(key).getRandomItems(params);
    }

    /** A drop at the boss that only {@code owner} can pick up. */
    private static ItemEntity drop(ServerLevel level, LivingEntity boss, ServerPlayer owner, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, boss.getX(), boss.getY() + 0.5, boss.getZ(), stack);
        item.setDefaultPickUpDelay();
        item.setTarget(owner.getUUID());
        return item;
    }
}
