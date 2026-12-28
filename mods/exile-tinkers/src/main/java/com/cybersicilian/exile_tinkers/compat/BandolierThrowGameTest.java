package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.combat.ClassAccessories;
import com.cybersicilian.exile_core.combat.KnifeBandolier;
import com.cybersicilian.exile_core.gear.AmmoSlots;
import com.cybersicilian.exile_core.technique.Techniques;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.modifier.FightVerbsGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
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
        // A logged-in player who ticks. A thrown tool a player lets go is held back by Exile Core's ThrowRelease until
        // the throw technique's release mark (#1457: 11 ticks into exile_core:throw), and a technique runs on the
        // thrower's PlayerTickEvent. The FakePlayer this test threw with never ticks, so the knife left the slot and
        // never joined the level (rerun pass 4, 2026-12-14: "thrown tools in the level []"). A mock player's
        // connection is never ticked either, so the test ticks them as it would (as CrimeItemsGameTest does).
        ServerPlayer p = MockPlayers.join(h, "bandolier");
        TestEnd.then(h, () -> MockPlayers.leave(p));
        for (EquipmentSlot slot : EquipmentSlot.values()) p.setItemSlot(slot, ItemStack.EMPTY);
        Vec3 at = h.absoluteVec(new Vec3(1.5, 1, 1.5));
        p.teleportTo(at.x, at.y, at.z);
        // The test grid lies millions of blocks past the border Exile Wilderness sets (it is on this runtime), and a
        // player's own tick takes the border's damage: a fifth of a point for every block out, so the first doTick
        // killed the thrower, and a dead thrower's technique is cut short (rerun pass 5, 2026-12-14: "alive false,
        // ... the technique running on them null"). The border is not under test, so this thrower takes no harm.
        p.getAbilities().invulnerable = true;
        h.onEachTick(p::doTick);
        ItemStack knife = FightVerbsGameTest.build(h, ExileTinkers.MODID + ":throwing_knife", "tconstruct:iron", "tconstruct:leather");
        h.assertTrue(knife.is(KnifeBandolier.KNIVES), "the throwing knife is a bandolier knife");
        h.assertTrue(AmmoSlots.put(p, Ammo.Kind.ARROWS, 0, knife) == 1, "the ammo slot accepts one throwing knife");
        h.assertFalse(KnifeBandolier.throwsKnife(p), "no bandolier worn, no throw");

        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ClassAccessories.KNIFE_BANDOLIER.get()));
        h.assertTrue(KnifeBandolier.throwsKnife(p), "with the bandolier the use key throws it");
        h.assertTrue(KnifeBandolier.throwOne(p), "it flies");
        h.assertTrue(KnifeBandolier.knife(p).isEmpty(), "the slot is empty");
        long thrownAt = h.getTick();
        h.succeedWhen(() -> {
            // every thrown tool in the level, loaded or not, for the message: where the knife went if it isn't near
            java.util.List<String> all = new java.util.ArrayList<>();
            for (net.minecraft.world.entity.Entity e : h.getLevel().getAllEntities()) {
                if (e instanceof ThrownTool t) all.add(t.position() + (t.isRemoved() ? " removed" : "") + " owner " + t.getOwner());
            }
            h.assertFalse(h.getLevel().getEntitiesOfClass(ThrownTool.class, p.getBoundingBox().inflate(4),
                    t -> t.getOwner() == p && t.getDeltaMovement().lengthSqr() > 0.01).isEmpty(),
                    "a thrown knife is in the air (thrower at " + p.position() + " in " + p.level().dimension().location()
                            + ", alive " + p.isAlive() + ", health " + p.getHealth() + ", last hurt by "
                            + (p.getLastDamageSource() == null ? "nothing" : p.getLastDamageSource().getMsgId())
                            + ", past the world border " + !h.getLevel().getWorldBorder().isWithinBounds(p.blockPosition())
                            + ", " + (h.getTick() - thrownAt) + " ticks after the throw, the technique"
                            + " running on them " + Techniques.running(p) + ", thrown tools in the level " + all + ")");
        });
    }
}
