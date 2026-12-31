package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Accessories;
import com.cybersicilian.exile.rules.spellcraft.Concentration.Kind;
import com.cybersicilian.exile.rules.spellcraft.Concentration.Sustained;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_core.accessory.AccessoryRegistry;
import com.cybersicilian.exile_core.accessory.Fused;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.inventory.AccessorySlots;
import com.cybersicilian.exile_core.inventory.BodySlots;
import com.cybersicilian.exile_core.inventory.ExileInventoryMenu;
import com.cybersicilian.exile_core.spellcraft.Concentrating;
import com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

/**
 * A combined accessory's parts worn in the hidden slot, written back, and taken off with it; a worn Spellguard charm
 * holds concentration (Curios loaded).
 * Registered only by ExileCompat when Curios is loaded: no {@code @GameTestHolder}, which would load it without Curios (#508).
 */
@PrefixGameTestTemplate(false)
public final class CuriosAccessoryGameTest {
    private CuriosAccessoryGameTest() {}

    /** The Accessories bridge can offer a pool tag even when the player has no actual places. */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void threePlacesTakeFlasksAndRefuseAmmo(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        List<AccessorySlots.Place> pool = AccessorySlots.column(player).stream()
                .filter(place -> place.type().equals(AccessoryPool.POOL) && place.open()).toList();
        helper.assertTrue(pool.size() == Accessories.POOL_START, "open accessory places on a new player: " + pool);
        ItemStack flask = new ItemStack(AlchemyRegistry.FLASK.get());
        ItemStack arrow = new ItemStack(Items.ARROW);
        helper.assertFalse(AccessoryPool.wear(player, arrow), "arrows cannot be worn in the pool");
        helper.assertTrue(arrow.getCount() == 1 && AccessoryPool.worn(player).isEmpty(), "refusal spent an arrow");
        for (var place : AccessorySlots.column(player)) {
            if (!place.open() || place.type().equals(AccessoryPool.POOL)) continue;
            Slot slot = AccessorySlots.slot(player, place, 0, 0);
            helper.assertTrue(slot != null && !slot.mayPlace(flask), "the flask cannot take over " + place);
            if (place.type().equals("back")) helper.assertTrue(slot.mayPlace(new ItemStack(Items.ELYTRA)), "wings fit the back");
            if (place.type().equals("ammo")) helper.assertTrue(slot.mayPlace(arrow), "the quiver accepts arrows");
            if (place.type().equals(Accessories.SHIELD))
                helper.assertTrue(slot.mayPlace(new ItemStack(Items.SHIELD)), "the shield fits its own slot");
        }
        for (var place : pool) {
            Slot slot = AccessorySlots.slot(player, place, 0, 0);
            helper.assertTrue(slot != null && slot.mayPlace(flask), "the column accepts a flask in " + place);
            helper.assertFalse(slot.mayPlace(arrow), "arrows belong in the quiver");
            if (place.index() == 0) {
                ExileInventoryMenu menu = new ExileInventoryMenu(0, player.getInventory(), AccessorySlots.column(player));
                player.getInventory().setItem(0, flask.copy());
                menu.quickMoveStack(player, ExileInventoryMenu.HOTBAR);
                helper.assertTrue(player.getInventory().getItem(0).isEmpty() && slot.getItem().is(flask.getItem()),
                        "shift-click should move one flask into the first pool slot");
                continue;
            }
            ItemStack in = flask.copy();
            helper.assertTrue(AccessoryPool.wear(player, in) && in.isEmpty() && slot.getItem().is(flask.getItem()),
                    "wearing one flask should move it into " + place);
        }
        helper.assertFalse(AccessoryPool.wear(player, flask), "a fourth flask cannot fit");
        ExileInventoryMenu full = new ExileInventoryMenu(0, player.getInventory(), AccessorySlots.column(player));
        player.getInventory().setItem(0, flask.copy());
        full.quickMoveStack(player, ExileInventoryMenu.HOTBAR);
        helper.assertTrue(player.getInventory().countItem(flask.getItem()) == 1, "a fourth flask stays in the bag");
        helper.assertTrue(flask.getCount() == 1 && AccessoryPool.worn(player).size() == pool.size(), "no flask lost");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, timeoutTicks = 1200, batch = "wearables")
    public static void obtainableWearablesHaveAWorkingSlot(GameTestHelper helper) {
        new WearableAudit(helper).scan();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void combinedPartsAreWornAndWrittenBack(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ICuriosItemHandler curios = CuriosApi.getCuriosInventory(player).orElse(null);
        helper.assertTrue(curios != null, "the player has a Curios inventory");
        ICurioStacksHandler pool = curios.getStacksHandler(AccessoryPool.POOL).orElse(null);
        ICurioStacksHandler parts = curios.getStacksHandler(AccessoryPool.FUSED).orElse(null);
        helper.assertTrue(pool != null && pool.getSlots() > 0, "the player has the pool");
        helper.assertTrue(parts != null && parts.getSlots() == 0, "the player has the parts slot, empty");
        // The bridge reports every handler visible. Check what a player can actually reach below.
        if (!net.neoforged.fml.ModList.get().isLoaded("accessories_compat_layer"))
            helper.assertFalse(parts.isVisible(), "native Curios keeps the parts slot hidden");

        ItemStack host = new ItemStack(Items.LEATHER_BOOTS);
        host.set(AccessoryRegistry.FUSED.get(), new Fused(AccessoryRegistry.FUSED.getId(),
                List.of(new ItemStack(Items.FEATHER), new ItemStack(Items.STRING))));
        pool.getStacks().setStackInSlot(0, host);
        CuriosFusedMirrors.sync(player);
        parts = curios.getStacksHandler(AccessoryPool.FUSED).orElseThrow();
        helper.assertTrue(parts.getSlots() == 2, "both parts are worn");
        helper.assertFalse(AccessorySlots.column(player).stream().anyMatch(p -> AccessoryPool.FUSED.equals(p.type())),
                "the inventory column exposes a part");
        var hidden = new AccessorySlots.Place(AccessoryPool.FUSED, 0, true);
        helper.assertTrue(AccessorySlots.slot(player, hidden, 0, 0) == null, "a part could be removed through a menu slot");
        ItemStack worn = parts.getStacks().getStackInSlot(0);
        helper.assertTrue(worn.is(Items.FEATHER) && worn.has(AccessoryRegistry.MIRROR.get()), "the feather is worn as a mirror");
        helper.assertFalse(CuriosPool.fits(worn), "a mirror never fits the pool");
        helper.assertFalse(AccessoryPool.fits(new ItemStack(Items.LEATHER_BOOTS)), "untagged boots don't fit the pool");
        helper.assertFalse(AccessoryPool.fits(new ItemStack(Items.SHIELD)), "a blocking shield goes in the shield slot, not the pool");
        helper.assertFalse(AccessoryPool.fits(new ItemStack(Items.ELYTRA)), "wings go on the back, not in the pool");

        ItemStack changed = worn.copy();
        changed.set(DataComponents.CUSTOM_NAME, Component.literal("worn"));
        parts.getStacks().setStackInSlot(0, changed);
        CuriosFusedMirrors.sync(player);
        ItemStack part = pool.getStacks().getStackInSlot(0).get(AccessoryRegistry.FUSED.get()).parts().get(0);
        helper.assertTrue(part.has(DataComponents.CUSTOM_NAME) && !part.has(AccessoryRegistry.MIRROR.get()),
                "a change to a worn part is written back to the combined accessory, without the mirror link");

        parts.getStacks().setStackInSlot(1, ItemStack.EMPTY);
        CuriosFusedMirrors.sync(player);
        helper.assertTrue(pool.getStacks().getStackInSlot(0).get(AccessoryRegistry.FUSED.get()).parts().size() == 1,
                "a part used up leaves the combined accessory");

        pool.getStacks().setStackInSlot(0, ItemStack.EMPTY);
        CuriosFusedMirrors.sync(player);
        helper.assertTrue(curios.getStacksHandler(AccessoryPool.FUSED).orElseThrow().getSlots() == 0,
                "taking the combined accessory off takes its parts off");
        helper.assertTrue(player.getInventory().items.stream().noneMatch(s -> s.has(AccessoryRegistry.MIRROR.get())),
                "no mirror reached the inventory");
        helper.succeed();
    }

    /**
     * #1094: shift-clicking an accessory from the hotbar puts it in the inventory's accessory column. The column's
     * Curios slots once lacked their active states, and CurioSlot.set threw on them. Passes as skipped if no item fits
     * an open place.
     *
     * <p>The accessory is the first item a slot of the column itself takes ({@code Slot.mayPlace}), not the first
     * {@code CuriosApi.isStackValid} passes for a place: Curios answers yes for the {@code curio} pool to any item valid
     * in any of the wearer's slot types, while the pool's real slot refuses what {@code CuriosPool.fits} refuses
     * (#2918). Asked that way the test picked a hod's or quiver's item for the pool, which no slot of a bare player's
     * column takes, so the shift-click rightly sent it to the bag.
     */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void shiftClickWearsAnAccessory(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        List<AccessorySlots.Place> column = AccessorySlots.column(player);
        ExileInventoryMenu menu = new ExileInventoryMenu(0, player.getInventory(), column);
        List<Slot> worn = menu.slots.subList(ExileInventoryMenu.ACCESSORIES, ExileInventoryMenu.ACCESSORIES + menu.accessories());
        ItemStack accessory = BuiltInRegistries.ITEM.stream().map(ItemStack::new)
                .filter(s -> BodySlots.armourFor(player, s) < 0
                        && worn.stream().anyMatch(slot -> slot.isActive() && !slot.hasItem() && slot.mayPlace(s)))
                .findFirst().orElse(ItemStack.EMPTY);
        if (accessory.isEmpty()) {
            helper.succeed();
            return;
        }
        String what = BuiltInRegistries.ITEM.getKey(accessory.getItem()) + " (column " + column + ", " + worn.size() + " slots)";
        player.getInventory().setItem(0, accessory.copyWithCount(1));
        menu.quickMoveStack(player, ExileInventoryMenu.HOTBAR);
        helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "the accessory left the hotbar: " + what);
        helper.assertTrue(menu.slots.subList(ExileInventoryMenu.ACCESSORIES, menu.slots.size()).stream()
                .anyMatch(s -> s.getItem().is(accessory.getItem())), "the accessory is worn in the column: " + what
                + ", it went to " + whereIs(menu, accessory));
        helper.succeed();
    }

