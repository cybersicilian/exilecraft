package com.cybersicilian.exile_wilderness.world.rings;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * Ring floors for wild spawns (#1087): a creature tagged {@code exile_wilderness:ring_floor/<ring>} spawns naturally
 * (and at chunk generation) only in that ring and outward, so danger rises with distance and a brave player meets a
 * later mob early by going out. Spawners, structures, eggs, commands and conversions are untouched, and a level
 * without the ring layout (the Nether, a test world) has no floors. The tags are written by
 * {@code tools/progression/gen_fauna.py} from {@code fauna_table.RING_FLOORS} and each creature's habitat, whatever
 * mod spawns it (biome modifiers, code or config).
 */
public final class RingFloors {
    private static final Map<String, TagKey<EntityType<?>>> TAGS = new ConcurrentHashMap<>();

    private RingFloors() {
    }

    public static void onFinalize(FinalizeSpawnEvent event) {
        MobSpawnType type = event.getSpawnType();
        if (type != MobSpawnType.NATURAL && type != MobSpawnType.CHUNK_GENERATION) {
            return;
        }
        RingLayout layout = InRing.layoutOf(event.getLevel().getLevel());
        if (layout == null) {
            return;
        }
        int floor = floorOf(event.getEntity().getType(), layout);
        if (floor > 0 && !RingPick.atOrBeyond(InRing.ringIndex(layout, event.getX(), event.getZ()), floor)) {
            event.setSpawnCancelled(true);
        }
    }

    /** The innermost ring this type may spawn in: the outermost ring whose floor tag names it, or 0. */
    static int floorOf(EntityType<?> type, RingLayout layout) {
        for (int k = layout.ringCount() - 1; k > 0; k--) {
            if (type.is(tag(layout.ringName(k)))) {
                return k;
            }
        }
        return 0;
    }

    static TagKey<EntityType<?>> tag(String ring) {
        return TAGS.computeIfAbsent(ring, r -> TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "ring_floor/" + r)));
    }
}
