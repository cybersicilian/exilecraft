package com.cybersicilian.exile_core.spellcraft.deck;

import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expectTrue;

import com.cybersicilian.exile.rules.spellcraft.Check;
import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Writing a logic card at the Arcana bench (#1499), through the player's own use, as a right-click would: use turns
 * the card's test, sneak-use turns its setting, any other block leaves the card alone, and the first card of each kind
 * and test is taken as a first (Arcana's once-only pay; a fake player's XP itself is always nothing).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LogicCardWritingGameTest {
    private LogicCardWritingGameTest() {}

    private static final BlockPos BENCH = new BlockPos(1, 1, 2);

    /** The player's use of the held card on the block at {@code rel}, as the server takes a right-click. */
    private static void use(GameTestHelper h, ServerPlayer p, BlockPos rel) {
        BlockPos at = h.absolutePos(rel);
        p.gameMode.useItemOn(p, h.getLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
    }

    private static LogicCard held(ServerPlayer p) {
        return p.getMainHandItem().get(DeckItems.LOGIC.get());
    }

    @GameTest(template = "empty")
    public static void useAtTheBenchTurnsTheTestAndSneakTurnsTheSetting(GameTestHelper h) {
        h.setBlock(BENCH, CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());
        ServerPlayer p = SpellcraftTestKit.caster(h, "exile_logic_write");
        p.setItemInHand(InteractionHand.MAIN_HAND, DeckItems.logicCard(LogicCard.blank(LogicCard.Kind.BRANCH)));

        use(h, p, BENCH);
        expectTrue(held(p).check() == Check.ALLY && !held(p).inverted(), "a use turns Foe to Ally: " + held(p));
        use(h, p, BENCH);
        expectTrue(held(p).check() == Check.PLAYER, "and Ally to Player: " + held(p));

        p.setShiftKeyDown(true);
        use(h, p, BENCH);
        p.setShiftKeyDown(false);
        expectTrue(held(p).check() == Check.PLAYER && held(p).inverted(), "a sneak-use turns the setting, not the test: " + held(p));
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void anyOtherBlockLeavesTheCardAlone(GameTestHelper h) {
        h.setBlock(BENCH, Blocks.OAK_PLANKS);
        ServerPlayer p = SpellcraftTestKit.caster(h, "exile_logic_elsewhere");
        LogicCard blank = LogicCard.blank(LogicCard.Kind.SEEK);
        p.setItemInHand(InteractionHand.MAIN_HAND, DeckItems.logicCard(blank));
        use(h, p, BENCH);
        expectTrue(blank.equals(held(p)), "planks write nothing: " + held(p));
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theFirstCardOfEachKindAndTestIsAFirst(GameTestHelper h) {
        h.setBlock(BENCH, CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());
        ServerPlayer p = SpellcraftTestKit.caster(h, "exile_logic_arcana");
        String first = "write:logic_card:repeat:ally";
        expectTrue(!ExileXp.of(p).progress().seen(first), "a fresh caster has written no Repeat on Ally");
        p.setItemInHand(InteractionHand.MAIN_HAND, DeckItems.logicCard(LogicCard.blank(LogicCard.Kind.REPEAT)));

        // A fake player trains nothing (ExileXp.award), so this checks the first is taken, which is what pays a real
        // player five times the base, once; LogicCardWriting asks seen() first, so a repeat never reaches award.
        use(h, p, BENCH);                       // Foe to Ally: a first
        expectTrue(ExileXp.of(p).progress().seen(first), "the first Repeat on Ally is taken as a first");
        String foe = "write:logic_card:repeat:foe";
        expectTrue(!ExileXp.of(p).progress().seen(foe), "the blank it started as was never written, so Foe is no first");
        h.succeed();
    }
}
