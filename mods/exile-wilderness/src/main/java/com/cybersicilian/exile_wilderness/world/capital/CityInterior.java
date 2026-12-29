package com.cybersicilian.exile_wilderness.world.capital;

import com.cybersicilian.exile_core.world.rewrite.LootHolds;
import com.cybersicilian.exile_wilderness.city.CityPlan;
import com.cybersicilian.exile_wilderness.city.CityPlan.Building;
import com.cybersicilian.exile_wilderness.city.CityPlan.Fit;
import com.cybersicilian.exile_wilderness.city.CityPlan.Room;
import com.cybersicilian.exile_wilderness.city.CityStyle.Resident;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Furnishes a capital's rooms from their plans ({@link com.cybersicilian.exile_wilderness.city.Furnisher}): each fit
 * is its role's pick from the city's decor palette, turned to face as planned, both halves of a bed; chests take their
 * loot (the item's, or the building's for a plain chest). Then the building's people, on its ground floor.
 */
final class CityInterior {
    private final CityCanvas c;
    private final ResourceLocation palette;

    CityInterior(CityCanvas c, CityPlan plan) {
        this.c = c;
        this.palette = ResourceLocation.parse(plan.style().palette());
    }

    void furnish(Building b) {
        if (!c.touches(b.rect())) {
            return;
        }
        for (Room r : b.rooms()) {
            int y0 = r.floor() * b.height();
            for (Fit f : r.fits()) {
                int y = y0 + f.y();
                if (!c.inside(f.x(), y, f.z())) {
                    continue;
                }
                RandomSource rnd = c.rnd(f.x(), y, f.z());
                // Both halves of a two-cell piece pick alike: draw from the head's spot.
                if ("foot".equals(f.part()) && f.facing() != null) {
                    rnd = c.rnd(f.x() + f.facing().dx, y, f.z() + f.facing().dz);
                }
                BlockState s = c.decor(palette, f.role(), f.facing(), rnd);
                if (s == null || s.isAir()) {
                    continue;
                }
                if (f.part() != null) {
                    s = CityCanvas.with(s, "part", f.part());
                }
                String table = f.loot() != null ? f.loot() : "chest".equals(f.role()) ? b.kind().loot() : null;
                if (table != null) {
                    s = LootHolds.forLoot(s); // loot only in a find (docs/loot-finds.md)
                }
                if (s.getBlock() instanceof com.cybersicilian.exile_core.homecraft.ServingBlock) {
                    // The table and pantry stay usable here. They are fixtures, like a lodge basket.
                    LootHolds.place(c.level, c.world(f.x(), y, f.z()), s, 2);
                } else {
                    c.set(f.x(), y, f.z(), s);
                }
                if (table != null) {
                    RandomizableContainer.setBlockEntityLootTable(c.level, rnd, c.world(f.x(), y, f.z()),
                            ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(table)));
                }
            }
        }
        people(b);
    }

    /** The building's residents, standing about its ground-floor rooms, kept from despawning. */
    private void people(Building b) {
        List<Room> ground = CityMason.rooms(b, 0);
        if (ground.isEmpty() || b.kind().residents() == null) {
            return;
        }
        int i = 0;
        for (Resident res : b.kind().residents()) {
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.tryParse(res.entity())).orElse(null);
            for (int n = 0; type != null && n < res.n(); n++, i++) {
                Room r = ground.get(i % ground.size());
                int x = r.area().cx() + (i % 3) - 1;
                int z = r.area().cz() + (i / 3 % 3) - 1;
                if (!c.inside(x, 0, z)) {
                    continue;
                }
                Entity e = type.create(c.level.getLevel());
                if (!(e instanceof Mob mob)) {
                    continue;
                }
                BlockPos p = c.world(x, 0, z);
                mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, (i * 97) % 360, 0f);
                mob.finalizeSpawn(c.level, c.level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
                mob.setPersistenceRequired();
                c.level.addFreshEntityWithPassengers(mob);
            }
        }
    }
}
