package com.cybersicilian.exile_core.character;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundRecipePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Putting one character to sleep and waking another in the same account (docs/characters.md). The awake body is saved
 * whole to its sleeper file, emptied, filled from the other sleeper's file (or left fresh for a new character), and
 * then respawned the way the End's return respawns a player: every mod copies and resyncs its data through the same
 * clone and respawn events it already handles, and the body lands where that sleeper lay down.
 */
final class SleeperSwap {
    /** Combat holds a sleeper awake this long after the last blow given or taken (10 s). */
    static final int COMBAT_TICKS = 200;

    /** Where each player mid-swap lands; read by {@link #onRespawnPosition}. */
    private static final Map<UUID, DimensionTransition> LANDING = new ConcurrentHashMap<>();

    /** Attachments that belong to the account, not the character, and so stay with whoever is awake. */
    static final Set<ResourceLocation> ACCOUNT_WIDE = ConcurrentHashMap.newKeySet();

    static {
        ACCOUNT_WIDE.add(ResourceLocation.fromNamespaceAndPath("exile_core", "hints_seen"));   // the tutorial hints shown
    }

    private SleeperSwap() {}

    /** Why the awake character can't lie down now (a lang key suffix), or empty. */
    static Optional<String> refusal(ServerPlayer p) {
        if (p.isDeadOrDying()) return Optional.of("dead");
        if (p.isSleeping()) return Optional.of("sleeping");
        if (BoonVerbs.pendingStand(p)) return Optional.of("last_stand");
        if (recent(p, p.getLastHurtByMobTimestamp()) || recent(p, p.getLastHurtMobTimestamp())) return Optional.of("combat");
        if (!p.onGround() && !p.isInWater() && !p.isPassenger() && !p.getAbilities().flying) return Optional.of("falling");
        return Optional.empty();
    }

    private static boolean recent(ServerPlayer p, int stamp) { return stamp > 0 && p.tickCount - stamp < COMBAT_TICKS; }

    /**
     * Puts {@code current} to sleep and wakes {@code target}: from its file, or a fresh body when {@code fresh}.
     * Returns the player object the account now plays as (the respawn makes a new one).
     */
    static ServerPlayer swap(ServerPlayer player, UUID current, UUID target, boolean fresh) throws IOException {
        MinecraftServer server = player.getServer();
        UUID account = player.getUUID();
        Optional<CompoundTag> stored = fresh ? Optional.empty() : SleeperStore.readBody(server, account, target);
        if (!fresh && stored.isEmpty()) throw new IOException("no body on file for sleeper " + target);
        player.stopRiding();
        player.ejectPassengers();
        player.closeContainer();

        // Everything that touches disk first, so a failure leaves the awake body as it was.
        player.getAdvancements().save();
        SleeperStore.stashAdvancements(server, account, current);
        SleeperStore.writeBody(server, account, current, player.saveWithoutId(new CompoundTag()));
        SleeperStore.restoreAdvancements(server, account, target);

        // Then the body: emptied, refilled, and its advancements read from the target's file.
        Map<AttachmentType<?>, Object> kept = keepAccountWide(player);
        List<ResourceLocation> knew = knownRecipes(player);
        clear(player);
        stored.ifPresent(body -> {
            DimensionTransition at = landing(server, body);
            if (at != null) LANDING.put(account, at);
            player.load(body);
        });
        restoreAccountWide(player, kept);
        player.getAdvancements().reload(server.getAdvancements());
        ServerPlayer body;
        try {
            body = server.getPlayerList().respawn(player, true, Entity.RemovalReason.CHANGED_DIMENSION);
        } finally {
            LANDING.remove(account);
        }
        // The client's recipe book only ever adds, so take back what the sleeper knew and the woken one doesn't.
        List<ResourceLocation> forget = knew.stream().filter(id -> !body.getRecipeBook().contains(id)).toList();
        if (!forget.isEmpty()) body.connection.send(new ClientboundRecipePacket(ClientboundRecipePacket.State.REMOVE,
                forget, List.of(), body.getRecipeBook().getBookSettings()));
        return body;
    }

    /**
     * Empties a body in place to a newborn's, as a fresh swap does but with no sleeper put to sleep: for a one-pattern
     * sleeper whose death ended it ({@link Sleepers#patternLost}). The account's own attachments stay; its
     * advancements and recipes go.
     */
    static void newborn(ServerPlayer p) throws IOException {
        MinecraftServer server = p.getServer();
        Map<AttachmentType<?>, Object> kept = keepAccountWide(p);
        List<ResourceLocation> knew = knownRecipes(p);
        clear(p);
        restoreAccountWide(p, kept);
        java.nio.file.Files.deleteIfExists(SleeperStore.liveAdvancements(server, p.getUUID()));
        p.getAdvancements().reload(server.getAdvancements());
        if (!knew.isEmpty()) p.connection.send(new ClientboundRecipePacket(ClientboundRecipePacket.State.REMOVE,
                knew, List.of(), p.getRecipeBook().getBookSettings()));
    }

    private static List<ResourceLocation> knownRecipes(ServerPlayer p) {
        List<ResourceLocation> out = new ArrayList<>();
        for (Tag t : p.getRecipeBook().toNbt().getList("recipes", Tag.TAG_STRING)) {
            ResourceLocation id = ResourceLocation.tryParse(t.getAsString());
            if (id != null) out.add(id);
        }
        return out;
    }

