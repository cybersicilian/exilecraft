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

/**
 * The stoneworks yard's done criteria (#2358): the yard built from its own file forms when its frame is struck with a
 * forming hammer; cobblestone loads on the bed (an iron ingot doesn't); a cut with no drive makes nothing, and a cut at
 * 64 RPM dresses four cobblestone into stone bricks on the tables (the rubble map, then the mason table's stonecutting);
 * the plate shows the bed; an empty hand at the tables takes the bricks; breaking the frame unforms it, keeps the drive
 * shaft and drops the bed's rubble. The drive is given to the cut directly, as Create's speed has its own tests. Without
 * the definition, a forming hammer or any block the file names first (Create, Chipped), the test passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StoneYardGameTest {
    private StoneYardGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "stoneworks_yard", timeoutTicks = 100)
    public static void aYardFormsDressesAndUnforms(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(StoneYard.ID).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        if (pattern.isEmpty() || hammer.isEmpty() || firsts(pattern.get()).isEmpty()) {
            ExileCore.LOGGER.warn("Stoneworks yard GameTest skipped: definition {}, a forming hammer or a frame block missing", StoneYard.ID);
            h.succeed();
            return;
        }
        FormedBehaviour behaviour = FormBehaviours.of(StoneYard.ID).orElseThrow(() -> new AssertionError("no yard behaviour"));
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        try {
            build(level, p, controller);
            BlockPos frame = controller.offset(-2, 0, 1);
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, frame, player, hammer.get()) == FormService.Outcome.FORMED, "the yard didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the saw");

            BlockPos bed = controller.offset(-1, 0, 0);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(bed), Direction.UP, bed, false);
            ItemStack iron = new ItemStack(Items.IRON_INGOT, 4);
            behaviour.use(master, StoneYard.BED, player, InteractionHand.MAIN_HAND, iron, hit);
            h.assertTrue(iron.getCount() == 4, "the bed takes no iron");
            ItemStack cobble = new ItemStack(Items.COBBLESTONE, 8);
            behaviour.use(master, StoneYard.BED, player, InteractionHand.MAIN_HAND, cobble, hit);
            h.assertTrue(cobble.isEmpty(), "cobblestone loads on the bed");

            h.assertTrue(StoneYard.cut(master, level, 0f, 1) == 0, "no drive, no cut");
            h.assertTrue(StoneYard.cut(master, level, 64f, 1) == StoneYard.BATCH, "a cut at 64 RPM dresses a batch");
            YardStore y = YardStore.read(master.data(), level.registryAccess());
            h.assertTrue(y.count() == 8 - StoneYard.BATCH && y.tables().get(0).is(Items.STONE_BRICKS), "rubble becomes stone bricks on the tables");

            MachinePlates.refresh(master);
            Optional<MachinePlates.Plate> plate = MachinePlates.of(master.data());
            h.assertTrue(plate.isPresent() && plate.get().gauges().get(0).share() > 0f, "the plate shows the bed");

            // #2600: a funnel loads the bed and empties the tables; the drive carries the yard's stress while it has work
            net.neoforged.neoforge.items.IItemHandler bedFace = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, bed, Direction.UP);
            h.assertTrue(bedFace != null && bedFace.insertItem(0, new ItemStack(Items.COBBLESTONE, 4), false).isEmpty(), "a funnel loads the bed");
            h.assertTrue(bedFace.insertItem(0, new ItemStack(Items.IRON_INGOT), true).getCount() == 1, "and not with iron");
            net.neoforged.neoforge.items.IItemHandler tableFace = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                    controller.offset(1, 0, 0), Direction.UP);
            h.assertTrue(tableFace != null && tableFace.extractItem(0, 64, true).is(Items.STONE_BRICKS), "a funnel can take the bricks");
            StoneYard.stress(master, level);
            h.assertTrue(com.cybersicilian.exile_core.compat.FormedStress.at(level, controller.offset(0, 0, -1)) == StoneYard.STRESS,
                    "the drive carries the yard's stress while it has work");

            BlockPos table = controller.offset(1, 0, 0);
            behaviour.use(master, StoneYard.TABLES, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY,
                    new BlockHitResult(Vec3.atCenterOf(table), Direction.UP, table, false));
            h.assertTrue(player.getInventory().items.stream().anyMatch(s -> s.is(Items.STONE_BRICKS) && s.getCount() == StoneYard.BATCH),
                    "an empty hand takes the bricks from the tables");

            level.destroyBlock(frame, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking the frame unforms the yard");
            h.assertTrue(level.getBlockState(controller.offset(0, 0, -1)).getBlock() == firsts(p).get().get(0), "the drive shaft stays");
            int rubble = level.getEntitiesOfClass(ItemEntity.class, new AABB(controller).inflate(3)).stream()
                    .filter(e -> e.getItem().is(Items.COBBLESTONE)).mapToInt(e -> e.getItem().getCount()).sum();
            h.assertTrue(rubble == 8 - StoneYard.BATCH + 4, "the bed's rubble drops");
            h.assertTrue(com.cybersicilian.exile_core.compat.FormedStress.at(level, controller.offset(0, 0, -1)) == 0, "unformed, the drive carries no load");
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