    /** The menu slots that hold {@code stack}'s item, for a failure message. */
    private static String whereIs(ExileInventoryMenu menu, ItemStack stack) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < menu.slots.size(); i++) {
            if (menu.slots.get(i).getItem().is(stack.getItem())) out.append(out.isEmpty() ? "slot " : ", ").append(i);
        }
        return out.isEmpty() ? "no slot of the menu" : out.toString();
    }

    /**
     * #550: a caster at Channeling 0 holding a spell takes a hit for half their health. Wearing a Spellguard charm (the
     * first item of {@code #exile_core:spellguard}) they keep it; without, it breaks. Passes as skipped if the tag is empty.
     */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void spellguardHoldsConcentration(GameTestHelper helper) {
        Optional<ItemStack> charm = BuiltInRegistries.ITEM.getTag(Concentrating.SPELLGUARD)
                .flatMap(t -> t.stream().findFirst()).map(i -> new ItemStack(i.value()));
        if (charm.isEmpty()) {
            helper.succeed();
            return;
        }
        ServerPlayer p = SpellcraftTestKit.caster(helper, "spellcraft-spellguard");
        Sustained held = new Sustained(Kind.ZONE, java.util.UUID.randomUUID().toString()); // a zone id is its entity's UUID (Ars reads it)
        ICurioStacksHandler slot = CuriosApi.getCuriosInventory(p).orElseThrow().getCurios().entrySet().stream()
                .filter(e -> e.getValue().getSlots() > 0
                        && CuriosAccessories.accepts(new SlotContext(e.getKey(), p, 0, false, true), charm.get()))
                .map(java.util.Map.Entry::getValue).findFirst().orElse(null);
        helper.assertTrue(slot != null, "a slot takes the Spellguard charm");

        slot.getStacks().setStackInSlot(0, charm.get());
        Concentrating.begin(p, held);
        Concentrating.struck(p, p.getMaxHealth() / 2);
        helper.assertTrue(Concentrating.held(p).filter(held::equals).isPresent(), "the charm holds concentration");

        slot.getStacks().setStackInSlot(0, ItemStack.EMPTY);
        Concentrating.struck(p, p.getMaxHealth() / 2);
        helper.assertTrue(Concentrating.held(p).isEmpty(), "without the charm the hit breaks it");
        helper.succeed();
    }
}
