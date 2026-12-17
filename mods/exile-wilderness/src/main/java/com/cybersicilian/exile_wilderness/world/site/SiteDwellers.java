package com.cybersicilian.exile_wilderness.world.site;

import com.cybersicilian.exile_core.api.ExileServices;
import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * Who stands at a Wayworks site's markers (#3562). Wayworks (life_net.py) decides who holds a tower, keep, camp or
 * dungeon and where each stands, and leaves a data marker {@code dweller:<role>}. This picks the creature for the role
 * from {@code wayworks/dwellers.json} by the ring the site stands in. An entry of an absent mod is passed over, and a
 * role with no entry for the ring stays empty.
 */
final class SiteDwellers {
    static final String MARK = "dweller:";
    private static final String FILE = "/data/exile_wilderness/wayworks/dwellers.json";

    private record Entry(String entity, List<String> rings, int weight) {
    }

    /** {@code ringless} is the ring a level without the ring layout counts as. */
    private record Roster(String ringless, Map<String, List<Entry>> roles) {
    }

    private record Pick(EntityType<?> type, int weight) {
    }

    private static final class Loaded {
        static final Roster ROSTER = read();
    }

    private SiteDwellers() {
    }

    static void place(String role, BlockPos pos, ServerLevelAccessor level, RandomSource random) {
        Roster roster = Loaded.ROSTER;
        String ring = Objects.requireNonNullElse(ExileServices.ring(level.getLevel(), pos), roster.ringless);
        List<Pick> fit = roster.roles.getOrDefault(role, List.of()).stream().filter(e -> e.rings.contains(ring))
                .flatMap(e -> BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(e.entity)).stream()
                        .map(t -> new Pick(t, e.weight))).toList();
        if (fit.isEmpty()) return;
        int roll = random.nextInt(fit.stream().mapToInt(Pick::weight).sum());
        for (Pick pick : fit) {
            roll -= pick.weight;
            if (roll >= 0) continue;
            if (pick.type.create(level.getLevel()) instanceof Mob mob) {
                mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextFloat() * 360F, 0F);
                mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
                mob.setPersistenceRequired();
                level.addFreshEntityWithPassengers(mob);
            }
            return;
        }
    }

    private static Roster read() {
        try (var in = new InputStreamReader(Objects.requireNonNull(SiteDwellers.class.getResourceAsStream(FILE), FILE),
                StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, Roster.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
