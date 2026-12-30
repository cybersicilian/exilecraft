package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CoreAssembly;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Check the actual installed recipes, capabilities and binding. Missing providers must never return a tool shell. */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CampToolsGameTest {
    private CampToolsGameTest() {}

    private static Item id(String item) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(item));
    }

    @GameTest(template = "field", batch = "pioneer_parts")
    public static void fieldAssemblyUsesTheRegisteredParts(GameTestHelper h) {
        var level = h.getLevel();
        h.assertTrue(CoreAssembly.form(level, Items.IRON_AXE, Items.DIRT).isEmpty(), "unregistered tool");
        if (ModList.get().isLoaded("exile_tinkers")) {
            var stone = id("exile_tinkers:loose_granite");
            var soft = id("exile_tinkers:loose_stone");
            var axe = id("tconstruct:hand_axe");
            var pick = id("tconstruct:pickaxe");
            h.assertTrue(CoreAssembly.form(level, axe, soft).isEmpty(), "soft hammerstone became a head");
            var knife = CoreAssembly.form(level, id("tconstruct:small_blade"), stone);
            h.assertTrue(!knife.isEmpty() && !knife.getComponentsPatch().isEmpty(), "no actual knapped blade");
            for (var blank : java.util.List.of(Items.FLINT, stone, Items.STICK)) {
                var a = CoreAssembly.form(level, axe, blank);
                var p = CoreAssembly.form(level, pick, blank);
                var k = CoreAssembly.form(level, id("tconstruct:kama"), blank);
                h.assertTrue(DistrictHand.tool(com.cybersicilian.exile.rules.district.DistrictKind.FIELD).test(k)
                        && k.getMaxDamage() > 1, "not a usable field tool from " + blank + " " + k);
                h.assertTrue(DistrictHand.tool(com.cybersicilian.exile.rules.district.DistrictKind.WOODLOT).test(a)
                        && a.getMaxDamage() > 1, "not a usable axe from " + blank + " " + a);
                h.assertTrue(DistrictHand.tool(com.cybersicilian.exile.rules.district.DistrictKind.MINE).test(p)
                        && p.getMaxDamage() > 1 && p.isCorrectToolForDrops(Blocks.STONE.defaultBlockState()),
                        "not a mining pick from " + blank + " " + p);
            }
        }
        h.succeed();
    }
}
