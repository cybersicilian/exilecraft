package com.cybersicilian.exile_tinkers.assembly;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.cybersicilian.exile_tinkers.compat.irons.IronsArms;
import com.cybersicilian.exile_tinkers.forge.Craft;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.Forged;
import com.cybersicilian.exile_tinkers.gunsmith.GunBuild;
import com.cybersicilian.exile_tinkers.gunsmith.Gunsmith;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Guns on the bench, headless, with Iron's Arms on the runtime ({@code ORG_GRADLE_PROJECT_withGuns=true}; without
 * it these pass as
 * skipped): a barrel, lock, stock and flint make a flintlock or, turned to it, a musket, which comes off the bench
 * carrying its build; and the barrel's material sets the damage Iron's composes for a shot.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class GunAssemblyGameTest {
    private GunAssemblyGameTest() {
    }

    @GameTest(template = "empty")
    public static void gunPlanBuildsAMusket(GameTestHelper helper) {
        if (skipped(helper)) {
            return;
        }
        ServerLevel level = helper.getLevel();
        ServerPlayer smith = FakePlayerFactory.getMinecraft(level);
        BlockPos top = new BlockPos(1, 2, 1);
        helper.setBlock(top.below(), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("tconstruct:tinker_station")));
        helper.setBlock(top, Assembly.ASSEMBLY.get().defaultBlockState().setValue(AssemblyBlock.FACING, Direction.EAST));
        AssemblyBlockEntity bench = (AssemblyBlockEntity) helper.getBlockEntity(top);
        ItemStack blank = TinkersParts.part(Gunsmith.BARREL.get(), "tconstruct:iron");
        ItemStack pressed = part(Gunsmith.LOCK.get(), "tconstruct:iron");
        pressed.set(Forge.FORGED.get(), Forged.byHand(ForgeQuality.FINE, "Tester",
                ResourceLocation.parse("tconstruct:iron"), Craft.PRESSED));
        ItemStack stock = TinkersParts.part(Gunsmith.STOCK.get(), "tconstruct:bone");
        if (bench.add(smith, blank) || blank.isEmpty() || bench.layFromHub(pressed)
                || GunBuild.finishedPart(stock) || !bench.parts().isEmpty()) {
            helper.fail("Unworked or pressed gun parts must stay off the bench");
            return;
        }
        stock.set(Forge.FORGED.get(), Forged.byHand(ForgeQuality.ROUGH, "Tester",
                ResourceLocation.parse("tconstruct:bone"), Craft.CARVED));
        if (!GunBuild.finishedPart(stock)) {
            helper.fail("Even a Rough carved stock must work");
            return;
        }
        for (ItemStack laid : List.of(fine(part(Gunsmith.BARREL.get(), "tconstruct:iron")),
                part(Gunsmith.LOCK.get(), "tconstruct:iron"), part(Gunsmith.STOCK.get(), "tconstruct:wood"))) {
            if (!bench.add(smith, laid)) {
                helper.fail("the bench refused " + laid);
                return;
            }
        }
        ItemStack flint = new ItemStack(Items.FLINT, 2);
        if (!AssemblyNeeds.next(level, bench.parts()).is(Items.FLINT)) {
            helper.fail("the missing fitting should show flint");
            return;
        }
        // Exercise the real use handler: add() alone bypasses the hammerstone conflict.
        BlockPos pos = bench.getBlockPos();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        Assembly.ASSEMBLY.get().useItemOn(flint, bench.getBlockState(), level, pos, smith, InteractionHand.MAIN_HAND, hit);
        if (bench.parts().size() != 4 || bench.joint().seated() || !bench.parts().getLast().is(Items.FLINT)
                || flint.getCount() != (smith.getAbilities().instabuild ? 2 : 1)
                || AssemblyNeeds.fitting(level, bench.parts(), flint)) {
            helper.fail("flint must fill exactly one slot without striking or accepting a duplicate");
            return;
        }
        if (!bench.preview().is(item("irons_artifice:flintlock"))) {
            helper.fail("expected the flintlock first, got " + bench.preview());
            return;
        }
        bench.cycle(smith);
        if (!bench.preview().is(item("irons_artifice:musket"))) {
            helper.fail("turning the plan did not reach the musket: " + bench.preview());
            return;
        }
        long t = level.getGameTime() + 1;
        // A three-step lean affects grade, but never demands an extra drive.
        int drives = bench.joint().drives();
        for (int i = 0; i <= drives; i++) {
            t = straight(t + 1, bench.phase());
            bench.strike(smith, i > 0 && i <= 3 ? -0.35 : 0.0, t);
        }
        ItemStack musket = popped(helper, top, item("irons_artifice:musket"));
        GunBuild build = musket.isEmpty() ? null : musket.get(Gunsmith.GUN_BUILD.get());
        if (build == null || !build.barrel().material().equals("tconstruct:iron")
                || build.barrel().grade() != ForgeQuality.FINE || build.fit() != ForgeQuality.PLAIN) {
            helper.fail("expected a musket with an iron Fine barrel and a three-step fit, got " + musket + " " + build);
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void barrelMaterialSetsDamage(GameTestHelper helper) {
        if (skipped(helper)) {
            return;
        }
        ServerPlayer shooter = FakePlayerFactory.getMinecraft(helper.getLevel());
        Item musket = item("irons_artifice:musket");
        double base = IronsArms.damage(shooter, new ItemStack(musket));
        double copper = IronsArms.damage(shooter, built(musket, "tconstruct:copper"));
        double iron = IronsArms.damage(shooter, built(musket, "tconstruct:iron"));
        double steel = IronsArms.damage(shooter, built(musket, "tconstruct:steel"));
        if (!(copper < iron && iron < steel) || Math.abs(iron - base) > 1e-6) {
            helper.fail("barrel damage: base " + base + ", copper " + copper + ", iron " + iron + ", steel " + steel);
            return;
        }
        helper.succeed();
    }

    static boolean skipped(GameTestHelper helper) {
        if (!ModList.get().isLoaded("irons_artifice")) {
            ExileTinkers.LOGGER.info("Gun GameTest skipped: Iron's Arms not on the runtime (ORG_GRADLE_PROJECT_withGuns=true)");
            helper.succeed();
            return true;
        }
        return false;
    }

    /** A musket whose plain parts are all of this barrel material but an oak stock, fitted straight. */
    private static ItemStack built(Item gun, String barrel) {
        ItemStack stack = new ItemStack(gun);
        GunBuild.Piece plain = new GunBuild.Piece("tconstruct:iron", ForgeQuality.PLAIN);
        stack.set(Gunsmith.GUN_BUILD.get(), new GunBuild(new GunBuild.Piece(barrel, ForgeQuality.PLAIN), plain,
                new GunBuild.Piece("tconstruct:wood", ForgeQuality.PLAIN), ForgeQuality.PLAIN, ForgeQuality.PLAIN));
        return stack;
    }

    static ItemStack popped(GameTestHelper helper, BlockPos at, Item wanted) {
        for (ItemEntity e : helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(helper.absolutePos(at)).inflate(2))) {
            if (e.getItem().is(wanted)) {
                return e.getItem();
            }
        }
        return ItemStack.EMPTY;
    }

    /** The first tick at or after {@code from} where the head hangs straight. */
    static long straight(long from, int phase) {
        long t = from;
        while (Math.floorMod(t + phase, com.cybersicilian.exile.rules.assembly.Fitting.SWAY_PERIOD / 2) != 0) {
            t++;
        }
        return t;
    }

    static ItemStack part(Item part, String material) {
        ItemStack stack = TinkersParts.part(part, material);
        if (GunBuild.parts().contains(part)) {
            Craft craft = part == Gunsmith.STOCK.get() ? Craft.WHITTLED : Craft.FORGED;
            stack.set(Forge.FORGED.get(), Forged.byHand(ForgeQuality.PLAIN, "Tester",
                    ResourceLocation.parse(material), craft));
        }
        return stack;
    }

    private static ItemStack fine(ItemStack part) {
        part.set(Forge.FORGED.get(), Forged.byHand(ForgeQuality.FINE, "Tester",
                ResourceLocation.parse("tconstruct:iron"), Craft.FORGED));
        return part;
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }
}
