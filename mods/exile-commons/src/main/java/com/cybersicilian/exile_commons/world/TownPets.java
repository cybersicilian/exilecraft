package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.Strays;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Town pets (#1181, rules in {@link Strays}): when the room survey finds a pet bed on a fed town's ground and the town
 * has no pet, a stray from {@link #PETS} turns up at the bed, stays about it and doesn't despawn. Its coming lifts the
 * town's Community once; anyone may pet it (Core's niche {@code pet} act). When it dies the town is free for another
 * after {@link Strays#REST_DAYS}. The pet is marked with its town's id ({@link #PET}).
 */
public final class TownPets {
    /** The animals a stray may be: cats, dogs, small wild things. */
    public static final TagKey<EntityType<?>> PETS =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("exile_commons", "town_pets"));
    /** The persistent-data key holding a pet's town id. */
    public static final String PET = "exile_commons.town_pet";
    /** How far from its bed a pet wanders. */
    static final int ROAM = 12;

    private TownPets() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(TownPets::onDeath);
    }

    /** After each room survey: a stray comes to the bed if {@link Strays#movesIn}. Returns the stray, or null. */
    public static Mob tend(ServerLevel level, SettlementData data, SettlementData.Town town) {
        long today = town.settlement.day;
        if (!Strays.movesIn(town.petBed != null, town.settlement.fed(DailyTick.goods), town.pet != null,
                town.lastDay.get(Strays.LAST), today)) return null;
        List<Holder<EntityType<?>>> kinds = BuiltInRegistries.ENTITY_TYPE.getTag(PETS).map(s -> s.stream().toList()).orElse(List.of());
        if (kinds.isEmpty()) return null;
        BlockPos at = town.petBed.above();
        Entity made = kinds.get(level.random.nextInt(kinds.size())).value().create(level);
        if (!(made instanceof Mob stray)) return null;
        stray.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360F, 0F);
        stray.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        stray.setPersistenceRequired();
        stray.getPersistentData().putUUID(PET, town.settlement.id);
        if (stray instanceof PathfinderMob walker) walker.restrictTo(town.petBed, ROAM);
        if (!level.addFreshEntity(stray)) return null;
        town.pet = stray.getUUID();
        town.lastDay.put(Strays.LAST, today);
        Strays.lift(town.settlement);
        data.setDirty();
        return stray;
    }

    /** A town's pet died: the town may take in another after the rest. */
    static void onDeath(LivingDeathEvent e) {
        Entity dead = e.getEntity();
        if (!(dead.level() instanceof ServerLevel level) || !dead.getPersistentData().hasUUID(PET)) return;
        UUID townId = dead.getPersistentData().getUUID(PET);
        SettlementData data = SettlementData.get(level.getServer());
        data.town(townId).filter(t -> dead.getUUID().equals(t.pet)).ifPresent(t -> {
            t.pet = null;
            data.setDirty();
        });
    }
}
