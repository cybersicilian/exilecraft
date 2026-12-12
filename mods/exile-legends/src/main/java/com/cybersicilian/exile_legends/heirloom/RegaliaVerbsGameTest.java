package com.cybersicilian.exile_legends.heirloom;

import com.cybersicilian.exile.rules.artifact.ArtifactForm;
import com.cybersicilian.exile_legends.ExileLegends;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** GameTests verifying every found Regalia heirloom's active verb (#3287, part of #1425). */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RegaliaVerbsGameTest {
    private RegaliaVerbsGameTest() {}

    @GameTest(template = "empty")
    public static void crownCommandBuffsVassalsAndSlowsFoes(GameTestHelper h) {
        ServerPlayer bearer = fakePlayer(h, "crown-bearer", new BlockPos(4, 2, 4));
        Villager vassal = h.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(5, 2, 4));
        Zombie foe = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 2, 4));
        ItemStack crown = regalia(ArtifactForm.CROWN);

        h.assertTrue(RegaliaVerbs.activate(h.getLevel(), bearer, crown), "crown command activates");
        h.assertTrue(vassal.hasEffect(MobEffects.DAMAGE_RESISTANCE), "vassal answers crown with Resistance");
        h.assertTrue(foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "nearby foe staggers under crown command");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void chalicePurifyCleansesHarmfulEffects(GameTestHelper h) {
        ServerPlayer bearer = fakePlayer(h, "chalice-bearer", new BlockPos(4, 2, 4));
        bearer.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
        bearer.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, 0));
        ItemStack chalice = regalia(ArtifactForm.CHALICE);

        h.assertTrue(RegaliaVerbs.activate(h.getLevel(), bearer, chalice), "chalice purify activates");
        h.assertFalse(bearer.hasEffect(MobEffects.POISON), "chalice removes poison");
        h.assertFalse(bearer.hasEffect(MobEffects.WITHER), "chalice removes wither");
        h.assertTrue(bearer.hasEffect(MobEffects.REGENERATION), "chalice grants brief regeneration");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void idolHallowSearsUndeadAndBannerSteadiesAllies(GameTestHelper h) {
        ServerPlayer bearer = fakePlayer(h, "idol-bearer", new BlockPos(4, 2, 4));
        Zombie undead = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 2, 4));
        Villager levy = h.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(5, 2, 4));
        levy.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));

        h.assertTrue(RegaliaVerbs.activate(h.getLevel(), bearer, regalia(ArtifactForm.IDOL)), "idol hallow activates");
        h.assertTrue(undead.isOnFire() && undead.hasEffect(MobEffects.WEAKNESS), "hallow sears and weakens undead");

        h.assertTrue(RegaliaVerbs.activate(h.getLevel(), bearer, regalia(ArtifactForm.BANNER)), "banner steady activates");
        h.assertFalse(levy.hasEffect(MobEffects.WEAKNESS), "banner clears weakness from levies");
        h.assertTrue(levy.hasEffect(MobEffects.ABSORPTION), "banner grants levies absorption");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void bookRecallIlluminatesAndHornRallies(GameTestHelper h) {
        ServerPlayer bearer = fakePlayer(h, "book-bearer", new BlockPos(4, 2, 4));
        Zombie hidden = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(8, 2, 4));
        Villager ally = h.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(7, 2, 4));

        h.assertTrue(RegaliaVerbs.activate(h.getLevel(), bearer, regalia(ArtifactForm.BOOK)), "book recall activates");
        h.assertTrue(hidden.hasEffect(MobEffects.GLOWING), "recall illuminates nearby mobs");

        h.assertTrue(RegaliaVerbs.activate(h.getLevel(), bearer, regalia(ArtifactForm.INSTRUMENT)), "horn rally activates");
        h.assertTrue(ally.hasEffect(MobEffects.MOVEMENT_SPEED), "horn rallies nearby allies with speed");
        h.succeed();
    }

    private static ItemStack regalia(ArtifactForm form) {
        ItemStack s = new ItemStack(HeirloomInit.HEIRLOOM.get());
        RegaliaVerbs.stampVerb(s, form);
        return s;
    }

    private static ServerPlayer fakePlayer(GameTestHelper h, String name, BlockPos rel) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        BlockPos abs = h.absolutePos(rel);
        p.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        return p;
    }
}
