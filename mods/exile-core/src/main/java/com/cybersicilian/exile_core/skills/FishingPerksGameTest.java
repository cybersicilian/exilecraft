package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Fishing perk nodes in {@link FishingPerks}, on a vanilla hook (#819, #820). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FishingPerksGameTest {
    private FishingPerksGameTest() {}

    /** A fresh angler at the test's centre with these perk nodes taken. */
    static ServerPlayer angler(GameTestHelper h, String name, String... perks) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        for (String perk : perks) ExileXp.of(p).progress().restorePerk(perk);
        Vec3 at = h.absoluteVec(new Vec3(1.5, 1, 1.5));
        p.moveTo(at.x, at.y, at.z);
        p.getInventory().clearContent();
        return p;
    }

    /** Posts a catch of {@code caught} for {@code p}, as a rod does when it reels in. */
    static void land(ServerPlayer p, ItemStack caught) {
        FishingHook hook = new FishingHook(p, p.level(), 0, 0);
        NeoForge.EVENT_BUS.post(new ItemFishedEvent(List.of(caught), 1, hook));
        hook.discard();
    }

    @GameTest(template = "empty")
    public static void cleanGutGivesFishMealAndOilWithEveryFish(GameTestHelper h) {
        ServerPlayer gutter = angler(h, "clean_gut", FishingPerks.CLEAN_GUT);
        land(gutter, new ItemStack(Items.COD));
        if (gutter.getInventory().countItem(Items.BONE_MEAL) != 1) { h.fail("Clean Gut should give fish meal with a cod"); return; }
        ServerPlayer plain = angler(h, "no_clean_gut");
        land(plain, new ItemStack(Items.COD));
        if (plain.getInventory().countItem(Items.BONE_MEAL) != 0) { h.fail("without Clean Gut a cod gives nothing more"); return; }
        land(gutter, new ItemStack(Items.STICK));
        if (gutter.getInventory().countItem(Items.BONE_MEAL) != 1) { h.fail("junk on the hook is not gutted"); return; }
        h.succeed();
    }
}
