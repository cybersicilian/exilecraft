package com.cybersicilian.exile_core.food.husbandry.abattoir;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The abattoir's done criteria (#2352): the killing floor built from its own file forms when the pen is struck with a
 * forming hammer; a kill takes the penned adult cow and leaves a named cow and a calf alone; the carcass's own loot
 * (beef) and the tables' cuts (two bones) land in the bin, and no XP drops; a pig's and a goat's cuts add a hide (#2605); the post's plate shows the bin; breaking the
 * pen unforms it and leaves the bin standing with what it holds. Kills are run directly, as the clock is the master's.
 * Without the definition, a forming hammer or a frame block, the test passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AbattoirGameTest {
    private AbattoirGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "abattoir", timeoutTicks = 100)
    public static void anAbattoirFormsButchersAndUnforms(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(Abattoir.ID).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        boolean present = pattern.isPresent() && pattern.get().keys().values().stream()
                .allMatch(ms -> ms.isEmpty() || isOpen(ms) || block(ms).isPresent());
        if (!present || hammer.isEmpty()) {
            ExileCore.LOGGER.warn("Abattoir GameTest skipped: definition {}, a hammer or a frame block missing", Abattoir.ID);
            h.succeed();
            return;
        }
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        try {
            build(level, p, controller);
            BlockPos pen = controller.offset(-1, 0, 0);
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, pen, player, hammer.get()) == FormService.Outcome.FORMED, "the abattoir didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the post");

            IItemHandler bin = Abattoir.bin(master, level);
            h.assertTrue(bin != null, "the bin is a real barrel");
            AABB box = Abattoir.floor(master);
            Vec3 middle = new Vec3(box.getCenter().x, box.minY, box.getCenter().z);
            Animal cow = spawn(level, EntityType.COW, middle, false);
            Animal named = spawn(level, EntityType.COW, middle, false);
            named.setCustomName(Component.literal("Bess"));
            Animal calf = spawn(level, EntityType.COW, middle, true);

            Abattoir.Kill k = Abattoir.kill(master, level, 3, 0.0);
            h.assertTrue(k.carcasses() == 1, "one carcass: the named cow and the calf are spared (got " + k.carcasses() + ")");
            h.assertTrue(cow.isDeadOrDying(), "the penned cow is killed");
            h.assertTrue(named.isAlive() && calf.isAlive(), "the named cow and the calf live");
            h.assertTrue(count(bin, Items.BEEF) > 0, "the carcass's own beef is in the bin");
            h.assertTrue(count(bin, Items.BONE) == 2, "the tables dress out two bones");
            h.assertTrue(level.getEntitiesOfClass(ExperienceOrb.class, box.inflate(4)).isEmpty(), "no XP");
            // #2605: a species' own cuts ride on every carcass's: a pig's and a goat's hide, a pig's second fat
            List<Abattoir.Cut> cowCuts = Abattoir.cuts(master, EntityType.COW), pigCuts = Abattoir.cuts(master, EntityType.PIG);
            Optional<Item> hide = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "raw_hide"));
            h.assertTrue(hide.isPresent() && pigCuts.stream().anyMatch(c -> c.item() == hide.get())
                    && Abattoir.cuts(master, EntityType.GOAT).stream().anyMatch(c -> c.item() == hide.get()), "pigs and goats are dressed of a hide");
            h.assertTrue(cowCuts.stream().noneMatch(c -> c.item() == hide.get()), "a cow's hide is its own loot's, not the tables'");
            h.assertTrue(pigCuts.size() > cowCuts.size(), "a pig's cuts add to every carcass's");

            MachinePlates.refresh(master);
            Optional<MachinePlates.Plate> plate = MachinePlates.of(master.data());
            h.assertTrue(plate.isPresent() && plate.get().gauges().get(1).share() > 0f, "the post's plate shows the bin");

            BlockPos binAt = Abattoir.cell(master, Abattoir.BIN).orElseThrow();
            level.destroyBlock(pen, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking the pen unforms the abattoir");
            IItemHandler standing = level.getCapability(Capabilities.ItemHandler.BLOCK, binAt, null);
            h.assertTrue(standing != null && count(standing, Items.BONE) == 2, "the bin stands with its cuts");
            for (Animal a : List.of(cow, named, calf)) a.discard();
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
            h.killAllEntitiesOfClass(Animal.class);
        }
    }

    private static Animal spawn(ServerLevel level, EntityType<? extends Animal> type, Vec3 at, boolean baby) {
        Animal a = type.create(level);
        if (a == null) throw new AssertionError("no " + type);
        a.moveTo(at.x, at.y, at.z, 0f, 0f);
        a.setNoAi(true);
        if (baby) a.setBaby(true);
        level.addFreshEntity(a);
        return a;
    }

    private static int count(IItemHandler h, Item item) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) n += h.getStackInSlot(i).getCount();
        return n;
    }

    private static boolean isOpen(List<BlockMatcher> ms) {
        for (BlockMatcher m : ms) if (m.kind() == BlockMatcher.Kind.AIR || m.kind() == BlockMatcher.Kind.ANY) return true;
        return false;
    }

    private static Optional<Block> block(List<BlockMatcher> ms) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(ms.get(0).value()));
    }

    private static void build(ServerLevel level, MultiblockPattern pattern, BlockPos controller) {
        level.setBlockAndUpdate(controller, state(pattern.keys().get(pattern.controller())));
        for (MultiblockPattern.Cell c : pattern.cells(0))
            level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), state(pattern.keys().get(c.key())));
    }

    private static BlockState state(List<BlockMatcher> ms) {
        if (isOpen(ms)) return Blocks.AIR.defaultBlockState();
        return block(ms).orElse(Blocks.AIR).defaultBlockState();
    }
}
