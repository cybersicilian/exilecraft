package com.cybersicilian.exile_genomics.gametest;

import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile_genomics.CropGenetics;
import com.cybersicilian.exile_genomics.ExileGenomics;
import com.cybersicilian.exile_genomics.PlantedGenes;
import com.cybersicilian.exile_core.holder.HolderItem;
import com.cybersicilian.exile_core.holder.HolderLines;
import com.cybersicilian.exile_core.holder.HolderType;
import com.cybersicilian.exile_core.holder.Holders;
import com.cybersicilian.exile_genomics.PinnedPackets;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import static com.cybersicilian.exile_core.storage.StorageRules.sameRefill;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Seed packets (Exile Core holders, docs/holders.md) keep every seed whole: two lines of wheat fold into one packet,
 * each line comes back out with its own genome and name, a seed planted from the packet gives the crop its genes, and
 * a packet pinned on a post replants a broken crop from its line. One stack alone stays loose.
 */
@GameTestHolder(ExileGenomics.MODID)
@PrefixGameTestTemplate(false)
public final class SeedPacketGameTest {
    private static final GameProfile PLANTER = new GameProfile(UUID.fromString("5eed5eed-0000-4000-8000-0000000000ac"), "[Packet]");

    private SeedPacketGameTest() {}

    static Genome gold() {
        return CropGenomicsGameTest.line("minecraft:wheat", "bountiful", "steady", "tender");
    }

    static Genome swift() {
        return CropGenomicsGameTest.line("minecraft:wheat", "fair", "brisk", "frost_hardy");
    }

