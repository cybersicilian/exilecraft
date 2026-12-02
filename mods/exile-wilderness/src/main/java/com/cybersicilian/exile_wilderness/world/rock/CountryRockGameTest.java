package com.cybersicilian.exile_wilderness.world.rock;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Country rock (#1775): ores and specimens read every region's rock as stone, so no region is bare of them. */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class CountryRockGameTest {
    private CountryRockGameTest() {
    }

    @GameTest(template = "empty")
    public static void everyCountryRockTakesOre(GameTestHelper h) {
        CountryRock rock;
        try (var in = new InputStreamReader(h.getLevel().getServer().getResourceManager()
                .getResourceOrThrow(ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "rings/overworld.json")).open())) {
            rock = CountryRock.parse(JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("country_rock"));
        } catch (java.io.IOException e) {
            h.fail("No ring data: " + e);
            return;
        }
        if (rock.rocks().size() < 5) h.fail("Fewer than five rocks");
        for (CountryRock.Rock r : rock.rocks()) {
            if (!r.state().is(BlockTags.BASE_STONE_OVERWORLD)) h.fail(r.id() + " is not base stone");
            if (!r.state().is(BlockTags.STONE_ORE_REPLACEABLES)) h.fail(r.id() + " takes no ore");
        }
        h.succeed();
    }
}
