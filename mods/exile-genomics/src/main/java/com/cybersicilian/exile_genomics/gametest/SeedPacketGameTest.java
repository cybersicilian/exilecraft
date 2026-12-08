package com.cybersicilian.exile_genomics.gametest;

import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile_genomics.CropGenetics;
import com.cybersicilian.exile_genomics.ExileGenomics;
import com.cybersicilian.exile_genomics.PlantedGenes;
import com.cybersicilian.exile_genomics.packet.SeedPacketContents;
import com.cybersicilian.exile_genomics.packet.SeedPacketItem;
import com.cybersicilian.exile_genomics.packet.SeedPackets;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Seed packets keep every seed whole: two lines of wheat fold into one packet, each line comes back out with its own
 * genome and name, and a seed planted from the packet gives the crop its genes. One stack alone stays loose.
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
    public static void twoLinesFoldIntoOnePacketAndComeBackWhole(GameTestHelper h) {
        NonNullList<ItemStack> inv = NonNullList.withSize(36, ItemStack.EMPTY);
        ItemStack named = CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 5), gold().named("Goldrush"));
        inv.set(3, named);
        inv.set(9, CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 7), swift()));
        inv.set(12, new ItemStack(Items.BEETROOT_SEEDS, 4));   // one stack of a kind stays loose
        SeedPackets.consolidate(inv);
        ItemStack packet = inv.get(3);
        if (!SeedPacketItem.is(packet)) { h.fail("the first wheat stack's slot should hold a packet, got " + packet); return; }
        if (!inv.get(9).isEmpty()) { h.fail("the second wheat stack should be in the packet, got " + inv.get(9)); return; }
        if (!inv.get(12).is(Items.BEETROOT_SEEDS)) { h.fail("a lone beetroot stack should stay loose"); return; }
        SeedPacketContents c = SeedPacketItem.contents(packet);
        if (c.lines().size() != 2 || c.total() != 12) { h.fail("expected two lines, 12 seeds, got " + c); return; }
        SeedPacketContents.Mutable m = new SeedPacketContents.Mutable(c);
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
        ItemStack packet = SeedPacketItem.of(CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 3), gold()));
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
        if (!SeedPacketItem.is(held) || SeedPacketItem.contents(held).total() != 2)
            h.fail("the packet should be back in hand with 2 seeds, got " + held);
        else h.succeed();
    }
}
