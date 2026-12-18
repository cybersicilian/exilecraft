package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Function;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Fishing accessories ({@link AnglerGear}): each piece is in its verb's tag and goes in the accessory pool; a wearer's
 * bait is kept and their cast is long; a tandem rig brings a second catch for a fish, none for a crate, none unworn.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AnglerGearGameTest {
    private static final GameProfile ANGLER =
            new GameProfile(UUID.fromString("7a1d0000-0000-4000-8000-0000000000b2"), "angler_gear_test");

    private AnglerGearGameTest() {}

    @GameTest(template = "empty", batch = "angler_gear")
    public static void eachPieceHasItsVerb(GameTestHelper h) {
        List<TagKey<Item>> tags = List.of(AnglerGear.KEEPS_BAIT, AnglerGear.CASTS_FAR, AnglerGear.SECOND_CATCH);
        for (int i = 0; i < AnglerGear.PIECES.size(); i++) {
            ItemStack piece = new ItemStack(Tackle.GEAR.get(i).get());
            for (TagKey<Item> tag : tags) {
                h.assertTrue(piece.is(tag) == (tag == tags.get(i)), AnglerGear.PIECES.get(i) + " should be in its own verb's tag only: " + tag.location());
            }
            h.assertTrue(piece.is(AccessoryPool.EXTRA) && piece.getMaxStackSize() == 1, AnglerGear.PIECES.get(i) + " is worn in the accessory pool, one to a stack");
        }
        ServerPlayer angler = FakePlayerFactory.get(h.getLevel(), ANGLER);
        BiPredicate<LivingEntity, TagKey<Item>> was = AnglerGear.worn;
        try {
            AnglerGear.worn = (who, tag) -> false;
            h.assertTrue(AnglerGear.keep(angler) == 0.0 && AnglerGear.castPower(angler) == 1.0, "bare, nothing changes");
            AnglerGear.worn = (who, tag) -> tag == AnglerGear.KEEPS_BAIT;
            h.assertTrue(AnglerGear.keep(angler) == AnglerGear.THRIFT && AnglerGear.castPower(angler) == 1.0, "the belt keeps bait and nothing else");
            AnglerGear.worn = (who, tag) -> tag == AnglerGear.CASTS_FAR;
            h.assertTrue(AnglerGear.keep(angler) == 0.0 && AnglerGear.castPower(angler) == AnglerGear.CAST, "the glove casts far and nothing else");
            h.assertTrue(AnglerGear.keep(null) == 0.0 && AnglerGear.castPower(null) == 1.0, "a line nobody holds has no wearer");
        } finally {
            AnglerGear.worn = was;
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "angler_gear")
    public static void aTandemRigBringsASecondCatch(GameTestHelper h) {
        ServerPlayer angler = FakePlayerFactory.get(h.getLevel(), ANGLER);
        Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
        angler.moveTo(at.x, at.y, at.z, 0, 0);
        int[] asked = {0};
        BiPredicate<LivingEntity, TagKey<Item>> wornWas = AnglerGear.worn;
        Function<LootParams, List<ItemStack>> rollerWas = AnglerGear.roller;
        FishingHook hook = new FishingHook(angler, h.getLevel(), 0, 0);
        try {
            AnglerGear.roller = p -> {
                asked[0]++;
                return List.of(new ItemStack(Items.COD));
            };
            AnglerGear.worn = (who, tag) -> tag == AnglerGear.SECOND_CATCH;
            angler.getInventory().clearContent();
            ItemStack rod = new ItemStack(Items.FISHING_ROD);
            angler.setItemInHand(InteractionHand.MAIN_HAND, rod);
            NeoForge.EVENT_BUS.post(new ItemFishedEvent(List.of(new ItemStack(Items.SALMON)), 1, hook));
            h.assertTrue(asked[0] == 1, "a fish for a rig wearer asks for one more roll, asked " + asked[0]);
            h.assertTrue(angler.getInventory().countItem(Items.COD) == 1, "the second catch reaches the angler");
            h.assertTrue(rod.getDamageValue() == 1, "the second catch wears the rod once more: " + rod.getDamageValue());
            NeoForge.EVENT_BUS.post(new ItemFishedEvent(List.of(new ItemStack(Items.CHEST)), 1, hook));
            h.assertTrue(asked[0] == 1, "a crate brings no second catch");
            AnglerGear.worn = (who, tag) -> false;
            NeoForge.EVENT_BUS.post(new ItemFishedEvent(List.of(new ItemStack(Items.SALMON)), 1, hook));
            h.assertTrue(asked[0] == 1, "without the rig there is no second catch");
        } finally {
            AnglerGear.worn = wornWas;
            AnglerGear.roller = rollerWas;
            hook.discard();
            angler.getInventory().clearContent();
        }
        h.succeed();
    }
}
