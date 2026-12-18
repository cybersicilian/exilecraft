package com.cybersicilian.exile_core.gadget;

import com.cybersicilian.exile.rules.gadget.Hooks;
import com.cybersicilian.exile.rules.gadget.Jetpacks;
import com.cybersicilian.exile.rules.gadget.Wings;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.inventory.PackRows;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Wings, jetpacks and grappling hooks on the server ({@link Aloft}, {@link Lines}): what is worn where, which claims
 * of a client's are taken, what flying costs a pack, and where a thrown hook holds and when it lets go. How each
 * piece moves its wearer is a pure rule, tested in exile-rules ({@code GadgetTest}). A fake player wears its wings or
 * pack on the chest, which counts as worn without the accessory mod ({@link Aloft#worn}).
 */
@PrefixGameTestTemplate(false)
public final class GadgetGameTest {
    private GadgetGameTest() {}

    /** A fresh fake player in the test's space, in the air, wearing {@code worn} (or nothing). */
    private static ServerPlayer wearer(GameTestHelper h, Item worn) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "gadget"));
        for (EquipmentSlot slot : EquipmentSlot.values()) p.setItemSlot(slot, ItemStack.EMPTY);
        p.getInventory().clearContent();
        if (worn != null) p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(worn));
        Vec3 at = h.absoluteVec(new Vec3(1.5, 1, 1.5));
        p.moveTo(at.x, at.y, at.z);
        p.setOnGround(false);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        Aloft.claim(p, Wings.Mode.NONE.ordinal());
        Lines.release(p);
        return p;
    }

    private static Item wings(String id) { return Gadgets.WINGS.get(id).get(); }

    private static Item pack(String id) { return Gadgets.PACKS.get(id).get(); }

    private static HookItem hook(String id) { return Gadgets.HOOKS.get(id).get(); }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "gadget")
    public static void wingsAndPacksGoOnTheBackAndHooksInTheHand(GameTestHelper h) {
        h.assertTrue(Gadgets.WINGS.size() == Wings.ALL.size() && Gadgets.PACKS.size() == Jetpacks.ALL.size()
                && Gadgets.HOOKS.size() == Hooks.ALL.size(), "every piece in the rules is an item");
        Gadgets.WINGS.values().forEach(i -> h.assertTrue(new ItemStack(i.get()).is(PackRows.WORN_ON_BACK), i.getId() + " is worn on the back"));
        Gadgets.PACKS.values().forEach(i -> h.assertTrue(new ItemStack(i.get()).is(PackRows.WORN_ON_BACK), i.getId() + " is worn on the back"));
        Gadgets.HOOKS.values().forEach(i -> h.assertFalse(new ItemStack(i.get()).is(PackRows.WORN_ON_BACK), i.getId() + " is held, not worn"));
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "gadget")
    public static void aClaimIsCheckedAgainstWhatIsWorn(GameTestHelper h) {
        ServerPlayer bare = wearer(h, null);
        Aloft.claim(bare, Wings.Mode.CLIMB.ordinal());
        h.assertTrue(Aloft.mode(bare) == Wings.Mode.NONE, "nothing worn, nothing flown");

        ServerPlayer plain = wearer(h, wings("waxwing_pinions"));
        Aloft.claim(plain, Wings.Mode.HOVER.ordinal());
        h.assertTrue(Aloft.mode(plain) == Wings.Mode.NONE, "plain wings don't hover");
        Aloft.claim(plain, Wings.Mode.CLIMB.ordinal());
        h.assertTrue(Aloft.mode(plain) == Wings.Mode.CLIMB, "they climb");
        Aloft.claim(plain, 99);
        h.assertTrue(Aloft.mode(plain) == Wings.Mode.NONE, "a claim out of range is no claim");

        ServerPlayer bat = wearer(h, wings("cavebat_wings"));
        Aloft.claim(bat, Wings.Mode.HOVER.ordinal());
        h.assertTrue(Aloft.mode(bat) == Wings.Mode.HOVER, "cavebat wings hover");

        ServerPlayer blast = wearer(h, pack("powder_harness"));
        Aloft.claim(blast, Wings.Mode.CLIMB.ordinal());
        h.assertTrue(Aloft.mode(blast) == Wings.Mode.NONE, "a blast pack has no steady thrust");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "gadget")
    public static void wingsSpreadKeepTheFallFromCountingAndFoldOnTheGround(GameTestHelper h) {
        ServerPlayer p = wearer(h, wings("waxwing_pinions"));
        p.fallDistance = 12;
        Aloft.claim(p, Wings.Mode.GLIDE.ordinal());
        Aloft.tickOnce(p);
        h.assertTrue(p.fallDistance == 0, "a glide forgets the fall");
        p.setOnGround(true);
        Aloft.tickOnce(p);
        h.assertTrue(Aloft.mode(p) == Wings.Mode.NONE, "wings fold on the ground");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "gadget")
    public static void samaraWingsTakeNoFallHarm(GameTestHelper h) {
        ServerPlayer plain = wearer(h, wings("waxwing_pinions"));
        h.assertTrue(plain.causeFallDamage(12, 1, plain.damageSources().fall()), "folded plain wings break no fall");
        ServerPlayer soft = wearer(h, wings("samara_wings"));
        h.assertFalse(soft.causeFallDamage(12, 1, soft.damageSources().fall()), "samara wings do, folded or not");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "gadget")
    public static void cinderWingsLightWhatIsUnderABeat(GameTestHelper h) {
        // in the template's own column: its chunk is the one the runner has loaded (gametest/Arena)
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(0, 2, 0));
        ServerPlayer p = wearer(h, wings("cinder_wings"));
        p.moveTo(pig.getX(), pig.getY() + 3, pig.getZ());
        Aloft.claim(p, Wings.Mode.CLIMB.ordinal());
        Aloft.tickOnce(p);
        h.assertTrue(pig.getRemainingFireTicks() > 0, "the pig under the beat is alight");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "gadget")
    public static void aKettlePackBurnsFromTheBagAndStopsWhenItIsOut(GameTestHelper h) {
        Jetpacks.Pack kettle = Jetpacks.byId("kettle_pack");
        ServerPlayer p = wearer(h, pack("kettle_pack"));
        p.getInventory().add(new ItemStack(Items.CHARCOAL, 2));
        Aloft.claim(p, Wings.Mode.CLIMB.ordinal());
        Aloft.tickOnce(p);
        h.assertTrue(Aloft.mode(p) == Wings.Mode.CLIMB, "fed, it thrusts");
        h.assertTrue(JetpackItem.fuel(Aloft.worn(p)) == kettle.burn() - 1, "one piece gives its burn, less the second begun");
        h.assertTrue(p.getInventory().countItem(Items.CHARCOAL) == 1, "and one piece is gone from the bag");

        p.getInventory().clearContent();
        JetpackItem.setFuel(Aloft.worn(p), 0);
        Aloft.tickOnce(p);
        h.assertTrue(Aloft.mode(p) == Wings.Mode.NONE, "dry and unfed, it stops");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "gadget")
    public static void aPowderHarnessBlastsOnceAPieceAndWaitsBetween(GameTestHelper h) {
        Jetpacks.Pack powder = Jetpacks.byId("powder_harness");
        ServerPlayer p = wearer(h, pack("powder_harness"));
        h.assertFalse(Aloft.burst(p), "no powder, no blast");
        p.getInventory().add(new ItemStack(Items.GUNPOWDER, 3));
        p.fallDistance = 9;
        h.assertTrue(Aloft.burst(p), "powder in the bag: it blasts");
        h.assertTrue(Math.abs(p.getDeltaMovement().y - powder.thrust()) < 1e-6, "up at the blast's speed");
        h.assertTrue(p.fallDistance == 0, "and the fall so far is forgotten");
        h.assertTrue(p.getInventory().countItem(Items.GUNPOWDER) == 2, "for one piece of powder");
        h.assertFalse(Aloft.burst(p), "not again at once");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "gadget")
    public static void aGrapnelHoldsInStoneWithinItsReachAndLetsGoWhenTheStoneDoes(GameTestHelper h) {
        HookItem grapnel = hook("hemp_grapnel");
        ServerPlayer p = wearer(h, null);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(grapnel));
        // well above the template, whose own roof of barriers would be the first thing a line met
        Vec3 high = h.absoluteVec(new Vec3(0.5, 10, 0.5));
        p.moveTo(high.x, high.y, high.z);
        BlockPos stone = new BlockPos(0, 16, 0), far = new BlockPos(0, 49, 0);
        p.lookAt(EntityAnchorArgument.Anchor.EYES, h.absoluteVec(new Vec3(0.5, 16.5, 0.5)));
        h.assertTrue(Lines.cast(p, grapnel.hook()) == null, "nothing to hold in: no line");

        h.setBlock(stone, Blocks.STONE);
        Lines.use(p, grapnel);
        Lines.Line line = Lines.of(p);
        h.assertTrue(line != null && h.absolutePos(stone).equals(line.block()), "it holds in the stone");
        h.assertTrue(line.draws() && line.target() < 0, "and draws its thrower");
        p.fallDistance = 7;
        h.assertTrue(Lines.hold(p, line), "the line holds");
        h.assertTrue(p.fallDistance == 0, "and no fall counts on it");

        h.setBlock(stone, Blocks.AIR);
        h.assertFalse(Lines.hold(p, line), "the stone gone, it lets go");
        h.setBlock(stone, Blocks.STONE);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.assertFalse(Lines.hold(p, line), "and so it does when the hook is put away");

        h.setBlock(stone, Blocks.AIR);
        h.setBlock(far, Blocks.STONE);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(grapnel));
        h.assertTrue(Lines.cast(p, grapnel.hook()) == null, "stone past its reach is out of reach");
        h.setBlock(far, Blocks.AIR);
        Lines.release(p);
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "gadget")
    public static void theVoidAnchorHoldsInOpenAir(GameTestHelper h) {
        HookItem anchor = hook("void_anchor");
        ServerPlayer p = wearer(h, null);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(anchor));
        Vec3 high = h.absoluteVec(new Vec3(0.5, 10, 0.5));
        p.moveTo(high.x, high.y, high.z);
        p.lookAt(EntityAnchorArgument.Anchor.EYES, h.absoluteVec(new Vec3(0.5, 60, 0.5)));
        Lines.Line line = Lines.cast(p, anchor.hook());
        h.assertTrue(line != null && line.block() == null, "it holds in nothing");
        h.assertTrue(Math.abs(line.anchor().distanceTo(p.getEyePosition()) - line.reach()) < 1e-6, "at the end of its reach");
        h.assertTrue(Lines.hold(p, line), "and goes on holding");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "gadget")
    public static void aBarbedGrapnelBringsASmallCreatureIn(GameTestHelper h) {
        HookItem barbed = hook("barbed_grapnel");
        // hen and thrower in the template's own column, the hen overhead: its chunk is the one loaded (gametest/Arena)
        Chicken hen = h.spawnWithNoFreeWill(EntityType.CHICKEN, new BlockPos(0, 7, 0));
        Vec3 under = h.absoluteVec(new Vec3(0.5, 2, 0.5));
        ServerPlayer p = wearer(h, null);
        p.moveTo(under.x, under.y, under.z);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(barbed));
        p.lookAt(EntityAnchorArgument.Anchor.EYES, hen.position().add(0, hen.getBbHeight() / 2, 0));
        Lines.Line line = Lines.cast(p, barbed.hook());
        h.assertTrue(line != null && line.target() == hen.getId(), "the barbs bite the hen");
        h.assertFalse(line.draws(), "a hen is small: it comes to the thrower");
        h.assertTrue(Lines.hold(p, line), "the line holds");
        Vec3 pull = hen.getDeltaMovement(), toward = p.position().subtract(hen.position());
        h.assertTrue(pull.dot(toward) > 0, "and the hen is drawn toward them");

        ServerPlayer plain = wearer(h, null);
        HookItem grapnel = hook("hemp_grapnel");
        plain.moveTo(under.x, under.y, under.z);
        plain.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(grapnel));
        plain.lookAt(EntityAnchorArgument.Anchor.EYES, hen.position().add(0, hen.getBbHeight() / 2, 0));
        Lines.Line through = Lines.cast(plain, grapnel.hook());
        h.assertTrue(through == null || through.target() < 0, "a plain grapnel bites no creature");
        h.succeed();
    }
}
