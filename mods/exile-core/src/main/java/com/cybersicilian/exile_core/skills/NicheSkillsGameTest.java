package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.SkillsGameTest.foe;
import static com.cybersicilian.exile_core.skills.SkillsGameTest.gains;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.event.NicheTicks;
import com.cybersicilian.exile_core.gametest.Arena;
import java.util.List;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.house.BedBuilders;
import com.cybersicilian.exile_core.house.HomeCollections;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Niche skills (#836, #894, #903, #904, #905): the niche skills load as Odd jobs with a full table, every act in
 * {@code act_xp/niche.json} trains one of them, and each act NicheActs and NicheTicks fire trains its skill from one
 * staged action. Sleep, Vandalism, Trapfinding, Spelunking and Storm Chasing need a world state the empty template
 * doesn't give (every player asleep, a structure, darkness underground, a thunderstorm).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class NicheSkillsGameTest {
    private NicheSkillsGameTest() {}

    static final int NICHE = 118, NODES = 6, UNLOCKS = 4, HURTABLE = 80;

    private static Skill skill(String id) { return Skill.require(id); }

    @GameTest(template = "empty", batch = "flight")
    public static void onlyThePilotTrainsInFlight(GameTestHelper h) {
        var id = ResourceLocation.parse("superbwarfare:ah_6");
        var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(id);
        if (type.isEmpty()) { h.succeed(); return; }
        var pilot = com.cybersicilian.exile_core.api.MockPlayers.join(h, "air_pilot");
        var crew = com.cybersicilian.exile_core.api.MockPlayers.join(h, "air_crew");
        var helicopter = type.get().create(h.getLevel());
        try {
            h.assertTrue(helicopter != null && Piloting.aircraft(helicopter), "Aircraft tag");
            h.assertTrue(pilot.startRiding(helicopter, true) && crew.startRiding(helicopter, true), "Two seats");
            h.assertTrue(Piloting.atControls(pilot, helicopter) && !Piloting.atControls(crew, helicopter), "Pilot seat");
            var flight = skill("piloting");
            long before = com.cybersicilian.exile_core.data.ExileXp.of(pilot).xp(flight);
            long passenger = com.cybersicilian.exile_core.data.ExileXp.of(crew).xp(flight);
            helicopter.setOnGround(false);
            NicheTicks.second(pilot);
            NicheTicks.second(crew);
            pilot.setPos(pilot.position().add(51, 0, 0));
            crew.setPos(crew.position().add(51, 0, 0));
            NicheTicks.second(pilot);
            NicheTicks.second(crew);
            h.assertTrue(com.cybersicilian.exile_core.data.ExileXp.of(pilot).xp(flight) > before, "Flight XP");
            h.assertTrue(com.cybersicilian.exile_core.data.ExileXp.of(crew).xp(flight) == passenger, "Passenger gained Piloting");
        } finally {
            if (helicopter != null) helicopter.discard();
            com.cybersicilian.exile_core.api.MockPlayers.leave(pilot);
            com.cybersicilian.exile_core.api.MockPlayers.leave(crew);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void nicheSkillsHaveTables(GameTestHelper helper) {
        // form skills (werewolf, vampire, lich) are Odd too, but full trees: FormsGameTest checks them
        List<Skill> odd = Skill.Area.ODD.skills().stream().filter(s -> SkillTable.def(s).isPresent())
                .filter(s -> com.cybersicilian.exile_core.forms.FormTable.ofSkill(s).isEmpty()).toList();
        if (odd.size() != NICHE) { helper.fail("niche skills with tables: " + odd.size()); return; }
        for (Skill s : odd) {
            var def = SkillTable.def(s).orElseThrow();
            if (def.constellation().nodes().size() != NODES && def.constellation().nodes().size() != NODES + 2) { helper.fail(s.id() + ": " + def.constellation().nodes().size() + " nodes"); return; } // five perks, or seven (ladder.py)
            if (def.unlocks().size() != UNLOCKS) { helper.fail(s.id() + ": " + def.unlocks().size() + " unlocks"); return; }
            if (def.discovered().isEmpty() || def.bonuses().isEmpty()) { helper.fail(s.id() + ": no line or bonus"); return; }
        }
        for (ResourceLocation act : List.of(NicheActs.FALL, NicheActs.EAT, NicheActs.TEACH, NicheTicks.SWIM, NicheTicks.PILOT, NicheTicks.SHIVER)) {
            var row = ActXpTable.of(act, null);
            if (row == null || row.skill().area() != Skill.Area.ODD) { helper.fail(act + " trains no niche skill"); return; }
        }
        helper.succeed();
    }

    // ---- event acts ---------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void fallingTrainsFalling(GameTestHelper helper) {
        gains(helper, "nk_fall", skill("falling"), 1, p -> p.causeFallDamage(10F, 1F, p.damageSources().fall()));
    }

    @GameTest(template = "empty")
    public static void losingAPursuerWhileHurtTrainsRunningAway(GameTestHelper helper) {
        Zombie z = foe(helper);
        gains(helper, "nk_run", skill("running_away"), 1, p -> {
            p.setHealth(4);
            z.setTarget(p);
            z.setTarget(null);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHitThatLeavesYouNearlyDeadTrainsLastLegs(GameTestHelper helper) {
        Zombie z = foe(helper);
        gains(helper, "nk_legs", skill("last_legs"), HURTABLE, p -> {
            p.setHealth(4);
            p.hurt(p.damageSources().mobAttack(z), 2.5F);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHitFromBehindTrainsGettingAmbushed(GameTestHelper helper) {
        Zombie z = foe(helper);
        gains(helper, "nk_ambush", skill("getting_ambushed"), HURTABLE, p -> {
            p.moveTo(z.getX(), z.getY(), z.getZ() + 2, 0F, 0F);   // facing +z, the zombie behind
            p.hurt(p.damageSources().mobAttack(z), 1);
        });
    }

    @GameTest(template = "empty")
    public static void hurtingYourselfTrainsClumsiness(GameTestHelper helper) {
        // The GameTest server has PvP off, and vanilla drops any player-caused hurt to a player then, so the hit is posted.
        gains(helper, "nk_clumsy", skill("clumsiness"), 1, p -> NeoForge.EVENT_BUS.post(
                new LivingIncomingDamageEvent(p, new DamageContainer(p.damageSources().playerAttack(p), 1))));
    }

    @GameTest(template = "empty")
    public static void aBlastYouLiveThroughTrainsBombSquad(GameTestHelper helper) {
        gains(helper, "nk_bomb", skill("bomb_squad"), 1, p ->
                helper.getLevel().explode(null, p.getX() + 2, p.getY(), p.getZ(), 1F, Level.ExplosionInteraction.NONE));
    }

    @GameTest(template = "empty")
    public static void hittingWithAStickTrainsImprovisedWeapons(GameTestHelper helper) {
        Zombie z = foe(helper);
        gains(helper, "nk_stick", skill("improvised_weapons"), 1, p -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            z.hurt(p.damageSources().playerAttack(p), 2);
        });
    }

    @GameTest(template = "empty")
    public static void hittingSomethingWithTwiceYourHealthTrainsBravery(GameTestHelper helper) {
        Zombie z = foe(helper);
        gains(helper, "nk_brave", skill(Bravery.SKILL), 1, p -> {
            giant(z, p);
            z.hurt(p.damageSources().playerAttack(p), 2);
        });
    }

    /** Bravery takes nothing off the shake at level 1, half its figure at 50, and all of it at 99 (Fearless). */
    @GameTest(template = "empty")
    public static void braveryTakesTheShakeOff(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "nk_calm");
        helper.runAfterDelay(1, () -> {
            float none = Bravery.calm(p);
            ExileXp.of(p).progress().addXp(skill(Bravery.SKILL), XpCurve.xpForLevel(50));
            float half = Bravery.calm(p);
            ExileXp.of(p).progress().addXp(skill(Bravery.SKILL), XpCurve.xpForLevel(99));
            float all = Bravery.calm(p);
            MockPlayers.leave(p);
            helper.assertTrue(none == 0 && Math.abs(half - 0.35F) < 0.001F && all == 1, none + ", " + half + ", " + all);
            helper.succeed();
        });
    }

    /** First In staggers an unhurt foe, and Don't Look Away keeps it from healing while the blow is fresh. */
    @GameTest(template = "empty")
    public static void braveryVerbsAct(GameTestHelper helper) {
        Zombie z = foe(helper);
        ServerPlayer p = MockPlayers.join(helper, "nk_nerve");
        helper.runAfterDelay(1, () -> {
            giant(z, p);
            ExileXp.of(p).progress().restorePerk(Bravery.FIRST_IN);
            ExileXp.of(p).progress().restorePerk(Bravery.DONT_LOOK_AWAY);
            z.hurt(p.damageSources().playerAttack(p), 2);
            boolean staggered = CombatBalance.staggered(z) && z.getTarget() == p;
            float hurt = z.getHealth();
            z.heal(1);
            boolean held = z.getHealth() == hurt;
            MockPlayers.leave(p);
            helper.assertTrue(staggered, "First In did not stagger and draw the foe");
            helper.assertTrue(held, "the foe healed from " + hurt + " to " + z.getHealth());
            helper.succeed();
        });
    }

    /** Four times the player's health, unhurt. */
    private static void giant(Zombie z, ServerPlayer p) {
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(p.getMaxHealth() * 4);
        z.setHealth(z.getMaxHealth());
    }

    @GameTest(template = "empty")
    public static void hittingInCursedGearTrainsCursed(GameTestHelper helper) {
        Zombie z = foe(helper);
        gains(helper, "nk_cursed", skill("cursed"), 1, p -> {
            ItemStack helm = new ItemStack(Items.LEATHER_HELMET);
            helm.enchant(p.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.BINDING_CURSE), 1);
            p.setItemSlot(EquipmentSlot.HEAD, helm);
            z.hurt(p.damageSources().playerAttack(p), 2);
        });
    }

    @GameTest(template = "empty")
    public static void killingSilverfishTrainsPestControl(GameTestHelper helper) {
        Silverfish s = helper.spawn(EntityType.SILVERFISH, new BlockPos(1, 2, 1));
        gains(helper, "nk_pest", skill("pest_control"), 1, p -> s.hurt(p.damageSources().playerAttack(p), 100));
    }

    @GameTest(template = "empty")
    public static void anAllysKillNearYouTrainsCoaching(GameTestHelper helper) {
        Zombie z = foe(helper);
        ServerPlayer fighter = MockPlayers.join(helper, "nk_fighter");
        gains(helper, "nk_coach", skill("coaching"), 1, p -> {
            p.moveTo(z.getX() + 2, z.getY(), z.getZ());
            z.hurt(fighter.damageSources().playerAttack(fighter), 100);
            MockPlayers.leave(fighter);
        });
    }

    @GameTest(template = "empty")
    public static void eatingTrainsEating(GameTestHelper helper) {
        gains(helper, "nk_eat", skill("eating"), 1, p ->
                EventHooks.onItemUseFinish(p, new ItemStack(Items.BREAD), 0, ItemStack.EMPTY));
    }

    @GameTest(template = "empty")
    public static void lightingACampfireTrainsFiremaking(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        gains(helper, "nk_fire", skill("firemaking"), 1, p -> {
            ItemStack flint = new ItemStack(Items.FLINT_AND_STEEL);
            p.setItemInHand(InteractionHand.MAIN_HAND, flint);
            BlockPos abs = helper.absolutePos(at);
            p.gameMode.useItemOn(p, helper.getLevel(), flint, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
        });
    }

    @GameTest(template = "empty")
    public static void lickingABlockTrainsLicking(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, Blocks.STONE);
        gains(helper, "nk_lick", skill("licking"), 1, p -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);   // mock players join with a starter kit
            p.setShiftKeyDown(true);
            BlockPos abs = helper.absolutePos(at);
            p.gameMode.useItemOn(p, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
        });
    }

    @GameTest(template = "empty")
    public static void pettingACowTrainsPetting(GameTestHelper helper) {
        Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        gains(helper, "nk_pet", skill("petting"), 1, p -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.setShiftKeyDown(true);
            p.interactOn(cow, InteractionHand.MAIN_HAND);
        });
    }

    @GameTest(template = "empty")
    public static void huggingAFriendTrainsHugging(GameTestHelper helper) {
        ServerPlayer friend = MockPlayers.join(helper, "nk_huggee");
        gains(helper, "nk_hug", skill("hugging"), 1, p -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.setShiftKeyDown(true);
            p.interactOn(friend, InteractionHand.MAIN_HAND);
            MockPlayers.leave(friend);
        });
    }

    @GameTest(template = "empty")
    public static void feedingAChickenTrainsBirdFeeding(GameTestHelper helper) {
        Chicken hen = helper.spawn(EntityType.CHICKEN, new BlockPos(1, 2, 1));
        gains(helper, "nk_bird", skill("bird_feeding"), 1, p -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT_SEEDS));
            p.interactOn(hen, InteractionHand.MAIN_HAND);
        });
    }

    @GameTest(template = "empty")
    public static void diggingDirtWithAShovelTrainsDigging(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, Blocks.DIRT);
        gains(helper, "nk_dig", skill("digging"), 1, p -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SHOVEL));
            p.gameMode.destroyBlock(helper.absolutePos(at));
        });
    }

    @GameTest(template = "empty")
    public static void launchingAFireworkTrainsPyrotechnics(GameTestHelper helper) {
        gains(helper, "nk_boom", skill("pyrotechnics"), 1, p -> helper.getLevel().addFreshEntity(
                new FireworkRocketEntity(helper.getLevel(), p, p.getX(), p.getY(), p.getZ(), new ItemStack(Items.FIREWORK_ROCKET))));
    }

    @GameTest(template = "empty")
    public static void snowballingAFriendTrainsSnowballFights(GameTestHelper helper) {
        ServerPlayer friend = MockPlayers.join(helper, "nk_target");
        gains(helper, "nk_snow", skill("snowball_fights"), 1, p -> {
            EventHooks.onProjectileImpact(new Snowball(helper.getLevel(), p), new EntityHitResult(friend));
            MockPlayers.leave(friend);
        });
    }

    @GameTest(template = "empty")
    public static void aThrownItemAnotherPlayerPicksUpTrainsGiftGiving(GameTestHelper helper) {
        ServerPlayer friend = MockPlayers.join(helper, "nk_giftee");
        gains(helper, "nk_gift", skill("gift_giving"), 1, p -> {
            ItemEntity gift = new ItemEntity(helper.getLevel(), friend.getX(), friend.getY(), friend.getZ(), new ItemStack(Items.APPLE));
            gift.setThrower(p);
            gift.setNoPickUpDelay();
            helper.getLevel().addFreshEntity(gift);
            gift.playerTouch(friend);
            MockPlayers.leave(friend);
        });
    }

    @GameTest(template = "empty")
    public static void aPupilLearningNearYouTrainsTeaching(GameTestHelper helper) {
        ServerPlayer pupil = MockPlayers.join(helper, "nk_pupil");
        gains(helper, "nk_teach", skill("teaching"), 1, p -> {
            pupil.moveTo(p.getX() + 1, p.getY(), p.getZ());   // players join spread over the spawn radius
            ExileXp.of(p).progress().addXp(Skill.MINING, 200_000);
            ExileXp.award(pupil, Skill.MINING, 20);
            MockPlayers.leave(pupil);
        });
    }

    // ---- once-a-second acts -------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void steeringABoatTrainsHelm(GameTestHelper helper) {
        gains(helper, "nk_helm", skill("helm"), 1, p -> {
            Boat boat = new Boat(helper.getLevel(), p.getX(), p.getY(), p.getZ());
            helper.getLevel().addFreshEntity(boat);
            p.startRiding(boat, true);
            NicheTicks.second(p);
            boat.setPos(boat.getX() + 60, boat.getY(), boat.getZ());
            boat.positionRider(p);
            NicheTicks.second(p);
            p.stopRiding();
            boat.discard();
        });
    }

    @GameTest(template = "empty")
    public static void travellingOffYourMapTrainsGettingLost(GameTestHelper helper) {
        gains(helper, "nk_lost", skill("getting_lost"), 1, p -> {
            if (ChartPerks.lost(p)) helper.fail("lost with no map at all");
            // a map of country far to the east: none of it is drawn, and the player stands off it
            p.getInventory().add(MapItem.create(helper.getLevel(), (int) p.getX() + 20_000, (int) p.getZ(), (byte) 0, false, false));
            if (!ChartPerks.lost(p)) helper.fail("not lost off the only map carried");
            NicheTicks.second(p);
            p.setPos(p.getX() + 60, p.getY(), p.getZ());
            NicheTicks.second(p);
        });
    }

    @GameTest(template = "empty")
    public static void aNightOnABedrollFarFromTownTrainsBushcraft(GameTestHelper helper) {
        gains(helper, "nk_camp", skill("bushcraft"), 1, p -> {
            BlockPos far = p.blockPosition().offset(20_000, 0, 0);   // no home and no town out there
            if (!NicheActs.wild(helper.getLevel(), far)) helper.fail("far country isn't the wild");
            NicheActs.campOut(p, helper.getLevel(), far);
        });
    }

    @GameTest(template = "empty")
    public static void doingNothingTrainsStandingStill(GameTestHelper helper) {
        gains(helper, "nk_still", skill("standing_still"), 1, p -> {
            for (int s = 0; s < 45; s++) NicheTicks.second(p);
        });
    }

    @GameTest(template = "empty")
    public static void freezingTrainsShivering(GameTestHelper helper) {
        gains(helper, "nk_cold", skill("shivering"), 1, p -> {
            p.setTicksFrozen(140);
            for (int s = 0; s < 31; s++) NicheTicks.second(p);
        });
    }

    // ---- #999: hooks in Core's own systems and the small vanilla ones ----------------------------------------------

    @GameTest(template = "empty")
    public static void eatingBerriesTrainsSeedSpitting(GameTestHelper helper) {
        gains(helper, "nk_spit", skill("seed_spitting"), 1, p ->
                EventHooks.onItemUseFinish(p, new ItemStack(Items.SWEET_BERRIES), 0, ItemStack.EMPTY));
    }

    @GameTest(template = "empty")
    public static void aSkeletonsMissNearYouTrainsDodging(GameTestHelper helper) {
        Skeleton archer = helper.spawn(EntityType.SKELETON, new BlockPos(1, 2, 1));
        archer.setNoAi(true);
        gains(helper, "nk_dodge", skill("dodging"), 1, p -> {
            archer.setTarget(p);
            Arrow arrow = new Arrow(helper.getLevel(), archer, new ItemStack(Items.ARROW), null);
            BlockPos beside = p.blockPosition().east();
            EventHooks.onProjectileImpact(arrow, new BlockHitResult(Vec3.atCenterOf(beside), Direction.UP, beside, false));
        });
    }

    @GameTest(template = "empty")
    public static void aNightAwakeTrainsInsomnia(GameTestHelper helper) {
        var level = helper.getLevel();
        gains(helper, "nk_awake", skill("insomnia"), 1, p -> {
            long was = level.getDayTime();
            try {
                var here = p.blockPosition();
                helper.assertTrue(LocalSky.bringNight(level, here), "a night at the test site");
                long night = LocalSky.localDayAt(level, here);
                long midnight = LocalSky.solarTickOfDayAt(level, here);
                helper.assertTrue(midnight >= 17000 && midnight < 19000, "local midnight was " + midnight);
                NicheTicks.second(p);
                level.setDayTime(level.getDayTime() + LocalSky.ticksToMorningAt(level, here) + 100);
                helper.assertTrue(LocalSky.localDayAt(level, here) == night + 1, "next local dawn");
                NicheTicks.second(p);
            } finally {
                level.setDayTime(was);
            }
        });
    }

    @GameTest(template = "empty")
    public static void sneezingTrainsAllergies(GameTestHelper helper) {
        gains(helper, "nk_sneeze", skill("allergies"), 1, NicheTicks::sneeze);
    }

    @GameTest(template = "empty")
    public static void chattingWithSomeoneTrainsGossip(GameTestHelper helper) {
        Cow neighbour = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        gains(helper, "nk_gossip", skill("gossip"), 1, p ->
                Talk.open(p, neighbour, Component.literal("Did you hear?"), List.of()));
    }

    @GameTest(template = "empty")
    public static void aNewRecordStockpileTrainsHoarding(GameTestHelper helper) {
        gains(helper, "nk_hoard", skill("hoarding"), 1, p ->
                HomeCollections.hoard(p, Map.of(ResourceLocation.withDefaultNamespace("cobblestone"), 300L)));
    }

    @GameTest(template = "empty")
    public static void aNewThingInAFrameTrainsCurating(GameTestHelper helper) {
        BlockPos wall = new BlockPos(1, 2, 1);
        helper.setBlock(wall, Blocks.STONE);
        BlockPos face = helper.absolutePos(wall).north();
        ItemFrame frame = new ItemFrame(helper.getLevel(), face, Direction.NORTH);
        frame.setItem(new ItemStack(Items.DIAMOND), false);
        helper.getLevel().addFreshEntity(frame);
        gains(helper, "nk_curate", skill("curating"), 1, p ->
                HomeCollections.curate(p, helper.getLevel(), new AABB(face).inflate(2)));
    }

    /** #1008: a display block's item counts, read through its saved data (a lectern stands in for a pedestal). */
    @GameTest(template = "empty")
    public static void aThingOnADisplayTrainsCurating(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, Blocks.LECTERN);
        if (helper.getBlockEntity(at) instanceof LecternBlockEntity lectern) lectern.setBook(new ItemStack(Items.WRITABLE_BOOK));
        gains(helper, "nk_curate_display", skill("curating"), 1, p -> HomeCollections.curate(p, helper.getLevel(),
                new AABB(helper.absolutePos(at)).inflate(2), state -> state.is(Blocks.LECTERN)));
    }

    /** #1008: a creature kept in a display (a jar's bug, a tank's fish) counts; a hive's bee stands in. */
    @GameTest(template = "empty")
    public static void aCreatureKeptOnShowTrainsCurating(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, Blocks.BEEHIVE);
        if (helper.getBlockEntity(at) instanceof BeehiveBlockEntity hive) hive.storeBee(BeehiveBlockEntity.Occupant.create(0));
        gains(helper, "nk_curate_creature", skill("curating"), 1, p -> HomeCollections.curate(p, helper.getLevel(),
                new AABB(helper.absolutePos(at)).inflate(2), state -> state.is(Blocks.BEEHIVE)));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHitInAPumpkinHelmTrainsImprovisedArmour(GameTestHelper helper) {
        Zombie z = foe(helper);
        gains(helper, "nk_junk", skill("improvised_armour"), HURTABLE, p -> {
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
            p.hurt(p.damageSources().mobAttack(z), 1);
        });
    }

    @GameTest(template = "empty")
    public static void aSkullAmongCalmHostilesIsADisguise(GameTestHelper helper) {
        // The foe stands a block past the template, maybe in a chunk not yet loaded, where queries miss it (#1089).
        Arena.whenLoaded(helper, BlockPos.ZERO, new BlockPos(3, 3, 2), () -> {
            Zombie z = foe(helper);
            ServerPlayer p = MockPlayers.join(helper, "nk_disguise");
            p.moveTo(z.getX() + 2, z.getY(), z.getZ());
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.ZOMBIE_HEAD));
            boolean calm = NicheTicks.disguised(p);
            z.setTarget(p);
            boolean spotted = NicheTicks.disguised(p);
            MockPlayers.leave(p);
            if (!calm || spotted) helper.fail("disguised: calm " + calm + ", spotted " + spotted);
            else helper.succeed();
        });
    }

    // ---- #1008 follow-ups: Property (#3016) -----------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void aTenantInABedYouBuiltTrainsProperty(GameTestHelper helper) {
        BlockPos foot = new BlockPos(1, 2, 1);
        net.minecraft.world.level.block.state.BlockState bed = Blocks.RED_BED.defaultBlockState()
                .setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.EAST);
        helper.setBlock(foot, bed);
        helper.setBlock(foot.east(), bed.setValue(net.minecraft.world.level.block.BedBlock.PART,
                net.minecraft.world.level.block.state.properties.BedPart.HEAD));
        Cow tenant = helper.spawn(EntityType.COW, new BlockPos(2, 2, 2));
        gains(helper, "nk_property", skill("property"), 1, p -> {
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent(
                    net.neoforged.neoforge.common.util.BlockSnapshot.create(helper.getLevel().dimension(), helper.getLevel(),
                            helper.absolutePos(foot)), Blocks.STONE.defaultBlockState(), p));
            BedBuilders.movedIn(helper.getLevel(), helper.absolutePos(foot.east()), tenant);
        });
    }

    // ---- #1008 follow-ups: Tidying's sort stud and Cybernetics per use (#3017) -------------------------------------

    @GameTest(template = "empty")
    public static void theSortStudTrainsTidying(GameTestHelper helper) {
        gains(helper, "nk_sort", skill("tidying"), 1, p -> {
            // out of order in every row, so whichever rows are open have something to put right
            for (int row = 9; row < 36; row += 9) {
                p.getInventory().setItem(row, new ItemStack(Items.STONE));
                p.getInventory().setItem(row + 1, new ItemStack(Items.DIRT));
            }
            com.cybersicilian.exile_core.inventory.InventorySort.ownRows(p);
        });
    }

    @GameTest(template = "empty")
    public static void usingAnImplantTrainsCybernetics(GameTestHelper helper) {
        gains(helper, "nk_implant", skill("cybernetics"), 1, p -> {
            com.cybersicilian.exile_core.implant.Implants.used(p);
            com.cybersicilian.exile_core.implant.Implants.settleUses(p);
        });
    }
}
