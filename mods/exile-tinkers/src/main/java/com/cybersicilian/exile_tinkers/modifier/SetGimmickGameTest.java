package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Immersive Armors' set gimmicks as Tinkers modifiers (docs/gear/immersive-armors.md): Aegis (divine) turns one hit
 * and then recharges, and never turns a hit with no attacker; Withering (wither, R3) withers a weapon's target and keeps
 * Wither I off whoever wears it; Fur-lined (the fur prefab, #1363) keeps its wearer from freezing; Raging on armour
 * (warrior) makes a hurt wearer's blows land harder; a full Immovable set (heavy) can't be shoved; Arrow-catching
 * (wooden) lodges arrows by the piece (#3018); Tideborn (prismarine) swims faster and holds its breath, Spellward
 * (robe) dulls magic and burns attackers, and a full Skeleton guise (bone) isn't aimed at until it hits one (#3019).
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class SetGimmickGameTest {
    /** The Prismarine prefab's born trait: data only, swim speed and breath ({@code modifiers/tideborn.json}). */
    private static final ModifierId TIDEBORN = new ModifierId(ExileTinkers.id("tideborn"));

    private SetGimmickGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aegisTurnsOneHitThenRecharges(GameTestHelper helper) {
        Pig wearer = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        Husk attacker = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(3, 1, 1));
        wearer.setItemSlot(EquipmentSlot.CHEST, withModifier(helper, "tconstruct:plate_chestplate", TinkersModifiers.AEGIS));
        DamageSource hit = helper.getLevel().damageSources().mobAttack(attacker);
        float full = wearer.getHealth();

        wearer.hurt(helper.getLevel().damageSources().fall(), 1);
        helper.assertTrue(wearer.getHealth() < full, "a fall is never turned");
        float afterFall = wearer.getHealth();
        wearer.invulnerableTime = 0;
        wearer.hurt(hit, 2);
        helper.assertTrue(wearer.getHealth() == afterFall, "the first hit glances off");
        wearer.invulnerableTime = 0;
        wearer.hurt(hit, 2);
        helper.assertTrue(wearer.getHealth() < afterFall, "the next hit lands while the ward recharges");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void witheringWithersTheTarget(GameTestHelper helper) {
        Husk wielder = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(1, 1, 1));
        Pig target = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 1, 1));
        ItemStack stack = withModifier(helper, "tconstruct:sword", TinkersModifiers.WITHERING);
        wielder.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ToolAttackUtil.attackEntity(ToolStack.from(stack), wielder, InteractionHand.MAIN_HAND, target,
                ToolAttackUtil.NO_COOLDOWN, false);
        helper.assertTrue(target.hasEffect(MobEffects.WITHER), "a Withering hit withers the target");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void witheringArmorKeepsWitherOff(GameTestHelper helper) {
        Pig wearer = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        wearer.setItemSlot(EquipmentSlot.CHEST, withModifier(helper, "tconstruct:plate_chestplate", TinkersModifiers.WITHERING));
        Pig bare = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 1));
        // The wearer's immunity is set when its equipment change is seen, on its next tick.
        helper.runAfterDelay(5, () -> {
            wearer.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 0));
            bare.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 0));
            helper.assertTrue(bare.hasEffect(MobEffects.WITHER), "a bare pig takes Wither I");
            helper.assertTrue(!wearer.hasEffect(MobEffects.WITHER), "Withering armor keeps Wither I off");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void furLiningKeepsTheColdOff(GameTestHelper helper) {
        Pig wearer = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        wearer.setItemSlot(EquipmentSlot.FEET, withModifier(helper, "tconstruct:plate_boots", FurLining.FUR_LINED));
        Pig bare = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 1));
        helper.assertTrue(bare.canFreeze(), "a bare pig can freeze");
        helper.assertTrue(!wearer.canFreeze(), "one fur-lined piece keeps the cold off");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void ragingArmorHitsHarderWhenHurt(GameTestHelper helper) {
        Husk attacker = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(1, 1, 1));
        Pig target = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 1));
        attacker.setHealth(attacker.getMaxHealth() / 2);
        // The same blow from the same plate before Raging goes on it, on a pig of its own: what a blow of 4 from this
        // husk lands as with everything else that touches a mob's blow, the plate's own materials included. Two runs on
        // the Mac (2026-12-14) took 4.375 where the bare husk's 4 x 1.0625 = 4.25 was expected: an eighth that the
        // bare blow doesn't have. The plate is built of random materials, whose traits are not under test, so the
        // control wears it too and only the Raging modifier differs between the two blows.
        ItemStack plate = withModifier(helper, "tconstruct:plate_chestplate", null);
        Pig bareControl = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 3));
        float bareBefore = bareControl.getHealth();
        bareControl.hurt(helper.getLevel().damageSources().mobAttack(attacker), 4);
        float bare = bareBefore - bareControl.getHealth();
        attacker.setItemSlot(EquipmentSlot.CHEST, plate.copy());
        Pig control = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 3));
        float controlBefore = control.getHealth();
        control.hurt(helper.getLevel().damageSources().mobAttack(attacker), 4);
        float plain = controlBefore - control.getHealth();
        helper.assertTrue(plain > 0, "the blow without Raging lands");
        ItemStack raging = plate.copy();
        ToolStack ragingTool = ToolStack.from(raging);
        ragingTool.addModifier(RagingPlate.RAGING, 1);
        ragingTool.updateStack(raging);
        helper.assertTrue(Worn.has(raging, RagingPlate.RAGING) && !Worn.has(plate, RagingPlate.RAGING),
                "only the second plate carries Raging");
        attacker.setItemSlot(EquipmentSlot.CHEST, raging);
        helper.assertTrue(Worn.pieces(attacker, RagingPlate.RAGING) == 1, "one raging piece is worn, counted "
                + Worn.pieces(attacker, RagingPlate.RAGING));
        float before = target.getHealth();
        float health = attacker.getHealth(), max = attacker.getMaxHealth();
        // What the blow is worth as it enters the damage event, as it leaves, and as it lands: three runs took 4.375
        // for 4.25 with the cause not found, and these say whether the extra eighth is put on by a listener before
        // Raging's, by one after it, or past the event altogether (2026-12-15, reading pass 7).
        float[] stages = {Float.NaN, Float.NaN, Float.NaN};
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent> first =
                e -> { if (e.getEntity() == target) stages[0] = e.getAmount(); };
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent> last =
                e -> { if (e.getEntity() == target) stages[1] = e.getAmount(); };
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre> landing =
                e -> { if (e.getEntity() == target) stages[2] = e.getNewDamage(); };
        var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, true,
                net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class, first);
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, true,
                net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class, last);
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, true,
                net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre.class, landing);
        try {
            target.hurt(helper.getLevel().damageSources().mobAttack(attacker), 4);
        } finally {
            bus.unregister(first);
            bus.unregister(last);
            bus.unregister(landing);
        }
        String ragingClass = ragingTool.getModifiers().getModifiers().stream()
                .filter(e -> e.getId().equals(RagingPlate.RAGING)).map(e -> e.getModifier().getClass().getName())
                .findFirst().orElse("none");
        float factor = RagingPlate.factor(1, health, max);
        float expected = plain * factor;
        helper.assertTrue(factor > 1, "a hurt wearer's blow is raised");
        helper.assertTrue(Math.abs(before - target.getHealth() - expected) < 0.01F,
                "the blow took " + (before - target.getHealth()) + ", expected " + expected + " (in the damage event "
                        + stages[0] + " in, " + stages[1] + " out, " + stages[2] + " landing; Raging is "
                        + ragingClass + "; the same plate without"
                        + " Raging " + plain + ", no plate " + bare + ", factor " + factor + " at " + health + " of " + max
                        + " before the blow and " + attacker.getHealth() + " of " + attacker.getMaxHealth()
                        + " after; the plate's materials " + ragingTool.getMaterials().getList() + ", its modifiers "
                        + ragingTool.getModifiers().getModifiers() + ")");
        helper.assertTrue(RagingPlate.factor(4, 20, 20) == 1, "an unhurt wearer hits as usual");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void fullImmovableSetCantBeShoved(GameTestHelper helper) {
        Pig wearer = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        String[] pieces = {"tconstruct:plate_helmet", "tconstruct:plate_chestplate", "tconstruct:plate_leggings",
                "tconstruct:plate_boots"};
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 3; i++) {
            wearer.setItemSlot(slots[i], withModifier(helper, pieces[i], Immovable.IMMOVABLE));
        }
        helper.assertTrue(wearer.isPushable(), "three pieces still let the wearer be shoved");
        wearer.setItemSlot(slots[3], withModifier(helper, pieces[3], Immovable.IMMOVABLE));
        helper.assertTrue(!wearer.isPushable(), "a full Immovable set can't be shoved");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void arrowCatchingGrowsByThePiece(GameTestHelper helper) {
        helper.assertTrue(!ArrowCatching.catches(0, helper.getLevel().random), "no wooden piece catches nothing");
        helper.assertTrue(Math.abs(ArrowCatching.chance(1) - 0.2F) < 1e-6, "one piece catches one arrow in five");
        helper.assertTrue(Math.abs(ArrowCatching.chance(4) - 0.8F) < 1e-6, "a full set catches four in five");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tidebornSwimsFasterAndHoldsBreath(GameTestHelper helper) {
        Pig wearer = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        Pig bare = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 1));
        wearer.setItemSlot(EquipmentSlot.CHEST, withModifier(helper, "tconstruct:plate_chestplate", TIDEBORN));
        // Worn attributes are applied when the equipment change is seen, on the wearer's next tick.
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(wearer.getAttributeValue(NeoForgeMod.SWIM_SPEED) > bare.getAttributeValue(NeoForgeMod.SWIM_SPEED),
                    "a Tideborn piece swims faster");
            helper.assertTrue(wearer.getAttributeValue(Attributes.OXYGEN_BONUS) >= 1
                    && bare.getAttributeValue(Attributes.OXYGEN_BONUS) < 1, "a Tideborn piece adds a level of breath");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void spellwardBurnsAttackersAndDullsMagic(GameTestHelper helper) {
        Pig wearer = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        Pig bare = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 3));
        Husk attacker = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(3, 1, 1));
        wearer.setItemSlot(EquipmentSlot.CHEST, withModifier(helper, "tconstruct:plate_chestplate", Spellward.SPELLWARD));
        helper.assertTrue(!attacker.isOnFire(), "the husk starts unlit");
        wearer.hurt(helper.getLevel().damageSources().mobAttack(attacker), 1);
        helper.assertTrue(attacker.isOnFire(), "striking a Spellward wearer sets the attacker alight");
        wearer.invulnerableTime = 0;
        float wearerBefore = wearer.getHealth();
        float bareBefore = bare.getHealth();
        wearer.hurt(helper.getLevel().damageSources().magic(), 4);
        bare.hurt(helper.getLevel().damageSources().magic(), 4);
        helper.assertTrue(wearerBefore - wearer.getHealth() < bareBefore - bare.getHealth(),
                "Spellward takes some of the magic damage off");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void fullBoneSetFoolsSkeletonsUntilHit(GameTestHelper helper) {
        // A husk wears the set: the guise breaks when its wearer strikes, and a mob's blow is read for its attack
        // damage on the way in, an attribute a pig does not have (the test threw on it, GameTest first run, 2026-12-14).
        Husk wearer = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(1, 1, 1));
        Skeleton skeleton = helper.spawnWithNoFreeWill(EntityType.SKELETON, new BlockPos(4, 1, 1));
        String[] pieces = {"tconstruct:plate_helmet", "tconstruct:plate_chestplate", "tconstruct:plate_leggings",
                "tconstruct:plate_boots"};
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 3; i++) {
            wearer.setItemSlot(slots[i], withModifier(helper, pieces[i], SkeletonGuise.SKELETON_GUISE));
        }
        skeleton.setTarget(wearer);
        helper.assertTrue(skeleton.getTarget() == wearer, "three pieces don't fool a skeleton");
        skeleton.setTarget(null);
        wearer.setItemSlot(slots[3], withModifier(helper, pieces[3], SkeletonGuise.SKELETON_GUISE));
        skeleton.setTarget(wearer);
        helper.assertTrue(skeleton.getTarget() == null, "a full bone set isn't aimed at");
        skeleton.hurt(helper.getLevel().damageSources().mobAttack(wearer), 1);
        skeleton.setTarget(wearer);
        helper.assertTrue(skeleton.getTarget() == wearer, "hitting a skeleton breaks the guise");
        helper.succeed();
    }

    private static ItemStack withModifier(GameTestHelper helper, String itemId, ModifierId modifier) {
        ResourceLocation id = ResourceLocation.parse(itemId);
        helper.assertTrue(BuiltInRegistries.ITEM.get(id) instanceof IModifiable, itemId + " is a Tinkers tool");
        IModifiable item = (IModifiable) BuiltInRegistries.ITEM.get(id);
        ItemStack stack = ToolBuildHandler.buildItemRandomMaterials(item, helper.getLevel().random);
        if (modifier == null) return stack;   // the bare tool, for a control
        ToolStack tool = ToolStack.from(stack);
        tool.addModifier(modifier, 1);
        tool.updateStack(stack);
        helper.assertTrue(tool.getModifierLevel(modifier) == 1, itemId + " carries " + modifier);
        return stack;
    }

}
