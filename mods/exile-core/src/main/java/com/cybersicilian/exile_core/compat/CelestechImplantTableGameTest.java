package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.CleanRoom.Test;
import com.cybersicilian.exile.rules.CleanRoom.Verdict;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.TestRooms;
import com.cybersicilian.exile_core.world.CleanRooms;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * CelesTech's implant table starts no implant outside a clean room (#450, #2972; {@code ImplantTableCleanRoomMixin}):
 * a table in a sealed stone box (not clean: no filter, stone walls) asked to start an implant recipe answers
 * {@code sala_sucia}, the refusal the table shows. The table ({@code celestech:implant_table}), its recipe type
 * ({@code celestech:implant_table}) and {@code MesaImplantesBE.iniciar} are reached by name and reflection, so Core
 * needs no CelesTech to compile; CelesTech is in Core's dev run only with {@code -PwithCelestech -PwithMagic}, and
 * without it this passes as skipped. The pass case (#3038) builds a room the clean room data calls clean
 * ({@link TestRooms#cleanBox}; its filter is Create's encased fan, in the run with {@code -PwithMagic}) and checks the
 * table's answer is anything but {@code sala_sucia}.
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
            TestRooms.stoneBox(level, o);
            BlockPos at = o.offset(TestRooms.MACHINE);
            BlockEntity table = table(level, at);
            h.assertFalse(CleanRooms.judge(level, at).clean(), "a stone box with no filter judged clean");
            Object answer = startImplant(level, table);
            h.assertTrue(DIRTY.equals(answer), "the table answered " + answer + " in a dirty room, not " + DIRTY);
            h.succeed();
        } finally {
            TestRooms.clear(level, o);
        }
    }

    /**
     * The pass case (#3038): in a room the clean room data calls clean, the table's answer is CelesTech's own, never
     * {@code sala_sucia} (it may still refuse for its own reasons, such as missing parts, or start the job).
     */
    @GameTest(template = "empty")
    public static void implantTableStartsInACleanRoom(GameTestHelper h) {
        if (!ModList.get().isLoaded("celestech")) {
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(1, 1, 1));
        try {
            Optional<String> cannot = TestRooms.cleanBox(level, o);
            if (cannot.isPresent()) { // the filter's mod is not in this run: skip, with the reason in the log
                ExileCore.LOGGER.info("implantTableStartsInACleanRoom skipped: can't build a clean room in this run: {}", cannot.get());
                h.succeed();
                return;
            }
            BlockPos at = o.offset(TestRooms.MACHINE);
            BlockEntity table = table(level, at);
            Verdict verdict = CleanRooms.judge(level, at);
            h.assertTrue(verdict.clean(), "the clean box failed " + verdict.failed().map(Test::id).orElse("?") + ": " + verdict);
            Object answer = startImplant(level, table);
            h.assertFalse(DIRTY.equals(answer), "the table answered " + DIRTY + " in a clean room");
            h.succeed();
        } finally {
            TestRooms.clear(level, o);
        }
    }

    /** Sets an implant table at {@code at} and returns its block entity. */
    private static BlockEntity table(ServerLevel level, BlockPos at) {
        level.setBlock(at, BuiltInRegistries.BLOCK.get(TABLE).defaultBlockState(), Block.UPDATE_ALL);
        BlockEntity table = level.getBlockEntity(at);
        if (table == null) throw new GameTestAssertException("no implant table block entity at " + at);
        return table;
    }

    /** Asks the table to start a clean-room implant recipe; its answer is the refusal key, or null when it starts. */
    private static Object startImplant(ServerLevel level, BlockEntity table) {
        RecipeHolder<?> implant = implantRecipe(level);
        if (implant == null) {
            throw new GameTestAssertException("no " + RECIPE_TYPE + " recipe makes a clean-room product (#exile_core:clean_room_products)");
        }
        try {
            return iniciar(table).invoke(table, implant);
        } catch (ReflectiveOperationException e) {
            throw new GameTestAssertException("CelesTech's implant table has no iniciar(RecipeHolder): " + e);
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
}
