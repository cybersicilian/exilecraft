package com.cybersicilian.exile_core.spellcraft;

import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** What Spellcraft's GameTests share: a clean survival caster, and the checks. */
public final class SpellcraftTestKit {
    private SpellcraftTestKit() {}

    /**
     * A survival caster named for the test, standing in it, with empty hands, no effects and nothing held under
     * concentration. Fake players are cached by profile, so each test names its own.
     */
    public static ServerPlayer caster(GameTestHelper h, String name) {
        GameProfile who = new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), name);
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), who);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1)));
        p.moveTo(at.x, at.y, at.z);
        for (EquipmentSlot s : EquipmentSlot.values()) p.setItemSlot(s, ItemStack.EMPTY);
        p.getInventory().clearContent();
        p.removeAllEffects();
        Concentrating.breakOff(p);
        return p;
    }

    public static void expect(double want, double got, String what) {
        if (Math.abs(want - got) > 1e-3) throw new GameTestAssertException(what + ": " + got + ", not " + want);
    }

    public static void expectTrue(boolean ok, String what) {
        if (!ok) throw new GameTestAssertException(what);
    }
}
