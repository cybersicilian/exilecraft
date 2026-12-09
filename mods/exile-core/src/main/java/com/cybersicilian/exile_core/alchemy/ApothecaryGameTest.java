package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.campfire.DryingRackTakes;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The apothecary (#1184), with the Alchemy bench as its hub (Ian, 2026-12-03): the room joins by tag (the bench, and
 * storage through it); a remembered brew repeated at the cauldron takes its makings off a shelf in the room, not one
 * outside it nor one in a room without the bench, and the bottled repeat pays Alchemy XP; the bench's rack lists the
 * remembered brew and a pick brews it in the room's cauldron off the shelf; a brew held at the bench takes its finish
 * off the shelf; herbs a drying rack in the room dried pay Alchemy XP when taken, herbs hung up dry or a rack out of
 * the room pay nothing. The rack case needs Twilight Forest ({@code -PwithTwilight}); without it, it logs and passes.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ApothecaryGameTest {
    private ApothecaryGameTest() {}

    private static final BlockPos POT = new BlockPos(4, 2, 2);

    /** A lit campfire with a water cauldron on it. */
    private static AlchemistCauldronBlockEntity pot(GameTestHelper h, ServerPlayer p) {
        h.setBlock(POT.below(), Blocks.CAMPFIRE);
        h.setBlock(POT, AlchemyRegistry.CAULDRON.get());
        if (!(h.getBlockEntity(POT) instanceof AlchemistCauldronBlockEntity be)) throw new IllegalStateException("no cauldron entity");
        be.reset();
        be.fill(AlchemyTables.map("water"), p);
        return be;
    }

    private static ServerPlayer apothecary(GameTestHelper h, String name) {
        ServerPlayer p = MockPlayers.join(h, name);
        p.getInventory().clearContent();
        RememberedBrews.of(p).clear();
        BlockPos at = h.absolutePos(POT.north());
        p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        return p;
    }

    /** Alchemy XP earned so far, with the fraction still carried toward the next whole point. */
    private static double trained(ServerPlayer p) {
        return ExileXp.of(p).xp(Skill.ALCHEMY) + ExileXp.of(p).xpCarry().carried(Skill.ALCHEMY);
    }

    @GameTest(template = "empty")
    public static void theRoomJoinsByTagAroundTheCauldron(GameTestHelper h) {
        h.setBlock(POT, AlchemyRegistry.CAULDRON.get());
        h.setBlock(POT.east(), AlchemyRegistry.BENCH.get());
        h.setBlock(POT.east(2), Blocks.BARREL);   // touches the bench, not the cauldron
        Workshop.Layout room = Apothecary.room(h.getLevel(), h.absolutePos(POT));
        h.assertTrue(room.has("bench"), "the Alchemy bench joins the room: " + room.kinds());
        h.assertTrue(room.has(WorkshopScanner.STORAGE), "a barrel touching the bench is a reagent shelf: " + room.kinds());
        h.assertTrue(Apothecary.room(h.getLevel(), h.absolutePos(POT.east(2))).has(Apothecary.CAULDRON),
                "from the shelf, the room has its cauldron");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aRepeatTakesItsMakingsOffTheShelves(GameTestHelper h) {
        RememberedBrewsGameTest.Found f = RememberedBrewsGameTest.find();
        ServerPlayer p = apothecary(h, "exile_apothecary_shelf");
        AlchemistCauldronBlockEntity be = pot(h, p);
        h.setBlock(POT.west(3), Blocks.BARREL);   // out of the room: no air gap is bridged
        ((Container) h.getBlockEntity(POT.west(3))).setItem(0, new ItemStack(f.item(), f.n()));
        h.assertTrue(be.repeat(p, f.card()) != null, "a shelf outside the room lends nothing");

        h.setBlock(POT.east(), Blocks.BARREL);
        ((Container) h.getBlockEntity(POT.east())).setItem(0, new ItemStack(f.item(), f.n()));
        h.assertTrue(be.repeat(p, f.card()) != null, "without the Alchemy bench the room lends nothing");
        h.setBlock(POT.south(), AlchemyRegistry.BENCH.get());
        h.assertTrue(be.repeat(p, f.card()) == null, "with the bench, the cauldron reaches the shelf touching it");
        h.assertTrue(((Container) h.getBlockEntity(POT.east())).getItem(0).isEmpty(), "the makings came off the shelf");
        // a repeat pays a recipe card's share, often under one XP: what it earns may wait in the carry
        double before = trained(p);
        h.assertFalse(be.bottle(p).isEmpty(), "the repeat bottles");
        h.assertTrue(trained(p) > before, "the bottled repeat trains Alchemy: " + before + " -> " + trained(p) + " for " + f.effects());
        MockPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void herbsDriedInTheRoomPayAlchemy(GameTestHelper h) {
        Block rack = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("twilightforest", "oak_drying_rack"));
        if (!ModList.get().isLoaded("twilightforest") || rack == Blocks.AIR) {
            ExileCore.LOGGER.info("ApothecaryGameTest: no drying rack without Twilight Forest; run with -PwithTwilight");
            h.succeed();
            return;
        }
        ServerPlayer p = apothecary(h, "exile_apothecary_rack");
        pot(h, p);
        h.setBlock(POT.south(), AlchemyRegistry.BENCH.get());
        h.setBlock(POT.east(), rack);
        h.setBlock(POT.west(3), rack);   // a rack out of the room
        ItemStack dried = dry(h, new ItemStack(Items.FERN));
        h.assertTrue(dried.is(Apothecary.DRIED), "the rack dries a tea herb into dried herbs: " + dried);
        BlockPos in = h.absolutePos(POT.east()), out = h.absolutePos(POT.west(3));

        h.assertFalse(Apothecary.rackTaken(p, h.getLevel(), in, dried.copy()), "herbs hung up already dry pay nothing");
        h.assertFalse(Apothecary.rackTaken(p, h.getLevel(), out, DryingRackTakes.dried(dried.copy())),
                "a rack out of the room pays nothing");
        long before = ExileXp.of(p).xp(Skill.ALCHEMY);
        h.assertTrue(Apothecary.rackTaken(p, h.getLevel(), in, DryingRackTakes.dried(dried)), "the room's rack pays");
        h.assertTrue(ExileXp.of(p).xp(Skill.ALCHEMY) > before, "herbs dried in the apothecary train Alchemy");
        MockPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theBenchRepeatsARememberedBrewOffTheShelf(GameTestHelper h) {
        RememberedBrewsGameTest.Found f = RememberedBrewsGameTest.find();
        ServerPlayer p = apothecary(h, "exile_apothecary_bench");
        AlchemistCauldronBlockEntity be = pot(h, p);
        RememberedBrews.of(p).remember(f.card(), 1.0);
        String key = RememberedBrews.of(p).all().get(0).key();
        BlockPos bench = h.absolutePos(POT.south());
        h.setBlock(POT.south(), AlchemyRegistry.BENCH.get());
        h.assertTrue(h.getBlockEntity(POT.south()) instanceof AlchemyBenchBlockEntity, "the bench hosts the rack");
        var room = Apothecary.room(h.getLevel(), bench);
        h.assertTrue(ApothecaryBench.missing(room).size() >= 1, "a bench beside a lone cauldron still wants a chest");

        h.setBlock(POT.east(), Blocks.BARREL);
        ((Container) h.getBlockEntity(POT.east())).setItem(0, new ItemStack(f.item(), f.n()));
        room = Apothecary.room(h.getLevel(), bench);
        var cards = ApothecaryBench.brewCards(p, ApothecaryBench.fresh(ApothecaryBench.pots(h.getLevel(), room)),
                Apothecary.shelvesOf(h.getLevel(), room));
        h.assertTrue(cards.size() == 1 && cards.get(0).ready(), "the bench lists the remembered brew, lit: " + cards);
        h.assertTrue(cards.get(0).recipe().equals(ApothecaryBench.brewId(key)), "its card names the brew");

        ApothecaryBench.pick(p, bench, cards.get(0).recipe(), false);
        h.assertFalse(be.fresh(), "the pick brewed it in the room's cauldron");
        h.assertTrue(((Container) h.getBlockEntity(POT.east())).getItem(0).isEmpty(), "the makings came off the shelf");
        MockPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theBenchFinishesABrewOffTheShelf(GameTestHelper h) {
        RememberedBrewsGameTest.Found f = RememberedBrewsGameTest.find();
        ServerPlayer p = apothecary(h, "exile_apothecary_finish");
        AlchemistCauldronBlockEntity be = pot(h, p);
        h.setBlock(POT.south(), AlchemyRegistry.BENCH.get());
        p.getInventory().add(new ItemStack(f.item(), f.n()));
        h.assertTrue(be.repeat(p, f.card()) == null, "the brew repeats from the pack");
        ItemStack vial = be.bottle(p);
        h.assertFalse(vial.isEmpty(), "it bottles");
        p.getInventory().clearContent();
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, vial);

        com.cybersicilian.exile.rules.alchemy.AlchemyFinish sealed = com.cybersicilian.exile.rules.alchemy.AlchemyFinish.SEALED;
        ItemStack[] wax = ApothecaryBench.stacks(AlchemyTables.finishes().getOrDefault(sealed, java.util.List.of()));
        h.assertTrue(wax.length > 0, "the sealed finish has an ingredient");
        h.setBlock(POT.east(), Blocks.BARREL);   // touches the cauldron, so the bench's room has it
        ((Container) h.getBlockEntity(POT.east())).setItem(0, wax[0].copyWithCount(1));
        ApothecaryBench.pickFinish(p, h.absolutePos(POT.south()), "sealed");
        h.assertTrue(((Container) h.getBlockEntity(POT.east())).getItem(0).isEmpty(), "the finisher came off the shelf");
        boolean sealedOne = p.getInventory().items.stream().anyMatch(s -> BrewItem.brew(s) != null
                && BrewItem.brew(s).finishList().contains(sealed));
        h.assertTrue(sealedOne, "a vial took the sealed finish");
        MockPlayers.leave(p);
        h.succeed();
    }

    /** What Twilight Forest's drying recipe makes of {@code in}, as the rack would. */
    @SuppressWarnings("unchecked")
    private static ItemStack dry(GameTestHelper h, ItemStack in) {
        ResourceLocation drying = ResourceLocation.fromNamespaceAndPath("twilightforest", "drying");
        var level = h.getLevel();
        Optional<Recipe<SingleRecipeInput>> r = level.getRecipeManager().getRecipes().stream()
                .filter(x -> drying.equals(BuiltInRegistries.RECIPE_TYPE.getKey(x.value().getType())))
                .map(x -> (Recipe<SingleRecipeInput>) x.value())
                .filter(x -> x.matches(new SingleRecipeInput(in), level))
                .findFirst();
        if (r.isEmpty()) throw new IllegalStateException("no drying recipe takes " + in);
        return r.get().assemble(new SingleRecipeInput(in), level.registryAccess());
    }
}
