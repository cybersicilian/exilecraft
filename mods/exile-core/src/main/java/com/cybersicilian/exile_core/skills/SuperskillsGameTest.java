package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.SkillTree;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Superskills (docs/progression/superskills.md): every skill nests under one, they train as it does, and their perks act. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SuperskillsGameTest {
    private SuperskillsGameTest() {}

    static final int SUPERSKILLS = 12, NODES = 4, UNLOCKS = 4;
    static final TagKey<DamageType> MACHINERY = TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "machinery"));

    @GameTest(template = "empty")
    public static void everySkillNestsUnderOneSuperskill(GameTestHelper helper) {
        SkillTree tree = SkillTable.tree();
        if (tree.superskills().size() != SUPERSKILLS) { helper.fail("superskills: " + tree.superskills().size()); return; }
        // Bonus skills (Social, Overachiever: levelled false, #2104) feed no level and sit under no superskill.
        List<Skill> tabled = Arrays.stream(Skill.values()).filter(s -> SkillTable.def(s).isPresent() && s.levelled()).toList();
        if (!tree.loose(tabled).isEmpty()) { helper.fail("under no superskill: " + tree.loose(tabled)); return; }
        for (SkillTree.Superskill s : tree.superskills()) {
            var def = SkillTable.def(s.skill()).orElseThrow();
            boolean whole = s.skill().isSuper() && s.groups().size() > 1 && (def.constellation().nodes().size() == NODES || def.constellation().nodes().size() == NODES + 4) // three perks, or seven (ladder.py)
                    && def.unlocks().size() == UNLOCKS && def.bonuses().containsKey(s.skill().id() + ".learning");
            if (!whole) { helper.fail(s.skill() + " isn't whole"); return; }
            for (Skill n : s.skills()) if (SkillTable.def(n).isEmpty()) { helper.fail(n + " under " + s.skill() + " has no table"); return; }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aSuperskillFollowsItsSkills(GameTestHelper helper) {
        with(helper, "su_feed", null, (p, data) -> {
            Skill above = Skill.require("industrialist");
            long given = ExileXp.award(p, Skill.MINING, 900);
            long now = data.progress().xp(above), asked = SkillTable.tree().xpOf(data.progress(), above);
            return given > 0 && now > 0 && now == asked ? null : given + " to Mining left " + now + " of " + asked;
        });
    }

    @GameTest(template = "empty")
    public static void aSuperskillTeachesAndGivesAHeadStart(GameTestHelper helper) {
        with(helper, "su_learn", null, (p, data) -> {
            Progress pr = data.progress();
            long plain = ExileXp.award(p, Skill.MINING, 4000);
            pr.restoreXp(Skill.require("combat"), XpCurve.xpForLevel(99));
            long taught = ExileXp.award(p, Skill.ARCHERY, 4000);
            if (Math.abs(taught - plain * 1.25) > 2) return "Combat 99 taught " + taught + " against " + plain;
            long kept = pr.xp(Skill.ARCHERY) - taught;
            return kept == XpCurve.xpForLevel(20) ? null : "Archery started at " + kept;
        });
    }

    @GameTest(template = "empty")
    public static void thePoisonCantTakeHold(GameTestHelper helper) {
        with(helper, "su_stub", "survivor.too_stubborn", (p, data) -> {
            p.setHealth(1);
            p.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
            return p.hasEffect(MobEffects.POISON) ? "poisoned under a quarter health" : null;
        });
    }

    @GameTest(template = "empty")
    public static void aSecondWeaponStaggersAndTheKillRouts(GameTestHelper helper) {
        with(helper, "su_hands", "combat.change_of_hands", (p, data) -> {
            data.progress().restorePerk("combat.rout");
            Zombie z = zombie(helper, 1), other = zombie(helper, 2);
            strike(p, z, Items.IRON_SWORD);
            if (z.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) return "one weapon staggered";
            strike(p, z, Items.BOW);   // a bow struck with is no weapon kind
            if (z.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) return "a bow's stave staggered";
            z.invulnerableTime = 0;
            z.hurt(p.damageSources().arrow(new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), p, new ItemStack(Items.ARROW), null), p), 1);
            if (!z.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) return "a second kind didn't stagger";
            other.setTarget(p);
            z.invulnerableTime = 0;
            z.hurt(p.damageSources().playerAttack(p), 1000);
            if (other.getTarget() != null) return "the kill didn't rout";
            other.setTarget(p);
            return other.getTarget() == null ? null : "it turned straight back";
        });
    }

    @GameTest(template = "empty")
    public static void aMealByTheFireCures(GameTestHelper helper) {
        with(helper, "su_camp", "survivor.camp_cure", (p, data) -> {
            p.addEffect(new MobEffectInstance(MobEffects.HUNGER, 400));
            ate(p);
            if (!p.hasEffect(MobEffects.HUNGER)) return "cured with no fire";
            helper.setBlock(new BlockPos(2, 2, 2), Blocks.CAMPFIRE);
            ate(p);
            return p.hasEffect(MobEffects.HUNGER) ? "not cured by a fire" : null;
        });
    }

    @GameTest(template = "empty")
    public static void aLongDropSetsYouRunning(GameTestHelper helper) {
        with(helper, "su_land", "wayfarer.hit_the_ground_running", (p, data) -> {
            NeoForge.EVENT_BUS.post(new LivingFallEvent(p, 3, 1));
            if (p.hasEffect(MobEffects.MOVEMENT_SPEED)) return "a short drop set them running";
            NeoForge.EVENT_BUS.post(new LivingFallEvent(p, 6, 1));
            return p.hasEffect(MobEffects.MOVEMENT_SPEED) ? null : "a long drop didn't";
        });
    }

    @GameTest(template = "empty")
    public static void aLedBeastTakesNoFall(GameTestHelper helper) {
        with(helper, "su_hoof", "naturalist.soft_hooves", (p, data) -> {
            Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
            cow.setLeashedTo(p, false);
            cow.hurt(cow.damageSources().fall(), 4);
            float led = cow.getHealth();
            cow.dropLeash(false, false);
            cow.invulnerableTime = 0;
            cow.hurt(cow.damageSources().fall(), 4);
            return led == cow.getMaxHealth() && cow.getHealth() < led ? null : "led " + led + ", loose " + cow.getHealth();
        });
    }

    @GameTest(template = "empty")
    public static void aBrokenChestEmptiesIntoYourHands(GameTestHelper helper) {
        with(helper, "su_shelf", "collector.clear_the_shelves", (p, data) -> {
            BlockPos at = new BlockPos(2, 2, 2);
            helper.setBlock(at, Blocks.CHEST);
            Container chest = (Container) helper.getBlockEntity(at);
            chest.setItem(0, new ItemStack(Items.DIAMOND, 3));
            NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(helper.getLevel(), helper.absolutePos(at), helper.getBlockState(at), p));
            return p.getInventory().countItem(Items.DIAMOND) == 3 && chest.isEmpty() ? null : "the chest kept its diamonds";
        });
    }

    @GameTest(template = "empty")
    public static void machineryNeverHurtsYou(GameTestHelper helper) {
        with(helper, "su_hat", "industrialist.hard_hat", (p, data) -> {
            if (p.hurt(p.damageSources().fallingBlock(p), 6)) return "an anvil hurt";
            var machinery = helper.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getTag(MACHINERY);
            int create = machinery.map(t -> (int) t.stream().filter(h -> h.is(k -> k.location().getNamespace().equals("create"))).count()).orElse(0);
            if (ModList.get().isLoaded("create") && create != 6) return create + " of Create's six machine damage types in the tag";
            for (var type : machinery.map(t -> t.stream().toList()).orElse(List.of())) {
                if (p.hurt(new DamageSource(type), 2)) return type.getRegisteredName() + " hurt";
            }
            return p.hurt(p.damageSources().generic(), 1) ? null : "nothing hurts them at all";
        });
    }

    @GameTest(template = "empty")
    public static void aCrimeHasYouRunning(GameTestHelper helper) {
        with(helper, "su_crime", "criminal.cut_and_run", (p, data) -> {
            ExileXp.award(p, Skill.MINING, 50);
            if (p.hasEffect(MobEffects.MOVEMENT_SPEED)) return "mining is no crime";
            ExileXp.award(p, Skill.require("lockpicking"), 50);
            return p.hasEffect(MobEffects.MOVEMENT_SPEED) ? null : "a crime didn't set them running";
        });
    }

    // ---- helpers ------------------------------------------------------------------------------------------------

    static Zombie zombie(GameTestHelper helper, int x) {
        Zombie z = helper.spawn(EntityType.ZOMBIE, new BlockPos(x, 2, 1));
        z.setNoAi(true);
        return z;
    }

    static void strike(ServerPlayer p, LivingEntity at, net.minecraft.world.item.Item with) {
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(with));
        at.invulnerableTime = 0;
        at.hurt(p.damageSources().playerAttack(p), 1);
    }

    private static void ate(ServerPlayer p) {
        NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(p, new ItemStack(Items.BREAD), 0, ItemStack.EMPTY));
    }

    /** A player with {@code perk} standing in the test; {@code act} returns what went wrong, or null. */
    static void with(GameTestHelper helper, String name, String perk, BiFunction<ServerPlayer, PlayerData, String> act) {
        ServerPlayer p = MockPlayers.join(helper, name);
        helper.runAfterDelay(1, () -> {
            p.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 1.5)));
            PlayerData data = ExileXp.of(p);
            if (perk != null) data.progress().restorePerk(perk);
            String wrong = act.apply(p, data);
            MockPlayers.leave(p);
            if (wrong != null) helper.fail(wrong);
            else helper.succeed();
        });
    }
}
