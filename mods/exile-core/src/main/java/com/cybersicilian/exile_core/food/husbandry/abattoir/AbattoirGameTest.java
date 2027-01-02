package com.cybersicilian.exile_core.food.husbandry.abattoir;

import com.cybersicilian.exile_core.food.husbandry.PenWork;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.TransferShelf;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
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
        boolean present = pattern.isPresent() && TestMultiblocks.canBuild(pattern.get());
        if (!present || hammer.isEmpty()) {
            ExileCore.LOGGER.warn("Abattoir GameTest skipped: definition {}, a hammer or a frame block missing", Abattoir.ID);
            h.succeed();
            return;
        }
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        try {
            TestMultiblocks.build(level, p, controller);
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

            var unrelated=new ItemEntity(level,middle.x,middle.y,middle.z,new ItemStack(Items.EMERALD));
            h.assertTrue(level.addFreshEntity(unrelated),"test bystander");
            Abattoir.Kill k = Abattoir.kill(master, level, 3, 0.0);
            h.assertTrue(k.carcasses() == 1, "one carcass: the named cow and the calf are spared (got " + k.carcasses() + ")");
            h.assertTrue(unrelated.isAlive() && count(bin,Items.EMERALD)==0,"only this animal's drops");
            unrelated.discard();
            h.assertTrue(cow.isDeadOrDying(), "the penned cow is killed");
            h.assertTrue(named.isAlive() && calf.isAlive(), "the named cow and the calf live");
            h.assertTrue(count(bin, Items.BEEF) > 0, "the carcass's own beef is in the bin");
            h.assertTrue(count(bin, Items.BONE) == 2, "the tables dress out two bones");
            var scene = ProcessWork.Job.read(master.data(), level.registryAccess());
            h.assertTrue(scene.outputs().stream().noneMatch(g -> g.sample().is(Items.EMERALD))
                    && scene.outputs().stream().mapToInt(ProcessWork.Goods::units).sum() == k.items()
                    && scene.legs().stream().allMatch(l -> l.outward() && l.offset().equals(MachineActivity.local(master, cow.blockPosition()))),
                    "only the collected cuts leave the occupied pen");
            var actions = PenWork.actions(MachineActivity.state(master.data()));
            h.assertTrue(actions.size() == 1 && actions.getFirst().tool().equals("dress")
                    && actions.getFirst().species().equals("minecraft:cow")
                    && actions.getFirst().at().equals(MachineActivity.local(master, cow.blockPosition())),
                    "one confirmed animal on the prepared floor");
            var shelf = new TransferShelf(master);
            var one = new net.neoforged.neoforge.items.ItemStackHandler(1);
            one.setStackInSlot(0, new ItemStack(Items.FEATHER, 63));
            int accepted = shelf.deposit(one, cow.blockPosition(), new ItemStack(Items.FEATHER, 3), true);
            h.assertTrue(accepted == 1 && TransferShelf.queued(master), "partial bin receipt");
            var returned = Abattoir.kill(master, level, 2, 0);
            h.assertTrue(returned.carcasses() == 0 && count(bin, Items.FEATHER) == 2 && !TransferShelf.queued(master)
                    && named.isAlive() && calf.isAlive(), "retry only moves the carried remainder");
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
}
