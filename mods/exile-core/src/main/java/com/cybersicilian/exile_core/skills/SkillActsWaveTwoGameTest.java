package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.SkillsGameTest.gains;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.hunt.HuntTrophies;
import io.redspace.ironsspellbooks.api.events.SpellHealEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.server.level.ServerPlayer;
import com.cybersicilian.exile_core.event.NicheTicks;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The second wave of 30-skill XP sources (#915): milking, mounting a trophy, an Iron's heal on another player; and a
 * machine driven 60 m (a minecart here, as a train or Offroad car would be) training Exploration and Engineering (#956).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SkillActsWaveTwoGameTest {
    private SkillActsWaveTwoGameTest() {}

    @GameTest(template = "empty")
    public static void milkingTrainsHusbandry(GameTestHelper helper) {
        Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        cow.setNoAi(true);
        gains(helper, "sk_milker", Skill.HUSBANDRY, 1, p -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            p.interactOn(cow, InteractionHand.MAIN_HAND);
        });
    }

    @GameTest(template = "empty")
    public static void mountingATrophyTrainsHunting(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, Blocks.ZOMBIE_HEAD);
        var be = helper.getBlockEntity(at);
        be.setComponents(DataComponentMap.builder().set(HuntTrophies.TROPHY.get(), BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.ZOMBIE)).build());
        gains(helper, "sk_taxidermist", Skill.HUNTING, 1, p -> {
            var level = helper.getLevel();
            NeoForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(
                    BlockSnapshot.create(level.dimension(), level, helper.absolutePos(at)), Blocks.AIR.defaultBlockState(), p));
        });
    }

    @GameTest(template = "empty")
    public static void healingAnotherPlayerTrainsWarding(GameTestHelper helper) {
        var ally = MockPlayers.join(helper, "sk_patient");
        gains(helper, "sk_healer", Skill.WARDING, 1, p -> {
            NeoForge.EVENT_BUS.post(new SpellHealEvent(p, ally, 8f, null));
            MockPlayers.leave(ally);
        });
    }

    /** Rides a minecart 60 m, a second either side, as the once-a-second tick sees it. */
    private static void drive(GameTestHelper helper, ServerPlayer p) {
        Minecart cart = new Minecart(helper.getLevel(), p.getX(), p.getY(), p.getZ());
        helper.getLevel().addFreshEntity(cart);
        p.startRiding(cart, true);
        NicheTicks.second(p);
        cart.setPos(cart.getX() + 60, cart.getY(), cart.getZ());
        cart.positionRider(p);
        NicheTicks.second(p);
        p.stopRiding();
        cart.discard();
    }

    @GameTest(template = "empty")
    public static void drivingAMachineTrainsExploration(GameTestHelper helper) {
        gains(helper, "sk_driver", Skill.EXPLORATION, 1, p -> drive(helper, p));
    }

    @GameTest(template = "empty")
    public static void drivingAMachineTrainsEngineering(GameTestHelper helper) {
        gains(helper, "sk_engineer", Skill.ENGINEERING, 1, p -> drive(helper, p));
    }
}
