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
import com.cybersicilian.exile_core.data.ExileXp;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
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
 * the lock's tier and the picker's Lockpicking.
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

    @GameTest(template = "empty")
    public static void aStrangerPicksATownLockAndASeenPickIsReported(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = door(helper);
        UUID townsperson = UUID.randomUUID();
        Locks.fit(level, abs, new LockRecord(townsperson, LockTier.IRON, false, false, 1431));
        ServerPlayer thief = at(helper, "lk_thief", DOOR.north());
        Villager witness = helper.spawn(EntityType.VILLAGER, DOOR.north().east());
        witness.setNoAi(true);
        witness.lookAt(thief, 360, 360);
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
            helper.assertTrue(seen.get(0).contains(witness.getUUID()), "with the villager who watched as witness");

            Vec3 inside = Vec3.atBottomCenterOf(helper.absolutePos(DOOR.south()));
            thief.moveTo(inside.x, inside.y, inside.z);
            LockEvents.checkNow(thief);
            helper.assertTrue(crimes.size() == 2 && crimes.get(1).kind() == CrimeKind.TRESPASS, "stepping through is trespass");
            helper.succeed();
        } finally {
            ExileServices.installCrimes(was);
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
}
