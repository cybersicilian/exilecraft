package com.cybersicilian.exile_tinkers.assembly;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.assembly.Fitting;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.forge.Carved;
import com.cybersicilian.exile_tinkers.forge.Craft;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.Forged;
import com.cybersicilian.exile_tinkers.forge.ForgedTools;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/**
 * Assembly, headless: a pickaxe laid out on a Tinker Station and struck together comes off the bench graded by its
 * parts and its fit, and a crooked seat shows on it. Strikes go through {@link AssemblyBlockEntity#strike} with
 * explicit game times, picked where the sway is known, so nothing needs to tick. Also: the station no longer builds
 * tools assembly covers.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class AssemblyGameTest {
    private AssemblyGameTest() {
    }

    @GameTest(template = "empty")
    public static void straightFitKeepsTheParts(GameTestHelper helper) {
        // Superior head and handle, a Plain binding (2.33), a dead-straight fit (Masterwork, 4): Superior.
        ItemStack tool = assemble(helper, false);
        if (tool == null) {
            return;
        }
        ToolStack stack = ToolStack.from(tool);
        if (stack.getUpgrades().getLevel(ForgedTools.qualityModifier(ForgeQuality.SUPERIOR)) != 1
                || stack.getUpgrades().getLevel(ForgedTools.FIT_LOOSE) != 0
                || stack.getUpgrades().getLevel(ForgedTools.FIT_ASKEW) != 0) {
            helper.fail("expected a Superior pickaxe with no fit mark, got " + stack.getUpgrades());
            return;
        }
        Carved.Parts marks = tool.get(Forge.PART_MARKS.get());
        if (marks == null || !NICKED.equals(marks.byIndex().get(1)) || marks.byIndex().size() != 1) {
            helper.fail("expected the handle's carved pixels on the pickaxe as part 1, got " + marks);
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void crookedSeatShowsAndCosts(GameTestHelper helper) {
        // The same parts seated at the far end of the sway (tilt 3) and never straightened: a Plain fit, so Fine.
        ItemStack tool = assemble(helper, true);
        if (tool == null) {
            return;
        }
        ToolStack stack = ToolStack.from(tool);
        if (stack.getUpgrades().getLevel(ForgedTools.qualityModifier(ForgeQuality.FINE)) != 1
                || stack.getUpgrades().getLevel(ForgedTools.FIT_LOOSE) != 1) {
            helper.fail("expected a Fine pickaxe with a loose fit, got " + stack.getUpgrades());
            return;
        }
        helper.succeed();
    }

    /**
     * A tool struck together on the bench is made by that hand (#3049): with Legends in, a smith at its maker's level
     * (Smithing 30) signs it, as a crafted one would be.
     */
    @GameTest(template = "empty")
    public static void benchMadeToolIsSigned(GameTestHelper helper) {
        if (!ModList.get().isLoaded("exile_legends")) {
            helper.succeed();   // nothing signs without Legends
            return;
        }
        ServerPlayer smith = FakePlayerFactory.getMinecraft(helper.getLevel());
        PlayerData data = ExileXp.of(smith);
        long was = data.progress().xp(Skill.SMITHING);
        data.progress().restoreXp(Skill.SMITHING, XpCurve.xpForLevel(30));
        ItemStack tool;
        try {
            tool = assemble(helper, false);
        } finally {
            data.progress().restoreXp(Skill.SMITHING, was);
        }
        if (tool == null) {
            return;
        }
        DataComponentType<?> story = BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.parse("exile_legends:story"));
        if (story == null || !tool.has(story)) {
            helper.fail("the bench-made pickaxe carries no maker's story: " + tool.getComponents());
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stationLeavesToolsToTheBench(GameTestHelper helper) {
        boolean pickaxe = false;
        for (RecipeHolder<?> holder : helper.getLevel().getRecipeManager().getRecipes()) {
            if (holder.value() instanceof ToolBuildingRecipe recipe
                    && BuiltInRegistries.ITEM.getKey(recipe.getOutput().asItem()).toString().equals("tconstruct:pickaxe")) {
                pickaxe = ToolPlans.byHand(recipe);
            }
        }
        if (!pickaxe) {
            helper.fail("the pickaxe's tool-building recipe is not left to the bench");
            return;
        }
        helper.succeed();
    }

    /** Lays a stamped head and handle and a plain binding on a station and strikes them together. */
    private static ItemStack assemble(GameTestHelper helper, boolean crooked) {
        ServerLevel level = helper.getLevel();
        ServerPlayer smith = FakePlayerFactory.getMinecraft(level);
        smith.getInventory().clearContent();
        BlockPos bench = new BlockPos(1, 1, 1);
        Block station = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("tconstruct:tinker_station"));
        helper.setBlock(bench, station.defaultBlockState());
        BlockPos top = bench.above();
        helper.setBlock(top, Assembly.ASSEMBLY.get().defaultBlockState().setValue(AssemblyBlock.FACING, Direction.EAST));
        AssemblyBlockEntity parts = (AssemblyBlockEntity) helper.getBlockEntity(top);
        ResourceLocation iron = ResourceLocation.parse("tconstruct:iron");
        for (ItemStack part : List.of(
                stamped(part("tconstruct:pick_head", "tconstruct:iron"), ForgeQuality.SUPERIOR, iron, Craft.FORGED),
                carved(stamped(part("tconstruct:tool_handle", "tconstruct:wood"), ForgeQuality.SUPERIOR,
                        ResourceLocation.parse("tconstruct:wood"), Craft.WHITTLED)),
                part("tconstruct:tool_binding", "tconstruct:iron"))) {
            if (!parts.add(smith, part)) {
                helper.fail("the bench refused " + part);
                return null;
            }
        }
        if (parts.preview().isEmpty()) {
            helper.fail("a pick head, handle and binding make no tool on the bench");
            return null;
        }
        int phase = parts.phase();
        long now = level.getGameTime() + 1;
        long straight = next(now, phase, 0);                       // sway 0
        long seat = crooked ? next(now, phase, 7) : straight;     // sway about 1: tilt 3
        if (!parts.strike(smith, 0.0, seat)) {
            helper.fail("the seat was refused");
            return null;
        }
        long t = Math.max(seat, straight);
        for (int i = 0; i < parts.joint().drives(); i++) {
            t = next(t + 1, phase, 0);
            parts.strike(smith, 0.0, t);
        }
        if (!helper.getLevel().getBlockState(helper.absolutePos(top)).isAir()) {
            helper.fail("the joint did not lock after " + Fitting.drivesFor(3) + " drives");
            return null;
        }
        List<ItemEntity> popped = level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(top)).inflate(2));
        for (ItemEntity e : popped) {
            if (e.getItem().is(item("tconstruct:pickaxe"))) {
                return e.getItem();
            }
        }
        helper.fail("no pickaxe came off the bench");
        return null;
    }

    /**
     * The first tick at or after {@code from} whose place in the sway is {@code at} ticks into a swing; 0 means any
     * tick where the head hangs straight (the start or the middle of a swing).
     */
    private static long next(long from, int phase, int at) {
        int period = at == 0 ? Fitting.SWAY_PERIOD / 2 : Fitting.SWAY_PERIOD;
        long t = from;
        while (Math.floorMod(t + phase, period) != at) {
            t++;
        }
        return t;
    }

    private static ItemStack part(String id, String material) {
        Item item = item(id);
        return ((IMaterialItem) item).withMaterial(MaterialVariantId.parse(material));
    }

    private static ItemStack stamped(ItemStack part, ForgeQuality grade, ResourceLocation material, Craft craft) {
        part.set(Forge.FORGED.get(), Forged.byHand(grade, "Tester", material, craft));
        return part;
    }

    /** A handle missing one pixel, as a nick leaves it. */
    private static final Carved NICKED = new Carved(PixelMask.EMPTY.with(10, 2).with(11, 2), PixelMask.EMPTY.with(10, 2),
            PixelMask.EMPTY);

    private static ItemStack carved(ItemStack part) {
        part.set(Forge.CARVED.get(), NICKED);
        return part;
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }
}
