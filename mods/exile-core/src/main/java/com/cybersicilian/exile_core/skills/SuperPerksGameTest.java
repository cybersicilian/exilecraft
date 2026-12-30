package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.SuperskillsGameTest.with;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.storage.StockpileData;
import com.cybersicilian.exile_core.storage.StockpileService;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.cybersicilian.exile_core.skills.superskill.WorkPerks;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The superskill perks #1761 left for a client, each one played out on a server: what it changes, and what it leaves
 * alone. Builder's Reach, Taken Down Whole and Built to Last (a home, a reach) stay for a client look.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SuperPerksGameTest {
    private SuperPerksGameTest() {}

    // ---- Magic --------------------------------------------------------------------------------------------------

    /** Backlash, Unbind and Steal Blessing, with whichever spell damage the run's magic mods bring (none: nothing to test). */
    @GameTest(template = "empty")
    public static void spellsCutBothWays(GameTestHelper helper) {
        with(helper, "su_spell", "magic.backlash", (p, data) -> {
            var spells = helper.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getTag(SkillEffects.SPELLS);
            var spell = spells.flatMap(t -> t.stream().findFirst()).orElse(null);
            if (spell == null) return null;
            stand(helper, p, 2, 2);
            Zombie z = mob(helper, EntityType.ZOMBIE, 2, 5);
            p.hurt(new DamageSource(spell, z), 2);
            if (z.getHealth() >= z.getMaxHealth()) return "a spell on them didn't lash back";
            data.progress().restorePerk("magic.unbind");
            data.progress().restorePerk("magic.steal_blessing");
            z.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 400));
            z.invulnerableTime = 0;
            z.hurt(new DamageSource(spell, p), 1);
            if (z.hasEffect(MobEffects.MOVEMENT_SPEED)) return "the spell stripped nothing";
            return p.hasEffect(MobEffects.MOVEMENT_SPEED) ? null : "the blessing wasn't stolen";
        });
    }

    // ---- Naturalist ---------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void itsOwnFoodMendsABeast(GameTestHelper helper) {
        with(helper, "su_mend", "naturalist.mend_beast", (p, data) -> {
            Cow cow = mob(helper, EntityType.COW, 3, 3);
            cow.setHealth(2);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            interact(p, cow);
            if (cow.getHealth() > 2) return "a stick mended it";
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT, 2));
            interact(p, cow);
            return cow.getHealth() == cow.getMaxHealth() && p.getMainHandItem().getCount() == 1 ? null
                    : "wheat left it at " + cow.getHealth() + " with " + p.getMainHandItem().getCount() + " wheat";
        });
    }

    @GameTest(template = "empty")
    public static void theBeastsRiseUp(GameTestHelper helper) {
        with(helper, "su_rise", "naturalist.rise_up", (p, data) -> {
            stand(helper, p, 2, 2);
            Wolf wolf = mob(helper, EntityType.WOLF, 4, 2);
            Zombie z = mob(helper, EntityType.ZOMBIE, 2, 5);
            if (!p.hurt(p.damageSources().mobAttack(z), 1)) return "the blow never landed";
            return wolf.getTarget() == z ? null : "the wolf didn't turn on it";
        });
    }

    // ---- Wayfarer -----------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void travellersPassUnseen(GameTestHelper helper) {
        with(helper, "su_road", "wayfarer.safe_passage", (p, data) -> {
            stand(helper, p, 2, 2);
            ServerPlayer walker = companion(helper, "su_road_b", 5, 2);
            Boat boat = helper.spawn(EntityType.BOAT, new BlockPos(2, 2, 2));
            Zombie far = mob(helper, EntityType.ZOMBIE, 2, 21), near = mob(helper, EntityType.ZOMBIE, 2, 8);
            try {
                if (!targets(far, p)) return "a far foe lost them on foot";
                p.startRiding(boat, true);
                if (targets(far, p)) return "a far foe saw them sail";
                if (!targets(near, p)) return "a near foe lost them";
                if (!targets(far, walker)) return "Safe Passage covered a companion";
                data.progress().restorePerk("wayfarer.fellow_travellers");
                return targets(far, walker) ? "Fellow Travellers didn't cover the walker" : null;
            } finally {
                p.stopRiding();
                MockPlayers.leave(walker);
            }
        });
    }

    // ---- Survivor -----------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void leftForDead(GameTestHelper helper) {
        with(helper, "su_dead", "survivor.left_for_dead", (p, data) -> {
            stand(helper, p, 2, 2);
            Zombie z = mob(helper, EntityType.ZOMBIE, 2, 5);
            z.setTarget(p);
            p.setHealth(3);
            p.hurt(p.damageSources().mobAttack(z), 0.5F);
            if (z.getTarget() == null) return "lost them standing";
            p.setShiftKeyDown(true);
            p.setHealth(p.getMaxHealth() / 4 + 0.25F);
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(z), 0.5F);
            if (z.getTarget() != null) return "sneaking at the last, still seen";
            return targets(z, p) ? "it took them straight back up" : null;
        });
    }

    // ---- Artisan ------------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void absorbedAtTheBench(GameTestHelper helper) {
        with(helper, "su_bench", "artisan.absorbed", (p, data) -> {
            stand(helper, p, 2, 2);
            Zombie far = mob(helper, EntityType.ZOMBIE, 2, 9), near = mob(helper, EntityType.ZOMBIE, 2, 4);
            if (!targets(far, p)) return "unseen with no bench open";
            far.setTarget(null);
            p.containerMenu = new CraftingMenu(1, p.getInventory());
            try {
                if (targets(far, p)) return "a foe 7 blocks off saw them at the bench";
                return targets(near, p) ? null : "a foe 2 blocks off missed them";
            } finally {
                p.containerMenu = p.inventoryMenu;
            }
        });
    }

    @GameTest(template = "empty")
    public static void inTheSwingTheWorkshopQuickens(GameTestHelper helper) {
        with(helper, "su_swing", "artisan.in_the_swing", (p, data) -> {
            data.progress().restorePerk("artisan.full_workshop");
            stand(helper, p, 2, 2);
            ServerPlayer mate = companion(helper, "su_swing_b", 5, 2);
            try {
                for (int i = 0; i < 4; i++) ExileXp.award(p, Skill.require("smithing"), 50);
                if (p.hasEffect(MobEffects.DIG_SPEED)) return "four makes gave Haste";
                ExileXp.award(p, Skill.require("smithing"), 50);
                if (!p.hasEffect(MobEffects.DIG_SPEED)) return "five makes gave no Haste";
                return mate.hasEffect(MobEffects.DIG_SPEED) ? null : "the workshop wasn't quickened";
            } finally {
                MockPlayers.leave(mate);
            }
        });
    }

    // ---- Industrialist ------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void straightInTheBin(GameTestHelper helper) {
        with(helper, "su_bin", "industrialist.straight_in_the_bin", (p, data) -> {
            BlockPos bin = new BlockPos(3, 2, 3);
            helper.setBlock(bin, Blocks.CHEST);
            Vec3 top = Vec3.atBottomCenterOf(helper.absolutePos(bin)).add(0, 0.95, 0);
            p.moveTo(top.x, top.y, top.z);
            p.move(MoverType.SELF, new Vec3(0, -0.2, 0));   // steps onto the lid, as in play: it stands on the chest
            // Flint from gravel, not dirt: a chest is items-only and refuses placeable blocks from item handlers
            // (StorageRules, ChestItemsOnlyMixin, 51ef3102), so dug dirt never goes in one.
            BlockPos broken = helper.absolutePos(new BlockPos(5, 2, 5));
            List<ItemEntity> drops = new ArrayList<>(List.of(new ItemEntity(helper.getLevel(), broken.getX(), broken.getY(), broken.getZ(), new ItemStack(Items.FLINT, 3))));
            NeoForge.EVENT_BUS.post(new BlockDropsEvent(helper.getLevel(), broken, Blocks.GRAVEL.defaultBlockState(), null, drops, p, ItemStack.EMPTY));
            int in = ((Container) helper.getBlockEntity(bin)).countItem(Items.FLINT);
            if (in == 3 && drops.isEmpty()) return null;
            var handler = helper.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, p.getOnPos(), net.minecraft.core.Direction.UP);
            return in + " flint in the bin, " + drops.size() + " drops left, standing on " + p.getOnPos().subtract(helper.absolutePos(BlockPos.ZERO))
                    + (handler == null ? ", no item handler there" : ", item handler of " + handler.getSlots() + " slots")
                    + (ExileSkills.has(p, "industrialist.straight_in_the_bin") ? "" : ", perk not held");
        });
    }

    /**
     * Straight in the Bin's blocks (#2538): dug dirt, which a chest refuses (items-only), piles in the stockpile the
     * player stands in, and none is left on the ground.
     */
    @GameTest(template = "empty")
    public static void straightInTheBinPilesBlocks(GameTestHelper helper) {
        with(helper, "su_bin_pile", "industrialist.straight_in_the_bin", (p, data) -> {
            ServerLevel level = helper.getLevel();
            BlockPos lo = helper.absolutePos(new BlockPos(2, 2, 2)), hi = helper.absolutePos(new BlockPos(4, 2, 4));
            BlockPos controller = helper.absolutePos(new BlockPos(0, 2, 0));
            StockpileData piles = StockpileData.get(level);
            piles.addFixed(controller, lo.getX(), lo.getZ(), hi.getX(), hi.getZ(), lo.getY(), 2, 8);
            try {
                stand(helper, p, 3, 3);
                BlockPos broken = helper.absolutePos(new BlockPos(6, 2, 6));
                List<ItemEntity> drops = new ArrayList<>(List.of(new ItemEntity(level, broken.getX(), broken.getY(), broken.getZ(), new ItemStack(Items.DIRT, 4))));
                NeoForge.EVENT_BUS.post(new BlockDropsEvent(level, broken, Blocks.DIRT.defaultBlockState(), null, drops, p, ItemStack.EMPTY));
                long piled = StockpileService.INSTANCE.contents(level, lo, hi.above()).getOrDefault(BuiltInRegistries.ITEM.getKey(Items.DIRT), 0L);
                if (piled == 4 && drops.isEmpty()) return null;
                return piled + " dirt piled, " + drops.size() + " drops left, in a stockpile: " + (piles.containing(p.blockPosition()) != null);
            } finally {
                piles.removeByStake(controller);
            }
        });
    }

    @GameTest(template = "empty")
    public static void aControlledBlast(GameTestHelper helper) {
        with(helper, "su_blast", "industrialist.controlled_blast", (p, data) -> {
            stand(helper, p, 3, 14);
            BlockPos chest = new BlockPos(3, 2, 3), dirt = new BlockPos(4, 2, 4);
            helper.setBlock(chest, Blocks.CHEST);
            ((Container) helper.getBlockEntity(chest)).setItem(0, new ItemStack(Items.DIAMOND));
            helper.setBlock(dirt, Blocks.DIRT);
            Vec3 at = helper.absoluteVec(new Vec3(3.5, 2.5, 4.5));
            ItemEntity goods = new ItemEntity(helper.getLevel(), at.x, at.y, at.z + 1, new ItemStack(Items.IRON_INGOT));
            helper.getLevel().addFreshEntity(goods);
            helper.getLevel().explode(null, at.x, at.y, at.z, 2, Level.ExplosionInteraction.TNT);
            if (!helper.getBlockState(chest).is(Blocks.CHEST)) return "the blast broke the chest";
            if (!goods.isAlive()) return "the blast took the goods on the ground";
            return helper.getBlockState(dirt).isAir() ? null : "the blast broke nothing at all";
        });
    }

    // ---- Collector ----------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void anEyeForTheNew(GameTestHelper helper) {
        with(helper, "su_eye", "collector.eye_for_it", (p, data) -> {
            stand(helper, p, 2, 2);
            CollectionBook.recordFind(p, new ItemStack(Items.STICK));
            ItemEntity known = drop(helper, Items.STICK), fresh = drop(helper, Items.DIAMOND);
            var lit = WorkPerks.newFinds(p);
            if (lit.contains(known) || !lit.contains(fresh)) return "wrong discoveries";
            if (fresh.hasGlowingTag()) return "private find glows for everyone";
            CollectionBook.recordFind(p, fresh.getItem());
            return WorkPerks.newFinds(p).contains(fresh) ? "a trade failed to retire the glow" : null;
        });
    }

    @GameTest(template = "empty")
    public static void handledWithCare(GameTestHelper helper) {
        with(helper, "su_care", "collector.handle_with_care", (p, data) -> {
            ItemEntity d = p.drop(new ItemStack(Items.DIRT), true);
            if (d == null || d.lifespan != 72_000) return "a drop's life is " + (d == null ? "nothing" : d.lifespan);
            if (d.hurt(helper.getLevel().damageSources().explosion(null, null), 10) || d.hurt(helper.getLevel().damageSources().lava(), 4)) {
                return "a blast or lava touched it";
            }
            return d.isAlive() ? null : "it's gone";
        });
    }

    // ---- Scholar ------------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void aFoeSightedMissesOnce(GameTestHelper helper) {
        with(helper, "su_known", "scholar.known_quantity", (p, data) -> {
            data.progress().restorePerk("scholar.word_of_warning");
            stand(helper, p, 2, 2);
            ServerPlayer mate = companion(helper, "su_known_b", 5, 2);
            Zombie z = mob(helper, EntityType.ZOMBIE, 2, 8);
            try {
                if (!p.hurt(p.damageSources().mobAttack(z), 1)) return "an unsighted foe missed";
                p.invulnerableTime = 0;
                sight(p, z);
                if (p.hurt(p.damageSources().mobAttack(z), 1)) return "the sighted foe's blow landed";
                p.invulnerableTime = 0;
                if (!p.hurt(p.damageSources().mobAttack(z), 1)) return "it missed twice";
                return mate.hurt(mate.damageSources().mobAttack(z), 1) ? "no word of warning reached a companion" : null;
            } finally {
                MockPlayers.leave(mate);
            }
        });
    }

    // room7, not empty: the spyglass must see the zombie, and past a 1x1x1 test's bounds the next test's barriers stand
    @GameTest(template = "room7")
    public static void aWeakPointSighted(GameTestHelper helper) {
        with(helper, "su_weak", "scholar.weak_point", (p, data) -> {
            stand(helper, p, 2, 1);
            Zombie z = mob(helper, EntityType.ZOMBIE, 2, 5);
            z.getAttribute(Attributes.ARMOR).setBaseValue(20);   // diamond's, counted at once (worn armour waits a tick)
            z.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(8);
            sight(p, z);
            float through = blow(p, z), turned = blow(p, z);
            return turned > 0 && through > 3 * turned ? null : "through the armour " + through + ", then " + turned;
        });
    }

    // ---- Socialite ----------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void catchIt(GameTestHelper helper) {
        with(helper, "su_catch", "socialite.catch", (p, data) -> {
            stand(helper, p, 2, 2);
            ServerPlayer mate = companion(helper, "su_catch_b", 2, 7);
            try {
                p.lookAt(EntityAnchorArgument.Anchor.EYES, mate.getEyePosition());
                if (p.drop(new ItemStack(Items.STICK, 3), true) != null) return "it fell to the ground";
                return mate.getInventory().countItem(Items.STICK) == 3 ? null : "it wasn't caught";
            } finally {
                MockPlayers.leave(mate);
            }
        });
    }

    @GameTest(template = "empty")
    public static void peaceThenCeasefire(GameTestHelper helper) {
        with(helper, "su_peace", "socialite.make_peace", (p, data) -> {
            stand(helper, p, 2, 2);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Wolf one = mob(helper, EntityType.WOLF, 4, 2), two = mob(helper, EntityType.WOLF, 4, 5);
            anger(one, p);
            anger(two, p);
            interact(p, one);
            if (angry(one)) return "an empty hand didn't calm it";
            if (!angry(two)) return "Make Peace calmed its kin";
            data.progress().restorePerk("socialite.ceasefire");
            anger(one, p);
            interact(p, one);
            return angry(one) || angry(two) ? "Ceasefire left one angry" : null;
        });
    }

    // ---- Criminal -----------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void aSoftLatch(GameTestHelper helper) {
        with(helper, "su_latch", "criminal.soft_latch", (p, data) -> {
            if (!heard(p, GameEvent.STEP)) return "their steps went silent";
            return heard(p, GameEvent.BLOCK_OPEN) || heard(p, GameEvent.CONTAINER_CLOSE) ? "a door or lid was heard" : null;
        });
    }

    @GameTest(template = "empty")
    public static void nobodySawAThing(GameTestHelper helper) {
        with(helper, "su_unseen", "criminal.nobody_saw", (p, data) -> {
            stand(helper, p, 2, 2);
            Zombie z = mob(helper, EntityType.ZOMBIE, 2, 8);
            z.setTarget(p);
            ExileXp.award(p, Skill.require("lockpicking"), 50);
            if (z.getTarget() == null) return "a crime standing tall went unseen";
            p.setShiftKeyDown(true);
            ExileXp.award(p, Skill.require("lockpicking"), 50);
            if (z.getTarget() != null) return "a crime done sneaking was seen";
            return targets(z, p) ? "it took them straight back up" : null;
        });
    }

    // ---- helpers ------------------------------------------------------------------------------------------------

    private static void stand(GameTestHelper helper, ServerPlayer p, int x, int z) {
        p.moveTo(helper.absoluteVec(new Vec3(x + 0.5, 2, z + 0.5)));
    }

    private static ServerPlayer companion(GameTestHelper helper, String name, int x, int z) {
        ServerPlayer p = MockPlayers.join(helper, name);
        stand(helper, p, x, z);
        return p;
    }

    private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type, int x, int z) {
        T m = helper.spawn(type, new BlockPos(x, 2, z));
        m.setNoAi(true);
        return m;
    }

    /** Whether {@code m} takes {@code p} up as its target (a truce or a perk may refuse it; a refusal keeps the old one). */
    private static boolean targets(Mob m, LivingEntity p) {
        m.setTarget(null);
        m.setTarget(p);
        return m.getTarget() == p;
    }

    private static void interact(ServerPlayer p, net.minecraft.world.entity.Entity at) {
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, at));
    }

    private static void anger(Wolf w, ServerPlayer at) {
        w.setTarget(at);
        w.setPersistentAngerTarget(at.getUUID());
        w.startPersistentAngerTimer();
    }

    private static boolean angry(Wolf w) { return w.getTarget() != null || w.isAngry(); }

    /** {@code p} raises a spyglass at {@code seen} (the perks look on every tenth tick of the raise). */
    private static void sight(ServerPlayer p, LivingEntity seen) {
        p.lookAt(EntityAnchorArgument.Anchor.EYES, seen.getEyePosition());
        NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Tick(p, new ItemStack(Items.SPYGLASS), 1200));
    }

    /** What a 10-point blow from {@code p} takes off {@code z}. */
    private static float blow(ServerPlayer p, Zombie z) {
        z.setHealth(z.getMaxHealth());
        z.invulnerableTime = 0;
        z.hurt(p.damageSources().playerAttack(p), 10);
        return z.getMaxHealth() - z.getHealth();
    }

    private static ItemEntity drop(GameTestHelper helper, net.minecraft.world.item.Item item) {
        Vec3 at = helper.absoluteVec(new Vec3(3.5, 2.5, 3.5));
        ItemEntity e = new ItemEntity(helper.getLevel(), at.x, at.y, at.z, new ItemStack(item));
        helper.getLevel().addFreshEntity(e);
        return e;
    }

    /** Whether a game event {@code p} sets off reaches anything that listens for vibrations. */
    private static boolean heard(ServerPlayer p, net.minecraft.core.Holder<GameEvent> event) {
        return !NeoForge.EVENT_BUS.post(new VanillaGameEvent(p.level(), event, p.position(), GameEvent.Context.of(p))).isCanceled();
    }
}
