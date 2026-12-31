package com.cybersicilian.exile_core.lockpick;

import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.lockpick.LockRules;
import com.cybersicilian.exile.rules.lockpick.LockTier;
import com.cybersicilian.exile.rules.lockpick.PickSession;
import com.cybersicilian.exile.rules.lockpick.PickSession.Feel;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.CrimeAccess;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.gametest.Arena;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Locks and picks in the world (#1431): an owned door keeps strangers out and lets its owner and their team in; a
 * player's lock is never picked; a stranger picks a town lock with the minigame's rules, the door opens, and a pick
 * someone saw is reported with them as witness, then the trespass through the door; and the pick's difficulty follows
 * the lock's tier and the picker's Lockpicking; and breaking into a locked building is a break-in, breaking a town's
 * block vandalism. What a player is told of a lock ({@link LockSight}, #1449) agrees with what it does to them.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LockpickGameTest {
    private LockpickGameTest() {}

    private static final BlockPos DOOR = new BlockPos(2, 2, 2);

    private static BlockPos door(GameTestHelper helper) {
        helper.setBlock(DOOR, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        helper.setBlock(DOOR.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        return helper.absolutePos(DOOR);
    }

    private static boolean use(ServerPlayer p, BlockPos abs, ItemStack held) {
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        p.gameMode.useItemOn(p, p.level(), held, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false));
        return p.level().getBlockState(abs).getValue(DoorBlock.OPEN);
    }

    private static void shut(ServerLevel level, BlockPos abs) {
        level.setBlock(abs, level.getBlockState(abs).setValue(DoorBlock.OPEN, false), 10);
    }

    private static ServerPlayer at(GameTestHelper helper, String name, BlockPos rel) {
        ServerPlayer p = MockPlayers.join(helper, name);
        Vec3 v = Vec3.atBottomCenterOf(helper.absolutePos(rel));
        p.moveTo(v.x, v.y, v.z, 0, 0);
        return p;
    }

    @GameTest(template = "empty")
    public static void pairedGateChecksBothKeys(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = at(helper, "GateOwner", DOOR.south());
        ServerPlayer visitor = at(helper, "GateVisitor", DOOR.south());
        BlockPos first = helper.absolutePos(DOOR);
        BlockPos second = helper.absolutePos(DOOR.east());
        try {
            helper.setBlock(DOOR, Blocks.OAK_FENCE_GATE);
            helper.setBlock(DOOR.east(), Blocks.OAK_FENCE_GATE);
            Locks.fit(level, second, new LockRecord(Characters.id(owner), LockTier.STEEL, true, false, 3751));
            helper.assertTrue(PairedOpenings.find(level, first, owner).size() == 2, "owner can open both");
            helper.assertTrue(PairedOpenings.find(level, first, visitor).size() == 1, "visitor cannot open a locked neighbour");
            helper.assertTrue(PairedOpenings.find(level, second, visitor).size() == 1, "locked origin cannot pass the click on");
            helper.assertTrue(PairedOpenings.find(level, first, null).size() == 1, "an unowned signal cannot borrow a key");
            if (net.neoforged.fml.ModList.get().isLoaded("doubledoors")) {
                use(visitor, first, ItemStack.EMPTY);
                helper.assertTrue(level.getBlockState(first).getValue(DoorBlock.OPEN)
                        && !level.getBlockState(second).getValue(DoorBlock.OPEN), "only the unlocked gate opens");
                shut(level, first);
                use(owner, first, ItemStack.EMPTY);
                helper.assertTrue(level.getBlockState(second).getValue(DoorBlock.OPEN), "Double Doors opens an authorized pair");
            }
        } finally {
            Locks.remove(level, second);
            MockPlayers.leave(visitor);
            MockPlayers.leave(owner);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anOwnedDoorLocksAndOnlyItsTeamGetsIn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = door(helper);
        ServerPlayer owner = at(helper, "lk_owner", DOOR.north()), mate = at(helper, "lk_mate", DOOR.north()),
                stranger = at(helper, "lk_stranger", DOOR.north());
        PlayerTeam team = level.getScoreboard().addPlayerTeam("lk_team_" + owner.getUUID().toString().substring(0, 8));
        try {
            level.getScoreboard().addPlayerToTeam(owner.getScoreboardName(), team);
            level.getScoreboard().addPlayerToTeam(mate.getScoreboardName(), team);
            owner.setShiftKeyDown(true);
            use(owner, abs, new ItemStack(LockItems.lock(LockTier.BRASS)));
            owner.setShiftKeyDown(false);
            Optional<LockRecord> lock = Locks.at(level, abs.above());
            helper.assertTrue(lock.isPresent() && lock.get().player() && lock.get().owner().equals(owner.getUUID()),
                    "sneak-using a lock fits it, keyed to the owner, on either half of the door");
            helper.assertTrue(owner.getMainHandItem().isEmpty(), "the lock is used up");

            helper.assertFalse(use(stranger, abs, ItemStack.EMPTY), "the stranger can't open it");
            helper.assertFalse(use(stranger, abs, new ItemStack(LockItems.LOCKPICK.get())), "nor pick a player's lock");
            helper.assertTrue(LockPicking.session(stranger).isEmpty(), "no pick starts on a player's lock");
            helper.assertTrue(use(owner, abs, ItemStack.EMPTY), "the owner opens it");
            shut(level, abs);
            helper.assertTrue(use(mate, abs, ItemStack.EMPTY), "so does the owner's team");
            shut(level, abs);

            helper.assertFalse(stranger.gameMode.destroyBlock(abs), "a stranger can't break a player's locked door");
            helper.assertTrue(level.getBlockState(abs).is(Blocks.OAK_DOOR), "the door still stands");
            helper.succeed();
        } finally {
            level.getScoreboard().removePlayerTeam(team);
            MockPlayers.leave(owner);
            MockPlayers.leave(mate);
            MockPlayers.leave(stranger);
        }
    }

    @GameTest(template = "room7")
    public static void aStrangerPicksATownLockAndASeenPickIsReported(GameTestHelper helper) {
        // Sight consults the level's live entity index. Wait until the witness and the door are in it.
        Arena.whenLoaded(helper, DOOR.north().east(), DOOR.south(), () -> pickWhileWatched(helper));
    }

    private static void pickWhileWatched(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = door(helper);
        UUID townsperson = UUID.randomUUID();
        Locks.fit(level, abs, new LockRecord(townsperson, LockTier.IRON, false, false, 1431));
        ServerPlayer thief = at(helper, "lk_thief", DOOR.north());
        // A second joined player stays in the world even in packs which replace villagers.
        ServerPlayer witness = at(helper, "lk_witness", DOOR.north().east());
        // Face the picker's centre. Looking horizontally at their eyes can leave the body in peripheral vision.
        Vec3 middle = thief.position().add(0, thief.getBbHeight() * 0.5, 0);
        witness.moveTo(thief.getX() + 1, thief.getY(), thief.getZ(), 90, 0);
        witness.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, middle);
        witness.setYHeadRot(witness.getYRot());
        CrimeAccess was = ExileServices.crimes();
        List<Crime> crimes = new CopyOnWriteArrayList<>();
        List<List<UUID>> seen = new CopyOnWriteArrayList<>();
        ExileServices.installCrimes(new CrimeAccess() {
            public void report(ServerLevel l, BlockPos pos, Crime crime, List<UUID> witnesses) {
                if (crime.offender().equals(thief.getUUID())) {
                    crimes.add(crime);
                    seen.add(witnesses);
                }
                was.report(l, pos, crime, witnesses);
            }

            public Optional<UUID> ownerOf(ServerLevel l, BlockPos pos) { return was.ownerOf(l, pos); }
        });
        try {
            helper.assertTrue(ExileServices.sight().sees(witness, thief), "picker is out of sight, notice "
                    + ExileServices.sight().noticed(witness, thief) + ", facing " + witness.getViewVector(1f));
            helper.assertTrue(ExileServices.sight().witnesses(level, thief, LockPicking.WITNESS_RADIUS).contains(witness),
                    "player outside the live witness search");
            helper.assertFalse(use(thief, abs, ItemStack.EMPTY), "the town lock keeps a stranger out");
            helper.assertFalse(use(thief, abs, new ItemStack(LockItems.LOCKPICK.get())), "a pick doesn't open it outright");
            PickSession s = LockPicking.session(thief).orElse(null);
            helper.assertTrue(s != null && s.pins() == LockTier.IRON.pins, "a lockpick starts picking the lock's pins");

            // A picker who knows the lock: lift the binding pin until the plug turns.
            Feel feel = Feel.STIFF;
            for (int i = 0; i < 64 && feel != Feel.OPEN; i++) feel = LockPicking.lift(thief, s.binding()).orElseThrow();
            helper.assertTrue(feel == Feel.OPEN, "an iron lock opens to the right lifts");
            helper.assertTrue(level.getBlockState(abs).getValue(DoorBlock.OPEN), "the picked door swings open");
            helper.assertFalse(Locks.keepsOut(level, abs, thief), "and stays open to its picker for a while");

            helper.assertTrue(crimes.size() == 1 && crimes.get(0).kind() == CrimeKind.LOCKPICK
                    && crimes.get(0).victim().equals(Optional.of(townsperson)), "the pick is reported against the owner");
            helper.assertTrue(seen.get(0).contains(witness.getUUID()), "with the player who watched as witness");

            Vec3 inside = Vec3.atBottomCenterOf(helper.absolutePos(DOOR.south()));
            thief.moveTo(inside.x, inside.y, inside.z);
            LockEvents.checkNow(thief);
            helper.assertTrue(crimes.size() == 2 && crimes.get(1).kind() == CrimeKind.TRESPASS, "stepping through is trespass");
            helper.succeed();
        } finally {
            ExileServices.installCrimes(was);
            MockPlayers.leave(witness);
            LockPicking.stop(thief);
            MockPlayers.leave(thief);
        }
    }

    @GameTest(template = "empty")
    public static void townLocksShutAtNightOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = door(helper);
        ServerPlayer passer = at(helper, "lk_passer", DOOR.north());
        try {
            Locks.fitTownLock(level, abs, UUID.randomUUID(), LockTier.IRON);
            boolean night = LockRules.shut(true, level.getDayTime());
            helper.assertTrue(Locks.keepsOut(level, abs, passer) == night, "a town lock is shut exactly at night");
            helper.succeed();
        } finally {
            MockPlayers.leave(passer);
        }
    }

    @GameTest(template = "empty")
    public static void whatAPlayerSeesOfALockMatchesWhatItDoes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = door(helper);
        ServerPlayer owner = at(helper, "lk_seen_owner", DOOR.north()), stranger = at(helper, "lk_seen_stranger", DOOR.north());
        try {
            helper.assertTrue(LockSight.of(level, abs, stranger).isEmpty(), "no lock, nothing to see");
            Locks.fit(level, abs, new LockRecord(Characters.id(owner), LockTier.STEEL, true, false, 1449));
            long t = level.getGameTime(), d = level.getDayTime();
            LockSight mine = LockSight.of(level, abs.above(), owner).orElseThrow(), theirs = LockSight.of(level, abs, stranger).orElseThrow();
            helper.assertTrue(mine.access(t, d) == LockRules.Access.YOURS && !Locks.keepsOut(level, abs, owner),
                    "the owner sees their own key, from either half of the door");
            helper.assertTrue(theirs.tier() == LockTier.STEEL && theirs.access(t, d) == LockRules.Access.BARRED
                    && Locks.keepsOut(level, abs, stranger), "a stranger sees a player's steel lock that no pick opens");

            Locks.fit(level, abs, new LockRecord(UUID.randomUUID(), LockTier.IRON, false, false, 1449));
            LockSight shut = LockSight.of(level, abs, stranger).orElseThrow();
            helper.assertTrue(shut.access(t, d) == LockRules.Access.SHUT && Locks.keepsOut(level, abs, stranger),
                    "a townsperson's lock is shut to a stranger");
            Locks.grantPass(level, stranger, abs, t + Locks.PASS_TICKS);
            LockSight picked = LockSight.of(level, abs.above(), stranger).orElseThrow();
            helper.assertTrue(picked.access(t, d) == LockRules.Access.PICKED && !Locks.keepsOut(level, abs, stranger),
                    "once picked it reads picked and lets the picker through");
            helper.assertTrue(picked.access(t + Locks.PASS_TICKS + 1, d) == LockRules.Access.SHUT,
                    "and shut again when the pass lapses, by the reader's own clock");

            Locks.fit(level, abs, new LockRecord(Characters.id(owner), LockTier.STEEL, true, false, 1450));
            helper.assertTrue(Locks.keepsOut(level,abs.above(),stranger) && Locks.passUntil(level,stranger,abs)==0,
                    "a player's replacement lock cannot inherit the previous town pass");

            ByteBuf buf = Unpooled.buffer();
            LockSight.CODEC.encode(buf, picked);
            helper.assertTrue(picked.equals(LockSight.CODEC.decode(buf)), "a lock's sight reaches the client whole");
            helper.succeed();
        } finally {
            Locks.forget(stranger.getUUID());
            MockPlayers.leave(owner);
            MockPlayers.leave(stranger);
        }
    }

    @GameTest(template = "empty")
    public static void difficultyFollowsTierAndSkill(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "lk_learner");
        try {
            LockRules.Difficulty iron = LockPicking.difficulty(p, LockTier.IRON), brass = LockPicking.difficulty(p, LockTier.BRASS),
                    steel = LockPicking.difficulty(p, LockTier.STEEL);
            helper.assertTrue(iron.pins() < brass.pins() && iron.overset() == 0 && steel.overset() > brass.overset(),
                    "better locks have more pins and overset more");
            ExileXp.of(p).progress().addXp(Skill.require("lockpicking"), XpCurve.xpForLevel(60));
            helper.assertTrue(LockPicking.level(p) >= 60, "Lockpicking trained to 60");
            LockRules.Difficulty trained = LockPicking.difficulty(p, LockTier.BRASS);
            helper.assertTrue(trained.tension() > brass.tension(), "skill gives more tension: " + trained.tension());
            helper.assertTrue(trained.overset() < brass.overset(), "and a lighter touch: " + trained.overset());
            helper.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "room7")
    public static void breakingIntoALockedBuildingOrATownsBlockIsACrime(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // A stone hut, x 1-5, z 1-5, floor y 1 and roof y 4, with an oak door in its north wall at (3, 2, 1).
        for (int x = 0; x <= 6; x++) for (int y = 1; y <= 5; y++) for (int z = 0; z <= 6; z++) {
            boolean shell = x >= 1 && x <= 5 && z >= 1 && z <= 5 && y <= 4
                    && (x == 1 || x == 5 || z == 1 || z == 5 || y == 1 || y == 4);
            helper.setBlock(new BlockPos(x, y, z), shell ? Blocks.STONE : Blocks.AIR);
        }
        BlockPos door = new BlockPos(3, 2, 1);
        helper.setBlock(door, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        helper.setBlock(door.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        UUID townsperson = UUID.randomUUID(), settlement = UUID.randomUUID();
        Locks.fit(level, helper.absolutePos(door), new LockRecord(townsperson, LockTier.IRON, false, false, 7));
        BlockPos townBlock = helper.absolutePos(new BlockPos(6, 1, 6));
        BlockPos nobodys = helper.absolutePos(new BlockPos(0, 1, 6));
        helper.setBlock(new BlockPos(6, 1, 6), Blocks.STONE);
        helper.setBlock(new BlockPos(0, 1, 6), Blocks.STONE);
        ServerPlayer breaker = at(helper, "lk_breaker", new BlockPos(3, 2, 0));
        CrimeAccess was = ExileServices.crimes();
        List<Crime> crimes = new CopyOnWriteArrayList<>();
        ExileServices.installCrimes(new CrimeAccess() {
            public void report(ServerLevel l, BlockPos pos, Crime crime, List<UUID> witnesses) {
                if (crime.offender().equals(breaker.getUUID())) crimes.add(crime);
                was.report(l, pos, crime, witnesses);
            }

            public Optional<UUID> ownerOf(ServerLevel l, BlockPos pos) {
                return pos.equals(townBlock) ? Optional.of(settlement) : was.ownerOf(l, pos);
            }
        });
        try {
            helper.assertTrue(breaker.gameMode.destroyBlock(helper.absolutePos(new BlockPos(1, 2, 3))), "the wall breaks");
            helper.assertTrue(crimes.size() == 1 && crimes.get(0).kind() == CrimeKind.BREAK_IN
                    && crimes.get(0).victim().equals(Optional.of(townsperson)), "breaking into a locked house is a break-in: " + crimes);
            breaker.gameMode.destroyBlock(helper.absolutePos(new BlockPos(1, 3, 3)));
            helper.assertTrue(crimes.size() == 1, "tearing down more of the wall is the same break-in");
            helper.assertTrue(breaker.gameMode.destroyBlock(townBlock), "the town's block breaks");
            helper.assertTrue(crimes.size() == 2 && crimes.get(1).kind() == CrimeKind.VANDALISM
                    && crimes.get(1).victim().equals(Optional.of(settlement)), "breaking a town's block is vandalism: " + crimes);
            helper.assertTrue(breaker.gameMode.destroyBlock(nobodys), "nobody's block breaks");
            helper.assertTrue(crimes.size() == 2, "and breaking nobody's block is no crime");
            helper.succeed();
        } finally {
            ExileServices.installCrimes(was);
            MockPlayers.leave(breaker);
        }
    }
}
