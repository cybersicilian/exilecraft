package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile_core.ExileCore;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Inspect the resolved river after biome modifiers. A source biome tag alone can be misleading. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RiverSpawnsGameTest {
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "content_trials")
    public static void oneRiverDuck(GameTestHelper h) {
        if (!ModList.get().isLoaded("duckling")) {
            h.succeed(); // core-only dev run
            return;
        }
        var river = h.getLevel().registryAccess().registryOrThrow(Registries.BIOME).getOrThrow(Biomes.RIVER);
        Set<String> ducks = new HashSet<>();
        for (var category : MobCategory.values()) {
            for (var spawn : river.getMobSettings().getMobs(category).unwrap()) {
                var id = BuiltInRegistries.ENTITY_TYPE.getKey(spawn.type);
                if ("duck".equals(id.getPath()) && spawn.getWeight().asInt() > 0) ducks.add(id.toString());
            }
        }
        h.assertTrue(ducks.equals(Set.of("duckling:duck")), "River duck spawn providers: " + ducks);
        h.succeed();
    }
}