    /** A sleeper wakes where it lay down rather than at its bed. A fresh body has no landing: the world spawn. */
    static void onRespawnPosition(PlayerRespawnPositionEvent e) {
        DimensionTransition at = LANDING.get(e.getEntity().getUUID());
        if (at == null) return;
        e.setDimensionTransition(at);
        e.setCopyOriginalSpawnPosition(true);
    }

    private static @org.jetbrains.annotations.Nullable DimensionTransition landing(MinecraftServer server, CompoundTag body) {
        ResourceKey<Level> dim = Level.RESOURCE_KEY_CODEC.parse(NbtOps.INSTANCE, body.get("Dimension")).result().orElse(Level.OVERWORLD);
        ServerLevel level = server.getLevel(dim);
        if (level == null) level = server.overworld();
        ListTag pos = body.getList("Pos", Tag.TAG_DOUBLE);
        ListTag rot = body.getList("Rotation", Tag.TAG_FLOAT);
        if (pos.size() < 3) return null;   // no position kept: the usual respawn point
        return new DimensionTransition(level, new Vec3(pos.getDouble(0), pos.getDouble(1), pos.getDouble(2)), Vec3.ZERO,
                rot.size() > 0 ? rot.getFloat(0) : 0, rot.size() > 1 ? rot.getFloat(1) : 0, DimensionTransition.DO_NOTHING);
    }

    /**
     * Empties the body to a newborn's: no items, effects, attachments, experience, recipes, tags, spawn point or mod
     * data, attribute bases at their defaults, full health and food.
     */
    static void clear(ServerPlayer p) {
        CharacterVerbs.clearTransient(p);
        com.cybersicilian.exile_core.net.PrivateGlow.leaveBody(p);
        p.getInventory().clearContent();
        p.getEnderChestInventory().clearContent();
        p.removeAllEffects();
        for (AttachmentType<?> type : NeoForgeRegistries.ATTACHMENT_TYPES) removeData(p, type);
        CompoundTag persisted = p.getPersistentData();
        for (String key : new ArrayList<>(persisted.getAllKeys())) persisted.remove(key);
        for (String tag : new ArrayList<>(p.getTags())) p.removeTag(tag);
        p.getRecipeBook().copyOverData(new net.minecraft.stats.RecipeBook());   // silently: the swap tells the client after
        p.setExperienceLevels(0);
        p.setExperiencePoints(0);
        p.totalExperience = 0;
        p.setScore(0);
        AttributeSupplier defaults = DefaultAttributes.getSupplier(EntityType.PLAYER);
        BuiltInRegistries.ATTRIBUTE.holders().forEach(h -> resetBase(p, defaults, h));
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        p.getFoodData().setSaturation(5f);
        p.getFoodData().setExhaustion(0f);
        p.setRespawnPosition(Level.OVERWORLD, null, 0, false, false);
        p.clearFire();
        p.setTicksFrozen(0);
        p.setAirSupply(p.getMaxAirSupply());
        p.fallDistance = 0;
        p.setLastDeathLocation(Optional.empty());
        clearShoulders(p);
    }

    /** A parrot on the shoulder belongs to the sleeper who carried it (it is in their file); the new body starts bare. */
    private static void clearShoulders(ServerPlayer p) {
        try {
            for (String name : new String[]{"setShoulderEntityLeft", "setShoulderEntityRight"}) {
                java.lang.reflect.Method m = net.minecraft.world.entity.player.Player.class.getDeclaredMethod(name, CompoundTag.class);
                m.setAccessible(true);
                m.invoke(p, new CompoundTag());
            }
        } catch (ReflectiveOperationException e) {
            com.cybersicilian.exile_core.ExileCore.LOGGER.warn("Could not clear shoulder entities in a swap: {}", e.toString());
        }
    }

    private static void resetBase(ServerPlayer p, AttributeSupplier defaults, Holder<Attribute> h) {
        AttributeInstance inst = p.getAttribute(h);
        if (inst == null) return;
        inst.setBaseValue(defaults.hasAttribute(h) ? defaults.getBaseValue(h) : h.value().getDefaultValue());
    }

    private static <T> void removeData(ServerPlayer p, AttachmentType<T> type) {
        if (p.hasData(type)) p.removeData(type);
    }

    /** The live values of the account's own attachments, held while the body is emptied and refilled. */
    private static Map<AttachmentType<?>, Object> keepAccountWide(ServerPlayer p) {
        Map<AttachmentType<?>, Object> kept = new java.util.HashMap<>();
        for (ResourceLocation id : ACCOUNT_WIDE) {
            AttachmentType<?> type = NeoForgeRegistries.ATTACHMENT_TYPES.get(id);
            if (type != null && p.hasData(type)) kept.put(type, p.getData(type));
        }
        return kept;
    }

    /** Puts the account's own attachments back over whatever the woken body carried. */
    private static void restoreAccountWide(ServerPlayer p, Map<AttachmentType<?>, Object> kept) {
        kept.forEach((type, value) -> put(p, type, value));
    }

    @SuppressWarnings("unchecked")
    private static <T> void put(ServerPlayer p, AttachmentType<T> type, Object value) { p.setData(type, (T) value); }

    static List<ResourceLocation> accountWide() { return List.copyOf(ACCOUNT_WIDE); }
}
