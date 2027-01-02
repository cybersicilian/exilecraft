package com.cybersicilian.exile_core.chemistry.atoms;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.chemistry.atoms.AtomBlocks.Kind;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.progress.ProgressTabs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AtomGameTest {
    private static AtomMachine build(GameTestHelper h, Kind kind, BlockPos origin, Chamber size) {
        var pattern = MultiblockTable.INSTANCE.get(kind.id()).orElseThrow().pattern();
        if (size != null) pattern = size.pattern(pattern);
        int turn = kind == Kind.VAULT ? 0 : 2;
        for (var cell : pattern.cells(turn)) {
            var key = pattern.keys().get(cell.key()).getFirst().value();
            var block = key.equals("air") ? Blocks.AIR : BuiltInRegistries.BLOCK.get(ResourceLocation.parse(key));
            h.setBlock(origin.offset(cell.dx(), cell.dy(), cell.dz()), block);
        }
        var state = AtomBlocks.MACHINES.get(kind).get().defaultBlockState();
        h.setBlock(origin, state.setValue(com.cybersicilian.exile_core.multiblock.MultiblockControllerBlock.FACING,
                turn == 0 ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH));
        var machine = (AtomMachine) h.getLevel().getBlockEntity(h.absolutePos(origin));
        machine.recheck();
        h.assertTrue(machine.online(), "unformed " + kind);
        return machine;
    }

    @GameTest(template = "atom_machines", batch = "atom_machines")
    public static void expandedVaultRejectsObstruction(GameTestHelper h) {
        var pos = new BlockPos(5, 2, 8);
        var vault = build(h, Kind.VAULT, pos, new Chamber(9, 8, 7));
        h.assertTrue(vault.definition().orElseThrow().pattern().cellsOf('A', 0).size() == 210, "wrong volume");
        h.setBlock(pos.north(), Blocks.STONE);
        vault.recheck();
        h.assertTrue(!vault.online(), "solid interior allowed");
        h.setBlock(pos.north(), Blocks.AIR);
        vault.recheck();
        h.assertTrue(vault.online(), "did not recover");
        h.succeed();
    }

    @GameTest(template = "atom_machines", batch = "atom_machines")
    public static void newChemistCanCommissionBothMachines(GameTestHelper h) {
        int[] grades = {0, 3, 4, 5, 6};
        for (int i = 0; i < grades.length; ++i) {
            h.assertTrue(AtomRecipe.highestGrade(6 + i) == grades[i], "template grade at Act " + (6 + i));
        }
        var seventh = ProgressTabs.INSTANCE.tabs().stream().filter(t -> t.isAct() && t.act() == 7).findFirst();
        if (seventh.isEmpty()) {
            h.succeed(); // A standalone core test world has no Act 7 tab.
            return;
        }
        var vault = build(h, Kind.VAULT, new BlockPos(7, 2, 8), null);
        var atomizer = build(h, Kind.ATOMIZER, new BlockPos(3, 2, 11), null);
        var fabricator = build(h, Kind.FABRICATOR, new BlockPos(11, 2, 11), null);
        var player = MockPlayers.join(h, "first_glass");
        try {
            var act = h.getLevel().getServer().getAdvancements().get(seventh.orElseThrow().root());
            act.value().criteria().keySet().forEach(k -> player.getAdvancements().award(act, k));
            var chemistry = Skill.named("chemistry");
            MockPlayers.trained(player, atomizer.getBlockPos().north(), chemistry, 1);
            var sand = new ItemStack(Items.SAND);
            atomizer.use(player, sand);
            h.assertTrue(sand.isEmpty() && atomizer.items.getStackInSlot(0).is(Items.SAND), "first sand refused");
            MockPlayers.trained(player, fabricator.getBlockPos().north(), chemistry, 1);
            var gold = new ItemStack(Items.GOLD_INGOT);
            fabricator.use(player, gold);
            h.assertTrue(gold.getCount() == 1, "spent a sample from a later Act");
            var glass = new ItemStack(Items.GLASS, 9);
            fabricator.use(player, glass);
            h.assertTrue(glass.getCount() == 1, "first study should take eight glass");
            h.assertTrue(ExileXp.of(player).progress().xp(chemistry) > 0, "study should teach Chemistry");
            MockPlayers.trained(player, fabricator.getBlockPos().north(), chemistry, 1);
            player.setShiftKeyDown(true);
            fabricator.use(player, glass);
            h.assertTrue(glass.getCount() == 1 && fabricator.cycle(vault).equals("power"),
                    "a novice can order a learned template and still needs power");
        } finally {
            MockPlayers.leave(player);
        }
        h.succeed();
    }

    @GameTest(template = "atom_machines", batch = "atom_machines")
    public static void separatedGlassSurvivesReload(GameTestHelper h) {
        var origin = new BlockPos(7, 2, 8);
        var vault = build(h, Kind.VAULT, origin, null);
        var atomizer = build(h, Kind.ATOMIZER, new BlockPos(3, 2, 11), null);
        var fabricator = build(h, Kind.FABRICATOR, new BlockPos(11, 2, 11), null);
        for (int x : new int[]{5, 9}) {
            h.setBlock(new BlockPos(x, 2, 9), AtomBlocks.CONDUIT.get());
            for (int dx = 0; dx <= 2; dx++) {
                h.setBlock(new BlockPos(x + (x == 5 ? -dx : dx), 3, 9), AtomBlocks.CONDUIT.get());
            }
            h.setBlock(new BlockPos(x == 5 ? 3 : 11, 3, 10), AtomBlocks.CONDUIT.get());
        }
        // The pipes run outside the chambers, reaching the upper ports from the front.
        h.assertTrue(AtomLink.vault(h.getLevel(), atomizer) == vault, "missing intake");
        h.assertTrue(AtomLink.vault(h.getLevel(), fabricator) == vault, "missing outlet");
        var registries = h.getLevel().registryAccess();
        var glass = AtomCatalog.recipe(new ItemStack(Items.GLASS));
        h.assertTrue(glass != null, "missing glass composition");
        var feed = atomizer.saveWithoutMetadata(registries);
        feed.putInt("Grade", 3);
        atomizer.loadWithComponents(feed, registries);
        atomizer.recheck();
        atomizer.energy.receiveEnergy(4096, false);
        h.assertTrue(atomizer.items.insertItem(0, new ItemStack(Items.SAND), false).isEmpty(), "input refused");
        h.assertTrue(atomizer.cycle(vault).equals("working"), "sand not separated");
        var saved = vault.saveWithoutMetadata(registries);
        h.assertTrue(saved.getCompound("Atoms").getLong("Si") == 1024, "silicon");
        h.assertTrue(saved.getCompound("Atoms").getLong("O") == 2048, "oxygen");
        vault.loadWithComponents(saved, registries);
        vault.recheck();
        var learned = fabricator.saveWithoutMetadata(registries);
        learned.putString("Selected", glass.key());
        learned.putInt("Grade", 3);
        learned.getCompound("Studies").putInt(glass.key(), 7);
        fabricator.loadWithComponents(learned, registries);
        fabricator.recheck();
        h.assertTrue(fabricator.cycle(vault).equals("study_needed"), "incomplete study accepted");
        learned.getCompound("Studies").putInt(glass.key(), 8);
        fabricator.loadWithComponents(learned, registries);
        fabricator.recheck();
        fabricator.energy.receiveEnergy(4096, false);
        h.assertTrue(fabricator.cycle(vault).equals("working"), "glass not formed");
        h.assertTrue(fabricator.items.getStackInSlot(0).is(Items.GLASS), "wrong product");
        h.assertTrue(fabricator.cycle(vault).equals("shortage"), "stock reused");
        h.assertTrue(vault.saveWithoutMetadata(registries).getCompound("Atoms").isEmpty(), "stock left");
        h.succeed();
    }
}
