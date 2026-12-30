package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.SkillsGameTest.gains;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.HitLocator;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.body.BodyInit;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.body.Grime;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheMods;
import com.cybersicilian.exile_core.event.SkillActs;
import com.cybersicilian.exile_core.hunt.HuntTrophies;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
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
 * The second wave of 30-skill XP sources (#915): milking, mounting a trophy, field-dressing a kill (which also leaves
 * you grimy, #910), dressing a wound, a song in a fight (an Iron's heal on another player is in
 * {@code compat.irons.WardingHealGameTest}); and a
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
        com.cybersicilian.exile_core.food.husbandry.Livestock.ate(cow);   // an unfed cow gives no milk (#2357)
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
    public static void ridingTheSameCartTrainsHitchhiking(GameTestHelper helper) {
        gains(helper,"sk_passenger",Skill.require("hitchhiking"),1,p -> drive(helper,p));
    }

    @GameTest(template = "empty")
    public static void drivingAMachineTrainsEngineering(GameTestHelper helper) {
        gains(helper, "sk_engineer", Skill.ENGINEERING, 1, p -> drive(helper, p));
    }

    /** A knife kill is dressed where it falls: Hunting, and the hunter is grimy; a bare-handed kill leaves them clean. */
    @GameTest(template = "empty")
    public static void fieldDressingSoilsAndTrainsHunting(GameTestHelper helper) {
        Cow dressed = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        Cow plain = helper.spawn(EntityType.COW, new BlockPos(3, 2, 3));
        dressed.setNoAi(true);
        plain.setNoAi(true);
        ServerPlayer hunter = MockPlayers.join(helper, "sk_dresser");
        ServerPlayer brute = MockPlayers.join(helper, "sk_brute");
        try {
            long before = ExileXp.of(hunter).xp(Skill.HUNTING);
            Optional<Item> knife = BuiltInRegistries.ITEM.getTag(HuntingPerks.KNIVES).flatMap(t -> t.stream().map(Holder::value).findFirst());
            if (knife.isPresent()) {
                hunter.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(knife.get()));
                dressed.hurt(hunter.damageSources().playerAttack(hunter), 1000);
            } else {
                SkillActs.fieldDressed(hunter, dressed);   // no knife mod in this run: the dressing itself
            }
            plain.hurt(brute.damageSources().playerAttack(brute), 1000);
            helper.assertTrue(Grime.grimy(hunter), "field-dressing a kill leaves the hunter grimy");
            helper.assertFalse(Grime.grimy(brute), "a kill without a knife is not dressed: the killer stays clean");
            helper.assertTrue(ExileXp.of(hunter).xp(Skill.HUNTING) > before, "field-dressing trains Hunting");
            helper.succeed();
        } finally {
            MockPlayers.leave(hunter);
            MockPlayers.leave(brute);
        }
    }

    /** A bandage on a hurt arm trains Warding (with First Aid's part health; without it there is nothing to dress). */
    @GameTest(template = "empty")
    public static void dressingAWoundTrainsWarding(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "sk_medic");
        try {
            if (!ExileBody.present()) {
                helper.succeed();
                return;
            }
            ExileBody.hurt(p, BodyPart.LEFT_ARM, 2f, HitLocator.Kind.DIRECTIONAL);
            long before = ExileXp.of(p).xp(Skill.WARDING);
            ItemStack bandage = new ItemStack(BodyInit.BANDAGE.get());
            bandage.getItem().finishUsingItem(bandage, helper.getLevel(), p);
            helper.assertTrue(ExileXp.of(p).xp(Skill.WARDING) > before, "dressing your own wound trains Warding");
            helper.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    /** A song struck up with a hostile near and a fresh hurt from it is a fight song: Performance, not Musicianship. */
    @GameTest(template = "empty")
    public static void aSongInAFightTrainsPerformance(GameTestHelper helper) {
        Zombie foe = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        foe.setNoAi(true);
        gains(helper, "sk_bard", Skill.PERFORMANCE, 1, p -> {
            // a logged-in player stands at the level's spawn until moved, and a fight song pays by the hostiles within
            // earshot of the bard (exile_core:fight_song: no foe, no pay), so the bard stands beside the foe
            p.moveTo(helper.absolutePos(new BlockPos(1, 2, 1)).getCenter());
            p.setLastHurtByMob(foe);
            NicheMods.songStarted(p, ResourceLocation.fromNamespaceAndPath("immersive_melodies", "test_song"));
        });
    }
}
