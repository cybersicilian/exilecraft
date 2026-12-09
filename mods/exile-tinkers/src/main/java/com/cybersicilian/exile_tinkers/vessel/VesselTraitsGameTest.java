package com.cybersicilian.exile_tinkers.vessel;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;

/**
 * The vessel trait verbs (#2401), one test each, on wands built from the trait's material: a copper shaft leaps a
 * lightning hit to the next creature, a silver binding sets a holy-struck zombie alight, a scorched stone shaft turns
 * away the holder's own fire, a starglass crystal's bolt lights the air it passes, and a shardglass crystal shuffles.
 * The spell schools' damage tags are Iron's, absent here, so the tests call the verbs with the school given.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class VesselTraitsGameTest {
    private static final GameProfile CASTER = new GameProfile(UUID.fromString("5f0c2b1e-7a44-4c3e-9d6b-24010000aa01"), "[vessel caster]");

    private VesselTraitsGameTest() {}

    @GameTest(template = "empty")
    public static void aCopperShaftLeapsALightningHit(GameTestHelper h) {
        ServerPlayer p = caster(h, wand("exile_tinkers:starglass", "tconstruct:copper", "tconstruct:string"));
        Pig first = h.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        Pig next = h.spawn(EntityType.PIG, new BlockPos(3, 1, 1));
        float before = next.getHealth();
        VesselTraits.answer(p, first, p.damageSources().playerAttack(p), 3f, true, false);
        h.assertTrue(next.getHealth() < before, "the second pig took the leap");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aSilverBindingBurnsTheUndead(GameTestHelper h) {
        ServerPlayer p = caster(h, wand("exile_tinkers:starglass", "tconstruct:wood", "tconstruct:silver"));
        Zombie z = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));   // no daylight burning to confuse it
        z.clearFire();
        Pig pig = h.spawn(EntityType.PIG, new BlockPos(3, 1, 1));
        DamageSource src = p.damageSources().playerAttack(p);
        VesselTraits.answer(p, z, src, 2f, false, true);
        VesselTraits.answer(p, pig, src, 2f, false, true);
        h.assertTrue(z.isOnFire(), "the zombie burns");
        h.assertFalse(pig.isOnFire(), "the living pig does not");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aScorchedStoneShaftTurnsAwayYourOwnFire(GameTestHelper h) {
        ServerPlayer p = caster(h, wand("exile_tinkers:starglass", "tconstruct:scorched_stone", "tconstruct:string"));
        DamageSource own = new DamageSource(p.damageSources().inFire().typeHolder(), p);
        DamageSource other = p.damageSources().inFire();
        h.assertTrue(VesselTraits.shields(p, own), "your own fire is turned away");
        h.assertFalse(VesselTraits.shields(p, other), "a stranger's fire still burns");
        h.assertFalse(VesselTraits.shields(caster(h, wand("exile_tinkers:starglass", "tconstruct:wood", "tconstruct:string")), own),
                "a wooden shaft has no Heatsink");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aStarglassBoltLightsItsWay(GameTestHelper h) {
        h.assertTrue(VesselTraits.has(wand("exile_tinkers:starglass", "tconstruct:wood", "tconstruct:string"), VesselTraits.BRIGHT),
                "a starglass crystal is Bright");
        Snowball bolt = h.spawn(EntityType.SNOWBALL, new Vec3(1.5, 3.5, 1.5));
        bolt.setNoGravity(true);
        bolt.setDeltaMovement(Vec3.ZERO);
        VesselTraits.follow(bolt);
        h.succeedWhen(() -> h.assertBlockPresent(Blocks.LIGHT, new BlockPos(1, 3, 1)));
    }

    @GameTest(template = "empty")
    public static void aShardglassCrystalShuffles(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        if (!Vessels.stats(wand("exile_tinkers:shardglass", "tconstruct:wood", "tconstruct:string"), false).shuffle())
            wrong.add("shardglass does not shuffle");
        if (Vessels.stats(wand("exile_tinkers:starglass", "tconstruct:wood", "tconstruct:string"), false).shuffle())
            wrong.add("starglass shuffles");
        if (!wrong.isEmpty()) h.fail(String.join("; ", wrong));
        else h.succeed();
    }

    private static ServerPlayer caster(GameTestHelper h, ItemStack wand) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), CASTER);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 1, 4)));
        p.moveTo(at.x, at.y, at.z);
        p.setItemInHand(InteractionHand.MAIN_HAND, wand);
        return p;
    }

    private static ItemStack wand(String... materials) {
        List<MaterialVariant> parts = new ArrayList<>();
        for (String m : materials) parts.add(MaterialVariant.of(MaterialVariantId.parse(m)));
        return ToolBuildHandler.buildItemFromMaterials(Vessels.WAND.get(), new MaterialNBT(parts));
    }
}
