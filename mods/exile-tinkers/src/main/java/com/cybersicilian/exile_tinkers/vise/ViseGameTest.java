package com.cybersicilian.exile_tinkers.vise;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_tinkers.compat.irons.IronsArms;
import com.cybersicilian.exile_tinkers.gunsmith.GunBuild;
import com.cybersicilian.exile_tinkers.gunsmith.GunWear;
import com.cybersicilian.exile_tinkers.gunsmith.Gunsmith;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The vise, headless, with Iron's Arms on the runtime ({@code ORG_GRADLE_PROJECT_withGuns=true}; skipped without
 * it): a musket clamped, an
 * Iron's modifier laid on it and struck goes into the gun's own slots; an empty hand on the work between the jaws takes it back out; a stick is not
 * clamped.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ViseGameTest {
    private ViseGameTest() {
    }

    @GameTest(template = "empty")
    public static void viseSeatsAnIronsModifier(GameTestHelper helper) {
        if (!ModList.get().isLoaded("irons_artifice")) {
            ExileTinkers.LOGGER.info("Vise GameTest skipped: Iron's Arms not on the runtime (ORG_GRADLE_PROJECT_withGuns=true)");
            helper.succeed();
            return;
        }
        ServerPlayer smith = FakePlayerFactory.getMinecraft(helper.getLevel());
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Vise.VISE.get());
        ViseBlockEntity vise = (ViseBlockEntity) helper.getBlockEntity(at);
        if (vise.clamp(smith, new ItemStack(Items.STICK))) {
            helper.fail("the vise clamped a stick");
            return;
        }
        if (!vise.clamp(smith, new ItemStack(item("irons_artifice:musket")))) {
            helper.fail("the vise did not clamp a musket");
            return;
        }
        ItemStack modifier = BuiltInRegistries.ITEM.stream()
                .filter(i -> BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("irons_artifice"))
                .map(ItemStack::new).filter(s -> vise.takes(s)).findFirst().orElse(ItemStack.EMPTY);
        if (modifier.isEmpty() || !vise.lay(smith, modifier.copy())) {
            helper.fail("no Iron's modifier could be laid on the musket");
            return;
        }
        if (!vise.strike(smith) || !vise.laid().isEmpty()) {
            helper.fail("the hammer did not seat " + modifier);
            return;
        }
        List<ItemStack> seated = IronsArms.modifiers(vise.clamped());
        if (seated.size() != 1 || !seated.getFirst().is(modifier.getItem())) {
            helper.fail("expected " + modifier + " in the musket's slots, got " + seated);
            return;
        }
        ItemStack back = vise.takeLast(smith);
        if (!back.is(modifier.getItem()) || !IronsArms.modifiers(vise.clamped()).isEmpty()) {
            helper.fail("the work did not give the modifier back: " + back);
            return;
        }
        if (!vise.unclamp(smith).is(item("irons_artifice:musket")) || !vise.clamped().isEmpty()) {
            helper.fail("the musket did not come out of the jaws");
            return;
        }
        helper.succeed();
    }

    /**
     * Wear (#491): a built musket holds its iron barrel's shots, jams once worn through, and an iron ingot struck in at
     * the vise mends a quarter of it. Skipped without Iron's Arms.
     */
    @GameTest(template = "empty")
    public static void viseMendsAWornGunWithItsBarrelMetal(GameTestHelper helper) {
        if (!ModList.get().isLoaded("irons_artifice")) {
            helper.succeed();
            return;
        }
        ServerPlayer smith = FakePlayerFactory.getMinecraft(helper.getLevel());
        ItemStack musket = new ItemStack(item("irons_artifice:musket"));
        GunBuild.Piece iron = new GunBuild.Piece("tconstruct:iron", ForgeQuality.PLAIN);
        Gunsmith.rebuild(musket, new GunBuild(iron, iron, new GunBuild.Piece("tconstruct:wood", ForgeQuality.PLAIN),
                ForgeQuality.PLAIN, ForgeQuality.PLAIN), helper.getLevel().registryAccess());
        if (!musket.isDamageableItem() || GunWear.misfires(smith, musket)) {
            helper.fail("a fresh musket should wear and fire: " + musket);
            return;
        }
        int shots = musket.getMaxDamage();
        musket.setDamageValue(shots);
        if (!GunWear.misfires(smith, musket)) {
            helper.fail("a worn-through musket fired");
            return;
        }
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Vise.VISE.get());
        ViseBlockEntity vise = (ViseBlockEntity) helper.getBlockEntity(at);
        if (!vise.clamp(smith, musket) || vise.lay(smith, new ItemStack(Items.COPPER_INGOT))
                || !vise.lay(smith, new ItemStack(Items.IRON_INGOT)) || !vise.strike(smith)) {
            helper.fail("the vise did not take an iron ingot (and only iron) to mend the musket");
            return;
        }
        int left = vise.clamped().getDamageValue();
        if (left != shots - (shots + 3) / 4) {
            helper.fail("expected wear " + (shots - (shots + 3) / 4) + " after one ingot, got " + left);
            return;
        }
        helper.succeed();
    }

    /**
     * Two gun fittings of different types seated on a clamped nailgun come
     * back out last first (#490). Either Gunsmithing or the native pack may register the parts.
     */
    @GameTest(template = "empty")
    public static void viseUnseatsTheLastNtglAttachment(GameTestHelper helper) {
        if (item("cgs:nailgun") == net.minecraft.world.item.Items.AIR) {
            ExileTinkers.LOGGER.info("Vise NTGL GameTest skipped: no registered nailgun");
            helper.succeed();
            return;
        }
        try {
            unseatLastNtgl(helper);
        } catch (GameTestAssertException e) {
            throw e;
        } catch (RuntimeException | LinkageError e) {   // the runner logs only the name otherwise (#971)
            ExileTinkers.LOGGER.error("viseUnseatsTheLastNtglAttachment threw", e);
            helper.fail(e.toString());
        }
    }

    private static void unseatLastNtgl(GameTestHelper helper) {
        ServerPlayer smith = FakePlayerFactory.getMinecraft(helper.getLevel());
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Vise.VISE.get());
        ViseBlockEntity vise = (ViseBlockEntity) helper.getBlockEntity(at);
        if (!vise.clamp(smith, new ItemStack(item("cgs:nailgun")))) {
            helper.fail("the vise did not clamp a nailgun");
            return;
        }
        List<Item> seated = new java.util.ArrayList<>();
        for (int n = 0; n < 2; n++) {
            // The vise takes one fitting per attachment type, so the second differs in type from the first.
            // Limit this check to gun parts. The vise can also consume upgrade materials like sigils.
            ItemStack next = BuiltInRegistries.ITEM.stream()
                    .filter(i -> {
                        String ns = BuiltInRegistries.ITEM.getKey(i).getNamespace();
                        return ns.equals("cgs") || ns.equals("ntgl");
                    })
                    .filter(i -> !seated.contains(i)).map(ItemStack::new)
                    .filter(vise::takes).findFirst().orElse(ItemStack.EMPTY);
            if (next.isEmpty() || !vise.lay(smith, next.copy()) || !vise.strike(smith)) {
                helper.fail("could not seat attachment " + (n + 1) + " on the nailgun (seated " + seated + ")");
                return;
            }
            seated.add(next.getItem());
        }
        ItemStack back = vise.takeLast(smith);
        if (!back.is(seated.get(1))) {
            helper.fail("expected the last seated " + seated.get(1) + " back first, got " + back);
            return;
        }
        if (!vise.takeLast(smith).is(seated.get(0)) || !vise.takeLast(smith).isEmpty()) {
            helper.fail("the first attachment did not come out second, or something was left");
            return;
        }
        helper.succeed();
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }
}
