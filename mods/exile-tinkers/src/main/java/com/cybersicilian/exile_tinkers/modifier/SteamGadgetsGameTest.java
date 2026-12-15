package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;

/**
 * The Steampunk prefab's gadgets (#3020, {@link SteamGadgets}): each runs only on steam and spends it. The pieces are
 * the prefab's own items, so each test also checks the piece is born with its gadget.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class SteamGadgetsGameTest {
    private SteamGadgetsGameTest() {
    }

    /** A steampunk piece born with {@code gadget}, holding {@code mb} of steam. */
    private static ItemStack piece(GameTestHelper helper, String slot, ModifierId gadget, int mb) {
        var item = BuiltInRegistries.ITEM.get(ExileTinkers.id("steampunk_" + slot));
        helper.assertTrue(item instanceof IModifiable, "steampunk_" + slot + " is a Tinkers piece");
        ItemStack stack = ToolBuildHandler.buildItemRandomMaterials((IModifiable) item, helper.getLevel().random);
        helper.assertTrue(Worn.has(stack, gadget), "steampunk_" + slot + " is born with " + gadget);
        SteamGadgets.setSteam(stack, mb);
        return stack;
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void steamJetCatchesAFall(GameTestHelper helper) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        ItemStack boots = piece(helper, "boots", SteamGadgets.JET, 100);
        pig.setItemSlot(EquipmentSlot.FEET, boots);
        float full = pig.getHealth();
        pig.causeFallDamage(10, 1, helper.getLevel().damageSources().fall());
        helper.assertTrue(pig.getHealth() == full, "a steam jet with steam takes no fall damage");
        helper.assertTrue(SteamGadgets.steam(boots) == 100 - 10 * SteamGadgets.JET_MB_PER_BLOCK, "the catch spends steam");
        SteamGadgets.setSteam(boots, 0);
        pig.causeFallDamage(10, 1, helper.getLevel().damageSources().fall());
        helper.assertTrue(pig.getHealth() < full, "dry boots catch nothing");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void radarLightsHostiles(GameTestHelper helper) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 1, 3));
        ItemStack helmet = piece(helper, "helmet", SteamGadgets.RADAR, 0);
        pig.setItemSlot(EquipmentSlot.HEAD, helmet);
        helper.assertTrue(SteamGadgets.ping(pig) == 0 && !zombie.hasEffect(MobEffects.GLOWING), "a dry radar sees nothing");
        SteamGadgets.setSteam(helmet, 50);
        helper.assertTrue(SteamGadgets.ping(pig) >= 1 && zombie.hasEffect(MobEffects.GLOWING), "the radar lights a zombie");
        helper.assertTrue(SteamGadgets.steam(helmet) == 50 - SteamGadgets.RADAR_MB, "the sweep spends steam");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void clockStrikesEachHour(GameTestHelper helper) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        ItemStack chest = piece(helper, "chestplate", SteamGadgets.CLOCK, 10);
        pig.setItemSlot(EquipmentSlot.CHEST, chest);
        helper.assertTrue(!SteamGadgets.tickClock(pig, 500), "putting it on sets the hands, no strike");
        helper.assertTrue(!SteamGadgets.tickClock(pig, 900), "no strike within the hour");
        helper.assertTrue(SteamGadgets.tickClock(pig, 1000), "it strikes the new hour");
        helper.assertTrue(SteamGadgets.steam(chest) == 10 - SteamGadgets.CLOCK_MB, "a strike spends steam");
        SteamGadgets.setSteam(chest, 0);
        helper.assertTrue(!SteamGadgets.tickClock(pig, 2000), "a dry clock is silent");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void steamJumpKicksOnceAFlight(GameTestHelper helper) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        ItemStack legs = piece(helper, "leggings", SteamGadgets.JUMP, SteamGadgets.JUMP_MB * 2);
        pig.setItemSlot(EquipmentSlot.LEGS, legs);
        pig.setOnGround(true);
        helper.assertTrue(!SteamGadgets.secondJump(pig), "no second jump from the ground");
        helper.assertTrue(SteamGadgets.steam(legs) == SteamGadgets.JUMP_MB * 2, "and no steam spent on it");
        pig.setOnGround(false);
        pig.fallDistance = 6;
        helper.assertTrue(SteamGadgets.secondJump(pig), "leggings with steam kick in mid-air");
        helper.assertTrue(pig.getDeltaMovement().y >= SteamGadgets.SECOND_JUMP, "the kick throws the wearer up");
        helper.assertTrue(pig.fallDistance == 0, "the fall so far is forgotten");
        helper.assertTrue(SteamGadgets.steam(legs) == SteamGadgets.JUMP_MB, "for one burst of steam");
        helper.assertTrue(!SteamGadgets.secondJump(pig), "once a flight");
        SteamGadgets.landed(pig);
        helper.assertTrue(SteamGadgets.secondJump(pig), "standing again gives the next flight its kick");
        SteamGadgets.landed(pig);
        helper.assertTrue(!SteamGadgets.secondJump(pig), "the last burst spent the steam");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aBoilerFillsWornPieces(GameTestHelper helper) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        ItemStack boots = piece(helper, "boots", SteamGadgets.JET, 0);
        pig.setItemSlot(EquipmentSlot.FEET, boots);
        helper.assertTrue(!SteamGadgets.fill(pig, 0), "no boiler, no steam");
        helper.assertTrue(SteamGadgets.fill(pig, 2), "a working boiler fills the piece");
        helper.assertTrue(SteamGadgets.steam(boots) == SteamGadgets.FILL_BASE + 2 * SteamGadgets.FILL_PER_HEAT, "by its heat");
        SteamGadgets.setSteam(boots, SteamGadgets.CAPACITY + 50);
        helper.assertTrue(SteamGadgets.steam(boots) == SteamGadgets.CAPACITY, "a piece holds no more than its capacity");
        helper.succeed();
    }
}
