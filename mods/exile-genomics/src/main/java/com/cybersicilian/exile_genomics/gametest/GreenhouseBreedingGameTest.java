package com.cybersicilian.exile_genomics.gametest;

import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.genome.AllelePair;
import com.cybersicilian.exile.rules.genome.BioticLine;
import com.cybersicilian.exile_core.greenhouse.BioticGear;
import com.cybersicilian.exile_genomics.LivestockGenetics;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.common.NeoForge;
import com.cybersicilian.exile.rules.genome.Gene;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile.rules.multiblock.form.FormSpec;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.greenhouse.GreenhouseHub;
import com.cybersicilian.exile_core.holder.HolderItem;
import com.cybersicilian.exile_core.holder.HolderLines;
import com.cybersicilian.exile_core.holder.HolderType;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormTable;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.process.hub.HubStores;
import com.cybersicilian.exile_genomics.CropGenetics;
import com.cybersicilian.exile_genomics.ExileGenomics;
import com.cybersicilian.exile_genomics.GreenhouseBreeding;
import com.cybersicilian.exile_genomics.GreenhouseCross;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The greenhouse breeding hub's done criteria (#2678): two true-bred wheat lines in a chest by a formed 5x5 greenhouse
 * make one card; picked, the courier plants them side by side, and the cross waits on the crops' own growth (the hub
 * never ages them: here the test stands in for the random ticks); ripe, they are harvested, the seed read through a
 * loupe in the chest, the best line (their hybrid) replanted and the rest stored; the board shows each step. The
 * machine is a stand-in for the master block entity, as in Core's GreenhouseGameTest. Lines kept in a seed packet are
 * offered and unpacked one seed at a time (#2751), a returned seed folds back into its packet's line (#2795), and the
 * store step counts that packet room (#2799).
 */
@GameTestHolder(ExileGenomics.MODID)
@PrefixGameTestTemplate(false)
public final class GreenhouseBreedingGameTest {
    private static final ResourceLocation SMALL = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "greenhouse_5x5");
    private static final BlockPos STOVE = new BlockPos(2, 2, 5);
    private static final UUID PICKER = UUID.fromString("5eed5eed-0000-4000-8000-000000002678");

    private GreenhouseBreedingGameTest() {}

    private record StandIn(ResourceLocation definition, FormSpec spec, int rotation, FormLayout layout, Level level,
                           BlockPos controllerPos, CompoundTag data) implements FormedMachine {
        @Override
        public void changed() {}
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "greenhouse_breeding", timeoutTicks = 100)
    public static void aCrossThroughTheGreenhouseTakesTheCropsOwnGrowth(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        GeneSet set = CropGenomicsGameTest.set(h);
        MultiblockPattern pattern = MultiblockTable.INSTANCE.get(SMALL).orElseThrow(() -> new AssertionError("no " + SMALL)).pattern();
        FormSpec spec = FormTable.INSTANCE.get(SMALL).orElseThrow(() -> new AssertionError(SMALL + " has no form block"));
        FormedBehaviour behaviour = FormBehaviours.of(SMALL).orElseThrow(() -> new AssertionError(SMALL + " has no behaviour"));
        h.assertTrue(GreenhouseHub.get() instanceof GreenhouseBreeding, "Genomics installs the greenhouse's breeding hub");
        MachinePanelSource panel = (MachinePanelSource) behaviour;
        BlockPos stove = h.absolutePos(STOVE);
        StandIn house = null;
        try {
            build(level, pattern, stove);
            house = new StandIn(SMALL, spec, 0, new FormLayout(pattern, 0, spec), level, stove, new CompoundTag());
            behaviour.formed(house);
            for (BlockPos p : GreenhouseHub.interior(house))
                if (p.getY() == stove.getY() - 1) level.setBlockAndUpdate(p, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));

            Genome gold = CropGenomicsGameTest.line("minecraft:wheat", "bountiful", "steady", "tender");
            Genome hardy = CropGenomicsGameTest.line("minecraft:wheat", "fair", "brisk", "frost_hardy");
            BlockPos chestAt = stove.offset(0, 0, 2);
            level.setBlockAndUpdate(chestAt, Blocks.CHEST.defaultBlockState());
            ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(chestAt);
            chest.setItem(0, CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 2), gold));
            chest.setItem(1, CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 2), hardy));
            chest.setItem(2, new ItemStack(ExileGenomics.BREEDERS_LOUPE.get()));

            h.assertTrue(panel.recipe(house).queue().size() == 1, "two lines of wheat make one card");
            h.assertTrue(GreenhouseBreeding.pick(level, house, 0, PICKER), "the card queues a cross");

            GreenhouseCross cross = runUntil(level, house, GreenhouseCross.Step.GROW, 600);
            BlockPos a = cross.bedA(), b = cross.bedB();
            h.assertTrue(a != null && b != null && a.distManhattan(b) == 1, "the parents stand side by side");
            CropBlock wheat = (CropBlock) Blocks.WHEAT;
            h.assertTrue(level.getBlockState(a).is(wheat) && wheat.getAge(level.getBlockState(a)) == 0, "the first parent is planted young");
            h.assertTrue(CropGenetics.genomeAt(level, a, level.getBlockState(a)).map(g -> g.genes().equals(gold.genes())).orElse(false),
                    "the first bed carries the first line's genes");
            h.assertTrue(CropGenetics.genomeAt(level, b, level.getBlockState(b)).map(g -> g.genes().equals(hardy.genes())).orElse(false),
                    "the second bed carries the second line's genes");
            h.assertTrue(chest.getItem(0).getCount() == 1 && chest.getItem(1).getCount() == 1, "one seed of each line was taken");
            h.assertTrue(chip(panel, house, 0) == ProcessJob.Status.DONE && chip(panel, house, 1) == ProcessJob.Status.DONE,
                    "the board shows both planted");
            h.assertTrue(chip(panel, house, 2) == ProcessJob.Status.RUNNING, "the board shows the cross growing");

            for (int i = 0; i < 3000; i++) GreenhouseHub.get().tick(house, level);
            h.assertTrue(step(level, house) == GreenhouseCross.Step.GROW && wheat.getAge(level.getBlockState(a)) == 0,
                    "the hub never grows the crops: three thousand ticks without a random tick leave them young");

            level.setBlockAndUpdate(a, wheat.getStateForAge(wheat.getMaxAge()));   // the random ticks, standing in
            level.setBlockAndUpdate(b, wheat.getStateForAge(3));
            for (int i = 0; i < 60; i++) GreenhouseHub.get().tick(house, level);
            h.assertTrue(step(level, house) == GreenhouseCross.Step.GROW, "one parent ripe is not enough: it waits for the slower");
            level.setBlockAndUpdate(b, wheat.getStateForAge(wheat.getMaxAge()));

            cross = runUntil(level, house, GreenhouseCross.Step.DONE, 1200);
            BlockState replanted = level.getBlockState(cross.bedA());
            h.assertTrue(replanted.is(wheat) && wheat.getAge(replanted) == 0, "the best line is replanted in the first bed");
            Genome best = CropGenetics.genomeAt(level, cross.bedA(), replanted).orElseThrow(() -> new AssertionError("the replant has no genes"));
            h.assertTrue(hybrid(set, best, gold, hardy), "the replant is the two lines' hybrid: " + best);
            h.assertTrue(level.getBlockState(b).isAir(), "the second bed is cleared");
            boolean storedHybrid = false;
            for (int i = 0; i < chest.getContainerSize(); i++)
                storedHybrid |= CropGenetics.seedGenome(chest.getItem(i)).map(g -> hybrid(set, g, gold, hardy)).orElse(false);
            h.assertTrue(storedHybrid, "the rest of the hybrid seed is in the chest");
            List<MachinePanel.Job> rows = panel.jobs(house);
            h.assertTrue(rows.size() == 1 && rows.get(0).chips().subList(0, 7).stream().allMatch(c -> c.status() == ProcessJob.Status.DONE),
                    "the board shows every step done: planted, grown, seeded, read, replanted, stored");
            h.succeed();
        } finally {
            if (house != null) behaviour.unforming(house);
            for (BlockPos p : BlockPos.betweenClosed(stove.offset(-2, -1, -5), stove.offset(3, 3, 3))) level.removeBlock(p, false);
        }
    }

    /**
     * #2751: two wheat lines kept in one seed packet in the chest make the card, and the courier takes one seed of each
     * line out of the packet, which stays in its slot with the rest.
     */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "greenhouse_breeding", timeoutTicks = 100)
    public static void aPacketsLinesAreOfferedAndUnpackedOneSeedEach(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        CropGenomicsGameTest.set(h);
        MultiblockPattern pattern = MultiblockTable.INSTANCE.get(SMALL).orElseThrow(() -> new AssertionError("no " + SMALL)).pattern();
        FormSpec spec = FormTable.INSTANCE.get(SMALL).orElseThrow(() -> new AssertionError(SMALL + " has no form block"));
        FormedBehaviour behaviour = FormBehaviours.of(SMALL).orElseThrow(() -> new AssertionError(SMALL + " has no behaviour"));
        MachinePanelSource panel = (MachinePanelSource) behaviour;
        BlockPos stove = h.absolutePos(STOVE);
        StandIn house = null;
        try {
            build(level, pattern, stove);
            house = new StandIn(SMALL, spec, 0, new FormLayout(pattern, 0, spec), level, stove, new CompoundTag());
            behaviour.formed(house);
            for (BlockPos p : GreenhouseHub.interior(house))
                if (p.getY() == stove.getY() - 1) level.setBlockAndUpdate(p, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));

            Genome gold = CropGenomicsGameTest.line("minecraft:wheat", "bountiful", "steady", "tender");
            Genome hardy = CropGenomicsGameTest.line("minecraft:wheat", "fair", "brisk", "frost_hardy");
            HolderType type = HolderType.of(level.registryAccess(), ExileGenomics.SEED_PACKET.get())
                    .orElseThrow(() -> new AssertionError("the seed packet has no holder type"));
            ItemStack packet = HolderItem.of(ExileGenomics.SEED_PACKET.get(), type, CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 2), gold));
            HolderItem.fill(type, packet, CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 2), hardy));
            h.assertTrue(HolderItem.lines(packet).lines().size() == 2, "the packet holds two lines");
            BlockPos chestAt = stove.offset(0, 0, 2);
            level.setBlockAndUpdate(chestAt, Blocks.CHEST.defaultBlockState());
            ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(chestAt);
            chest.setItem(0, packet);

            h.assertTrue(panel.recipe(house).queue().size() == 1, "a packet of two wheat lines makes one card");
            h.assertTrue(GreenhouseBreeding.pick(level, house, 0, PICKER), "the card queues a cross");
            GreenhouseCross cross = runUntil(level, house, GreenhouseCross.Step.GROW, 600);
            h.assertTrue(CropGenetics.genomeAt(level, cross.bedA(), level.getBlockState(cross.bedA())).map(g -> g.genes().equals(gold.genes())).orElse(false),
                    "the first bed carries the first line's genes, from the packet");
            h.assertTrue(CropGenetics.genomeAt(level, cross.bedB(), level.getBlockState(cross.bedB())).map(g -> g.genes().equals(hardy.genes())).orElse(false),
                    "the second bed carries the second line's genes, from the packet");
            ItemStack left = chest.getItem(0);
            HolderLines lines = HolderItem.lines(left);
            h.assertTrue(left.is(ExileGenomics.SEED_PACKET.get()) && lines.lines().size() == 2
                    && lines.lines().stream().allMatch(l -> l.count() == 1), "one seed of each line came out; the packet keeps the rest in its slot: " + lines);
            h.succeed();
        } finally {
            if (house != null) behaviour.unforming(house);
            for (BlockPos p : BlockPos.betweenClosed(stove.offset(-2, -1, -5), stove.offset(3, 3, 3))) level.removeBlock(p, false);
        }
    }

    /**
     * #2795: a seed the hub returns (an unplanted parent, the stored harvest) goes back onto its line in a seed packet in
     * the chests; a seed of a line no packet holds lies loose. Through {@code HubStores.storeFolding}, as the hub returns.
     */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "greenhouse_breeding", timeoutTicks = 100)
    public static void aReturnedSeedFoldsBackIntoItsPacketsLine(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        CropGenomicsGameTest.set(h);
        BlockPos chestAt = h.absolutePos(STOVE);
        try {
            Genome gold = CropGenomicsGameTest.line("minecraft:wheat", "bountiful", "steady", "tender");
            Genome hardy = CropGenomicsGameTest.line("minecraft:wheat", "fair", "brisk", "frost_hardy");
            HolderType type = HolderType.of(level.registryAccess(), ExileGenomics.SEED_PACKET.get())
                    .orElseThrow(() -> new AssertionError("the seed packet has no holder type"));
            level.setBlockAndUpdate(chestAt, Blocks.CHEST.defaultBlockState());
            ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(chestAt);
            chest.setItem(0, HolderItem.of(ExileGenomics.SEED_PACKET.get(), type, CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 2), gold)));
            List<HubStores.Bin> bins = HubStores.around(level, chestAt, 1, 1, 1, be -> false);

            HubStores.storeFolding(level, bins, chestAt, CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 1), gold));
            HolderLines lines = HolderItem.lines(chest.getItem(0));
            h.assertTrue(lines.lines().size() == 1 && lines.lines().getFirst().count() == 3, "the returned seed joined its line in the packet: " + lines);
            h.assertTrue(chest.getItem(1).isEmpty(), "nothing of the packet's line lies loose");

            HubStores.storeFolding(level, bins, chestAt, CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 1), hardy));
            h.assertTrue(HolderItem.lines(chest.getItem(0)).lines().size() == 1, "no packet holds the other line, so none is opened for it");
            ItemStack loose = chest.getItem(1);
            h.assertTrue(loose.is(Items.WHEAT_SEEDS) && loose.getCount() == 1
                    && CropGenetics.seedGenome(loose).map(g -> g.genes().equals(hardy.genes())).orElse(false), "the other line's seed lies loose");
            h.succeed();
        } finally {
            level.removeBlock(chestAt, false);
        }
    }

    /**
     * #2799: with every chest slot taken, the STORE step still carries a harvest that a packet in the chests holds the
     * line of, folds it in and finishes; a harvest of a line no packet holds waits with "chests full".
     */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "greenhouse_breeding", timeoutTicks = 100)
    public static void aFullChestStillStoresIntoItsPacketsLine(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        CropGenomicsGameTest.set(h);
        MultiblockPattern pattern = MultiblockTable.INSTANCE.get(SMALL).orElseThrow(() -> new AssertionError("no " + SMALL)).pattern();
        FormSpec spec = FormTable.INSTANCE.get(SMALL).orElseThrow(() -> new AssertionError(SMALL + " has no form block"));
        h.assertTrue(GreenhouseHub.get() instanceof GreenhouseBreeding, "Genomics installs the greenhouse's breeding hub");
        BlockPos stove = h.absolutePos(STOVE);
        BlockPos chestAt = stove.offset(0, 0, 2);
        try {
            Genome gold = CropGenomicsGameTest.line("minecraft:wheat", "bountiful", "steady", "tender");
            Genome hardy = CropGenomicsGameTest.line("minecraft:wheat", "fair", "brisk", "frost_hardy");
            HolderType type = HolderType.of(level.registryAccess(), ExileGenomics.SEED_PACKET.get())
                    .orElseThrow(() -> new AssertionError("the seed packet has no holder type"));
            level.setBlockAndUpdate(chestAt, Blocks.CHEST.defaultBlockState());
            ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(chestAt);
            chest.setItem(0, HolderItem.of(ExileGenomics.SEED_PACKET.get(), type, CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 2), gold)));
            for (int i = 1; i < chest.getContainerSize(); i++) chest.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
            ItemStack goldSeed = CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 3), gold);
            ItemStack hardySeed = CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 1), hardy);
            List<HubStores.Bin> bins = HubStores.around(level, chestAt, 1, 1, 1, be -> false);
            h.assertTrue(HubStores.foldingRoom(level, bins, goldSeed) == 3 && HubStores.roomFor(bins, goldSeed).isEmpty(),
                    "the full chest has no loose room, but its packet has room for the gold line");
            h.assertTrue(HubStores.foldingRoom(level, bins, hardySeed) == 0, "no packet holds the hardy line");

            StandIn house = new StandIn(SMALL, spec, 0, new FormLayout(pattern, 0, spec), level, stove, new CompoundTag());
            storing(level, house, goldSeed);
            runUntil(level, house, GreenhouseCross.Step.DONE, 600);
            HolderLines lines = HolderItem.lines(chest.getItem(0));
            h.assertTrue(lines.lines().size() == 1 && lines.lines().getFirst().count() == 5, "the harvest folded into its packet's line: " + lines);

            StandIn other = new StandIn(SMALL, spec, 0, new FormLayout(pattern, 0, spec), level, stove, new CompoundTag());
            storing(level, other, hardySeed);
            for (int i = 0; i < 60; i++) GreenhouseHub.get().tick(other, level);
            h.assertTrue(step(level, other) == GreenhouseCross.Step.STORE
                    && "chests_full".equals(other.data().getList("crosses", 10).getCompound(0).getString("why")),
                    "a line no packet holds waits for loose room");
            h.succeed();
        } finally {
            level.removeBlock(chestAt, false);
        }
    }

    /** A cross at its STORE step with {@code harvest} left to put away, as the hub saves it. */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "greenhouse_breeding")
    public static void bioticGearGrowsAndMendsFromTheSameLines(GameTestHelper h) {
        if (BioticGear.get().isEmpty()) {
            h.succeed(); // Genomics also runs without Tinkers.
            return;
        }
        ServerLevel level = h.getLevel();
        var pattern = MultiblockTable.INSTANCE.get(SMALL).orElseThrow().pattern();
        var spec = FormTable.INSTANCE.get(SMALL).orElseThrow();
        var behaviour = FormBehaviours.of(SMALL).orElseThrow();
        var stove = h.absolutePos(STOVE);
        build(level, pattern, stove);
        var layout = new FormLayout(pattern, 0, spec);
        FormedMachine house = new StandIn(SMALL, spec, 0, layout, level, stove, new CompoundTag());
        behaviour.formed(house);
        ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "grower"));
        player.getInventory().clearContent();
        player.getInventory().setItem(8, new ItemStack(ExileGenomics.BREEDERS_LOUPE.get()));
        try {
            var soil = GreenhouseHub.interior(house).stream().filter(p -> p.getY() == stove.getY() - 1).findFirst().orElseThrow();
            level.setBlockAndUpdate(soil, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
            var crops = CropGenomicsGameTest.set(h);
            var wheat = crops.wild("minecraft:wheat");
            var spring = wheat.with("rib", AllelePair.twice("spring"));
            var seed = com.cybersicilian.exile.rules.genome.Breeding.offspring(crops, wheat, spring, new java.util.Random(1));
            var animals = LivestockGenetics.set(level.registryAccess()).orElseThrow();
            var ewe = h.spawn(EntityType.SHEEP, new BlockPos(1, 2, 1));
            var ram = h.spawn(EntityType.SHEEP, new BlockPos(2, 2, 1));
            var slip = animals.wild("minecraft:sheep");
            LivestockGenetics.put(ewe, slip);
            LivestockGenetics.put(ram, slip.with("fleece", AllelePair.twice("clasp")));
            var lamb = h.spawn(EntityType.SHEEP, new BlockPos(3, 2, 1));
            var fleece = LivestockGenetics.bred(level, ewe, ram, lamb, 0).orElseThrow();
            lamb.setAge(0);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
            NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, lamb));
            h.assertTrue(lamb.isSheared(), "the adult offspring was shorn");
            var sample = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, lamb.getBoundingBox().inflate(3))
                    .stream().map(e -> e.getItem()).filter(s -> fleece.equals(s.get(ExileGenomics.GENOME.get()))).findFirst().orElseThrow();
            var hub = GreenhouseHub.get();
            for (boolean spear : List.of(true, false)) {
                ItemStack seeds = CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 2), seed);
                ItemStack wool = sample.copyWithCount(2);
                player.setItemInHand(InteractionHand.MAIN_HAND, spear ? seeds : wool);
                player.setItemInHand(InteractionHand.OFF_HAND, spear ? wool : seeds);
                h.assertTrue(hub.use(house, player, InteractionHand.MAIN_HAND), "form is accepted");
                h.assertTrue(seeds.getCount() == 1 && wool.getCount() == 1, "one of each input");
                for (int i = 0; i < 100; i++) hub.tick(house, level);
                house = new StandIn(SMALL, spec, 0, layout, level, stove, house.data().copy());
                level.setBlockAndUpdate(soil, Blocks.FARMLAND.defaultBlockState());
                CompoundTag before = house.data().copy();
                hub.tick(house, level);
                h.assertTrue(before.equals(house.data()), "dry soil pauses the saved job");
                level.setBlockAndUpdate(soil, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
                for (int i = 0; i < 1200; i++) hub.tick(house, level);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ExileGenomics.BREEDERS_LOUPE.get()));
                for (int i = 1; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.STICK));
                hub.use(house, player, InteractionHand.MAIN_HAND);
                h.assertTrue(!hub.jobs(house).isEmpty(), "a full inventory leaves the piece in the bed");
                player.getInventory().setItem(1, ItemStack.EMPTY);
                hub.use(house, player, InteractionHand.MAIN_HAND);
                h.assertTrue(!hub.use(house, player, InteractionHand.MAIN_HAND), "a second pickup cannot duplicate gear");
                ItemStack piece = player.getInventory().removeItemNoUpdate(1);
                var line = piece.get(ExileGenomics.BIOTIC.get());
                h.assertTrue(line != null && line.rib() == BioticLine.Rib.SPRING && line.fleece() == BioticLine.Fleece.CLASP, "lineage survives harvest");
                h.assertTrue(BuiltInRegistries.ITEM.getKey(piece.getItem()).toString().equals(spear ? "exile_tinkers:spear" : "tconstruct:plate_chestplate"), "the chosen form");
                piece.set(DataComponents.CUSTOM_NAME, Component.literal("First Growth"));
                piece.setDamageValue(5);
                player.setItemInHand(InteractionHand.MAIN_HAND, piece);
                player.getInventory().setItem(1, seeds);
                player.setItemInHand(InteractionHand.OFF_HAND, CropGenetics.withGenome(sample.copyWithCount(1), slip));
                hub.use(house, player, InteractionHand.MAIN_HAND);
                h.assertTrue(hub.jobs(house).isEmpty() && seeds.getCount() == 1 && !piece.isEmpty(), "wrong fleece spends nothing");
                player.setItemInHand(InteractionHand.OFF_HAND, wool);
                hub.use(house, player, InteractionHand.MAIN_HAND);
                h.assertTrue(piece.isEmpty() && seeds.isEmpty() && wool.isEmpty(), "the repair takes the worn piece and matching stock");
                for (int i = 0; i < 1200; i++) hub.tick(house, level);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ExileGenomics.BREEDERS_LOUPE.get()));
                hub.use(house, player, InteractionHand.MAIN_HAND);
                ItemStack fixed = player.getInventory().removeItemNoUpdate(1);
                h.assertTrue(!BioticGear.get().orElseThrow().worn(fixed) && line.equals(fixed.get(ExileGenomics.BIOTIC.get()))
                        && fixed.getHoverName().getString().equals("First Growth"), "repair keeps the name and lineage");
                player.getInventory().clearContent();
                player.getInventory().setItem(8, new ItemStack(ExileGenomics.BREEDERS_LOUPE.get()));
            }
        } finally {
            behaviour.unforming(house);
            player.getInventory().clearContent();
        }
        h.succeed();
    }

    private static void storing(ServerLevel level, FormedMachine house, ItemStack harvest) {
        CompoundTag t = new CompoundTag();
        t.putInt("id", 0);
        t.putUUID("picker", PICKER);
        t.put("a", harvest.copyWithCount(1).save(level.registryAccess()));
        t.put("b", harvest.copyWithCount(1).save(level.registryAccess()));
        t.putString("step", GreenhouseCross.Step.STORE.name());
        ListTag stored = new ListTag();
        stored.add(harvest.save(level.registryAccess()));
        t.put("harvest", stored);
        ListTag crosses = new ListTag();
        crosses.add(t);
        house.data().put("crosses", crosses);
    }

    /** Ticks the hub until the only cross reaches {@code want}, failing after {@code most} ticks. */
    private static GreenhouseCross runUntil(ServerLevel level, FormedMachine house, GreenhouseCross.Step want, int most) {
        for (int i = 0; i < most; i++) {
            GreenhouseCross c = GreenhouseCross.all(house.data(), level.registryAccess()).get(0);
            if (c.step() == want) return c;
            GreenhouseHub.get().tick(house, level);
        }
        throw new AssertionError("the cross never reached " + want + "; it is at " + step(level, house)
                + " (" + house.data().getList("crosses", 10).getCompound(0).getString("why") + ")");
    }

    private static GreenhouseCross.Step step(ServerLevel level, FormedMachine house) {
        return GreenhouseCross.all(house.data(), level.registryAccess()).get(0).step();
    }

    private static ProcessJob.Status chip(MachinePanelSource panel, FormedMachine house, int i) {
        return panel.jobs(house).get(0).chips().get(i).status();
    }

    /** Every gene holds one allele from each true-bred parent. */
    private static boolean hybrid(GeneSet set, Genome g, Genome p, Genome q) {
        for (Gene gene : set.genes()) {
            String x = set.pair(p, gene).first(), y = set.pair(q, gene).first();
            if (!set.pair(g, gene).has(x) || !set.pair(g, gene).has(y)) return false;
        }
        return true;
    }

    /** The frame from the file: each key's first exact block, air where the key takes air or anything. */
    private static void build(ServerLevel level, MultiblockPattern pattern, BlockPos controller) {
        level.setBlockAndUpdate(controller, first(pattern.keys().get(pattern.controller())));
        for (MultiblockPattern.Cell c : pattern.cells(0))
            level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), first(pattern.keys().get(c.key())));
    }

    private static BlockState first(List<BlockMatcher> keys) {
        for (BlockMatcher m : keys) if (m.kind() == BlockMatcher.Kind.AIR || m.kind() == BlockMatcher.Kind.ANY) return Blocks.AIR.defaultBlockState();
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(keys.get(0).value())).defaultBlockState();
    }
}
