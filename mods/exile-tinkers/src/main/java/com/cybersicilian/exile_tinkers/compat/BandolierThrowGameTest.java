package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile_core.combat.ClassAccessories;
import com.cybersicilian.exile_core.combat.KnifeBandolier;
import com.cybersicilian.exile_core.gear.AmmoSlots;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.modifier.FightVerbsGameTest;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.tools.entity.ThrownTool;

/** #2985: with the Knife bandolier worn, a throwing knife in the ammo slot flies at the use key, whatever is held. */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class BandolierThrowGameTest {
    private BandolierThrowGameTest() {}

    @GameTest(template = "empty")
    public static void aKnifeFromTheSlotFlies(GameTestHelper h) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "bandolier"));
        for (EquipmentSlot slot : EquipmentSlot.values()) p.setItemSlot(slot, ItemStack.EMPTY);
        Vec3 at = h.absoluteVec(new Vec3(1.5, 1, 1.5));
        p.moveTo(at.x, at.y, at.z);
        ItemStack knife = FightVerbsGameTest.build(h, ExileTinkers.MODID + ":throwing_knife", "tconstruct:iron", "tconstruct:leather");
        h.assertTrue(knife.is(KnifeBandolier.KNIVES), "the throwing knife is a bandolier knife");
        h.assertTrue(AmmoSlots.put(p, Ammo.Kind.ARROWS, 0, knife), "it rides the arrow ammo slot");
        h.assertFalse(KnifeBandolier.throwsKnife(p), "no bandolier worn, no throw");

        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ClassAccessories.KNIFE_BANDOLIER.get()));
        h.assertTrue(KnifeBandolier.throwsKnife(p), "with the bandolier the use key throws it");
        h.assertTrue(KnifeBandolier.throwOne(p), "it flies");
        h.assertTrue(KnifeBandolier.knife(p).isEmpty(), "the slot is empty");
        // every thrown tool in the level, loaded or not, for the message: where the knife went if it isn't near
        java.util.List<String> all = new java.util.ArrayList<>();
        for (net.minecraft.world.entity.Entity e : h.getLevel().getAllEntities()) {
            if (e instanceof ThrownTool t) all.add(t.position() + (t.isRemoved() ? " removed" : "") + " owner " + t.getOwner());
        }
        h.assertFalse(h.getLevel().getEntitiesOfClass(ThrownTool.class, new AABB(at, at).inflate(4)).isEmpty(),
                "a thrown knife is in the air (thrower at " + p.position() + " in " + p.level().dimension().location()
                        + ", thrown tools in the level " + all + ")");
        h.succeed();
    }
}
