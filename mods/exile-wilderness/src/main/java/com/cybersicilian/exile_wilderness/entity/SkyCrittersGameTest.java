package com.cybersicilian.exile_wilderness.entity;

import com.cybersicilian.exile_core.critters.CritterNet;
import com.cybersicilian.exile_core.critters.NettedCritterItem;
import com.cybersicilian.exile_core.holder.Holders;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The sky critters (#2703, docs/sky-life.md): skyjellies are out by day and moths by night, only in the sky and only
 * round land; a moth climbs the light to a lamp; both are critters a net takes whole, two netted fold into one critter
 * jar, and a Supplementaries jar may hold either. A stick stands in for the net, as in Core's CritterNetGameTest.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class SkyCrittersGameTest {
    private static final TagKey<EntityType<?>> JAR_CATCHABLE =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("supplementaries", "jar_catchable"));
    /** Local times of day on vanilla's {@code getTimeOfDay} clock, which WildVoices reads: 0 is noon, 0.5 midnight. */
    private static final double NOON = 0.0, MIDNIGHT = 0.5;

    private SkyCrittersGameTest() {}

    private static SkyCritter spawn(GameTestHelper h, SkyCritter.Kind kind, BlockPos at) {
        SkyCritter c = h.spawn(WildEntities.SKY_CRITTERS.get(kind).get(), at);
        c.setNoAi(true);
        return c;
    }

    @GameTest(template = "empty")
    public static void eachSkyCritterMakesABody(GameTestHelper h) {
        WildEntities.SKY_CRITTERS.forEach((k, t) -> {
            SkyCritter c = (SkyCritter) t.get().create(h.getLevel());
            h.assertTrue(c != null && c.kind == k && c.isNoGravity(), k + " should be a weightless " + k);
        });
        h.succeed();
    }

    /** Jellies by day, moths by night; neither on the ground's level, in a wall, or far from land. */
    @GameTest(template = "empty")
    public static void skyCrittersSpawnAtTheirHourInTheSky(GameTestHelper h) {
        SkyCritter.Kind jelly = SkyCritter.Kind.SKYJELLY, moth = SkyCritter.Kind.SKY_MOTH;
        h.assertTrue(SkyCritter.spawns(jelly, true, NOON, true, true), "a skyjelly should be out at noon in the sky");
        h.assertFalse(SkyCritter.spawns(jelly, true, MIDNIGHT, true, true), "a skyjelly should not be out at midnight");
        h.assertTrue(SkyCritter.spawns(moth, true, MIDNIGHT, true, true), "a sky moth should be out at midnight in the sky");
        h.assertFalse(SkyCritter.spawns(moth, true, NOON, true, true), "a sky moth should not be out at noon");
        for (SkyCritter.Kind k : SkyCritter.Kind.values()) {
            double hour = k == jelly ? NOON : MIDNIGHT;
            h.assertFalse(SkyCritter.spawns(k, false, hour, true, true), k + " spawned below the sky");
            h.assertFalse(SkyCritter.spawns(k, true, hour, false, true), k + " spawned in a wall");
            h.assertFalse(SkyCritter.spawns(k, true, hour, true, false), k + " spawned far from land");
            // The test floor sits far below y 150 in the overworld: not the sky, so a natural spawn is refused.
            h.assertFalse(SkyCritter.checkSpawnRules(k, h.getLevel(), MobSpawnType.NATURAL, h.absolutePos(new BlockPos(1, 3, 1)),
                    RandomSource.create(1)), k + " spawned naturally at the ground's level");
        }
        h.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        BlockPos air = h.absolutePos(new BlockPos(1, 3, 1));
        h.assertTrue(SkyCritter.nearLand(h.getLevel(), air), "a stone two blocks down should count as land near");
        h.succeed();
    }

    /** With a lamp beside it, a moth's looks always find a brighter spot than the dark it starts in. */
    @GameTest(template = "empty")
    public static void aSkyMothClimbsTheLightToALamp(GameTestHelper h) {
        BlockPos lamp = new BlockPos(3, 2, 1), start = new BlockPos(1, 3, 1);
        h.setBlock(lamp, Blocks.GLOWSTONE);
        h.runAfterDelay(5, () -> {
            var level = h.getLevel();
            BlockPos from = h.absolutePos(start);
            int here = level.getBrightness(LightLayer.BLOCK, from);
            BlockPos to = SkyCritter.brighter(level, from, RandomSource.create(7), 2, 64);
            int there = level.getBrightness(LightLayer.BLOCK, to);
            if (here >= 15) h.fail("the start should not already be at full light");
            else if (there <= here) h.fail("a moth should find brighter air near a lamp: " + here + " -> " + there);
            else h.succeed();
        });
    }

    /** Both are critters: a net takes each whole, two netted fold into one critter jar, and a jar may hold either. */
    @GameTest(template = "empty")
    public static void skyCrittersAreNettedIntoACritterJar(GameTestHelper h) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "sky-net-test"));
        Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
        p.moveTo(at.x, at.y, at.z, 0f, 0f);
        for (SkyCritter.Kind k : SkyCritter.Kind.values()) {
            EntityType<SkyCritter> type = WildEntities.SKY_CRITTERS.get(k).get();
            h.assertTrue(type.is(JAR_CATCHABLE), k + " should be in #supplementaries:jar_catchable");
            h.assertTrue(CritterNet.isCritter(type), k + " should be a critter by its bestiary page");
            SkyCritter one = spawn(h, k, new BlockPos(1, 3, 3)), two = spawn(h, k, new BlockPos(2, 3, 3));
            h.assertTrue(CritterNet.catchable(p, one), "a net should be able to catch a " + k);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            h.assertTrue(CritterNet.take(p, p.getMainHandItem(), one), "the net should take the " + k);
            NettedCritterItem.Netted netted = p.getMainHandItem().get(CritterNet.NETTED.get());
            String id = ExileWilderness.id(k.id()).toString();
            h.assertTrue(netted != null && id.equals(netted.entity().copyTag().getString("id")), "the net should hold a " + id);
            NonNullList<ItemStack> inv = NonNullList.withSize(36, ItemStack.EMPTY);
            inv.set(0, p.getMainHandItem().copy());
            inv.set(1, CritterNet.bag(new ItemStack(Items.STICK), two));
            Holders.fold(Holders.types(h.getLevel().registryAccess()), inv);
            h.assertTrue(inv.get(0).is(Holders.CRITTER_JAR.get()) && inv.get(1).isEmpty(),
                    "two netted " + k + "s should fold into one critter jar, got " + inv.get(0) + " and " + inv.get(1));
        }
        h.succeed();
    }
}
