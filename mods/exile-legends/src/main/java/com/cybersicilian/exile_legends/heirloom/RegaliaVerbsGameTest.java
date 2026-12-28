package com.cybersicilian.exile_legends.heirloom;

import com.cybersicilian.exile.rules.artifact.ArtifactForm;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTests verifying every found Regalia heirloom's active verb (#3287, part of #1425).
 *
 * <p>Each verb reads the living things round its bearer from the world, so the bearer is a player logged in to the
 * level ({@link MockPlayers}; a FakePlayer is never in the world, and no verb found it), and the vassals are the pack's
 * townspeople: Commons turns a vanilla villager away as it joins and makes a townsperson of it a tick later
 * ({@code VillagerConversion}), so a villager a test spawns is never in the world either. The ground the test stands
 * them on reaches past its one-block template, so the test waits until all of it ticks ({@link Arena#whenLoaded}): a
 * mob set down in a chunk that doesn't is hidden from every entity query.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RegaliaVerbsGameTest {
    private static final BlockPos BEARER = new BlockPos(4, 2, 4);

    private RegaliaVerbsGameTest() {}

    @GameTest(template = "empty")
    public static void winterHornRemembersTheft(GameTestHelper h) {
        withBearer(h, "dirge-bearer", (bearer, made) -> {
            Zombie foe = zombie(h, new BlockPos(6, 2, 4), made);
            var roll = com.cybersicilian.exile.rules.artifact.HeirloomPower.decode("DIRGE/STOLEN").orElseThrow();
            h.assertTrue(HeirloomPowers.activate(bearer, roll), "horn plays its dirge");
            h.assertTrue(foe.hasEffect(MobEffects.WEAKNESS) && foe.getTicksFrozen() > 0, "dirge chills foes");
            h.assertTrue(bearer.hasEffect(MobEffects.INVISIBILITY), "theft grants concealment");
            h.assertTrue(!HeirloomPowers.activate(bearer, roll), "no second use during cooldown");
        });
    }

    @GameTest(template = "empty")
    public static void crownCommandBuffsVassalsAndSlowsFoes(GameTestHelper h) {
        withBearer(h, "crown-bearer", (bearer, made) -> {
            TownspersonEntity vassal = townsperson(h, new BlockPos(5, 2, 4), made);
            Zombie foe = zombie(h, new BlockPos(6, 2, 4), made);
            ItemStack crown = regalia(ArtifactForm.CROWN);

            h.assertTrue(RegaliaVerbs.activate(h.getLevel(), bearer, crown), "crown command activates");
            h.assertTrue(vassal.hasEffect(MobEffects.DAMAGE_RESISTANCE), "vassal answers crown with Resistance");
            h.assertTrue(foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "nearby foe staggers under crown command");
        });
    }

    @GameTest(template = "empty")
    public static void chalicePurifyCleansesHarmfulEffects(GameTestHelper h) {
        withBearer(h, "chalice-bearer", (bearer, made) -> {
            bearer.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
            bearer.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, 0));
            h.assertTrue(bearer.hasEffect(MobEffects.POISON) && bearer.hasEffect(MobEffects.WITHER), "the bearer is poisoned and withering");
            ItemStack chalice = regalia(ArtifactForm.CHALICE);

            h.assertTrue(RegaliaVerbs.activate(h.getLevel(), bearer, chalice), "chalice purify activates");
            h.assertFalse(bearer.hasEffect(MobEffects.POISON), "chalice removes poison");
            h.assertFalse(bearer.hasEffect(MobEffects.WITHER), "chalice removes wither");
            h.assertTrue(bearer.hasEffect(MobEffects.REGENERATION), "chalice grants brief regeneration");
        });
    }

    @GameTest(template = "empty")
    public static void idolHallowSearsUndeadAndBannerSteadiesAllies(GameTestHelper h) {
        withBearer(h, "idol-bearer", (bearer, made) -> {
            Zombie undead = zombie(h, new BlockPos(6, 2, 4), made);
            TownspersonEntity levy = townsperson(h, new BlockPos(5, 2, 4), made);
            levy.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
            h.assertTrue(levy.hasEffect(MobEffects.WEAKNESS), "the levy is weakened");

            h.assertTrue(RegaliaVerbs.activate(h.getLevel(), bearer, regalia(ArtifactForm.IDOL)), "idol hallow activates");
            h.assertTrue(undead.isOnFire() && undead.hasEffect(MobEffects.WEAKNESS), "hallow sears and weakens undead");

            h.assertTrue(RegaliaVerbs.activate(h.getLevel(), bearer, regalia(ArtifactForm.BANNER)), "banner steady activates");
            h.assertFalse(levy.hasEffect(MobEffects.WEAKNESS), "banner clears weakness from levies");
            h.assertTrue(levy.hasEffect(MobEffects.ABSORPTION), "banner grants levies absorption");
        });
    }

    @GameTest(template = "empty")
    public static void bookRecallIlluminatesAndHornRallies(GameTestHelper h) {
        withBearer(h, "book-bearer", (bearer, made) -> {
            Zombie hidden = zombie(h, new BlockPos(8, 2, 4), made);
            TownspersonEntity ally = townsperson(h, new BlockPos(7, 2, 4), made);

            h.assertTrue(RegaliaVerbs.activate(h.getLevel(), bearer, regalia(ArtifactForm.BOOK)), "book recall activates");
            h.assertTrue(hidden.hasEffect(MobEffects.GLOWING), "recall illuminates nearby mobs");

            h.assertTrue(RegaliaVerbs.activate(h.getLevel(), bearer, regalia(ArtifactForm.INSTRUMENT)), "horn rally activates");
            h.assertTrue(ally.hasEffect(MobEffects.MOVEMENT_SPEED), "horn rallies nearby allies with speed");
        });
    }

    private static ItemStack regalia(ArtifactForm form) {
        ItemStack s = new ItemStack(HeirloomInit.HEIRLOOM.get());
        RegaliaVerbs.stampVerb(s, form);
        return s;
    }

    /**
     * Runs {@code body} with a bearer logged in and standing at {@link #BEARER}, once the ground the test uses ticks;
     * then logs the bearer out, takes away what the body made, and passes the test if nothing failed.
     */
    private static void withBearer(GameTestHelper h, String name, BiConsumer<ServerPlayer, List<Entity>> body) {
        Arena.whenLoaded(h, new BlockPos(0, 0, 0), new BlockPos(9, 4, 5), () -> {
            ServerPlayer bearer = MockPlayers.join(h, name);
            List<Entity> made = new ArrayList<>();
            try {
                bearer.moveTo(Vec3.atBottomCenterOf(h.absolutePos(BEARER)));
                body.accept(bearer, made);
            } finally {
                made.forEach(Entity::discard);
                MockPlayers.leave(bearer);
            }
            h.succeed();
        });
    }

    /** A townsperson standing still at {@code rel}: who a regalia's bearer leads in this pack. */
    private static TownspersonEntity townsperson(GameTestHelper h, BlockPos rel, List<Entity> made) {
        TownspersonEntity e = CommonsRegistries.TOWNSPERSON.get().create(h.getLevel());
        if (e == null) throw new GameTestAssertException("a townsperson should be made");
        e.moveTo(Vec3.atBottomCenterOf(h.absolutePos(rel)));
        e.setNoAi(true);
        made.add(e);
        if (!h.getLevel().addFreshEntity(e)) throw new GameTestAssertException("the townsperson should join the world");
        return e;
    }

    private static Zombie zombie(GameTestHelper h, BlockPos rel, List<Entity> made) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, rel);
        made.add(z);
        return z;
    }
}
