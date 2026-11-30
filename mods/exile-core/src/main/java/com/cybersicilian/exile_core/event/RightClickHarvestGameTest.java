package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The pack test for right-click harvest (#101, #31; Ian, 28 Nov 2026: "make sure that rightclickharvest, of course,
 * works with everything"). It walks every registered plant with an {@code age} (a bush, or in {@code minecraft:crops}
 * or {@code c:crops}) and fails on any that no harvester covers:
 * <ul>
 *   <li>RightClickHarvest: {@link CropBlock}s outside {@code #rightclickharvest:blacklist}, and nether wart</li>
 *   <li>the block itself: sweet berry bushes and their subclasses</li>
 *   <li>Exile Core ({@link HarvestEvents}): {@code #exile_core:harvest/on_use} and {@code #exile_core:harvest/lower_half}</li>
 * </ul>
 * A plant that should not right-click harvest (a sapling, a colony that is knifed) goes in
 * {@code data/<ns>/exile/right_click_harvest.json}'s {@code exempt}, with its reason.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RightClickHarvestGameTest {
    private static final TagKey<Block> C_CROPS = TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:crops"));
    private static final TagKey<Block> RCH_BLACKLIST =
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("rightclickharvest:blacklist"));
    private static final ResourceLocation EXEMPT = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "exile/right_click_harvest.json");

    private RightClickHarvestGameTest() {}

    @GameTest(template = "empty")
    public static void everyCropRightClickHarvests(GameTestHelper helper) {
        Set<String> exempt = exempt(helper.getLevel().getServer().getResourceManager());
        List<String> gaps = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            BlockState s = block.defaultBlockState();
            if (!plant(s) || covered(s) || exempted(s, exempt)) continue;
            gaps.add(BuiltInRegistries.BLOCK.getKey(block) + " (" + block.getClass().getSimpleName() + ")");
        }
        if (gaps.isEmpty()) helper.succeed();
        else helper.fail(gaps.size() + " crops no right click harvests (cover or exempt them): " + String.join(", ", gaps));
    }

    static boolean plant(BlockState s) {
        boolean aged = s.getProperties().stream().anyMatch(p -> p instanceof IntegerProperty && "age".equals(p.getName()));
        return aged && (s.getBlock() instanceof BushBlock || s.is(BlockTags.CROPS) || s.is(C_CROPS));
    }

    static boolean covered(BlockState s) {
        Block b = s.getBlock();
        if (s.is(HarvestEvents.ON_USE) || s.is(HarvestEvents.LOWER_HALF)) return true;
        if (b instanceof CropBlock) return !s.is(RCH_BLACKLIST);
        return b instanceof NetherWartBlock || b instanceof SweetBerryBushBlock;
    }

    static boolean exempted(BlockState s, Set<String> exempt) {
        if (exempt.contains(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString())) return true;
        return s.getTags().anyMatch(t -> exempt.contains("#" + t.location()));
    }

    /** Every {@code exempt} key (block id or {@code #tag}) across the data packs' copies of the file. */
    static Set<String> exempt(ResourceManager rm) {
        Set<String> out = new HashSet<>();
        for (Resource r : rm.getResourceStack(EXEMPT)) {
            try (Reader in = r.openAsReader()) {
                JsonObject root = JsonParser.parseReader(in).getAsJsonObject();
                if (root.has("exempt")) out.addAll(root.getAsJsonObject("exempt").keySet());
            } catch (Exception ex) {
                ExileCore.LOGGER.error("Bad {}: {}", EXEMPT, ex.getMessage());
            }
        }
        return out;
    }
}