    @GameTest(template = "empty")
    public static void refillKeepsTheSelectedLine(GameTestHelper h) {
        ItemStack last = CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS), gold());
        h.assertTrue(sameRefill(last, last.copyWithCount(16)), "stack count should not matter");
        h.assertTrue(!sameRefill(last, new ItemStack(Items.WHEAT_SEEDS)), "plain wheat has no selected line");
        h.assertTrue(!sameRefill(last, CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS), swift())),
                "unnamed wheat lines must not replace each other");
        ItemStack worn = new ItemStack(Items.IRON_HOE);
        worn.setDamageValue(7);
        h.assertTrue(sameRefill(new ItemStack(Items.IRON_HOE), worn) && worn.getDamageValue() == 7,
                "a used spare hoe should keep its wear");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void twoLinesFoldIntoOnePacketAndComeBackWhole(GameTestHelper h) {
        NonNullList<ItemStack> inv = NonNullList.withSize(36, ItemStack.EMPTY);
        ItemStack named = CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 5), gold().named("Goldrush"));
        inv.set(3, named);
        inv.set(9, CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 7), swift()));
        inv.set(12, new ItemStack(Items.BEETROOT_SEEDS, 4));   // one stack of a kind stays loose
        Holders.fold(Holders.types(h.getLevel().registryAccess()), inv);
        ItemStack packet = inv.get(3);
        if (!packet.is(ExileGenomics.SEED_PACKET.get())) { h.fail("the first wheat stack's slot should hold a packet, got " + packet); return; }
        if (!inv.get(9).isEmpty()) { h.fail("the second wheat stack should be in the packet, got " + inv.get(9)); return; }
        if (!inv.get(12).is(Items.BEETROOT_SEEDS)) { h.fail("a lone beetroot stack should stay loose"); return; }
        HolderLines c = HolderItem.lines(packet);
        if (c.lines().size() != 2 || c.total() != 12) { h.fail("expected two lines, 12 seeds, got " + c); return; }
        HolderLines.Mutable m = new HolderLines.Mutable(c, x -> 1024);
        ItemStack first = m.takeSelected(64);
        Optional<Genome> g = CropGenetics.seedGenome(first);
        Component name = first.get(DataComponents.CUSTOM_NAME);
        if (first.getCount() != 5 || g.isEmpty() || !g.get().genes().equals(gold().genes()) || name == null || !name.getString().equals("Goldrush")) {
            h.fail("the first line should come back as 5 Goldrush seeds with their genes, got " + first + " " + g);
            return;
        }
        ItemStack second = m.takeSelected(64);
        if (second.getCount() != 7 || !CropGenetics.seedGenome(second).map(x -> x.genes().equals(swift().genes())).orElse(false)) {
            h.fail("the second line should come back as 7 seeds of its own genes, got " + second);
            return;
        }
        if (!m.isEmpty()) h.fail("the packet should be empty now");
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void plantingFromAPacketGivesTheCropTheSeedsGenes(GameTestHelper h) {
        h.setBlock(new BlockPos(1, 1, 1), Blocks.FARMLAND);
        h.setBlock(new BlockPos(1, 2, 1), Blocks.AIR); // the empty template's ceiling is barrier
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), PLANTER);
        ItemStack packet = packet(h, CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 3), gold()));
        p.setItemInHand(InteractionHand.MAIN_HAND, packet);
        BlockPos soil = h.absolutePos(new BlockPos(1, 1, 1));
        packet.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(soil).add(0, 0.5, 0), Direction.UP, soil, false)));
        h.assertBlockPresent(Blocks.WHEAT, new BlockPos(1, 2, 1));
        Optional<Genome> stored = PlantedGenes.get(h.getLevel(), soil.above());
        if (stored.isEmpty() || !stored.get().genes().equals(gold().genes())) {
            h.fail("wheat planted from a packet should carry the seed's genes, got " + stored);
            return;
        }
        ItemStack held = p.getMainHandItem();
        if (!HolderItem.is(held) || HolderItem.lines(held).total() != 2)
            h.fail("the packet should be back in hand with 2 seeds, got " + held);
        else h.succeed();
    }

    static ItemStack packet(GameTestHelper h, ItemStack seeds) {
        HolderType type = HolderType.of(h.getLevel().registryAccess(), ExileGenomics.SEED_PACKET.get())
                .orElseThrow(() -> new AssertionError("no exile_genomics:seed_packet holder data"));
        return HolderItem.of(ExileGenomics.SEED_PACKET.get(), type, seeds);
    }

    @GameTest(template = "empty")
    public static void aPinnedPacketReplantsABrokenCropFromItsLine(GameTestHelper h) {
        BlockPos crop = new BlockPos(1, 2, 1), post = new BlockPos(2, 2, 1);
        h.setBlock(new BlockPos(1, 1, 1), Blocks.FARMLAND);
        h.setBlock(post, Blocks.OAK_FENCE);
        h.setBlock(post.above(), PinnedPackets.PIN.get());
        if (!(h.getLevel().getBlockEntity(h.absolutePos(post.above())) instanceof PinnedPackets.Pin pin)) { h.fail("no pin block entity"); return; }
        pin.set(packet(h, CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 2), gold())));
        CropGenomicsGameTest.ripe(h, crop, Blocks.WHEAT, swift());
        // Break it with drops: the replant is queued from the crop-harvest loot modifier, which
        // GameTestHelper.destroyBlock (drops=false) never runs.
        h.getLevel().destroyBlock(h.absolutePos(crop), true);
        h.runAfterDelay(2, () -> {
            h.assertBlockPresent(Blocks.WHEAT, crop);
            Optional<Genome> g = PlantedGenes.get(h.getLevel(), h.absolutePos(crop));
            if (g.isEmpty() || !g.get().genes().equals(gold().genes())) { h.fail("the replanted wheat should be the pinned line, got " + g); return; }
            if (HolderItem.lines(pin.packet()).total() != 1) h.fail("the pinned packet should have paid one seed");
            else h.succeed();
        });
    }

    /** Seed Vault (#3036): a vaulted pin replants a broken crop from its line and pays no seed. */
    @GameTest(template = "empty")
    public static void aVaultedPinReplantsAndPaysNoSeed(GameTestHelper h) {
        BlockPos crop = new BlockPos(1, 2, 1), post = new BlockPos(2, 2, 1);
        h.setBlock(new BlockPos(1, 1, 1), Blocks.FARMLAND);
        h.setBlock(post, Blocks.OAK_FENCE);
        h.setBlock(post.above(), PinnedPackets.PIN.get());
        if (!(h.getLevel().getBlockEntity(h.absolutePos(post.above())) instanceof PinnedPackets.Pin pin)) { h.fail("no pin block entity"); return; }
        pin.set(packet(h, CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 1), gold())));
        pin.vault(true);
        CropGenomicsGameTest.ripe(h, crop, Blocks.WHEAT, swift());
        // Break it with drops: the replant is queued from the crop-harvest loot modifier, which
        // GameTestHelper.destroyBlock (drops=false) never runs.
        h.getLevel().destroyBlock(h.absolutePos(crop), true);
        h.runAfterDelay(2, () -> {
            h.assertBlockPresent(Blocks.WHEAT, crop);
            Optional<Genome> g = PlantedGenes.get(h.getLevel(), h.absolutePos(crop));
            if (g.isEmpty() || !g.get().genes().equals(gold().genes())) { h.fail("the replanted wheat should be the pinned line, got " + g); return; }
            int left = HolderItem.lines(pin.packet()).total();
            if (left != 1) h.fail("a vaulted pin keeps its last seed, has " + left);
            else h.succeed();
        });
    }

    /**
     * A hired farmhand's harvest (#2713), as Exile Command's field work does it through Core's crop service: the drops
     * are rolled (which queues the pin's own replant), the crop is cut, the farmhand takes the pinned line's seed and
     * plants it. The line grows there and the packet pays one seed, not two.
     */
    @GameTest(template = "empty")
    public static void aFarmhandReplantsFromAPinnedPacketAndItPaysOnce(GameTestHelper h) {
        BlockPos crop = new BlockPos(1, 2, 1), post = new BlockPos(2, 2, 1);
        h.setBlock(new BlockPos(1, 1, 1), Blocks.FARMLAND);
        h.setBlock(post, Blocks.OAK_FENCE);
        h.setBlock(post.above(), PinnedPackets.PIN.get());
        if (!(h.getLevel().getBlockEntity(h.absolutePos(post.above())) instanceof PinnedPackets.Pin pin)) { h.fail("no pin block entity"); return; }
        pin.set(packet(h, CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 3), gold())));
        CropGenomicsGameTest.ripe(h, crop, Blocks.WHEAT, swift());
        net.minecraft.server.level.ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(crop);
        net.minecraft.world.level.block.state.BlockState ripe = level.getBlockState(at);
        net.minecraft.world.level.block.Block.getDrops(ripe, level, at, null);
        level.removeBlock(at, false);
        com.cybersicilian.exile_core.api.CropTraits traits = com.cybersicilian.exile_core.api.ExileServices.cropTraits();
        var sown = Blocks.WHEAT.defaultBlockState();
        if (traits.plantPinned(level, at, sown, Items.CARROT) || HolderItem.lines(pin.packet()).total() != 3) {
            h.fail("a mismatched seed should leave the pin alone"); return;
        }
        if (!traits.plantPinned(level, at, sown, Items.WHEAT_SEEDS)) {
            h.fail("the pin should plant a seed of its line"); return;
        }
        h.runAfterDelay(2, () -> {
            h.assertBlockPresent(Blocks.WHEAT, crop);
            Optional<Genome> g = PlantedGenes.get(level, at);
            if (g.isEmpty() || !g.get().genes().equals(gold().genes())) { h.fail("the farmhand's wheat should be the pinned line, got " + g); return; }
            int left = HolderItem.lines(pin.packet()).total();
            if (left != 2) h.fail("the pinned packet should have paid one seed, has " + left + " of 3");
            else h.succeed();
        });
    }
}
