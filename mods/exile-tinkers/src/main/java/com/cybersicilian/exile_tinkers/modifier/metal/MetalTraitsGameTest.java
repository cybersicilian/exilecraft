package com.cybersicilian.exile_tinkers.modifier.metal;

import com.cybersicilian.exile.rules.gear.MetalVerbs;
import com.cybersicilian.exile_core.gear.ChargeCells;
import com.cybersicilian.exile_core.storage.StorageRules;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The six mod metals' traits (#3511), one test a verb. Nickel and titanium load with the pack's own tags, so their
 * tests build the real material; energite, sky steel, prometheum and iridium load only with their mods (Oritech, MEGA
 * Cells, CelesTech), which a dev run may lack, so those tests put the trait on an iron pick and check the material
 * only when its mod is there. Not checked here: the right click that links an Entangled tool, a real block broken
 * with a Dynamo tool, and how each verb feels (play checks).
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class MetalTraitsGameTest {
    private MetalTraitsGameTest() {
    }

    /** Nickel: a full hit pulls the weapon from a mob's hand, and it is back after five seconds and before death. */
    @GameTest(template = "empty", timeoutTicks = 160)
    public static void aNickelHeadDisarmsAMob(GameTestHelper helper) {
        ItemStack pick = build(helper, "tconstruct:pickaxe", "exile_tinkers:nickel", "tconstruct:wood", "tconstruct:wood");
        helper.assertTrue(level(pick, MetalTraits.DISARMING) == 1, "a nickel head gives Disarming");
        helper.assertTrue(level(ironPick(helper, null), MetalTraits.DISARMING) == 0, "an iron head doesn't");

        // A husk, so five seconds under the sky do not burn it.
        Husk armed = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(1, 1, 1));
        armed.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
        TestPlayers.TestPlayer smith = TestPlayers.spawn(helper,
                Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, 1, 1))), "disarming_test");
        smith.setItemInHand(InteractionHand.MAIN_HAND, pick);
        ToolAttackUtil.attackEntity(ToolStack.from(pick), smith, InteractionHand.MAIN_HAND, armed,
                ToolAttackUtil.NO_COOLDOWN, false);
        TestPlayers.remove(smith);
        helper.assertTrue(DisarmingModifier.disarmed(armed), "a full hit disarms it");
        helper.assertTrue(armed.getMainHandItem().isEmpty(), "its hand is empty");
        helper.assertFalse(DisarmingModifier.disarm(armed), "an empty hand has nothing more to pull");

        // A mob that dies disarmed has its weapon back first, so its drops are what they would have been.
        Zombie doomed = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        helper.assertFalse(DisarmingModifier.disarm(doomed), "a bare-handed mob is not disarmed");
        doomed.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BONE));
        helper.assertTrue(DisarmingModifier.disarm(doomed), "an armed one is");
        DisarmingModifier.onDeath(new LivingDeathEvent(doomed, doomed.damageSources().generic()));
        helper.assertTrue(doomed.getMainHandItem().is(Items.BONE), "it dies with its weapon in hand");
        helper.assertFalse(DisarmingModifier.disarmed(doomed), "and is no longer counted disarmed");
        doomed.discard();

        helper.runAfterDelay(MetalVerbs.DISARM_TICKS + 5, () -> {
            helper.assertTrue(armed.getMainHandItem().is(Items.STICK), "after five seconds the weapon is back in its hand");
            helper.assertFalse(DisarmingModifier.disarmed(armed), "and it is armed again");
            armed.discard();
            helper.succeed();
        });
    }

    /** Energite: work makes charge, and it goes to the off hand first, then the first carried thing that takes it. */
    @GameTest(template = "empty")
    public static void aDynamoChargesWhatYouCarry(GameTestHelper helper) {
        materialCarries(helper, "oritech", "exile_tinkers:energite", MetalTraits.DYNAMO);
        ItemStack pick = ironPick(helper, MetalTraits.DYNAMO);
        helper.assertTrue(MetalTraits.on(pick, MetalTraits.DYNAMO), "the pick carries Dynamo");

        TestPlayers.TestPlayer smith = TestPlayers.spawn(helper,
                Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, 1, 0))), "dynamo_test");
        smith.setItemInHand(InteractionHand.MAIN_HAND, pick);
        helper.assertValueEqual(Dynamo.charge(smith, 100), 0, "charge taken with nothing to charge");

        ItemStack carried = new ItemStack(ChargeCells.CELL.get());
        smith.getInventory().setItem(5, carried);
        int stone = MetalVerbs.chargeForBlock(1.5F);
        helper.assertValueEqual(Dynamo.charge(smith, stone), stone, "charge a carried cell takes for a block of stone");
        helper.assertValueEqual(ChargeCells.charge(carried), stone, "charge in the carried cell");

        ItemStack offhand = new ItemStack(ChargeCells.CELL.get());
        smith.setItemInHand(InteractionHand.OFF_HAND, offhand);
        int blow = MetalVerbs.chargeForBlow(8.0F);
        helper.assertValueEqual(Dynamo.charge(smith, blow), blow, "charge the off hand takes for a blow");
        helper.assertValueEqual(ChargeCells.charge(offhand), blow, "charge in the off-hand cell");
        helper.assertValueEqual(ChargeCells.charge(carried), stone, "charge in the carried cell, which waits its turn");
        helper.assertValueEqual(Dynamo.charge(smith, 0), 0, "charge from no work");
        TestPlayers.remove(smith);
        helper.succeed();
    }

    /** Sky steel: what a killing blow did not need lands with the next blow, once. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aKillingBlowsSurplusIsHeldOver(GameTestHelper helper) {
        materialCarries(helper, "megacells", "exile_tinkers:sky_steel", MetalTraits.HOLDOVER);
        TestPlayers.TestPlayer smith = TestPlayers.spawn(helper,
                Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, 1, 1))), "holdover_test");
        smith.setItemInHand(InteractionHand.MAIN_HAND, ironPick(helper, MetalTraits.HOLDOVER));

        Pig first = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        first.hurt(smith.damageSources().playerAttack(smith), 1.0F);
        helper.assertTrue(first.isAlive() && Holdover.held(smith) == 0.0F, "a blow that does not kill holds nothing over");
        first.invulnerableTime = 0;
        first.setHealth(2.0F);
        first.hurt(smith.damageSources().playerAttack(smith), 6.0F);
        float held = Holdover.held(smith);
        helper.assertTrue(!first.isAlive(), "the second blow kills");
        helper.assertTrue(held > 0.0F && held <= first.getMaxHealth(),
                "the kill's surplus is held, and no more than the pig's whole health (held " + held + ")");

        Pig second = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        Pig control = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        float before = second.getHealth();
        second.hurt(smith.damageSources().playerAttack(smith), 1.0F);
        float withHeld = before - second.getHealth();
        helper.assertTrue(Holdover.held(smith) == 0.0F, "the held blow is spent");
        float plainBefore = control.getHealth();
        control.hurt(smith.damageSources().playerAttack(smith), 1.0F);
        float plain = plainBefore - control.getHealth();
        helper.assertTrue(withHeld > plain + held * 0.5F,
                "the next blow lands with what was held (plain " + plain + ", held " + held + ", landed " + withHeld + ")");

        // An empty hand holds nothing: the surplus belongs to the tool's trait, not to the smith.
        smith.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        control.invulnerableTime = 0;
        control.setHealth(1.0F);
        control.hurt(smith.damageSources().playerAttack(smith), 6.0F);
        helper.assertTrue(Holdover.held(smith) == 0.0F, "a kill without the trait holds nothing over");
        TestPlayers.remove(smith);
        first.discard();
        second.discard();
        control.discard();
        helper.succeed();
    }

    /** Prometheum: a linked tool's drops arrive in its container; what does not fit, or has nowhere to go, stays. */
    @GameTest(template = "empty")
    public static void anEntangledToolSendsItsDropsToItsContainer(GameTestHelper helper) {
        materialCarries(helper, "oritech", "exile_tinkers:prometheum", MetalTraits.ENTANGLED);
        ItemStack pick = ironPick(helper, MetalTraits.ENTANGLED);
        BlockPos chest = new BlockPos(1, 1, 1);
        helper.setBlock(chest, Blocks.BARREL);
        Level level = helper.getLevel();
        helper.assertTrue(Entangled.linked(pick, level.getServer()) == null, "an unlinked tool sends nothing anywhere");
        Entangled.link(pick, level, helper.absolutePos(chest));
        IItemHandler into = Entangled.linked(pick, level.getServer());
        helper.assertTrue(into != null, "a linked tool finds its container (a barrel with an item handler)");

        // The pack's chest rule (Exile Core StorageRules: item containers refuse placeable blocks) holds at the far
        // end too, so the drops sent here are items: raw ore and flint, not cobblestone.
        Vec3 at = helper.absoluteVec(new Vec3(0.5, 1.0, 0.5));
        List<ItemEntity> drops = new ArrayList<>(Arrays.asList(
                new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.RAW_COPPER, 3)),
                new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.FLINT))));
        helper.assertValueEqual(Entangled.send(drops, into), 2, "stacks sent whole");
        helper.assertTrue(drops.isEmpty(), "nothing is left to drop");
        int ore = 0, flint = 0;
        for (int slot = 0; slot < into.getSlots(); slot++) {
            ItemStack in = into.getStackInSlot(slot);
            if (in.is(Items.RAW_COPPER)) ore += in.getCount();
            if (in.is(Items.FLINT)) flint += in.getCount();
        }
        helper.assertTrue(ore == 3 && flint == 1, "the container holds them (" + ore + " raw copper, " + flint + " flint)");

        // A block is sent only where the container takes blocks: a barrel under the chest rule leaves it a drop.
        ItemStack cobble = new ItemStack(Items.COBBLESTONE, 3);
        boolean refused = StorageRules.refusedInItemStorage(cobble);
        List<ItemEntity> blocks = new ArrayList<>(List.of(new ItemEntity(level, at.x, at.y, at.z, cobble)));
        helper.assertValueEqual(Entangled.send(blocks, into), refused ? 0 : 1,
                "block stacks sent to a barrel (the chest rule refuses blocks: " + refused + ")");
        helper.assertTrue(refused ? blocks.size() == 1 && blocks.get(0).getItem().getCount() == 3 : blocks.isEmpty(),
                "a block the barrel refuses stays a whole drop; one it takes is gone");

        // Fill it, and the next drop has nowhere to go and stays a drop.
        for (int slot = 0; slot < into.getSlots(); slot++) {
            into.insertItem(slot, new ItemStack(Items.STICK, 64), false);
        }
        for (int slot = 0; slot < into.getSlots(); slot++) {
            helper.assertTrue(into.getStackInSlot(slot).getCount() >= into.getStackInSlot(slot).getMaxStackSize()
                    || !into.insertItem(slot, new ItemStack(Items.BONE), true).isEmpty(), "the barrel is full at slot " + slot);
        }
        List<ItemEntity> more = new ArrayList<>(List.of(new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.BONE, 2))));
        helper.assertValueEqual(Entangled.send(more, into), 0, "stacks sent into a full container");
        helper.assertTrue(more.size() == 1 && more.get(0).getItem().getCount() == 2, "what does not fit stays a drop");

        // Break the container, and the link has nothing at its end.
        helper.getLevel().removeBlockEntity(helper.absolutePos(chest));
        helper.setBlock(chest, Blocks.AIR);
        helper.assertTrue(Entangled.linked(pick, level.getServer()) == null, "a broken container ends the sending");
        helper.assertValueEqual(Entangled.send(more, null), 0, "stacks sent nowhere");
        helper.succeed();
    }

    /** Titanium: the plate takes a burn for the wearer and pays for it; other harm is the wearer's own. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void titaniumPlateTakesTheBurn(GameTestHelper helper) {
        ItemStack plate = build(helper, "tconstruct:plate_chestplate", "exile_tinkers:titanium", "exile_tinkers:titanium");
        helper.assertTrue(MetalTraits.on(plate, MetalTraits.ABLATIVE), "a titanium plate gives Ablative");

        Husk wearer = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(1, 1, 1));
        Husk bare = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(1, 1, 1));
        wearer.setItemSlot(EquipmentSlot.CHEST, plate);
        helper.assertValueEqual(Ablative.plates(wearer).size(), 1, "sound Ablative plates worn");
        helper.assertValueEqual(Ablative.plates(bare).size(), 0, "plates on a bare husk");

        float wornBefore = wearer.getHealth(), bareBefore = bare.getHealth();
        wearer.hurt(wearer.damageSources().onFire(), 4.0F);
        bare.hurt(bare.damageSources().onFire(), 4.0F);
        float worn = wornBefore - wearer.getHealth(), unworn = bareBefore - bare.getHealth();
        helper.assertTrue(unworn > 0.0F, "fire hurts a bare husk (" + unworn + ")");
        helper.assertTrue(worn < unworn, "one plate takes part of the burn (worn " + worn + ", bare " + unworn + ")");
        int paid = ToolStack.from(wearer.getItemBySlot(EquipmentSlot.CHEST)).getDamage();
        helper.assertTrue(paid > 0, "the plate pays for it in durability");

        // A second burn inside the gap is still taken, and costs the plate nothing more.
        wearer.invulnerableTime = 0;
        wearer.hurt(wearer.damageSources().onFire(), 4.0F);
        helper.assertValueEqual(ToolStack.from(wearer.getItemBySlot(EquipmentSlot.CHEST)).getDamage(), paid,
                "plate damage after a second burn in the same half second");

        // A blow that is neither fire nor blast is none of the plate's business.
        wearer.invulnerableTime = 0;
        wearer.hurt(wearer.damageSources().generic(), 1.0F);
        helper.assertValueEqual(ToolStack.from(wearer.getItemBySlot(EquipmentSlot.CHEST)).getDamage(), paid,
                "plate damage after a plain blow");
        helper.assertFalse(Ablative.exhaust(wearer.damageSources().generic()), "a plain blow is not exhaust");
        helper.assertTrue(Ablative.exhaust(wearer.damageSources().explosion(null, null)), "a blast is");
        wearer.discard();
        bare.discard();
        helper.succeed();
    }

    /** Iridium: a struck foe cannot teleport, and a blast it sets off goes nowhere. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aContainedFoeNeitherLeapsNorBursts(GameTestHelper helper) {
        materialCarries(helper, "celestech", "exile_tinkers:iridium", MetalTraits.CONTAINMENT);
        ItemStack pick = ironPick(helper, MetalTraits.CONTAINMENT);
        BlockPos spot = new BlockPos(1, 1, 1);
        Creeper struck = helper.spawnWithNoFreeWill(EntityType.CREEPER, spot);
        Creeper free = helper.spawnWithNoFreeWill(EntityType.CREEPER, spot);
        helper.assertFalse(ContainmentModifier.contained(struck), "an unstruck foe is not contained");

        TestPlayers.TestPlayer smith = TestPlayers.spawn(helper,
                Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, 1, 1))), "containment_test");
        smith.setItemInHand(InteractionHand.MAIN_HAND, pick);
        ToolAttackUtil.attackEntity(ToolStack.from(pick), smith, InteractionHand.MAIN_HAND, struck,
                ToolAttackUtil.NO_COOLDOWN, false);
        TestPlayers.remove(smith);
        helper.assertTrue(struck.isAlive(), "the creeper survives the blow");
        helper.assertTrue(ContainmentModifier.contained(struck), "a struck foe is contained");

        helper.assertTrue(leapCancelled(struck), "a contained foe cannot teleport");
        helper.assertFalse(leapCancelled(free), "an uncontained one can");

        Pig nearStruck = helper.spawnWithNoFreeWill(EntityType.PIG, spot);
        float whole = nearStruck.getHealth();
        helper.getLevel().explode(struck, struck.getX(), struck.getY(), struck.getZ(), 3.0F, Level.ExplosionInteraction.NONE);
        helper.assertTrue(nearStruck.getHealth() == whole, "a contained foe's blast goes nowhere");
        helper.getLevel().explode(free, free.getX(), free.getY(), free.getZ(), 3.0F, Level.ExplosionInteraction.NONE);
        helper.assertTrue(nearStruck.getHealth() < whole, "an uncontained foe's blast lands");
        struck.discard();
        free.discard();
        nearStruck.discard();
        helper.succeed();
    }

    /** Whether a chorus-fruit hop of {@code mob} is cancelled on the game bus. */
    private static boolean leapCancelled(Creeper mob) {
        return NeoForge.EVENT_BUS.post(new EntityTeleportEvent.ChorusFruit(mob, mob.getX() + 8, mob.getY(), mob.getZ()))
                .isCanceled();
    }

    /** When {@code modid} is in the pack, its metal's head must carry {@code trait}; otherwise the check is skipped. */
    private static void materialCarries(GameTestHelper helper, String modid, String material, ModifierId trait) {
        if (!ModList.get().isLoaded(modid)) {
            ExileTinkers.LOGGER.info("MetalTraitsGameTest: {} is not in this run; {} is not checked", modid, material);
            return;
        }
        ItemStack pick = build(helper, "tconstruct:pickaxe", material, "tconstruct:wood", "tconstruct:wood");
        helper.assertTrue(level(pick, trait) == 1, "a head of " + material + " gives " + trait);
    }

    /** An iron pickaxe, with {@code trait} added when it isn't null. */
    private static ItemStack ironPick(GameTestHelper helper, ModifierId trait) {
        ItemStack stack = build(helper, "tconstruct:pickaxe", "tconstruct:iron", "tconstruct:wood", "tconstruct:wood");
        if (trait == null) return stack;
        ToolStack tool = ToolStack.from(stack);
        tool.addModifier(trait, 1);
        return tool.createStack();
    }

    private static int level(ItemStack stack, ModifierId modifier) {
        return ToolStack.from(stack).getModifierLevel(modifier);
    }

    private static ItemStack build(GameTestHelper helper, String tool, String... materials) {
        ResourceLocation id = ResourceLocation.parse(tool);
        helper.assertTrue(BuiltInRegistries.ITEM.get(id) instanceof IModifiable, tool + " is a Tinkers tool");
        return ToolBuildHandler.buildItemFromMaterials((IModifiable) BuiltInRegistries.ITEM.get(id),
                new MaterialNBT(Arrays.stream(materials).map(m -> MaterialVariant.of(MaterialVariantId.parse(m))).toList()));
    }
}
