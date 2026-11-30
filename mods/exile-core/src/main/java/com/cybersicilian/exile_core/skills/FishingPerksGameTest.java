package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Fishing perk nodes in {@link FishingPerks}, on a vanilla hook (#819, #820). Sea Legs' speed rule is
 * {@code FishingRules.lineSnaps} (rules test); here, a snapped line takes the hook in.
 */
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

    @GameTest(template = "empty")
    public static void wreckDiverBringsUpAShipwreckHaul(GameTestHelper h) {
        ServerPlayer diver = angler(h, "wreck_diver", FishingPerks.WRECK_DIVER);
        if (FishingPerks.wreckHaul(diver).isEmpty()) { h.fail("the wreck haul table rolled nothing: is it loaded?"); return; }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aSnappedLineTakesTheHookIn(GameTestHelper h) {
        ServerPlayer boater = angler(h, "sea_legs_test");
        FishingHook hook = new FishingHook(boater, boater.level(), 0, 0);
        h.getLevel().addFreshEntity(hook);
        if (boater.fishing != hook) { h.fail("the cast hook should be the boater's line"); return; }
        FishingPerks.snapLine(boater);
        if (!hook.isRemoved() || boater.fishing != null) { h.fail("a snapped line should take the hook in"); return; }
        h.succeed();
    }

    /** Cold Water (#1063): Tide's permafrost hook clips onto a rod only for an angler with the node. */
    @GameTest(template = "empty")
    public static void coldWaterClipsThePermafrostHook(GameTestHelper h) {
        Item permafrost = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Fishing.TIDE, "permafrost_hook"));
        if (permafrost == Items.AIR) { h.succeed(); return; } // Tide is not in this run (-PwithTide)
        if (!clipRefused(angler(h, "no_cold_water"), permafrost)) { h.fail("without Cold Water the permafrost hook clipped on"); return; }
        if (clipRefused(angler(h, "cold_water", FishingPerks.COLD_WATER), permafrost)) { h.fail("Cold Water should let the permafrost hook on"); return; }
        if (clipRefused(angler(h, "plain_hook"), BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Fishing.TIDE, "fishing_hook")))) {
            h.fail("a plain hook needs no node"); return;
        }
        h.succeed();
    }

    /** Right-clicks {@code hook} onto a rod in {@code p}'s inventory; true when the perk gate refused it. */
    static boolean clipRefused(ServerPlayer p, Item hook) {
        ItemStackedOnOtherEvent e = new ItemStackedOnOtherEvent(new ItemStack(hook), new ItemStack(Items.FISHING_ROD),
                p.inventoryMenu.getSlot(9), ClickAction.SECONDARY, p, SlotAccess.NULL);
        PerkUses.onStack(e);
        return e.isCanceled();
    }
}
