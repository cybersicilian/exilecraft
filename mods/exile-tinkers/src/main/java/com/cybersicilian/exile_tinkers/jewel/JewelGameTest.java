package com.cybersicilian.exile_tinkers.jewel;

import com.cybersicilian.exile_tinkers.lapidary.GemCut;
import com.cybersicilian.exile.rules.assembly.Fitting;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.cybersicilian.exile_tinkers.assembly.Assembly;
import com.cybersicilian.exile_tinkers.assembly.AssemblyBlock;
import com.cybersicilian.exile_tinkers.assembly.AssemblyBlockEntity;
import com.cybersicilian.exile_tinkers.bridge.gembonus.ResonantBonus;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTests for jewelry assembly and band traits (#684):
 * <ol>
 *   <li>Lays a band and a gem-set setting on an assembly bench, seats a Ring, and checks that the ring enters the
 *       accessory pool ({@code exile_tinkers:accessory}) carrying its gem's socketed bonus.</li>
 *   <li>Checks that an Electrum ring carries Resonance ({@link ResonantBonus#carries}) while a Silver ring does not
 *       (and instead carries {@link JewelTraits#isSilverWarded}).</li>
 * </ol>
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class JewelGameTest {
    private JewelGameTest() {}

    @GameTest(template = "empty")
    public static void aRejectedStoneStaysInItsSetting(GameTestHelper h) {
        var level = h.getLevel();
        var smith = FakePlayerFactory.getMinecraft(level);
        var band = TinkersParts.part(Jewelry.BAND.get(), "tconstruct:copper");
        var jade = loadedSetting(h, smith, "core/samurai");
        var diamond = loadedSetting(h, smith, "core/breach");
        var garnet = loadedSetting(h, smith, "the_nether/blood_lord");
        var laid = List.of(band, jade, diamond, jade.copy());
        var circlet = JewelPlans.INSTANCE.specs().stream().filter(s -> s.output() == Jewelry.CIRCLET.get())
                .findFirst().orElseThrow();
        var invalid = new JewelPlans.JewelPlan(circlet, laid);
        h.assertTrue(JewelPlans.INSTANCE.plans(level, laid).isEmpty(), "no preview for repeated Jade");
        h.assertTrue(invalid.finish(ForgeQuality.PLAIN).isEmpty(), "no partial output at finish");
        h.assertTrue(laid.stream().filter(p -> !SetGem.in(p).isEmpty()).count() == 3, "all three gems remain");
        var plans = JewelPlans.INSTANCE.plans(level, List.of(band, jade, diamond, garnet));
        h.assertTrue(plans.size() == 1, "three different gems make one circlet");
        var result = plans.getFirst().finish(ForgeQuality.PLAIN);
        h.assertTrue(SocketHelper.getGems(result).streamValidGems().count() == 3, "all three gems transfer");
        h.succeed();
    }

    private static ItemStack loadedSetting(GameTestHelper h, ServerPlayer smith, String id) {
        var setting = TinkersParts.part(Jewelry.SETTING.get(), "tconstruct:copper");
        var gem = GemRegistry.INSTANCE.getValue(ResourceLocation.fromNamespaceAndPath("apotheosis", id));
        h.assertTrue(gem != null, "missing " + id);
        var cut = GemCut.stamp(GemRegistry.createGemStack(gem, Purity.NORMAL));
        h.assertTrue(SettingFitter.INSTANCE.seat(setting, cut, smith), "cannot set " + id);
        return setting;
    }

    @GameTest(template = "empty")
    public static void benchSeatsRingWithGemInAccessoryPool(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer smith = FakePlayerFactory.getMinecraft(level);
        BlockPos top = new BlockPos(1, 2, 1);
        helper.setBlock(top.below(), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("tconstruct:tinker_station")));
        helper.setBlock(top, Assembly.ASSEMBLY.get().defaultBlockState().setValue(AssemblyBlock.FACING, Direction.EAST));
        AssemblyBlockEntity bench = (AssemblyBlockEntity) helper.getBlockEntity(top);

        ItemStack band = TinkersParts.part(Jewelry.BAND.get(), "tconstruct:copper");
        ItemStack setting = TinkersParts.part(Jewelry.SETTING.get(), "tconstruct:copper");
        DynamicHolder<Gem> gemHolder = GemRegistry.INSTANCE.holder(ResourceLocation.fromNamespaceAndPath("apotheosis", "core/ballast"));
        helper.assertTrue(gemHolder.isBound(), "core/ballast gem loaded");
        ItemStack gem = GemCut.stamp(GemRegistry.createGemStack(gemHolder.get(), Purity.NORMAL));   // cut: a rough stone sets nowhere (#683)
        helper.assertTrue(SettingFitter.INSTANCE.seat(setting, gem, smith), "vise seats gem in jewel_setting");

        helper.assertTrue(bench.add(smith, band), "bench accepts jewel_band");
        helper.assertTrue(bench.add(smith, setting), "bench accepts set jewel_setting");
        helper.assertTrue(bench.preview().is(Jewelry.RING.get()), "preview is Ring, got " + bench.preview());

        long t = level.getGameTime() + 1;
        for (int i = 0; i <= bench.joint().drives() && helper.getBlockEntity(top) instanceof AssemblyBlockEntity; i++) {
            t = straight(t + 1, bench.phase());
            bench.strike(smith, 0.0, t);
        }

        ItemStack ring = popped(helper, top, Jewelry.RING.get());
        helper.assertTrue(!ring.isEmpty(), "ring popped off bench");
        helper.assertTrue(AccessoryPool.fits(ring), "ring fits generic accessory pool");
        helper.assertTrue(!LootCategory.forItem(ring).isNone(), "ring has Apotheosis accessory category");
        helper.assertTrue(SocketHelper.getSockets(ring) == 1, "ring has 1 socket");
        helper.assertTrue(SocketHelper.getGems(ring).streamValidGems().count() == 1,
                "ring carries the gem set in its setting");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void electrumCarriesResonanceAndSilverWards(GameTestHelper helper) {
        ItemStack electrumRing = new ItemStack(Jewelry.RING.get());
        electrumRing.set(Jewelry.JEWEL_BUILD.get(), new JewelBuild(
                List.of(new JewelBuild.Piece("tconstruct:electrum", ForgeQuality.PLAIN),
                        new JewelBuild.Piece("tconstruct:electrum", ForgeQuality.PLAIN)),
                ForgeQuality.PLAIN, ForgeQuality.PLAIN));

        ItemStack silverRing = new ItemStack(Jewelry.RING.get());
        silverRing.set(Jewelry.JEWEL_BUILD.get(), new JewelBuild(
                List.of(new JewelBuild.Piece("tconstruct:silver", ForgeQuality.PLAIN),
                        new JewelBuild.Piece("tconstruct:silver", ForgeQuality.PLAIN)),
                ForgeQuality.PLAIN, ForgeQuality.PLAIN));

        helper.assertTrue(ResonantBonus.carries(electrumRing), "electrum ring carries Resonance for spell gems");
        helper.assertFalse(ResonantBonus.carries(silverRing), "silver ring does not carry Resonance");
        helper.assertTrue(JewelTraits.isSilverWarded(silverRing), "silver ring carries Silver's undead ward");
        helper.assertFalse(JewelTraits.isSilverWarded(electrumRing), "electrum ring is not silver-warded");
        helper.succeed();
    }

    private static long straight(long from, int phase) {
        long t = from;
        while (Math.floorMod(t + phase, Fitting.SWAY_PERIOD / 2) != 0) {
            t++;
        }
        return t;
    }

    private static ItemStack popped(GameTestHelper helper, BlockPos top, Item item) {
        AABB box = new AABB(helper.absolutePos(top)).inflate(2.0);
        for (ItemEntity e : helper.getLevel().getEntitiesOfClass(ItemEntity.class, box)) {
            if (e.getItem().is(item)) {
                return e.getItem();
            }
        }
        return ItemStack.EMPTY;
    }
}
