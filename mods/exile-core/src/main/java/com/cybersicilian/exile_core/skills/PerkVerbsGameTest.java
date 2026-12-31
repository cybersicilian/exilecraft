package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.body.BodyTemperature;
import com.cybersicilian.exile_core.chemistry.ChemistryFieldPerks;
import com.cybersicilian.exile_core.gametest.Arena;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * One verb from each class built for #3461 (#3546), played by a joined player against one without the perk: Blow on It
 * ({@link HandVerbPerks}), Sand Bucket ({@link ChemistryFieldPerks}), Signal Fire ({@link FieldcraftPerks}), Knee
 * Halter ({@link HandlerPerks}), Course by Course ({@link BuilderPerks}), Set Your Feet ({@link StancePerks} through
 * {@link Stance}) and Dark Eyes ({@link WeatherAndSensePerks}); and from {@link RoughLivingPerks}, Sleep Rough, Stamp Your
 * Feet and Huddle. Run alone with {@code EXILE_GAMETEST_BATCHES=perk_verbs}.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PerkVerbsGameTest {
    private PerkVerbsGameTest() {}

    private static ServerPlayer player(GameTestHelper h, String name, BlockPos at, String skill, String... perks) {
        return MockPlayers.trained(MockPlayers.join(h, name), h.absolutePos(at), Skill.byId(skill).orElseThrow(), 30, perks);
    }

    /** Posts a use of what {@code p} holds on {@code rel}'s top face, as a right click does. */
    private static void use(GameTestHelper h, ServerPlayer p, BlockPos rel, ItemStack held, boolean crouched) {
        BlockPos at = h.absolutePos(rel);
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        p.setShiftKeyDown(crouched);
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, at,
                new BlockHitResult(at.getCenter(), Direction.UP, at, false)));
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void lightFingersRespectsBothLocks(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        ServerPlayer p = player(h, "quiet_chest", new BlockPos(2, 1, 3), "trapfinding", SensePerks.LIGHT_FINGERS);
        MockPlayers.check(h, List.of(p), () -> {
            var level = h.getLevel();
            var left = Blocks.TRAPPED_CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH)
                    .setValue(ChestBlock.TYPE, ChestType.LEFT);
            BlockPos a = h.absolutePos(at), b = a.relative(ChestBlock.getConnectedDirection(left));
            level.setBlock(a, left, 2);
            level.setBlock(b, left.setValue(ChestBlock.TYPE, ChestType.RIGHT), 2);
            var other = level.getBlockEntity(b);
            if (other == null) return "missing second chest";
            CompoundTag lock = new CompoundTag();
            lock.putString("Lock", "test key");
            other.loadCustomOnly(lock, level.registryAccess());
            use(h, p, at, ItemStack.EMPTY, false);
            if (p.containerMenu != p.inventoryMenu) return "Light Fingers bypassed the other lock";
            other.loadCustomOnly(new CompoundTag(), level.registryAccess());
            use(h, p, at, ItemStack.EMPTY, false);
            if (!(p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu menu)
                    || menu.getRowCount() != 6) return "unlocked double chest did not open";
            if (level.hasNeighborSignal(a.below()) || level.hasNeighborSignal(b.below())) return "chest signalled";
            p.closeContainer();
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void stickPressesWithoutBreakingPlate(GameTestHelper h) {
        var rel=new BlockPos(1,1,1);
        var p=player(h,"pole_user",new BlockPos(3,1,3),"trapfinding",OddJobsWaveTenPerks.TEN_FOOT_POLE);
        MockPlayers.check(h,List.of(p),() -> {
            var at=h.absolutePos(rel);
            var level=h.getLevel();
            level.setBlockAndUpdate(at.below(),Blocks.STONE.defaultBlockState());
            if (!TrapSurvey.safe(level,at)) return "clear floor not safe";
            level.setBlockAndUpdate(at,Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
            if (TrapSurvey.safe(level,at)) return "trap marked safe";
            use(h,p,rel,new ItemStack(Items.BONE),false);
            if (level.hasNeighborSignal(at.below())) return "a bone triggered the pole perk";
            use(h,p,rel,new ItemStack(Items.STICK),false);
            if (!level.getBlockState(at).is(Blocks.STONE_PRESSURE_PLATE)
                    || !level.hasNeighborSignal(at.below())) return "the plate was broken or did not power its support";
            level.getBlockState(at).tick(level,at,level.random);
            return level.hasNeighborSignal(at.below()) ? "empty plate stayed powered" : null;
        });
    }

    private static BlockState campfire(boolean lit) {
        return Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, lit);
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void aWalkerAvoidsContactWithoutCuringAnOldBurn(GameTestHelper h) {
        var plain = player(h,"walk_plain",new BlockPos(1,1,3),"firemaking");
        var walker = player(h,"walk_fire",new BlockPos(3,1,3),"firemaking",FirePerks.FIRE_WALK);
        MockPlayers.check(h,List.of(plain,walker),() -> {
            var level = h.getLevel();
            var pos = h.absolutePos(new BlockPos(2,1,2));
            var flame = Blocks.FIRE.defaultBlockState();
            plain.setRemainingFireTicks(-1);
            walker.setRemainingFireTicks(-1);
            flame.entityInside(level,pos,plain);
            flame.entityInside(level,pos,walker);
            if (!plain.isOnFire() || walker.getRemainingFireTicks()!=-1) return "Fire contact did not distinguish the walker";
            walker.setRemainingFireTicks(40);
            flame.entityInside(level,pos,walker);
            if (walker.getRemainingFireTicks()!=40) return "Fire Walk changed a pre-existing burn";
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void hotHandsRecoversOneRealServing(GameTestHelper h) {
        var plain = player(h,"lift_plain",new BlockPos(1,1,3),"emberskin");
        var cook = player(h,"lift_cook",new BlockPos(3,1,3),"emberskin",FirePerks.HOT_HANDS);
        var at = new BlockPos(2,1,2);
        MockPlayers.check(h,List.of(plain,cook),() -> {
            h.setBlock(at,campfire(true));
            var pos = h.absolutePos(at);
            if (!(h.getLevel().getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.CampfireBlockEntity fire))
                return "Missing hearth";
            var meal = new ItemStack(Items.SALMON);
            meal.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Catch"));
            var expected = meal.copy();
            var items = fire.getItems();
            items.set(1,meal);
            items.set(3,new ItemStack(Items.BEEF));
            use(h,plain,at,ItemStack.EMPTY,false);
            if (!plain.getMainHandItem().isEmpty() || !ItemStack.matches(expected,items.get(1))) return "Untrained lift";
            use(h,cook,at,ItemStack.EMPTY,false);
            if (!ItemStack.matches(expected,cook.getMainHandItem()) || !items.get(1).isEmpty()) return "Lost or duplicated dinner";
            if (FirePerks.lift(cook,pos) || !items.get(3).is(Items.BEEF) || !CampfireBlock.isLitCampfire(h.getBlockState(at)))
                return "Changed second slot, occupied hand or heat";
            items.set(3,ItemStack.EMPTY);
            cook.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            use(h,cook,at,ItemStack.EMPTY,false);
            if (!cook.getMainHandItem().isEmpty() || cook.getInventory().countItem(Items.CHARCOAL)!=0)
                return "An empty fire yielded free goods";
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void blowOnItRelightsADeadCampfire(GameTestHelper h) {
        ServerPlayer plain = player(h, "blow_plain", new BlockPos(1, 1, 3), "emberskin");
        ServerPlayer sharp = player(h, "blow_sharp", new BlockPos(3, 1, 3), "emberskin", HandVerbPerks.BLOW_ON_IT);
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(3, 1, 1);
        h.setBlock(a, campfire(false));
        h.setBlock(b, campfire(false));
        MockPlayers.check(h, List.of(plain, sharp), () -> {
            use(h, plain, a, ItemStack.EMPTY, true);
            use(h, sharp, b, ItemStack.EMPTY, true);
            if (h.getBlockState(a).getValue(CampfireBlock.LIT)) return "a bare hand lit a campfire without Blow on It";
            if (!h.getBlockState(b).getValue(CampfireBlock.LIT)) return "Blow on It did not bring the campfire back";
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void sandBucketPutsOutACampfire(GameTestHelper h) {
        ServerPlayer plain = player(h, "sand_plain", new BlockPos(1, 1, 3), "chemistry");
        ServerPlayer sharp = player(h, "sand_sharp", new BlockPos(3, 1, 3), "chemistry", ChemistryFieldPerks.SAND_BUCKET);
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(3, 1, 1);
        h.setBlock(a, campfire(true));
        h.setBlock(b, campfire(true));
        MockPlayers.check(h, List.of(plain, sharp), () -> {
            use(h, plain, a, new ItemStack(Items.SAND, 4), false);
            ItemStack sand = new ItemStack(Items.SAND, 4);
            use(h, sharp, b, sand, false);
            if (!h.getBlockState(a).getValue(CampfireBlock.LIT)) return "sand put a fire out without Sand Bucket";
            if (h.getBlockState(b).getValue(CampfireBlock.LIT)) return "Sand Bucket left the campfire burning";
            if (sand.getCount() != 3) return "Sand Bucket spent " + (4 - sand.getCount()) + " sand, not one";
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void signalFireSendsTheSmokeHigh(GameTestHelper h) {
        ServerPlayer plain = player(h, "signal_plain", new BlockPos(1, 1, 3), "survivor");
        ServerPlayer sharp = player(h, "signal_sharp", new BlockPos(3, 1, 3), "survivor", FieldcraftPerks.SIGNAL_FIRE);
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(3, 1, 1);
        h.setBlock(a, campfire(true));
        h.setBlock(b, campfire(true));
        MockPlayers.check(h, List.of(plain, sharp), () -> {
            use(h, plain, a, new ItemStack(Items.OAK_LEAVES), false);
            use(h, sharp, b, new ItemStack(Items.OAK_LEAVES), false);
            if (h.getBlockState(a).getValue(CampfireBlock.SIGNAL_FIRE)) return "leaves made a signal fire without the perk";
            if (!h.getBlockState(b).getValue(CampfireBlock.SIGNAL_FIRE)) return "Signal Fire did not raise the smoke";
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void kneeHalterTiesAnAnimalWhereItStands(GameTestHelper h) {
        ServerPlayer plain = player(h, "halter_plain", new BlockPos(1, 1, 3), "husbandry");
        ServerPlayer sharp = player(h, "halter_sharp", new BlockPos(3, 1, 3), "husbandry", HandlerPerks.KNEE_HALTER);
        Cow loose = h.spawn(EntityType.COW, new BlockPos(1, 1, 1)), tied = h.spawn(EntityType.COW, new BlockPos(3, 1, 1));
        MockPlayers.check(h, List.of(plain, sharp), () -> {
            for (ServerPlayer p : List.of(plain, sharp)) {
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STRING));
                NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, p == plain ? loose : tied));
            }
            if (Tether.pinned(loose, HandlerPerks.HALTER)) return "string tied a cow without Knee Halter";
            if (!Tether.pinned(tied, HandlerPerks.HALTER)) return "Knee Halter did not tie the cow";
            if (!sharp.getMainHandItem().isEmpty()) return "the halter cord was not used up";
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void courseByCourseLaysTheNextCourse(GameTestHelper h) {
        ServerPlayer plain = player(h, "course_plain", new BlockPos(1, 1, 4), "architect");
        ServerPlayer sharp = player(h, "course_sharp", new BlockPos(3, 1, 4), "architect", BuilderPerks.COURSE_BY_COURSE);
        Arena.open(h, new BlockPos(0, 2, 0), new BlockPos(4, 2, 4));   // the runner's barrier roof sits on the course's row
        for (int x = 1; x <= 3; x++) {
            h.setBlock(new BlockPos(x, 1, 1), Blocks.COBBLESTONE);
            h.setBlock(new BlockPos(x, 1, 3), Blocks.COBBLESTONE);
        }
        MockPlayers.check(h, List.of(plain, sharp), () -> {
            use(h, plain, new BlockPos(2, 1, 1), new ItemStack(Items.COBBLESTONE, 8), true);
            ItemStack stack = new ItemStack(Items.COBBLESTONE, 8);
            use(h, sharp, new BlockPos(2, 1, 3), stack, true);
            for (int x = 1; x <= 3; x++) {
                if (!h.getBlockState(new BlockPos(x, 2, 1)).isAir()) return "a course was laid without the perk at x=" + x;
                if (!h.getBlockState(new BlockPos(x, 2, 3)).is(Blocks.COBBLESTONE)) return "Course by Course missed x=" + x;
            }
            if (stack.getCount() != 5) return "Course by Course took " + (8 - stack.getCount()) + " blocks for a course of three";
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void setYourFeetHoldsAgainstAKnock(GameTestHelper h) {
        ServerPlayer plain = player(h, "feet_plain", new BlockPos(1, 1, 1), "resilience");
        ServerPlayer sharp = player(h, "feet_sharp", new BlockPos(3, 1, 1), "resilience", StancePerks.SET_YOUR_FEET);
        MockPlayers.check(h, List.of(plain, sharp), () -> {
            for (ServerPlayer p : List.of(plain, sharp)) {
                p.setShiftKeyDown(true);
                NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(p));   // Stance sees the crouch begin this tick
                p.setDeltaMovement(Vec3.ZERO);
                p.knockback(1.0, 1.0, 0.0);
            }
            if (plain.getDeltaMovement().horizontalDistanceSqr() == 0) return "a crouch alone held against the knock";
            if (sharp.getDeltaMovement().horizontalDistanceSqr() != 0) return "Set Your Feet did not hold: " + sharp.getDeltaMovement();
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs", timeoutTicks = 100)
    public static void darkEyesOpenInTheDark(GameTestHelper h) {
        for (BlockPos rel : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(4, 5, 4))) {
            boolean inside = rel.getX() > 0 && rel.getX() < 4 && rel.getZ() > 0 && rel.getZ() < 4 && rel.getY() > 1 && rel.getY() < 5;
            h.setBlock(rel.immutable(), inside ? Blocks.AIR : Blocks.STONE);
        }
        ServerPlayer sharp = player(h, "dark_eyes", new BlockPos(2, 2, 2), "vampire", WeatherAndSensePerks.DARK_EYES);
        h.runAfterDelay(30, () -> {   // the light engine settles the closed box first
            String wrong = null;
            try {
                sharp.moveTo(h.absoluteVec(new Vec3(2.5, 2, 2.5)));
                sharp.removeEffect(MobEffects.NIGHT_VISION);
                sharp.tickCount = 0;
                NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(sharp));
                if (!sharp.hasEffect(MobEffects.NIGHT_VISION)) {
                    wrong = "Dark Eyes did not open in a closed stone box (light "
                            + h.getLevel().getMaxLocalRawBrightness(sharp.blockPosition().above()) + ")";
                }
            } finally {
                MockPlayers.leave(sharp);
            }
            if (wrong != null) h.fail(wrong);
            else h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void sleepRoughLiesDownOnBareGround(GameTestHelper h) {
        ServerPlayer plain = player(h, "rough_plain", new BlockPos(1, 1, 3), "survivor");
        ServerPlayer sharp = player(h, "rough_sharp", new BlockPos(3, 1, 3), "survivor", RoughLivingPerks.SLEEP_ROUGH);
        Arena.open(h, new BlockPos(0, 1, 0), new BlockPos(4, 3, 4));
        BlockPos a = new BlockPos(1, 0, 1), b = new BlockPos(3, 0, 1);
        h.setBlock(a, Blocks.DIRT);
        h.setBlock(b, Blocks.DIRT);
        long day = h.getLevel().getDayTime();
        h.getLevel().setDayTime(18_000);   // midnight
        MockPlayers.check(h, List.of(plain, sharp), () -> {
            try {
                h.getLevel().updateSkyBrightness();   // the clock was moved mid-tick
                use(h, plain, a, ItemStack.EMPTY, true);
                use(h, sharp, b, ItemStack.EMPTY, true);
                if (plain.isSleeping()) return "a bare hand on the ground lay down without Sleep Rough";
                if (!sharp.isSleeping()) return "Sleep Rough did not lie down on the dirt";
                if (!EventHooks.canEntityContinueSleeping(sharp, Player.BedSleepingProblem.OTHER_PROBLEM)) {
                    return "a rough sleeper is woken for having no bed";
                }
                if (EventHooks.canEntityContinueSleeping(sharp, Player.BedSleepingProblem.NOT_POSSIBLE_NOW)) {
                    return "a rough sleeper sleeps on through the day";
                }
                sharp.stopSleeping();
                return null;
            } finally {
                h.getLevel().setDayTime(day);
            }
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void stampYourFeetWarmsFromInside(GameTestHelper h) {
        ServerPlayer plain = player(h, "stamp_plain", new BlockPos(1, 1, 1), "shivering");
        ServerPlayer sharp = player(h, "stamp_sharp", new BlockPos(3, 1, 1), "shivering", RoughLivingPerks.STAMP_YOUR_FEET);
        MockPlayers.check(h, List.of(plain, sharp), () -> {
            for (ServerPlayer p : List.of(plain, sharp)) {
                for (int i = 0; i < RoughLivingPerks.STAMPS; i++) NeoForge.EVENT_BUS.post(new LivingEvent.LivingJumpEvent(p));
            }
            if (BodyTemperature.warmedInside(plain)) return "three jumps warmed a player without Stamp Your Feet";
            if (!BodyTemperature.warmedInside(sharp)) return "Stamp Your Feet did not warm after three jumps in place";
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void huddleWarmsBothPlayers(GameTestHelper h) {
        ServerPlayer sharp = player(h, "huddle_sharp", new BlockPos(1, 1, 1), "shivering", RoughLivingPerks.HUDDLE);
        ServerPlayer ally = player(h, "huddle_ally", new BlockPos(1, 1, 2), "shivering");
        MockPlayers.check(h, List.of(sharp, ally), () -> {
            sharp.tickCount = 0;
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(sharp));
            if (!BodyTemperature.warmedInside(sharp)) return "Huddle did not warm the huddler";
            if (!BodyTemperature.warmedInside(ally)) return "Huddle did not warm the ally beside them";
            return null;
        });
    }
}
