package com.cybersicilian.exile_tinkers;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Tinkers rod casts Tide's hook (#349; the Tide fork's change 5, {@code #tide:casts_tide_hook}), so it gets Tide's
 * fish tables, minigame and catch gates instead of Tinkers' own hook and vanilla loot. Runs only with Tide in the dev
 * run: {@code ./gradlew :exile-tinkers:runGameTestServer -PwithTide} (build {@code mods/tide} first, FORK.md);
 * without Tide it passes as skipped. Names no Tide class, so it compiles without the fork. Tackle goes on the rod by
 * hand in an inventory (the fork's change 7), so it needs no angling table.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class TideRodGameTest {
    private static final ResourceLocation TIDE_BOBBER = ResourceLocation.fromNamespaceAndPath("tide", "fishing_bobber");
    private static final ResourceLocation HOOK_SLOT = ResourceLocation.fromNamespaceAndPath("tide", "fishing_hook");
    /** The menu slot of the first hotbar slot in a player's inventory menu. */
    private static final int HOTBAR_0 = InventoryMenu.USE_ROW_SLOT_START;
    private static final GameProfile ANGLER =
            new GameProfile(UUID.fromString("7a1d0000-0000-4000-8000-0000000349aa"), "tide_rod_test");
    /** Its own angler, so its hook never meets another test's on the same fake player. */
    private static final GameProfile FIGHTER =
            new GameProfile(UUID.fromString("7a1d0000-0000-4000-8000-000000003433"), "tide_fight_test");
    private static final String HOOK = "com.li64.tide.registries.entities.misc.fishing.TideFishingHook";
    private static final String MINIGAME = "com.li64.tide.data.minigame.FishCatchMinigame";

    private TideRodGameTest() {}

    @GameTest(template = "empty")
    public static void tinkersRodCastsTideHook(GameTestHelper h) {
        if (!ModList.get().isLoaded("tide")) {
            h.succeed();
            return;
        }
        ServerPlayer angler = FakePlayerFactory.get(h.getLevel(), ANGLER);
        Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
        angler.moveTo(at.x, at.y, at.z, 0, 30);
        ItemStack rod = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tconstruct:fishing_rod")));
        angler.setItemInHand(InteractionHand.MAIN_HAND, rod);
        angler.gameMode.useItem(angler, h.getLevel(), rod, InteractionHand.MAIN_HAND);

        EntityType<?> bobber = BuiltInRegistries.ENTITY_TYPE.get(TIDE_BOBBER);
        AABB around = new AABB(BlockPos.containing(at)).inflate(16);
        List<Entity> hooks = h.getLevel().getEntities((Entity) null, around, e -> e instanceof Projectile p && p.getOwner() == angler);
        if (hooks.isEmpty()) h.fail("the Tinkers rod cast no hook");
        else if (hooks.stream().anyMatch(e -> e.getType() != bobber))
            h.fail("the Tinkers rod cast " + hooks.stream().map(e -> BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())).toList()
                    + ", not Tide's " + TIDE_BOBBER);
        else {
            hooks.forEach(Entity::discard);
            h.succeed();
        }
    }

    /**
     * #3433: a fish biting a Tinkers rod's hook starts Tide's catch minigame on the next right-click (a junk or crate
     * bite reels in with none). The bite is set with the fork's {@code TideFishingHook.biteNow} (change 21), so the
     * test needs no water or wait; the minigame is then timed out as a client would.
     */
    @GameTest(template = "empty")
    public static void aFishOnTheTinkersRodStartsTheMinigame(GameTestHelper h) {
        if (!ModList.get().isLoaded("tide")) {
            h.succeed();
            return;
        }
        ServerPlayer angler = FakePlayerFactory.get(h.getLevel(), FIGHTER);
        Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
        angler.moveTo(at.x, at.y, at.z, 0, 30);
        ItemStack rod = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tconstruct:fishing_rod")));
        angler.setItemInHand(InteractionHand.MAIN_HAND, rod);
        angler.gameMode.useItem(angler, h.getLevel(), rod, InteractionHand.MAIN_HAND);
        AABB around = new AABB(BlockPos.containing(at)).inflate(16);
        List<Entity> hooks = h.getLevel().getEntities((Entity) null, around, e -> e instanceof Projectile p && p.getOwner() == angler);
        if (hooks.size() != 1) {
            hooks.forEach(Entity::discard);
            h.fail("the Tinkers rod should cast one hook, cast " + hooks.size());
            return;
        }
        Entity hook = hooks.get(0);
        try {
            ItemStack fish = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tide:bluegill")));
            Class.forName(HOOK).getMethod("biteNow", List.class).invoke(hook, List.of(fish));
            angler.gameMode.useItem(angler, h.getLevel(), rod, InteractionHand.MAIN_HAND);
            Class<?> minigame = Class.forName(MINIGAME);
            boolean started = (boolean) minigame.getMethod("minigameActive", Player.class).invoke(null, angler);
            Object game = minigame.getMethod("getInstance", Player.class).invoke(null, angler);
            if (game != null) minigame.getMethod("handleClientEvent", byte.class).invoke(game, (byte) 0);
            if (started) h.succeed();
            else h.fail("a bluegill on the Tinkers rod's hook should start Tide's minigame on the right-click");
        } catch (ReflectiveOperationException e) {
            h.fail("Tide's fork should have TideFishingHook.biteNow and FishCatchMinigame (FORK.md change 21): " + e);
        } finally {
            hook.discard();
        }
    }

    @GameTest(template = "empty")
    public static void tideTackleClipsOntoTheTinkersRodByHand(GameTestHelper h) {
        if (!ModList.get().isLoaded("tide")) {
            h.succeed();
            return;
        }
        ServerPlayer angler = FakePlayerFactory.get(h.getLevel(), ANGLER);
        ItemStack rod = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tconstruct:fishing_rod")));
        angler.getInventory().setItem(0, rod);
        InventoryMenu menu = angler.inventoryMenu;
        menu.setCarried(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tide:fiery_hook"))));
        menu.clicked(HOTBAR_0, 1, ClickType.PICKUP, angler); // right-click the hook onto the rod
        DataComponentType<?> hookSlot = BuiltInRegistries.DATA_COMPONENT_TYPE.get(HOOK_SLOT);
        ItemStack held = angler.getInventory().getItem(0);
        if (!menu.getCarried().isEmpty() || hookSlot == null || !String.valueOf(held.get(hookSlot)).contains("fiery_hook")) {
            h.fail("the fiery hook should clip onto the Tinkers rod: rod " + held.getComponents() + ", cursor " + menu.getCarried());
            return;
        }
        menu.setCarried(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tide:fishing_hook"))));
        menu.clicked(HOTBAR_0, 1, ClickType.PICKUP, angler);
        if (!menu.getCarried().is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tide:fiery_hook")))) {
            h.fail("swapping hooks should hand back the fiery hook, cursor " + menu.getCarried());
            return;
        }
        menu.setCarried(ItemStack.EMPTY);
        h.succeed();
    }
}
