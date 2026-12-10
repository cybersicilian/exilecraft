package com.cybersicilian.exile_tinkers.gunsmith;

import com.cybersicilian.exile.rules.ChargeCell;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.gunsmithing.GunForm;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.compat.guns.IronsArmsAmmo;
import com.cybersicilian.exile_core.gear.ChargeCells;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.compat.irons.IronsArms;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Gun forms on a real Iron's Arms musket (docs/gun-forms.md), headless, with {@code ORG_GRADLE_PROJECT_withGuns=true}
 * (skipped without Iron's Arms): the forms' data loads, a Heavy barrel hits harder than a plain one, an Endmark lock's
 * signature holds only for the last round, and the built gun is named "Heavy Endmark Musket" in its grade's colour.
 * A Coil barrel's musket reloads from the charge cells carried, not bullets (#1173).
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class GunFormsGameTest {
    private static final ResourceLocation HEAVY = ResourceLocation.fromNamespaceAndPath(ExileTinkers.MODID, "barrel/heavy");
    private static final ResourceLocation ENDMARK = ResourceLocation.fromNamespaceAndPath(ExileTinkers.MODID, "lock/endmark");
    private static final ResourceLocation COIL = ResourceLocation.fromNamespaceAndPath(ExileTinkers.MODID, "barrel/coil");

    private GunFormsGameTest() {
    }

    @GameTest(template = "empty")
    public static void formsChangeTheShotAndTheName(GameTestHelper helper) {
        if (!ModList.get().isLoaded("irons_artifice")) {
            helper.succeed();
            return;
        }
        if (GunForms.byId(HEAVY).isEmpty() || GunForms.byId(ENDMARK).isEmpty()) {
            helper.fail("gun forms not loaded: " + GunForms.all().size() + " forms");
            return;
        }
        Item musket = BuiltInRegistries.ITEM.get(ResourceLocation.parse("irons_artifice:musket"));
        ServerPlayer shooter = FakePlayerFactory.getMinecraft(helper.getLevel());
        double plain = IronsArms.damage(shooter, built(musket, Optional.empty(), Optional.empty()));
        double heavy = IronsArms.damage(shooter, built(musket, Optional.of(HEAVY), Optional.empty()));
        if (!(heavy > plain * 1.2)) {
            helper.fail("a heavy barrel should hit x1.25: plain " + plain + ", heavy " + heavy);
            return;
        }
        GunForm.Shot last = new GunForm.Shot(false, false, false, 1, 0, 0, Integer.MAX_VALUE, 1);
        GunBuild endmark = built(musket, Optional.empty(), Optional.of(ENDMARK)).get(Gunsmith.GUN_BUILD.get());
        double onLast = GunForm.changes(endmark.effects(), last).get(GunForm.Stat.DAMAGE).multiply();
        if (onLast != 3.0 || GunForm.changes(endmark.effects(), GunForm.Shot.IDLE).containsKey(GunForm.Stat.DAMAGE)) {
            helper.fail("Endmark should triple only the last round, was x" + onLast);
            return;
        }
        ItemStack both = built(musket, Optional.of(HEAVY), Optional.of(ENDMARK));
        Gunsmith.rebuild(both, both.get(Gunsmith.GUN_BUILD.get()), helper.getLevel().registryAccess());
        Component name = both.get(DataComponents.ITEM_NAME);
        String text = name == null ? "" : name.getString();
        if (!text.endsWith("Musket") || !text.contains("Heavy") || !text.contains("Endmark")) {
            helper.fail("built name was '" + text + "'");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCoilBarrelReloadsFromCells(GameTestHelper helper) {
        if (!ModList.get().isLoaded("irons_artifice")) {
            helper.succeed();
            return;
        }
        helper.assertTrue(GunForms.byId(COIL).map(GunForms.Spec::cellFed).orElse(false), "the Coil barrel loads, cell-fed");
        Item musket = BuiltInRegistries.ITEM.get(ResourceLocation.parse("irons_artifice:musket"));
        ItemStack coil = built(musket, Optional.of(COIL), Optional.empty());
        helper.assertTrue(ChargeCells.firesCells(coil), "a Coil musket fires cells");
        helper.assertTrue(!ChargeCells.firesCells(built(musket, Optional.of(HEAVY), Optional.empty())),
                "a Heavy musket fires bullets");
        ServerPlayer p = MockPlayers.join(helper, "coil_gun");
        try {
            ItemStack cell = new ItemStack(ChargeCells.CELL.get());
            ChargeCells.setCharge(cell, ChargeCell.PER_ROUND * 4);
            p.getInventory().add(cell);
            p.setItemInHand(InteractionHand.MAIN_HAND, coil);
            helper.assertValueEqual(IronsArmsAmmo.rounds(p, 7), 4, "a Coil musket counts the cell's shots, not bullets");
            helper.assertValueEqual(IronsArmsAmmo.take(p, 3), 3, "a reload spends the cell's charge");
            helper.assertValueEqual(ChargeCells.charge(cell), ChargeCell.PER_ROUND, "charge left");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }

    private static ItemStack built(Item gun, Optional<ResourceLocation> barrel, Optional<ResourceLocation> lock) {
        ItemStack stack = new ItemStack(gun);
        stack.set(Gunsmith.GUN_BUILD.get(), new GunBuild(
                new GunBuild.Piece("tconstruct:iron", ForgeQuality.PLAIN, barrel),
                new GunBuild.Piece("tconstruct:iron", ForgeQuality.PLAIN, lock),
                new GunBuild.Piece("tconstruct:wood", ForgeQuality.PLAIN), ForgeQuality.PLAIN, ForgeQuality.PLAIN));
        return stack;
    }
}
