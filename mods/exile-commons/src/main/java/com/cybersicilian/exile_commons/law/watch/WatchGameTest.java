package com.cybersicilian.exile_commons.law.watch;

import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The watch (docs/crime/watch.md): a guard walks up to a wanted player and stops them; paying the fine at the stop
 * clears the heat; coming along to the cell and serving the sentence clears it too, and the cell door opens.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WatchGameTest {
    /** Over the tests' floor, as the other built-room tests do. */
    private static final BlockPos BASE = new BlockPos(0, 40, 0);

    private WatchGameTest() {}

    /** A town with one guard, and a wanted player standing two blocks from it. */
    private record Scene(SettlementData.Town town, TownspersonEntity guard, ServerPlayer player) {
        UUID who() { return Characters.id(player); }
    }

    private static Scene scene(GameTestHelper h, String name) {
        ServerLevel level = h.getLevel();
        BlockPos base = h.absolutePos(BASE);
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-2, -1, 6), base.offset(8, -1, 12))) {
            level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
        }
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, base, name);
        BlockPos post = base.offset(2, 0, 8);
        TownspersonEntity guard = CommonsRegistries.TOWNSPERSON.get().spawn(level, post, MobSpawnType.COMMAND);
        guard.setOutfit(Duties.GUARD);
        guard.setHome(post);
        town.settlement.people.add(new Townsperson(guard.getUUID(), null));
        town.settlement.people.add(new Townsperson(UUID.randomUUID(), null));
        ServerPlayer player = MockPlayers.join(h, name.toLowerCase(java.util.Locale.ROOT).replace(' ', '_'));
        player.teleportTo(level, post.getX() + 2.5, post.getY(), post.getZ() + 0.5, 90, 0);
        Law.addHeat(level, town.settlement.id, Characters.id(player), Heat.WANTED, Optional.empty());
        return new Scene(town, guard, player);
    }

    /** A 3x2x3 stone cell south of the base: a bed, an iron door, three iron bars. Returns the door's lower half. */
    private static BlockPos cell(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos c = h.absolutePos(BASE);
        for (BlockPos p : BlockPos.betweenClosed(c, c.offset(4, 3, 4))) {
            int x = p.getX() - c.getX(), y = p.getY() - c.getY(), z = p.getZ() - c.getZ();
            boolean inside = x > 0 && x < 4 && y > 0 && y < 3 && z > 0 && z < 4;
            level.setBlockAndUpdate(p, inside ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState());
        }
        BlockPos door = c.offset(2, 1, 4);
        BlockState leaf = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        level.setBlockAndUpdate(door, leaf);
        level.setBlockAndUpdate(door.above(), leaf.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (BlockPos bar : new BlockPos[] {c.offset(1, 1, 4), c.offset(3, 1, 4), c.offset(3, 2, 4)}) {
            level.setBlockAndUpdate(bar, Blocks.IRON_BARS.defaultBlockState());
        }
        BlockState frame = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(c.offset(1, 1, 1), frame.setValue(BedBlock.PART, BedPart.HEAD));
        level.setBlockAndUpdate(c.offset(1, 1, 2), frame);
        Cells.forget();
        return door;
    }

    private static void done(Scene s) {
        MockPlayers.leave(s.player());
        s.guard().discard();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGuardStopsAWantedPlayer(GameTestHelper h) {
        Scene s = scene(h, "Stop Test");
        ServerLevel level = h.getLevel();
        Watch.call(s.town().settlement.id, s.who(), level.getGameTime());   // seen for sure, whatever the light
        h.succeedWhen(() -> {
            h.assertTrue(Challenge.line(s.player(), s.guard()).isPresent(), "the guard has not stopped the wanted player");
            h.assertTrue(!Challenge.options(s.player(), s.guard(), s.town()).isEmpty(), "the stop offers no way out");
            done(s);
        });
    }

    /**
     * The guard's stop with a forged paper (#1501): only a paper made out to this town is offered; shown, the guard
     * keeps it either way; taken, the stop ends and the heat is no worse; seen through, it is fraud on top.
     */
    @GameTest(template = "empty")
    public static void aForgedPaperIsShownAtTheStop(GameTestHelper h) {
        Scene s = scene(h, "Paper Test");
        ServerLevel level = h.getLevel();
        UUID townId = s.town().settlement.id;
        Challenge.claim(s.who(), s.guard().getUUID(), townId);
        s.player().getInventory().add(com.cybersicilian.exile_commons.law.Forgery.paper(UUID.randomUUID(), "Elsewhere", 60, 0, false));
        boolean strangers = Challenge.options(s.player(), s.guard(), s.town()).stream().anyMatch(o -> o.id().equals(Challenge.FORGED));
        s.player().getInventory().clearContent();
        s.player().getInventory().add(com.cybersicilian.exile_commons.law.Forgery.paper(townId, "Paper Test", 60, 0, false));
        boolean offered = Challenge.options(s.player(), s.guard(), s.town()).stream().anyMatch(o -> o.id().equals(Challenge.FORGED));
        int before = Law.standing(level, townId, s.who()).heat();
        Challenge.open(s.player(), s.guard(), s.town());
        s.guard().choose(s.player(), Challenge.FORGED);
        boolean kept = com.cybersicilian.exile_commons.law.Forgery.heldFor(s.player(), townId).isEmpty();
        int after = Law.standing(level, townId, s.who()).heat();
        boolean taken = !Challenge.underway(s.who());
        String wrong = strangers ? "a paper made out to another town was offered"
                : !offered ? "a paper made out to this town was not offered"
                : !kept ? "the guard handed the paper back"
                : taken && after > before ? "a paper the guard took still raised the heat"
                : !taken && after <= before ? "a paper seen through was no fraud" : null;
        done(s);
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void payingTheFineClearsTheHeat(GameTestHelper h) {
        Scene s = scene(h, "Fine Test");
        ServerLevel level = h.getLevel();
        UUID townId = s.town().settlement.id;
        long fine = Law.standing(level, townId, s.who()).fineCopper();
        Purse.add(s.player(), fine);
        long before = Purse.balance(s.player());
        Challenge.claim(s.who(), s.guard().getUUID(), townId);
        Challenge.open(s.player(), s.guard(), s.town());
        s.guard().choose(s.player(), Challenge.PAY);
        long paid = before - Purse.balance(s.player());
        String wrong = !Law.standing(level, townId, s.who()).clean() ? "paid, the heat is still there"
                : paid != fine ? "the fine cost " + paid + ", not " + fine
                : Challenge.underway(s.who()) ? "the stop outlived the fine" : null;
        done(s);
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void servingTheSentenceClearsTheHeat(GameTestHelper h) {
        BlockPos door = cell(h);
        Scene s = scene(h, "Cell Test");
        ServerLevel level = h.getLevel();
        UUID townId = s.town().settlement.id;
        Challenge.claim(s.who(), s.guard().getUUID(), townId);
        Challenge.open(s.player(), s.guard(), s.town());
        s.guard().choose(s.player(), Challenge.COME);
        Optional<WatchData.Sentence> sentence = WatchData.get(level.getServer()).sentence(s.who());
        String wrong = sentence.isEmpty() ? "come along, and no sentence (no cell found?)"
                : Locks.at(level, door).isEmpty() ? "the cell door is not locked"
                : !sentence.get().holds(s.player().blockPosition()) ? "the prisoner is not in the cell" : null;
        if (wrong == null) {
            Jail.step(s.player(), sentence.get().seconds * 20 + Jail.STEP_TICKS);
            wrong = Jail.serving(level, s.who()) ? "served, still a prisoner"
                    : !Law.standing(level, townId, s.who()).clean() ? "served, the heat is still there"
                    : Locks.at(level, door).filter(l -> !l.nightly()).isPresent() ? "served, the cell is still locked"
                    : !level.getBlockState(door).getValue(DoorBlock.OPEN) ? "served, the door stayed shut" : null;
        }
        WatchData.get(level.getServer()).free(s.who());
        done(s);
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }
}
