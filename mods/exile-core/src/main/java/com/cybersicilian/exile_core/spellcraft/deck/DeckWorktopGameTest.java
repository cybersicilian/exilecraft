package com.cybersicilian.exile_core.spellcraft.deck;

import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expectTrue;

import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile.rules.spellcraft.DeckCard;
import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlock;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Editing a wand's deck on the Arcana bench's worktop (#1518), through the player's own use of a cell, as a right-click
 * would: the wand is laid on a cell, cards used on it go along it in order (a logic card too, not written), a card past
 * its slots is refused and stays in hand, a sneak-use with an empty hand takes the last card back, and a plain one
 * takes the wand up with its deck.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DeckWorktopGameTest {
    private DeckWorktopGameTest() {}

    private static final BlockPos BENCH = new BlockPos(1, 1, 2);

    /** The player's use of what they hold on the bench cell {@code cell}, as the server takes a right-click on it. */
    private static void use(GameTestHelper h, ServerPlayer p, int[] cell, boolean sneak) {
        BlockPos at = h.absolutePos(BENCH);
        BlockState state = h.getLevel().getBlockState(at);
        StationKind kind = CraftingStumpBlock.kind(state);
        float[] o = CraftingStumpBlock.cellCentre(kind, state.getValue(CraftingStumpBlock.FACING), cell[0], cell[1]);
        Vec3 hit = new Vec3(at.getX() + 0.5 + o[0], at.getY() + kind.top(), at.getZ() + 0.5 + o[1]);
        p.setShiftKeyDown(sneak);
        p.gameMode.useItemOn(p, h.getLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(hit, Direction.UP, at, false));
        p.setShiftKeyDown(false);
    }

    /** The first cell the bench owns from the start, {row, col}. */
    private static int[] ownedCell(CraftingStumpBlockEntity bench) {
        for (int r = 0; r < bench.size(); r++) {
            for (int c = 0; c < bench.size(); c++) if (bench.owns(r, c)) return new int[]{r, c};
        }
        throw new IllegalStateException("a fresh Arcana bench owns no cell");
    }

    private static void lay(GameTestHelper h, ServerPlayer p, int[] cell, ItemStack card) {
        p.setItemInHand(InteractionHand.MAIN_HAND, card);
        CraftingStumpBlockEntity bench = (CraftingStumpBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(BENCH));
        if (DeckRuntime.card(card).isPresent() && !bench.at(cell[0], cell[1]).isEmpty()) {
            // FakePlayer never earns advancements. Exercise the unlocked placement after testing the real refusal.
            DeckWorktop.use(p, bench, p.getMainHandItem(), cell[0], cell[1], false, 10);
        } else use(h, p, cell, false);
    }

    private static String deck(ItemStack wand) {
        return DeckRuntime.cards(wand).stream().map(s -> String.valueOf(DeckRuntime.card(s).orElse(null))).toList().toString();
    }

    @GameTest(template = "empty")
    public static void cardsGoAlongTheWandInOrderAndAFullWandRefuses(GameTestHelper h) {
        h.setBlock(BENCH, CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());
        CraftingStumpBlockEntity bench = (CraftingStumpBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(BENCH));
        expectTrue(bench != null, "the Arcana bench has its worktop");
        int[] cell = ownedCell(bench);
        ServerPlayer p = SpellcraftTestKit.caster(h, "exile_deck_worktop");

        lay(h, p, cell, new ItemStack(DeckItems.WAND.get()));
        expectTrue(bench.at(cell[0], cell[1]).is(DeckItems.WAND.get()), "the wand lies on the cell");

        p.setItemInHand(InteractionHand.MAIN_HAND, DeckItems.deckCard(DeckCard.TWIN));
        use(h, p, cell, false);
        expectTrue(p.getMainHandItem().get(DeckItems.KIND.get()) == DeckCard.TWIN
                && DeckRuntime.cards(bench.at(cell[0], cell[1])).isEmpty(),
                "a later-act card is refused and stays in hand");

        LogicCard repeat = LogicCard.blank(LogicCard.Kind.REPEAT);
        lay(h, p, cell, DeckItems.deckCard(DeckCard.TWIN));
        lay(h, p, cell, DeckItems.logicCard(repeat));
        lay(h, p, cell, DeckItems.deckCard(DeckCard.FAN));
        ItemStack wand = bench.at(cell[0], cell[1]);
        List<ItemStack> cards = DeckRuntime.cards(wand);
        expectTrue(cards.size() == 3 && cards.get(0).get(DeckItems.KIND.get()) == DeckCard.TWIN
                && repeat.equals(cards.get(1).get(DeckItems.LOGIC.get()))
                && cards.get(2).get(DeckItems.KIND.get()) == DeckCard.FAN,
                "three cards along the wand in the order laid, the logic card unwritten: " + deck(wand));
        expectTrue(p.getMainHandItem().isEmpty(), "each laid card left the hand");

        for (DeckCard more : List.of(DeckCard.TRIGGER, DeckCard.TIMER, DeckCard.EXPIRY)) lay(h, p, cell, DeckItems.deckCard(more));
        expectTrue(DeckRuntime.cards(bench.at(cell[0], cell[1])).size() == 6, "the test wand's six slots are full");
        lay(h, p, cell, DeckItems.deckCard(DeckCard.DIVIDE));
        expectTrue(p.getMainHandItem().get(DeckItems.KIND.get()) == DeckCard.DIVIDE,
                "a seventh card is refused and stays in hand: " + p.getMainHandItem());
        expectTrue(DeckRuntime.cards(bench.at(cell[0], cell[1])).size() == 6, "and the deck is unchanged");
        expectTrue(bench.at(cell[0], cell[1]).is(DeckItems.WAND.get()), "and the wand still lies there");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void sneakTakesTheLastCardAndAPlainHandTheWand(GameTestHelper h) {
        h.setBlock(BENCH, CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());
        CraftingStumpBlockEntity bench = (CraftingStumpBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(BENCH));
        expectTrue(bench != null, "the Arcana bench has its worktop");
        int[] cell = ownedCell(bench);
        ServerPlayer p = SpellcraftTestKit.caster(h, "exile_deck_worktop_take");

        lay(h, p, cell, new ItemStack(DeckItems.WAND.get()));
        lay(h, p, cell, DeckItems.deckCard(DeckCard.TWIN));
        lay(h, p, cell, DeckItems.deckCard(DeckCard.FAN));

        use(h, p, cell, true);
        expectTrue(p.getMainHandItem().get(DeckItems.KIND.get()) == DeckCard.FAN, "the last card comes back to the hand");
        expectTrue(DeckRuntime.cards(bench.at(cell[0], cell[1])).size() == 1, "and one is left on the wand");

        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        use(h, p, cell, false);
        expectTrue(bench.at(cell[0], cell[1]).isEmpty(), "a plain empty hand takes the wand up");
        ItemStack taken = p.getInventory().items.stream().filter(s -> s.is(DeckItems.WAND.get())).findFirst()
                .orElse(ItemStack.EMPTY);
        List<ItemStack> left = DeckRuntime.cards(taken);
        expectTrue(left.size() == 1 && left.get(0).get(DeckItems.KIND.get()) == DeckCard.TWIN,
                "the wand keeps its deck when taken up: " + deck(taken));
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theBenchDistinguishesActSchoolAndCapacity(GameTestHelper h) {
        var base = DeckRuntime.TEST_WAND;
        var stats = new Vessel.Stats(new Vessel.Crystal(1, 1, java.util.Set.of(School.EVOCATION)),
                base.shaft(), base.binding(), false, false);
        var bolt = new Card.Sentence(1, 0, java.util.Set.of(School.EVOCATION));
        var mixed = new Card.Sentence(1, 0, java.util.Set.of(School.EVOCATION, School.FIRE));
        expectTrue(DeckLaying.refusal(List.of(), stats, bolt, 3).isEmpty(), "compatible spell");
        expectTrue(DeckLaying.refusal(List.of(), stats, mixed, 3).orElseThrow() == Why.WRONG_TOOL,
                "every school must fit");
        expectTrue(DeckLaying.refusal(List.of(), stats, DeckCard.FAN, 3).orElseThrow() == Why.UNSKILLED,
                "a later control is act-locked");
        expectTrue(DeckLaying.refusal(List.of(DeckItems.deckCard(DeckCard.TWIN)), stats, bolt, 3)
                .orElseThrow() == Why.FULL, "capacity");
        h.succeed();
    }
}
