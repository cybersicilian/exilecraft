package com.cybersicilian.exile_core.stoneworks;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Fitted39GameTest {
    private Fitted39GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "stoneworks_yard", timeoutTicks = 100)
    public static void blockedTablesThenRemovedBedStopsCut(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MultiblockPattern p = MultiblockTable.INSTANCE.get(StoneYard.ID).map(d -> d.pattern())
                .orElseThrow(() -> new AssertionError("yard definition missing"));
        ItemStack hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()))
                .orElseThrow(() -> new AssertionError("forming hammer missing"));
        if (firsts(p).isEmpty()) throw new AssertionError("yard frame provider missing");
        FormedBehaviour behaviour = FormBehaviours.of(StoneYard.ID)
                .orElseThrow(() -> new AssertionError("yard behaviour missing"));
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        try {
            build(level, p, controller);
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, controller.offset(-2, 0, 1), player, hammer)
                    == FormService.Outcome.FORMED, "yard must form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master))
                throw new AssertionError("no master at saw");
            BlockPos bed = controller.offset(-1, 0, 0);
            ItemStack input = new ItemStack(Items.COBBLESTONE, 8);
            behaviour.use(master, StoneYard.BED, player, InteractionHand.MAIN_HAND, input,
                    new BlockHitResult(Vec3.atCenterOf(bed), Direction.UP, bed, false));
            h.assertTrue(input.isEmpty(), "bed must accept eight cobblestone");
            h.assertTrue(StoneYard.cut(master, level, 64f, 1) == StoneYard.BATCH, "first cut must work");
            YardStore y = YardStore.read(master.data(), level.registryAccess());
            h.assertTrue(y.count() == 4 && y.dressed() == 4 && y.tables().get(0).is(Items.STONE_BRICKS),
                    "first cut must consume and produce four");
            h.assertTrue(StoneYard.demand(master, level) > 0, "remaining input must create demand before blockage");
            // Fill the actual output store, including the partial first stack.
            var brick = new ItemStack(Items.STONE_BRICKS);
            int capacity = YardStore.TABLE_SLOTS * brick.getMaxStackSize();
            y.lay(brick, y.room(brick));
            StoneYard.save(master, level, y);
            y = YardStore.read(master.data(), level.registryAccess());
            h.assertTrue(y.room(new ItemStack(Items.STONE_BRICKS)) == 0 && y.dressed() == capacity,
                    "tables must be full before testing blockage");
            h.assertTrue(StoneYard.demand(master, level) == 0, "blocked tables must stop demand");
            h.assertTrue(StoneYard.cut(master, level, 64f, 1) == 0, "blocked cut must stop");
            y = YardStore.read(master.data(), level.registryAccess());
            h.assertTrue(y.count() == 4 && y.dressed() == capacity, "blocked cut must preserve input and output");
            int removed = y.clearBed().stream().mapToInt(ItemStack::getCount).sum();
            h.assertTrue(removed == 4, "remove the remaining input");
            int taken = y.lift(-1).stream().mapToInt(ItemStack::getCount).sum();
            h.assertTrue(taken == capacity, "clear the outlet before the next cut");
            StoneYard.save(master, level, y);
            h.assertTrue(StoneYard.demand(master, level) == 0, "empty bed must stop demand");
            h.assertTrue(StoneYard.cut(master, level, 64f, 1) == 0, "empty bed must stop the next cut");
            y = YardStore.read(master.data(), level.registryAccess());
            h.assertTrue(y.count() == 0 && y.dressed() == 0, "no duplicate output after input removal");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
        }
    }

    /** Each key's first exact block, the drive shaft ({@code K}) first; empty when any is missing from this runtime. */
    private static Optional<List<Block>> firsts(MultiblockPattern p) {
        List<Block> out = new ArrayList<>();
        List<Character> keys = new ArrayList<>(p.keys().keySet());
        keys.remove(Character.valueOf('K'));
        keys.add(0, 'K');
        for (char k : keys) {
            List<BlockMatcher> ms = p.keys().get(k);
            if (ms == null || ms.isEmpty()) continue;
            Optional<Block> b = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(ms.get(0).value()));
            if (b.isEmpty()) return Optional.empty();
            out.add(b.get());
        }
        return Optional.of(out);
    }

    private static void build(ServerLevel level, MultiblockPattern pattern, BlockPos controller) {
        level.setBlockAndUpdate(controller, block(pattern, pattern.controller()));
        for (MultiblockPattern.Cell c : pattern.cells(0))
            level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), block(pattern, c.key()));
    }

    private static BlockState block(MultiblockPattern pattern, char key) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(pattern.keys().get(key).get(0).value()))
                .orElse(Blocks.AIR).defaultBlockState();
    }
}
