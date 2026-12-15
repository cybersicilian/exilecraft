package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The 30-skill layout in the running game (#548): every core skill has its table, an old save keeps its melee and
 * Defense XP as Warrior and Sentinel, and each skill the layout added (or reshaped) gains XP from one action. Gunnery
 * and Gunsmithing are tested in Exile Tinkers, which has the guns on its runtime ({@code CgsGunGameTest}).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SkillsGameTest {
    private SkillsGameTest() {}

    @GameTest(template = "empty")
    public static void thirtyCoreSkillsHaveTables(GameTestHelper helper) {
        if (Skill.core().size() != 30) { helper.fail("core skills: " + Skill.core().size()); return; }
        for (Skill s : Skill.core()) {
            var def = SkillTable.def(s).orElse(null);
            if (def == null) { helper.fail("no table for " + s.id()); return; }
            int nodes = def.constellation().nodes().size(); // a root and three branches of up to seven (#1154, tools/skills/ladder.py)
            if (nodes < 2 || nodes > 22) {
                helper.fail(s.id() + " has " + nodes + " nodes, not a root and one to twenty-one");
                return;
            }
        }
        for (String old : List.of("blades", "blunt", "polearms", "defense")) {
            if (Skill.byId(old).isPresent()) { helper.fail(old + " is still a skill"); return; }
        }
        if (SkillTable.backgrounds().size() < 30) { helper.fail("backgrounds: " + SkillTable.backgrounds().size()); return; }   // 30 first, more since (DCSS backgrounds)
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void oldSaveMigratesToWarriorAndSentinel(GameTestHelper helper) {
        CompoundTag t = new CompoundTag();
        CompoundTag xp = new CompoundTag();
        xp.putLong("blades", 1000);
        xp.putLong("blunt", 500);
        xp.putLong("polearms", 250);
        xp.putLong("defense", 700);
        xp.putLong("mining", 90);
        xp.putLong("a_skill_since_removed", 40);
        t.put("xp", xp);
        CompoundTag leg = new CompoundTag();
        leg.putInt("blunt", 1);
        t.put("legendary", leg);
        CompoundTag perks = new CompoundTag();
        perks.putInt("blades.riposte", 1);     // Warrior keeps it: same node
        perks.putInt("defense.shield_up", 1);  // Sentinel keeps it
        perks.putInt("blades.footwork", 1);    // cut: refunded
        perks.putInt("defense.tourniquet", 1); // moved to Warding: refunded
        t.put("perks", perks);
        t.put("feats", new ListTag());
        t.putInt("drafts_done", 2);
        t.putInt("draft_credit", 0);
        Progress p = ProgressNbt.read(t);
        String why = p.xp(Skill.WARRIOR) != 1750 ? "warrior XP " + p.xp(Skill.WARRIOR)
                : p.xp(Skill.SENTINEL) != 700 ? "sentinel XP " + p.xp(Skill.SENTINEL)
                : p.xp(Skill.MINING) != 90 ? "mining XP " + p.xp(Skill.MINING)
                : p.legendary(Skill.WARRIOR) != 1 ? "warrior legendary " + p.legendary(Skill.WARRIOR)
                : !p.has("warrior.riposte") || !p.has("sentinel.shield_up") ? "kept perks " + p.perks()
                : p.perks().size() != 2 ? "perks " + p.perks()
                // An offer keeps Draft.PICKS cards (one since #3107), so the two refunded perks come back as that many offers.
                : p.draftCredit() != (2 + com.cybersicilian.exile.rules.Draft.PICKS - 1) / com.cybersicilian.exile.rules.Draft.PICKS
                        ? "two refunded perks should credit " + (2 + com.cybersicilian.exile.rules.Draft.PICKS - 1)
                        / com.cybersicilian.exile.rules.Draft.PICKS + " offer(s), got " + p.draftCredit()
                : null;
        if (why == null) {
            CompoundTag back = ProgressNbt.write(p).getCompound("xp");
            if (back.contains("blades") || back.contains("defense") || back.getLong("warrior") != 1750) why = "saved back as " + back;
            else if (back.getLong("a_skill_since_removed") != 40) why = "XP under an unknown id was dropped: " + back;
        }
        if (why != null) helper.fail(why);
        else helper.succeed();
    }

    /** Joins a player, runs {@code act} after {@code delay} ticks, and checks that {@code skill} gained XP. */
    public static void gains(GameTestHelper helper, String name, Skill skill, int delay, Consumer<ServerPlayer> act) {
        ServerPlayer p = MockPlayers.join(helper, name);
        long before = ExileXp.of(p).xp(skill);
        helper.runAfterDelay(delay, () -> {
            try {
                act.accept(p);
            } catch (RuntimeException e) {
                MockPlayers.leave(p);
                throw e;
            }
            helper.runAfterDelay(3, () -> {
                long after = ExileXp.of(p).xp(skill);
                MockPlayers.leave(p);
                if (after <= before) helper.fail(skill.id() + " gained no XP (" + before + " -> " + after + ")");
                else helper.succeed();
            });
        });
    }

    static Zombie foe(GameTestHelper helper) {
        Zombie z = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        z.setNoAi(true);
        return z;
    }

    @GameTest(template = "empty")
    public static void meleeTrainsWarrior(GameTestHelper helper) {
        Zombie z = foe(helper);
        gains(helper, "sk_warrior", Skill.WARRIOR, 1, p -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            z.hurt(p.damageSources().playerAttack(p), 4);
        });
    }

    /** After the joining player's spawn protection (60 ticks) runs out. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void takingHitsTrainsSentinel(GameTestHelper helper) {
        Zombie z = foe(helper);
        gains(helper, "sk_sentinel", Skill.SENTINEL, 80, p -> p.hurt(p.damageSources().mobAttack(z), 2));
    }

    @GameTest(template = "empty")
    public static void aThrownSpearTrainsThrowing(GameTestHelper helper) {
        Zombie z = foe(helper);
        gains(helper, "sk_throwing", Skill.THROWING, 1, p -> {
            ThrownTrident spear = new ThrownTrident(helper.getLevel(), p, new ItemStack(Items.TRIDENT));
            z.hurt(p.damageSources().trident(spear, p), 4);
        });
    }

    @GameTest(template = "empty")
    public static void healingAnotherPlayerTrainsWarding(GameTestHelper helper) {
        ServerPlayer friend = MockPlayers.join(helper, "sk_patient");
        gains(helper, "sk_warding", Skill.WARDING, 1, p -> {
            friend.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1), p);
            MockPlayers.leave(friend);
        });
    }

    @GameTest(template = "empty")
    public static void soundingAHornTrainsPerformance(GameTestHelper helper) {
        gains(helper, "sk_horn", Skill.PERFORMANCE, 1, p -> {
            ItemStack horn = new ItemStack(Items.GOAT_HORN);
            p.setItemInHand(InteractionHand.MAIN_HAND, horn);
            p.gameMode.useItem(p, helper.getLevel(), horn, InteractionHand.MAIN_HAND);
        });
    }

    @GameTest(template = "empty")
    public static void aChargeYouLitTrainsSiegecraft(GameTestHelper helper) {
        gains(helper, "sk_siege", Skill.SIEGECRAFT, 1, p -> {
            BlockPos at = helper.absolutePos(new BlockPos(1, 3, 1));
            PrimedTnt charge = new PrimedTnt(helper.getLevel(), at.getX(), at.getY(), at.getZ(), p);
            helper.getLevel().explode(charge, at.getX(), at.getY(), at.getZ(), 0.5f, Level.ExplosionInteraction.NONE);
        });
    }

    @GameTest(template = "empty")
    public static void enchantingTrainsEnchanting(GameTestHelper helper) {
        gains(helper, "sk_enchant", Skill.ENCHANTING, 1, p -> p.onEnchantmentPerformed(new ItemStack(Items.IRON_SWORD), 3));
    }

    @GameTest(template = "empty")
    public static void breedingTrainsHusbandry(GameTestHelper helper) {
        Cow a = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        Cow b = helper.spawn(EntityType.COW, new BlockPos(2, 2, 1));
        gains(helper, "sk_herd", Skill.HUSBANDRY, 1, p -> {
            a.setInLove(p);
            b.setInLove(p);
            a.spawnChildFromBreeding(helper.getLevel(), b);
        });
    }

    @GameTest(template = "empty")
    public static void pickingWildMushroomsTrainsForaging(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at.below(), Blocks.MYCELIUM);
        helper.setBlock(at, Blocks.BROWN_MUSHROOM);
        gains(helper, "sk_forage", Skill.FORAGING, 1, p -> p.gameMode.destroyBlock(helper.absolutePos(at)));
    }

    @GameTest(template = "empty")
    public static void killingGameTrainsHunting(GameTestHelper helper) {
        Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        gains(helper, "sk_hunt", Skill.HUNTING, 1, p -> cow.hurt(p.damageSources().playerAttack(p), 1000));
    }
}
