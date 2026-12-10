package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.CleanRooms;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * CelesTech's implant table starts no implant outside a clean room (#450, #2972; {@code ImplantTableCleanRoomMixin}):
 * a table in a sealed stone box (not clean: no filter, stone walls) asked to start an implant recipe answers
 * {@code sala_sucia}, the refusal the table shows. The table ({@code celestech:implant_table}), its recipe type
 * ({@code celestech:implant_table}) and {@code MesaImplantesBE.iniciar} are reached by name and reflection, so Core
 * needs no CelesTech to compile; CelesTech is in Core's dev run only with {@code -PwithCelestech -PwithMagic}, and
 * without it this passes as skipped. The clean case's numbers are the rule's own tests ({@code libs/exile-rules}
 * {@code CleanRoomTest}).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CelestechImplantTableGameTest {
    private static final ResourceLocation TABLE = ResourceLocation.parse("celestech:implant_table");
    private static final ResourceLocation RECIPE_TYPE = ResourceLocation.parse("celestech:implant_table");
    private static final String DIRTY = "sala_sucia";

    private CelestechImplantTableGameTest() {}

    @GameTest(template = "empty")
    public static void implantTableRefusesAnImplantOutsideACleanRoom(GameTestHelper h) {
        if (!ModList.get().isLoaded("celestech")) {
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(1, 1, 1));
        try {
            stoneBox(level, o);
            BlockPos at = o.offset(2, 1, 2);
            level.setBlock(at, BuiltInRegistries.BLOCK.get(TABLE).defaultBlockState(), Block.UPDATE_ALL);
            BlockEntity table = level.getBlockEntity(at);
            if (table == null) {
                h.fail("no implant table block entity at " + at);
                return;
            }
            h.assertTrue(!CleanRooms.judge(level, at).clean(), "a stone box with no filter judged clean");
            RecipeHolder<?> implant = implantRecipe(level);
            if (implant == null) {
                h.fail("no " + RECIPE_TYPE + " recipe makes a clean-room product (#exile_core:clean_room_products)");
                return;
            }
            Object answer = iniciar(table).invoke(table, implant);
            h.assertTrue(DIRTY.equals(answer), "the table answered " + answer + " to " + implant.id()
                    + " in a dirty room, not " + DIRTY);
            h.succeed();
        } catch (ReflectiveOperationException e) {
            h.fail("CelesTech's implant table has no iniciar(RecipeHolder): " + e);
        } finally {
            for (BlockPos p : BlockPos.betweenClosed(o, o.offset(4, 4, 4))) level.removeBlock(p, false);
        }
    }

    /** The first implant table recipe whose result needs a clean room. */
    private static RecipeHolder<?> implantRecipe(ServerLevel level) {
        for (RecipeHolder<?> r : level.getRecipeManager().getRecipes()) {
            ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(r.value().getType());
            if (RECIPE_TYPE.equals(type) && CleanRooms.needs(r.value().getResultItem(level.registryAccess()))) {
                return r;
            }
        }
        return null;
    }

    private static Method iniciar(BlockEntity table) throws NoSuchMethodException {
        for (Class<?> c = table.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod("iniciar", RecipeHolder.class);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {
                // up the hierarchy
            }
        }
        throw new NoSuchMethodException(table.getClass().getName() + ".iniciar(RecipeHolder)");
    }

    /** A stone box 3x3x3 inside with one iron door: sealed, but not clean (as {@code Ae2CleanRoomChecks}). */
    private static void stoneBox(ServerLevel level, BlockPos o) {
        for (BlockPos p : BlockPos.betweenClosed(o, o.offset(4, 4, 4))) {
            boolean shell = p.getX() == o.getX() || p.getX() == o.getX() + 4 || p.getY() == o.getY() || p.getY() == o.getY() + 4
                    || p.getZ() == o.getZ() || p.getZ() == o.getZ() + 4;
            level.setBlock(p, shell ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        BlockPos door = o.offset(2, 1, 0);
        level.setBlock(door, Blocks.IRON_DOOR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(door.above(), Blocks.IRON_DOOR.defaultBlockState()
                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
    }
}
