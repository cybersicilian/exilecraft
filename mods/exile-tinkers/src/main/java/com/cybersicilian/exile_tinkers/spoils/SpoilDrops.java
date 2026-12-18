package com.cybersicilian.exile_tinkers.spoils;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * The boss spoils' drop (#3594, {@code docs/bosses/spoils.md} rule 3): when a boss dies, each player within
 * {@link #REACH} blocks gets one piece of that boss's own set, and never one their character has had from it until
 * they have had them all; after that, any. A Dissonant kill gives two. A boss's set is data, under
 * {@code data/<ns>/exile/spoils/<boss>.json}: {@code entities} (the entity types whose death pays it) and
 * {@code pieces} (item ids; one not registered yet is skipped), written by
 * {@code tools/progression/boss_spoils.py --emit}. What a character has had is kept with the player, by character
 * ({@link Characters#id}), so it survives death and follows the character.
 */
public final class SpoilDrops extends SimpleJsonResourceReloadListener {
    /** A fight's players are those this near the boss when it dies: the reach boss health is scaled by. */
    static final double REACH = 48.0;
    private static final String HAD = "exile_tinkers:spoils";
    private static final Gson GSON = new Gson();

    /** One boss's set: its name in the data and the pieces that exist. */
    record Spoils(String boss, List<Item> pieces) {}

    private static volatile Map<EntityType<?>, Spoils> byEntity = Map.of();

    private SpoilDrops() {
        super(GSON, "exile/spoils");
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(new SpoilDrops()));
        NeoForge.EVENT_BUS.addListener(SpoilDrops::onDeath);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<EntityType<?>, Spoils> rows = new HashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> file : files.entrySet()) {
            JsonObject json = GsonHelper.convertToJsonObject(file.getValue(), "spoils");
            List<Item> pieces = new ArrayList<>();
            for (JsonElement piece : GsonHelper.getAsJsonArray(json, "pieces")) {
                ResourceLocation id = ResourceLocation.tryParse(piece.getAsString());
                if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
                    pieces.add(BuiltInRegistries.ITEM.get(id));
                }
            }
            Spoils spoils = new Spoils(file.getKey().getPath(), List.copyOf(pieces));
            for (JsonElement entity : GsonHelper.getAsJsonArray(json, "entities")) {
                ResourceLocation id = ResourceLocation.tryParse(entity.getAsString());
                if (id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
                    rows.put(BuiltInRegistries.ENTITY_TYPE.get(id), spoils);
                }
            }
        }
        byEntity = Map.copyOf(rows);
    }

    private static void onDeath(LivingDeathEvent event) {
        LivingEntity boss = event.getEntity();
        Spoils spoils = byEntity.get(boss.getType());
        if (spoils == null || spoils.pieces().isEmpty() || !(boss.level() instanceof ServerLevel level)) {
            return;
        }
        int each = Resonance.dissonant(level.getServer()) ? 2 : 1;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || player.distanceToSqr(boss) > REACH * REACH) {
                continue;
            }
            for (int i = 0; i < each; i++) {
                give(player, pick(player, spoils, level.getRandom()));
            }
        }
    }

    /** A piece this character hasn't had from the boss, or any piece once they have had them all; and note it. */
    static Item pick(Player player, Spoils spoils, RandomSource random) {
        CompoundTag had = hadBy(player);
        ListTag list = had.getList(spoils.boss(), Tag.TAG_STRING);
        Set<String> seen = new HashSet<>();
        list.forEach(tag -> seen.add(tag.getAsString()));
        List<Item> fresh = spoils.pieces().stream()
                .filter(item -> !seen.contains(BuiltInRegistries.ITEM.getKey(item).toString())).toList();
        List<Item> from = fresh.isEmpty() ? spoils.pieces() : fresh;
        Item item = from.get(random.nextInt(from.size()));
        if (!fresh.isEmpty()) {
            list.add(StringTag.valueOf(BuiltInRegistries.ITEM.getKey(item).toString()));
            had.put(spoils.boss(), list);
        }
        return item;
    }

    /** What this player's current character has had, by boss; kept across death. */
    private static CompoundTag hadBy(Player player) {
        CompoundTag root = player.getPersistentData();
        CompoundTag kept = child(root, Player.PERSISTED_NBT_TAG);
        return child(child(kept, HAD), Characters.id(player).toString());
    }

    private static CompoundTag child(CompoundTag parent, String key) {
        if (!parent.contains(key, Tag.TAG_COMPOUND)) {
            parent.put(key, new CompoundTag());
        }
        return parent.getCompound(key);
    }

    /** Into the bag, or at the player's feet as their own drop when the bag is full. */
    private static void give(ServerPlayer player, Item item) {
        ItemStack stack = new ItemStack(item);
        if (!player.getInventory().add(stack)) {
            var dropped = player.drop(stack, false);
            if (dropped != null) {
                dropped.setTarget(player.getUUID());
            }
        }
    }
}
