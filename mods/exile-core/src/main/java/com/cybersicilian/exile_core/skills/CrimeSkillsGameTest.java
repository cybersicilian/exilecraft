package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.SkillsGameTest.gains;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.CrimeAccess;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.crime.Arson;
import com.cybersicilian.exile_core.crime.CrimePerksGameTest;
import com.cybersicilian.exile_core.crime.Looting;
import com.cybersicilian.exile_core.crime.Stores;
import com.cybersicilian.exile_core.event.CrimeActs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The five crime skills that need no law (#1501): each act trains its skill, and the co-op and once-only rules hold. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CrimeSkillsGameTest {
    private CrimeSkillsGameTest() {}

    private static Skill skill(String id) { return Skill.require(id); }

    private static Pillager foe(GameTestHelper helper) {
        Pillager p = helper.spawn(EntityType.PILLAGER, new BlockPos(1, 2, 1));
        p.setNoAi(true);
        return p;
    }

    /** A search is held, so the XP is read once it finishes rather than by {@code gains}' fixed delay. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void searchingAFoeYouFelledTrainsLooting(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "cr_loot");
        long before = ExileXp.of(p).xp(skill("looting"));
        helper.runAfterDelay(1, () -> {
            p.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 1.5)));
            Pillager dead = foe(helper);
            ServerLevel level = helper.getLevel();
            Looting.fell(level, dead, level.damageSources().playerAttack(p), p);
            CrimePerksGameTest.hold(helper, p, dead.blockPosition().below(), () -> {
                long after = ExileXp.of(p).xp(skill("looting"));
                MockPlayers.leave(p);
                if (after <= before) helper.fail("looting gained no XP (" + before + " -> " + after + ")");
                else helper.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void aStrangersKillCantBeSearched(GameTestHelper helper) {
        ServerPlayer killer = MockPlayers.join(helper, "cr_killer"), other = MockPlayers.join(helper, "cr_other");
        helper.runAfterDelay(1, () -> {
            Pillager dead = foe(helper);
            ServerLevel level = helper.getLevel();
            Looting.fell(level, dead, level.damageSources().playerAttack(killer), killer);
            boolean stranger = Looting.search(other, level, dead.blockPosition().below());
            boolean own = Looting.search(killer, level, dead.blockPosition().below());
            MockPlayers.leave(killer);
            MockPlayers.leave(other);
            if (stranger) helper.fail("a player outside the killer's side searched the body");
            else if (!own) helper.fail("the killer couldn't search their own kill");
            else helper.succeed();
        });
    }

    private static void take(GameTestHelper helper, String name, String skill, ResourceLocation act) {
        gains(helper, name, skill(skill), 1, p -> {
            BlockPos chest = helper.absolutePos(new BlockPos(2, 2, 2));
            helper.getLevel().setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            Stores.carriedOff(p, helper.getLevel(), chest, act, List.of(new ItemStack(Items.BONE, 16)));
        });
    }

    @GameTest(template = "empty")
    public static void carryingOffCampStoresTrainsPlundering(GameTestHelper helper) {
        take(helper, "cr_plunder", "plundering", CrimeActs.PLUNDER);
    }

    @GameTest(template = "empty")
    public static void takingGraveGoodsTrainsGraveRobbing(GameTestHelper helper) {
        take(helper, "cr_grave", "grave_robbing", CrimeActs.GRAVE_ROB);
    }

    @GameTest(template = "empty")
    public static void aContainerPaysOnlyItsFirstTake(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "cr_twice");
        helper.runAfterDelay(1, () -> {
            BlockPos chest = helper.absolutePos(new BlockPos(2, 2, 2));
            helper.getLevel().setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            Stores.carriedOff(p, helper.getLevel(), chest, CrimeActs.PLUNDER, List.of(new ItemStack(Items.BONE, 16)));
            long once = ExileXp.of(p).xp(skill("plundering"));
            Stores.carriedOff(p, helper.getLevel(), chest, CrimeActs.PLUNDER, List.of(new ItemStack(Items.BONE, 16)));
            long twice = ExileXp.of(p).xp(skill("plundering"));
            MockPlayers.leave(p);
            if (once <= 0 || twice != once) helper.fail("plunder XP " + once + " then " + twice);
            else helper.succeed();
        });
    }

    /** A law that says a townsperson owns everything, and logs reports. */
    static final class Owned implements CrimeAccess {
        final UUID owner = UUID.randomUUID();
        final List<Crime> crimes = new ArrayList<>();

        public void report(ServerLevel level, BlockPos pos, Crime crime, List<UUID> witnesses) { crimes.add(crime); }

        public Optional<UUID> ownerOf(ServerLevel level, BlockPos pos) { return Optional.of(owner); }
    }

    @GameTest(template = "empty")
    public static void settingAnOwnedRoomAlightTrainsArsonAndIsReported(GameTestHelper helper) {
        Owned law = new Owned();
        CrimeAccess was = ExileServices.crimes();
        gains(helper, "cr_arson", skill("arson"), 1, p -> {
            BlockPos planks = helper.absolutePos(new BlockPos(2, 2, 2));
            helper.getLevel().setBlockAndUpdate(planks, Blocks.OAK_PLANKS.defaultBlockState());
            ExileServices.installCrimes(law);
            try {
                Arson.setAlight(p, helper.getLevel(), planks);
            } finally {
                ExileServices.installCrimes(was);
            }
            if (law.crimes.size() != 1 || law.crimes.get(0).kind() != CrimeKind.ARSON) helper.fail("reported " + law.crimes);
        });
    }

    @GameTest(template = "empty")
    public static void anUnownedFireOutsideACampIsNoArson(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "cr_campfire");
        helper.runAfterDelay(1, () -> {
            BlockPos planks = helper.absolutePos(new BlockPos(2, 2, 2));
            helper.getLevel().setBlockAndUpdate(planks, Blocks.OAK_PLANKS.defaultBlockState());
            boolean arson = Arson.setAlight(p, helper.getLevel(), planks);
            MockPlayers.leave(p);
            if (arson) helper.fail("a fire in the open counted as arson");
            else helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void huntingDownARaidLeaderTrainsBountyHunting(GameTestHelper helper) {
        gains(helper, "cr_bounty", skill("bounty_hunting"), 1, p -> CrimeActs.bountyHunted(p, 1));
    }
}
