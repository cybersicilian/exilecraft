package com.cybersicilian.exile_tinkers.fishing;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.modifier.FightVerbsGameTest;
import com.mojang.authlib.GameProfile;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The rod kinds ({@link RodKinds}): each builds from its parts, is born with its one trait and with angling, and casts
 * Tide's hook; the traits give the figures the Tide gates are sent; a limb's material sets Fishing power; a tandem rod
 * brings a second catch for a fish and none for a crate or on a plain rod. With Tide in the run
 * ({@code -PwithTide}) the surf rod's hook leaves faster than a plain rod's and the cane pole's slower.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class RodKindsGameTest {
    private static final TagKey<Item> CASTS_TIDE_HOOK =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("tide", "casts_tide_hook"));
    private static final GameProfile ANGLER =
            new GameProfile(UUID.fromString("7a1d0000-0000-4000-8000-0000000000b1"), "rod_kinds_test");

    /** A rod's own trait (null for Tinkers' plain rod) and its parts' materials, in its definition's order. */
    private record Spec(ModifierId trait, List<String> materials) {}

    private static final Map<String, Spec> RODS = new LinkedHashMap<>();

    static {
        RODS.put("tconstruct:fishing_rod", new Spec(null, List.of("tconstruct:wood", "tconstruct:string", "tconstruct:flint")));
        RODS.put("exile_tinkers:cane_pole", new Spec(RodKinds.THRIFTY, List.of("tconstruct:wood", "tconstruct:string", "tconstruct:flint")));
        RODS.put("exile_tinkers:jig_rod", new Spec(RodKinds.JIGGING, List.of("tconstruct:wood", "tconstruct:string", "tconstruct:flint")));
        RODS.put("exile_tinkers:surf_rod", new Spec(RodKinds.LONG_CAST,
                List.of("tconstruct:wood", "tconstruct:wood", "tconstruct:string", "tconstruct:flint")));
        RODS.put("exile_tinkers:tandem_rod", new Spec(RodKinds.TANDEM,
                List.of("tconstruct:wood", "tconstruct:string", "tconstruct:flint", "tconstruct:flint")));
    }

    private RodKindsGameTest() {}

    private static ItemStack rod(GameTestHelper h, String id) {
        return FightVerbsGameTest.build(h, id, RODS.get(id).materials().toArray(String[]::new));
    }

    @GameTest(template = "empty")
    public static void eachRodKindIsBornWithItsTrait(GameTestHelper h) {
        RODS.forEach((id, spec) -> {
            ItemStack built = rod(h, id);
            h.assertFalse(built.isEmpty(), id + " builds from its parts");
            ToolStack tool = ToolStack.from(built);
            h.assertTrue(tool.getModifierLevel(RodKinds.ANGLING) >= 1, id + " is born angling");
            h.assertTrue(built.is(CASTS_TIDE_HOOK), id + " casts Tide's hook (#tide:casts_tide_hook)");
            for (ModifierId trait : List.of(RodKinds.THRIFTY, RodKinds.JIGGING, RodKinds.LONG_CAST, RodKinds.TANDEM)) {
                h.assertTrue((tool.getModifierLevel(trait) >= 1) == trait.equals(spec.trait()),
                        id + " should " + (trait.equals(spec.trait()) ? "" : "not ") + "be born " + trait);
            }
        });
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void eachKindGivesItsOwnFigure(GameTestHelper h) {
        ItemStack plain = rod(h, "tconstruct:fishing_rod"), cane = rod(h, "exile_tinkers:cane_pole"),
                jig = rod(h, "exile_tinkers:jig_rod"), surf = rod(h, "exile_tinkers:surf_rod"),
                tandem = rod(h, "exile_tinkers:tandem_rod");
        h.assertTrue(RodKinds.lure(jig) == RodKinds.JIG_LURE, "the jig rod adds its lure levels");
        h.assertTrue(RodKinds.castPower(surf) == RodKinds.SURF_CAST, "the surf rod casts far");
        h.assertTrue(RodKinds.castPower(cane) == RodKinds.CANE_CAST, "the cane pole casts short");
        h.assertTrue(RodKinds.keep(cane) == RodKinds.THRIFT, "the cane pole keeps its bait half the time");
        for (ItemStack other : List.of(plain, surf, tandem, cane)) h.assertTrue(RodKinds.lure(other) == 0, "only the jig rod adds lure");
        for (ItemStack other : List.of(plain, jig, tandem)) h.assertTrue(RodKinds.castPower(other) == 1.0, "a plain cast is 1");
        for (ItemStack other : List.of(plain, jig, surf, tandem)) h.assertTrue(RodKinds.keep(other) == 0.0, "only the cane pole keeps bait");
        h.assertTrue(RodKinds.castPower(ItemStack.EMPTY) == 1.0 && RodKinds.lure(new ItemStack(Items.STICK)) == 0, "no rod, no figure");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theLimbsMaterialSetsFishingPower(GameTestHelper h) {
        h.assertTrue(AnglingModifier.power(1) == 0.0 && AnglingModifier.power(0) == 0.0, "a tier 1 limb adds no power");
        h.assertTrue(AnglingModifier.power(4) == 3 * AnglingModifier.POWER_PER_TIER, "a tier 4 limb adds three steps");
        ToolStack wood = ToolStack.from(rod(h, "tconstruct:fishing_rod"));
        ToolStack iron = ToolStack.from(FightVerbsGameTest.build(h, "tconstruct:fishing_rod", "tconstruct:iron", "tconstruct:string", "tconstruct:flint"));
        int woodTier = wood.getMaterial(0).get().getTier(), ironTier = iron.getMaterial(0).get().getTier();
        h.assertTrue(ironTier > woodTier, "iron should be a higher tier than wood: " + ironTier + " over " + woodTier);
        h.assertTrue(AnglingModifier.power(iron) == AnglingModifier.power(ironTier) && AnglingModifier.power(iron) > AnglingModifier.power(wood),
                "an iron-limbed rod should have more Fishing power than a wooden one: " + AnglingModifier.power(iron) + " over " + AnglingModifier.power(wood));
        // The pole's handle and the jig rod's grip are the part that counts on those kinds.
        ToolStack pole = ToolStack.from(FightVerbsGameTest.build(h, "exile_tinkers:cane_pole", "tconstruct:iron", "tconstruct:string", "tconstruct:flint"));
        h.assertTrue(AnglingModifier.power(pole) == AnglingModifier.power(ironTier), "a cane pole's handle sets its power");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aTandemRodBringsASecondCatch(GameTestHelper h) {
        ServerPlayer angler = FakePlayerFactory.get(h.getLevel(), ANGLER);
        Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
        angler.moveTo(at.x, at.y, at.z, 0, 0);
        int[] asked = {0};
        Function<LootParams, List<ItemStack>> was = RodKinds.roller(p -> {
            asked[0]++;
            return List.of(new ItemStack(Items.COD));
        });
        try {
            angler.getInventory().clearContent();
            ItemStack tandem = rod(h, "exile_tinkers:tandem_rod");
            angler.setItemInHand(InteractionHand.MAIN_HAND, tandem);
            FishingHook hook = new FishingHook(angler, h.getLevel(), 0, 0);
            NeoForge.EVENT_BUS.post(new ItemFishedEvent(List.of(new ItemStack(Items.SALMON)), 1, hook));
            h.assertTrue(asked[0] == 1, "a fish on a tandem rod asks for one more roll, asked " + asked[0]);
            h.assertTrue(angler.getInventory().countItem(Items.COD) == 1, "the second catch reaches the angler");
            h.assertTrue(ToolStack.from(tandem).getDamage() == 1, "the second catch wears the rod once more: " + ToolStack.from(tandem).getDamage());
            NeoForge.EVENT_BUS.post(new ItemFishedEvent(List.of(new ItemStack(Items.CHEST)), 1, hook));
            h.assertTrue(asked[0] == 1, "a crate brings no second catch");
            angler.getInventory().clearContent();
            angler.setItemInHand(InteractionHand.MAIN_HAND, rod(h, "tconstruct:fishing_rod"));
            NeoForge.EVENT_BUS.post(new ItemFishedEvent(List.of(new ItemStack(Items.SALMON)), 1, hook));
            h.assertTrue(asked[0] == 1 && angler.getInventory().countItem(Items.COD) == 0, "a plain rod brings no second catch");
            hook.discard();
        } finally {
            RodKinds.roller(was);
            angler.getInventory().clearContent();
        }
        h.succeed();
    }

    /** With Tide: the hook leaves a surf rod faster than a plain rod, and a cane pole slower (Tide fork change 22). */
    @GameTest(template = "empty")
    public static void theSurfRodCastsFarthest(GameTestHelper h) {
        if (!ModList.get().isLoaded("tide")) {
            h.succeed();
            return;
        }
        double cane = castSpeed(h, "exile_tinkers:cane_pole"), plain = castSpeed(h, "tconstruct:fishing_rod"),
                surf = castSpeed(h, "exile_tinkers:surf_rod");
        h.assertTrue(cane > 0 && cane < plain && plain < surf, "cast speed should run cane pole < rod < surf rod: " + cane + ", " + plain + ", " + surf);
        h.assertTrue(Math.abs(surf / plain - RodKinds.SURF_CAST) < 0.05 && Math.abs(cane / plain - RodKinds.CANE_CAST) < 0.05,
                "the casts should be the kinds' factors of a plain one: " + surf / plain + ", " + cane / plain);
        h.succeed();
    }

    /** The speed of the hook {@code id} casts, straight ahead; the hook is removed. */
    private static double castSpeed(GameTestHelper h, String id) {
        ServerPlayer angler = FakePlayerFactory.get(h.getLevel(), ANGLER);
        Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
        angler.moveTo(at.x, at.y, at.z, 0, 0);
        ItemStack rod = rod(h, id);
        angler.setItemInHand(InteractionHand.MAIN_HAND, rod);
        angler.gameMode.useItem(angler, h.getLevel(), rod, InteractionHand.MAIN_HAND);
        List<Entity> hooks = h.getLevel().getEntities((Entity) null, new AABB(BlockPos.containing(at)).inflate(16),
                e -> e instanceof Projectile p && p.getOwner() == angler);
        double speed = hooks.isEmpty() ? 0 : hooks.get(0).getDeltaMovement().length();
        hooks.forEach(Entity::discard);
        angler.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return speed;
    }
}
