package com.cybersicilian.exile_wilderness.entity;

import com.cybersicilian.exile_core.critters.CritterNet;
import com.cybersicilian.exile_core.critters.NettedCritterItem;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The crystalback (#1514, docs/gemstones.md § Gem critters): it lives only in the dark, its homes load with their
 * colours, a player's kill takes its gem's find and anything else's takes nothing, and it keeps its gem through a save,
 * a net and a release, so a jarred one shows its crystal. A stick stands in for the net, as in SkyCrittersGameTest.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class CrystalbackGameTest {
    private static final TagKey<EntityType<?>> JAR_CATCHABLE =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("supplementaries", "jar_catchable"));
    /** A gem whose find is an Exile Core specimen, there in every game: rock crystal's quartz point. */
    private static final String PLAIN_GEM = "rock_crystal";

    private CrystalbackGameTest() {}

    private static Crystalback spawn(GameTestHelper h, String gem, BlockPos at) {
        Crystalback c = h.spawn(WildEntities.CRYSTALBACK.get(), at);
        c.setNoAi(true);
        GemCritterHomes.of(gem).ifPresentOrElse(c::setGem, () -> h.fail("no crystalback home for " + gem));
        return c;
    }

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "crystalback-test"));
        Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
        p.moveTo(at.x, at.y, at.z, 0f, 0f);
        return p;
    }

    @GameTest(template = "empty")
    public static void crystalbacksLiveOnlyInTheDark(GameTestHelper h) {
        h.assertTrue(Crystalback.dark(0, 0), "a black cave should be a crystalback's");
        h.assertTrue(Crystalback.dark(0, Crystalback.DARK), "a dim cave should be a crystalback's");
        h.assertFalse(Crystalback.dark(1, 0), "a cave open to the sky should not be a crystalback's");
        h.assertFalse(Crystalback.dark(0, Crystalback.DARK + 1), "a lit tunnel should not be a crystalback's");
        h.succeed();
    }

    /** Every home loads with a colour; a climate's corundum is a narrow home, rock crystal a wide one. */
    @GameTest(template = "empty")
    public static void crystalbackHomesLoadWithTheirColours(GameTestHelper h) {
        h.assertTrue(GemCritterHomes.all().size() >= 30, "the gem critter table should load ~34 homes, got " + GemCritterHomes.all().size());
        GemCritterHomes.all().values().forEach(home -> h.assertTrue(home.colour() > 0, home.gem() + " should have a colour"));
        h.assertTrue(GemCritterHomes.of("ruby").map(r -> r.colour() == 0xC2152B && !r.place().everywhere()).orElse(false),
                "ruby should be red and live only in the Badlands");
        h.assertTrue(GemCritterHomes.of(PLAIN_GEM).map(r -> r.place().everywhere()).orElse(false), "rock crystal should live in any stone");
        h.succeed();
    }

    /** A player's kill drops the gem's find; a kill with no player near drops none. */
    @GameTest(template = "empty")
    public static void aHuntedCrystalbackDropsItsGem(GameTestHelper h) {
        ServerPlayer p = player(h);
        Crystalback hunted = spawn(h, PLAIN_GEM, new BlockPos(1, 2, 1)), crushed = spawn(h, PLAIN_GEM, new BlockPos(5, 2, 1));
        ItemStack find = hunted.find();
        h.assertFalse(find.isEmpty(), "rock crystal's crystalback should carry a quartz point");
        hunted.hurt(h.getLevel().damageSources().playerAttack(p), 100);
        crushed.hurt(h.getLevel().damageSources().generic(), 100);
        h.runAfterDelay(2, () -> {
            h.assertTrue(near(h, hunted.position(), find), "a hunted crystalback should drop " + find);
            h.assertFalse(near(h, crushed.position(), find), "a crystalback killed by no player should drop no gem");
            h.succeed();
        });
    }

    private static boolean near(GameTestHelper h, Vec3 at, ItemStack find) {
        return !h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(1.0),
                e -> ItemStack.isSameItemSameComponents(e.getItem(), find)).isEmpty();
    }

    /** Saved, netted and let go, it is still a ruby crystalback in ruby red: the terrarium shows its crystal. */
    @GameTest(template = "empty")
    public static void aCaughtCrystalbackKeepsItsGem(GameTestHelper h) {
        EntityType<Crystalback> type = WildEntities.CRYSTALBACK.get();
        h.assertTrue(type.is(JAR_CATCHABLE), "the crystalback should be in #supplementaries:jar_catchable");
        h.assertTrue(CritterNet.isCritter(type), "the crystalback should be a critter by its bestiary page");
        Crystalback ruby = spawn(h, "ruby", new BlockPos(1, 2, 3));
        CompoundTag saved = ruby.saveWithoutId(new CompoundTag());
        Crystalback again = type.create(h.getLevel());
        h.assertTrue(again != null, "a crystalback should make a body");
        again.load(saved);
        h.assertTrue("ruby".equals(again.gem()) && again.colour() == 0xC2152B, "a reloaded ruby crystalback should stay ruby red");
        ServerPlayer p = player(h);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        h.assertTrue(CritterNet.take(p, p.getMainHandItem(), ruby), "the net should take the crystalback");
        NettedCritterItem.Netted netted = p.getMainHandItem().get(CritterNet.NETTED.get());
        h.assertTrue(netted != null && "ruby".equals(netted.entity().copyTag().getString("Gem")), "the net should hold a ruby crystalback");
        h.succeed();
    }
}
