package com.cybersicilian.exile_core.trinket;

import com.cybersicilian.exile.rules.gadget.Trinkets;
import com.cybersicilian.exile.rules.gadget.Trinkets.Verb;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_core.body.BodyTemperature;
import com.cybersicilian.exile_core.spellcraft.SpellBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The sixteen worn pieces ({@link Pieces}) on the server: each verb is called as its event would call it, on a fake
 * player who wears the piece on the chest (an armour slot counts as worn without the accessory mod). The arithmetic
 * is tested in exile-rules ({@code TrinketsTest}); the fins and the soles are the wearer's own client and have only
 * that. Everything stays in the template's own column, the one chunk sure to be loaded.
 */
@PrefixGameTestTemplate(false)
public final class TrinketGameTest {
    private TrinketGameTest() {}

    /** A fresh fake player at {@code y} in the test's column, wearing the piece for {@code verb} (or nothing). */
    private static ServerPlayer wearer(GameTestHelper h, Verb verb, double y) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "trinket"));
        for (EquipmentSlot slot : EquipmentSlot.values()) p.setItemSlot(slot, ItemStack.EMPTY);
        p.getInventory().clearContent();
        if (verb != null) p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Pieces.item(verb)));
        Vec3 at = h.absoluteVec(new Vec3(0.5, y, 0.5));
        p.moveTo(at.x, at.y, at.z, 0, 0);
        p.setOnGround(false);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        p.setHealth(p.getMaxHealth());
        return p;
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "trinket")
    public static void everyPieceIsAnItemWithItsVerbThatThePoolTakes(GameTestHelper h) {
        h.assertTrue(Pieces.PIECES.size() == Trinkets.ALL.size(), "every piece in the rules is an item");
        for (Verb verb : Verb.values()) {
            ItemStack stack = new ItemStack(Pieces.item(verb));
            h.assertTrue(stack.is(Pieces.tag(verb)), verb + ": the piece does its verb");
            h.assertTrue(stack.is(AccessoryPool.EXTRA), verb + ": the pool takes it");
            for (Verb other : Verb.values()) {
                if (other != verb) h.assertFalse(stack.is(Pieces.tag(other)), verb + " does " + other + " too");
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "trinket")
    public static void stompersGiveTheFallToWhatTheyLandOn(GameTestHelper h) {
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(0, 2, 0));
        float before = pig.getHealth();
        ServerPlayer bare = wearer(h, null, 2.8);
        h.assertFalse(Wards.stomp(bare, 6), "no stompers, no stomp");
        ServerPlayer p = wearer(h, Verb.STOMP, 2.8);
        h.assertFalse(Wards.stomp(p, 1), "a step down stomps nothing");
        h.assertTrue(pig.getHealth() == before, "the pig is unharmed so far");
        p.fallDistance = 6;
        h.assertTrue(Wards.stomp(p, 6), "a fall onto a creature is a stomp");
        h.assertTrue(pig.getHealth() < before, "the pig took the fall");
        h.assertTrue(p.fallDistance == 0 && p.getDeltaMovement().y > 0, "and the wearer bounced off unharmed");
        pig.discard();
        h.assertFalse(Wards.stomp(p, 6), "with nothing underfoot the fall is the wearer's own");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "trinket")
    public static void blastBootsSpareOnlyTheWearersOwnBlast(GameTestHelper h) {
        ServerPlayer p = wearer(h, Verb.BLAST, 2);
        ServerPlayer bare = wearer(h, null, 2);
        h.assertTrue(Wards.ownBlast(p, p.damageSources().explosion(p, p)), "their own blast doesn't harm them");
        h.assertFalse(Wards.ownBlast(p, p.damageSources().explosion(null, null)), "a blast nobody set does");
        h.assertFalse(Wards.ownBlast(p, p.damageSources().explosion(bare, bare)), "another's blast does");
        h.assertFalse(Wards.ownBlast(p, p.damageSources().playerAttack(p)), "a blow is no blast");
        h.assertFalse(Wards.ownBlast(bare, bare.damageSources().explosion(bare, bare)), "no boots, no sparing");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "trinket")
    public static void theBracerGuardsTheFrontAndBaresTheBack(GameTestHelper h) {
        ServerPlayer p = wearer(h, Verb.FLANK, 2);   // faces +z
        var kind = p.damageSources().generic().typeHolder();
        DamageSource front = new DamageSource(kind, p.position().add(0, 0, 3));
        DamageSource back = new DamageSource(kind, p.position().add(0, 0, -3));
        DamageSource side = new DamageSource(kind, p.position().add(3, 0, 0));
        h.assertTrue(Wards.warded(p, front, 10) == 10 * Trinkets.FLANK_FRONT, "a blow from the front harms less");
        h.assertTrue(Wards.warded(p, back, 10) == 10 * Trinkets.FLANK_BACK, "a blow from behind harms more");
        h.assertTrue(Wards.warded(p, side, 10) == 10, "a blow from the side is as it was");
        h.assertTrue(Wards.warded(p, p.damageSources().generic(), 10) == 10, "harm from nowhere is as it was");
        ServerPlayer bare = wearer(h, null, 2);
        h.assertTrue(Wards.warded(bare, back, 10) == 10, "no bracer, no turn");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "trinket")
    public static void thePhylacteryPaysInManaAndTheCuffFillsTheBarFromHealth(GameTestHelper h) {
        SpellBody body = Spellcraft.body();
        ServerPlayer aegis = wearer(h, Verb.AEGIS, 2);
        ServerPlayer cuff = wearer(h, Verb.BLOOD, 2);
        float max = body.maxMana(cuff);
        if (max <= 0) {   // no mana bar in this run: both pieces do nothing
            h.assertTrue(Wards.warded(aegis, aegis.damageSources().generic(), 8) == 8, "no mana, the blow lands whole");
            h.assertFalse(Wards.bleed(cuff), "no bar to fill, no blood drawn");
            h.succeed();
            return;
        }
        body.addMana(aegis, -body.mana(aegis));
        h.assertTrue(Wards.warded(aegis, aegis.damageSources().generic(), 8) == 8, "an empty bar pays for nothing");
        body.addMana(aegis, 30);
        float had = body.mana(aegis);
        h.assertTrue(had >= 12, "the test's wearer holds mana: " + had);
        h.assertTrue(Wards.warded(aegis, aegis.damageSources().generic(), 4) == 0, "mana pays for the whole blow");
        h.assertTrue(Math.abs(had - body.mana(aegis) - 4 * Trinkets.AEGIS_PRICE) < 0.01, "at 3 mana a point");
        ServerPlayer bare = wearer(h, null, 2);
        body.addMana(bare, 30);
        h.assertTrue(Wards.warded(bare, bare.damageSources().generic(), 4) == 4, "no phylactery, the blow lands whole");

        body.addMana(cuff, -body.mana(cuff));
        h.assertTrue(Wards.bleed(cuff), "an empty bar is filled from the wearer's health");
        h.assertTrue(body.mana(cuff) >= max * Trinkets.BLOOD_GIVES - 0.01, "by a quarter of the bar: " + body.mana(cuff));
        h.assertFalse(Wards.bleed(cuff), "a bar a quarter full draws no more blood");
        body.addMana(bare, -body.mana(bare));
        h.assertFalse(Wards.bleed(bare), "no cuff, no blood drawn");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "trinket")
    public static void theCapMendsItsWearer(GameTestHelper h) {
        ServerPlayer p = wearer(h, Verb.MEND, 2);
        p.setHealth(10);
        Wards.mendNow(p);
        h.assertTrue(p.getHealth() == 10 + Trinkets.MEND_AMOUNT, "one beat mends a little");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "trinket")
    public static void theCharmSwingsFasterTheBarerTheBag(GameTestHelper h) {
        ServerPlayer p = wearer(h, Verb.LIGHT, 2);
        AttributeInstance speed = p.getAttribute(Attributes.ATTACK_SPEED);
        double plain = speed.getValue();
        Wards.lighten(p);
        double bare = speed.getValue();
        h.assertTrue(Math.abs(bare - plain * (1 + Trinkets.LIGHT_MOST)) < 1e-6, "an empty bag swings fastest: " + bare);
        for (int i = 0; i < p.getInventory().items.size(); i++) p.getInventory().items.set(i, new ItemStack(Items.COBBLESTONE));
        Wards.lighten(p);
        h.assertTrue(Math.abs(speed.getValue() - plain) < 1e-6, "a full bag swings as ever");
        p.getInventory().clearContent();
        p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        Wards.lighten(p);
        h.assertTrue(Math.abs(speed.getValue() - plain) < 1e-6, "the bonus leaves with the charm");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "trinket")
    public static void theMittThrowsFasterAndLeavesArrowsAlone(GameTestHelper h) {
        ServerPlayer p = wearer(h, Verb.PITCH, 2);
        Snowball ball = new Snowball(h.getLevel(), p);
        ball.setDeltaMovement(0, 0, 1);
        h.assertTrue(Wards.pitch(p, ball), "a thrown thing is pitched");
        h.assertTrue(Math.abs(ball.getDeltaMovement().z - Trinkets.PITCH_SPEED) < 1e-6, "it leaves the hand faster");
        var arrow = new net.minecraft.world.entity.projectile.Arrow(h.getLevel(), p, new ItemStack(Items.ARROW), null);
        arrow.setDeltaMovement(0, 0, 1);
        h.assertFalse(Wards.pitch(p, arrow), "an arrow is shot, not thrown");
        ServerPlayer bare = wearer(h, null, 2);
        Snowball plain = new Snowball(h.getLevel(), bare);
        plain.setDeltaMovement(0, 0, 1);
        h.assertFalse(Wards.pitch(bare, plain), "no mitt, no pitch");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "trinket")
    public static void theGreavesLeapFromTheGroundByHowLongTheyWereHeld(GameTestHelper h) {
        ServerPlayer p = wearer(h, Verb.COIL, 2);
        h.assertFalse(Footing.leap(p, Trinkets.COIL_FULL), "no leap from the air");
        p.setOnGround(true);
        h.assertFalse(Footing.leap(p, Trinkets.COIL_MIN - 1), "a tap of sneak coils nothing");
        h.assertTrue(Footing.leap(p, Trinkets.COIL_FULL), "a full coil leaps");
        h.assertTrue(Math.abs(p.getDeltaMovement().y - Trinkets.leap(Trinkets.COIL_FULL)) < 1e-6, "as high as the rule says");
        h.assertTrue(Footing.sprung(p) > 4, "and the greaves take the leap's own fall");
        ServerPlayer bare = wearer(h, null, 2);
        bare.setOnGround(true);
        h.assertFalse(Footing.leap(bare, Trinkets.COIL_FULL), "no greaves, no leap");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "trinket")
    public static void theBeltSpinsAFloorThatFrays(GameTestHelper h) {
        BlockPos under = new BlockPos(0, 5, 0);
        ServerPlayer bare = wearer(h, null, 6);
        h.assertFalse(Spun.spin(bare), "no belt, no web");
        ServerPlayer p = wearer(h, Verb.WEB, 6);
        h.assertTrue(Spun.spin(p), "the belt spins under a falling wearer");
        h.assertTrue(h.getBlockState(under).is(Spun.WEB.get()), "a sheet of web is under their feet");
        h.assertFalse(Spun.spin(p), "the belt rests before it spins again");
        BlockPos abs = h.absolutePos(under);
        h.getLevel().getBlockState(abs).tick(h.getLevel(), abs, h.getLevel().getRandom());
        h.assertTrue(h.getBlockState(under).isAir(), "the web frays to nothing when its time comes");
        for (BlockPos at : BlockPos.betweenClosed(abs.offset(-1, 0, -1), abs.offset(1, 0, 1))) {
            if (h.getLevel().getBlockState(at).is(Spun.WEB.get())) h.getLevel().removeBlock(at, false);
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "trinket")
    public static void theMaskRaisesOneFallenFoeAtATime(GameTestHelper h) {
        ServerPlayer p = wearer(h, Verb.MOURN, 2);
        Zombie first = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(0, 2, 0));
        Zombie second = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(0, 2, 0));
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(0, 2, 0));
        ServerPlayer bare = wearer(h, null, 2);
        h.assertTrue(Mourned.raise(bare, first) == null, "no mask, nothing rises");
        h.assertTrue(Mourned.raise(p, pig) == null, "a beast is no foe");
        Mob risen = Mourned.raise(p, first);
        h.assertTrue(risen != null && risen.getType() == EntityType.ZOMBIE && risen.isAlive(), "a fallen foe rises as its kind");
        h.assertTrue(Mourned.isRisen(risen) && Mourned.risenOf(p) == risen, "it is the wearer's");
        h.assertTrue(Mourned.raise(p, second) == null, "one mask raises one at a time");
        h.assertTrue(Mourned.raise(p, risen) == null, "the risen don't rise again");
        risen.setTarget(bare);
        h.assertTrue(risen.getTarget() != bare, "the risen can't turn on a player");
        Mourned.expire(risen);
        Mourned.thinkNow(risen);
        h.assertTrue(risen.isRemoved() && Mourned.risenOf(p) == null, "its time up, it falls again");
        first.discard();
        second.discard();
        pig.discard();
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "trinket")
    public static void thePebbleHoldsTheFireOrTheSnowItSatBy(GameTestHelper h) {
        ServerPlayer p = wearer(h, Verb.HEARTH, 3);
        ItemStack pebble = p.getItemBySlot(EquipmentSlot.CHEST);
        h.setBlock(new BlockPos(0, 2, 0), Blocks.CAMPFIRE);
        Hearth.second(p);
        h.assertTrue(pebble.getOrDefault(Pieces.HELD_HEAT.get(), 0) == Trinkets.HEARTH_SECONDS, "by a fire the pebble warms through");
        h.assertTrue(BodyTemperature.warmedInside(p), "and warms its wearer");
        h.setBlock(new BlockPos(0, 2, 0), Blocks.SNOW_BLOCK);
        Hearth.second(p);
        h.assertTrue(pebble.getOrDefault(Pieces.HELD_HEAT.get(), 0) == -Trinkets.HEARTH_SECONDS, "on snow it takes the cold");
        h.assertTrue(BodyTemperature.cooledInside(p), "and cools its wearer");
        h.setBlock(new BlockPos(0, 2, 0), Blocks.STONE);
        Hearth.second(p);
        h.assertTrue(pebble.getOrDefault(Pieces.HELD_HEAT.get(), 0) == -Trinkets.HEARTH_SECONDS + 1, "away from both it fades a second at a time");
        h.setBlock(new BlockPos(0, 2, 0), Blocks.AIR);
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "trinket")
    public static void theNoseShowsWhereACreatureHasBeen(GameTestHelper h) {
        ServerPlayer p = wearer(h, Verb.SCENT, 2);
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(0, 2, 0));
        Scent.sniff(p);
        int before = Scent.sniff(p);
        pig.moveTo(pig.getX(), pig.getY() + 3, pig.getZ());
        int after = Scent.sniff(p);
        h.assertTrue(after == before + 1, "a creature that moved leaves one more track: " + before + " then " + after);
        pig.discard();
        h.succeed();
    }
}
