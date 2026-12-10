package com.cybersicilian.exile_tinkers.assembly;

import static com.cybersicilian.exile_tinkers.assembly.GunAssemblyGameTest.item;
import static com.cybersicilian.exile_tinkers.assembly.GunAssemblyGameTest.part;
import static com.cybersicilian.exile_tinkers.assembly.GunAssemblyGameTest.popped;
import static com.cybersicilian.exile_tinkers.assembly.GunAssemblyGameTest.straight;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.look.Looks;
import com.cybersicilian.exile_tinkers.modifier.ArrowCatching;
import com.cybersicilian.exile_tinkers.modifier.Conduction;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.SlotType;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Prefabs are Tinkers builds ({@code prefab/}, #1007): the divine helmet's plan takes helmet plating, maille, a totem and two gold
 * ingots on the assembly bench, and the piece that comes off is a Tinkers tool of the parts' materials, carrying a
 * grade, the Aegis trait it is born with and a free upgrade slot, worn as Immersive Armors' divine set and seen by
 * storm conduction like any metal Tinkers armor.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class PrefabGameTest {
    private static final ModifierId AEGIS = new ModifierId(ExileTinkers.id("aegis"));

    private PrefabGameTest() {
    }

    @GameTest(template = "empty")
    public static void divinePlanBuildsAGradedTinkersPiece(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer smith = FakePlayerFactory.getMinecraft(level);
        BlockPos top = new BlockPos(1, 2, 1);
        helper.setBlock(top.below(), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("tconstruct:tinker_station")));
        helper.setBlock(top, Assembly.ASSEMBLY.get().defaultBlockState().setValue(AssemblyBlock.FACING, Direction.EAST));
        AssemblyBlockEntity bench = (AssemblyBlockEntity) helper.getBlockEntity(top);
        Item helmet = item("exile_tinkers:divine_helmet");
        for (ItemStack laid : List.of(part(item("tconstruct:helmet_plating"), "tconstruct:iron"),
                part(item("tconstruct:maille"), "tconstruct:iron"), new ItemStack(Items.TOTEM_OF_UNDYING),
                new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.GOLD_INGOT))) {
            if (!bench.add(smith, laid)) {
                helper.fail("the bench refused " + laid);
                return;
            }
        }
        if (!bench.preview().is(helmet)) {
            helper.fail("expected the divine helmet over the parts, got " + bench.preview());
            return;
        }
        long t = level.getGameTime() + 1;
        for (int i = 0; i <= bench.joint().drives() && helper.getBlockEntity(top) instanceof AssemblyBlockEntity; i++) {
            t = straight(t + 1, bench.phase());
            bench.strike(smith, 0.0, t);
        }
        ItemStack piece = popped(helper, top, helmet);
        if (piece.isEmpty()) {
            helper.fail("no divine helmet came off the bench");
            return;
        }
        ToolStack tool = ToolStack.from(piece);
        helper.assertTrue(tool.getMaterial(0).getId().toString().equals("tconstruct:iron"),
                "the plating's material is the piece's: " + tool.getMaterials());
        helper.assertTrue(tool.getModifierLevel(AEGIS) == 1, "the divine helmet is born with Aegis");
        helper.assertTrue(tool.getModifiers().getModifiers().stream()
                        .anyMatch(m -> m.getId().getPath().startsWith("quality_")),
                "a straight fit grades the piece: " + tool.getModifiers());
        helper.assertTrue(tool.getFreeSlots(SlotType.UPGRADE) >= 1, "the piece still takes upgrades at the station");
        helper.assertTrue(Conduction.conducts(piece), "an iron prefab conducts storm lightning like plate armor");
        helper.succeed();
    }

    /** The Act 0 wooden set (#3018): wood plating, cordage maille and two planks make a helmet born Arrow-catching. */
    @GameTest(template = "empty")
    public static void woodenPlanBuildsAnActZeroPiece(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer smith = FakePlayerFactory.getMinecraft(level);
        BlockPos top = new BlockPos(1, 2, 1);
        helper.setBlock(top.below(), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("tconstruct:tinker_station")));
        helper.setBlock(top, Assembly.ASSEMBLY.get().defaultBlockState().setValue(AssemblyBlock.FACING, Direction.EAST));
        AssemblyBlockEntity bench = (AssemblyBlockEntity) helper.getBlockEntity(top);
        Item helmet = item("exile_tinkers:wooden_helmet");
        for (ItemStack laid : List.of(part(item("tconstruct:helmet_plating"), "tconstruct:wood"),
                part(item("tconstruct:maille"), "exile_tinkers:cordage"), new ItemStack(Items.OAK_PLANKS),
                new ItemStack(Items.OAK_PLANKS))) {
            if (!bench.add(smith, laid)) {
                helper.fail("the bench refused " + laid);
                return;
            }
        }
        if (!bench.preview().is(helmet)) {
            helper.fail("expected the wooden helmet over the parts, got " + bench.preview());
            return;
        }
        long t = level.getGameTime() + 1;
        for (int i = 0; i <= bench.joint().drives() && helper.getBlockEntity(top) instanceof AssemblyBlockEntity; i++) {
            t = straight(t + 1, bench.phase());
            bench.strike(smith, 0.0, t);
        }
        ItemStack piece = popped(helper, top, helmet);
        if (piece.isEmpty()) {
            helper.fail("no wooden helmet came off the bench");
            return;
        }
        ToolStack tool = ToolStack.from(piece);
        helper.assertTrue(tool.getMaterial(0).getId().toString().equals("tconstruct:wood"),
                "the plating's wood is the piece's: " + tool.getMaterials());
        helper.assertTrue(tool.getModifierLevel(ArrowCatching.ARROW_CATCHING) == 1, "the wooden helmet is born Arrow-catching");
        helper.assertTrue(ResourceLocation.parse("immersive_armors:wooden").equals(Looks.of(piece)),
                "a wooden piece wears Immersive Armors' wooden set: " + Looks.of(piece));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void prefabWearsItsSetsLook(GameTestHelper helper) {
        ItemStack helmet = new ItemStack(item("exile_tinkers:divine_helmet"));
        helper.assertTrue(ResourceLocation.parse("immersive_armors:divine").equals(Looks.of(helmet)),
                "a divine piece wears Immersive Armors' divine set: " + Looks.of(helmet));
        helper.assertTrue(Looks.of(new ItemStack(item("tconstruct:plate_helmet"))) == null,
                "plate armor wears no look until a template puts one on");
        helper.succeed();
    }
}
