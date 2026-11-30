package com.matthewperiut.clay;

import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.entity.EntityTypeTest;

/**
 * What the rest of the pack may call without reflection (the Friendsgiving owner layer; see FORK.md).
 */
public final class ClaySoldiers {
    /** {@code #clay:soldiers}: every soldier entity type ({@code clay:soldier/<colour>}). Horses are not in it. */
    public static final TagKey<EntityType<?>> SOLDIERS = TagKey.create(Registries.ENTITY_TYPE, ClayMod.id("soldiers"));

    private ClaySoldiers() {
    }

    /** The living soldiers {@code owner} placed, among the entities loaded in {@code level}. */
    public static List<SoldierDollEntity> ownedBy(ServerLevel level, UUID owner) {
        return List.copyOf(level.getEntities(EntityTypeTest.forClass(SoldierDollEntity.class),
                soldier -> soldier.isAlive() && owner.equals(soldier.getOwnerUUID())));
    }

    /** How many living soldiers {@code owner} has loaded in {@code level}. */
    public static int countOwnedBy(ServerLevel level, UUID owner) {
        return ownedBy(level, owner).size();
    }
}
