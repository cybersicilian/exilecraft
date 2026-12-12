package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile_legends.realm.RealmPeoples;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Live historical beasts at their lairs and on raids (#1694): resolves the pack's data-driven beast roster
 * ({@link RealmPeoples#beast}), spawns the named boss or crowned den beast carrying its history (raids, wronged
 * houses, fallen hunters), and records its slaying when killed in play.
 */
public final class DelveBeasts {
    public static final String BEAST_ID_TAG = "exile_legends:lair_beast";
    public static final String SITE_TAG = "exile_legends:lair_site";
    public static final String KIND_TAG = "exile_legends:lair_kind";
    public static final String RAIDS_TAG = "exile_legends:lair_raids";
    public static final String WRONGED_TAG = "exile_legends:lair_wronged";
    public static final String HEROES_TAG = "exile_legends:lair_heroes";

    private DelveBeasts() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(DelveBeasts::onDeath);
    }

    /**
     * Spawns a historical beast at {@code at}, named and carrying its history tags. Returns empty if the beast has
     * already been slain in play or its entity cannot be created.
     */
    public static Optional<Mob> spawn(ServerLevel level, BlockPos at, int site, int beastId,
                                      @Nullable DelveData.LairBeast info) {
        DelveData data = DelveData.get(level.getServer());
        if (data.isBeastSlain(beastId)) return Optional.empty();
        String kindId = info != null && !info.kind().isEmpty() ? info.kind() : "brood_mother";
        RealmPeoples.BeastEntry entry = RealmPeoples.INSTANCE.beast(kindId).orElse(null);
        EntityType<?> type = resolveType(entry);
        Entity created = type.create(level);
        Mob mob;
        if (created instanceof Mob made) {
            mob = made;
        } else {
            if (created != null) created.discard();
            mob = EntityType.RAVAGER.create(level);
            if (mob == null) return Optional.empty();
        }
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360F, 0F);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
        mob.setPersistenceRequired();
        Component name = info != null && !info.name().isEmpty()
                ? Component.literal(info.name())
                : Component.translatable("exile_legends.beast." + kindId);
        mob.setCustomName(name);
        mob.setCustomNameVisible(true);
        if (entry != null && entry.crown()) {
            DelveLord.crown(mob);
        }
        CompoundTag tag = mob.getPersistentData();
        tag.putInt(BEAST_ID_TAG, beastId);
        tag.putInt(SITE_TAG, site);
        tag.putString(KIND_TAG, kindId);
        if (info != null) {
            tag.putInt(RAIDS_TAG, info.raids());
            tag.putString(WRONGED_TAG, String.join(", ", info.wronged()));
            tag.putInt(HEROES_TAG, info.heroes());
        }
        level.addFreshEntity(mob);
        return Optional.of(mob);
    }

    private static EntityType<?> resolveType(@Nullable RealmPeoples.BeastEntry entry) {
        if (entry != null) {
            Optional<EntityType<?>> primary = tryType(entry.entity());
            if (primary.isPresent()) return primary.get();
            Optional<EntityType<?>> fallback = tryType(entry.fallback());
            if (fallback.isPresent()) return fallback.get();
        }
        return EntityType.RAVAGER;
    }

    private static Optional<EntityType<?>> tryType(String id) {
        if (id == null || id.isEmpty()) return Optional.empty();
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Optional.empty() : BuiltInRegistries.ENTITY_TYPE.getOptional(rl);
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        CompoundTag tag = event.getEntity().getPersistentData();
        if (!tag.contains(BEAST_ID_TAG)) return;
        int beastId = tag.getInt(BEAST_ID_TAG);
        DelveData.get(level.getServer()).markBeastSlain(beastId);
        String name = event.getEntity().getDisplayName().getString();
        String slayer = event.getSource().getEntity() != null
                ? event.getSource().getEntity().getDisplayName().getString() : "";
        ChronicleData.record(level, "beast_slain", event.getEntity().blockPosition(),
                Map.of("beast", name, "slayer", slayer), List.of(), true);
    }
}
