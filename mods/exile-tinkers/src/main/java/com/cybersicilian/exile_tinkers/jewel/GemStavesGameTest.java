package com.cybersicilian.exile_tinkers.jewel;

import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.bridge.ApothBridge;
import com.cybersicilian.exile_tinkers.bridge.GemSetting;
import com.cybersicilian.exile_tinkers.compat.irons.GemStaffCasting;
import com.cybersicilian.exile_tinkers.lapidary.GemCut;
import com.cybersicilian.exile_tinkers.vise.Vise;
import com.cybersicilian.exile_tinkers.vise.ViseBlockEntity;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;

/**
 * Gem staves (#1515). The map as loaded: each school's spell gem picks that school's bolt at its purity's level, and a
 * stat spell gem picks none. The staff itself: an electrum gem staff takes a spell gem at the vise and casts its
 * school's bolt at its purity's level; prying it and setting another school's gem changes the bolt; a copper setting
 * casts nothing. Run on the game test server ({@code ./gradlew :exile-tinkers:runGameTestServer -PwithSpells}); the
 * staff test passes vacuously without Iron's Spells, whose spell gems load only beside it.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class GemStavesGameTest {
    private static final Map<String, String> BOLTS = Map.of(
            "citrine", "firebolt", "snow_quartz", "icicle", "rutilated_quartz", "lightning_lance",
            "amethyst", "magic_missile", "chrysoprase", "poison_arrow", "bloodstone", "blood_needles",
            "rock_crystal", "guiding_bolt", "aventurine", "fang_strike");
    private static final List<String> STAT_GEMS = List.of("rose_quartz", "smoky_quartz", "agate", "jasper", "onyx");

    private GemStavesGameTest() {
    }

    @GameTest(template = "empty")
    public static void schoolGemsPickTheirBolt(GameTestHelper h) {
        GemStaves.Table table = GemStaves.INSTANCE.table();
        List<String> wrong = new ArrayList<>();
        BOLTS.forEach((gem, spell) -> {
            Optional<GemStaves.Bolt> bolt = table.bolt(ExileTinkers.id("spell/" + gem), "flawless");
            ResourceLocation want = irons(spell);
            if (bolt.isEmpty() || !bolt.get().spell().equals(want) || bolt.get().level() != 5) {
                wrong.add(gem + " -> " + bolt.map(Object::toString).orElse("none") + ", want " + want + " at 5");
            }
        });
        STAT_GEMS.stream().filter(g -> table.bolt(ExileTinkers.id("spell/" + g), "perfect").isPresent())
                .forEach(g -> wrong.add(g + " is a stat gem but picks a bolt"));
        if (!wrong.isEmpty()) h.fail(String.join("; ", wrong));
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void staffCastsItsGemsBoltAndTheViseSwapsIt(GameTestHelper h) {
        if (!ModList.get().isLoaded("irons_spellbooks")) {
            h.succeed();   // the spell gems are Iron's-only data
            return;
        }
        ServerPlayer smith = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "[StaffSmith]"));
        while (!GemSetting.whole(smith)) {
            ExileXp.of(smith).progress().grantLevel(GemSetting.GEMCUTTING);   // pried gems come out whole
        }
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, Vise.VISE.get());
        ViseBlockEntity vise = (ViseBlockEntity) h.getBlockEntity(at);

        ItemStack staff = staff("tconstruct:electrum", "tconstruct:wood");
        h.assertTrue(GemStaffCategory.ID.equals(Apoth.BuiltInRegs.LOOT_CATEGORY.getKey(
                LootCategory.forItem(staff))), "the bridge must resolve a staff before generic melee tools");
        h.assertTrue(SocketHelper.getSockets(staff) == 1, "the setting is the staff's one socket");
        h.assertTrue(vise.clamp(smith, staff), "the vise clamps a gem staff");
        set(h, vise, smith, gem(h, "citrine", Purity.NORMAL));
        expect(h, vise.clamped(), "firebolt", 4);

        h.assertTrue(ItemStack.isSameItemSameComponents(vise.takeLast(smith), gem(h, "citrine", Purity.NORMAL)),
                "the citrine is pried whole");
        h.assertTrue(GemStaves.bolt(vise.clamped()).isEmpty() && GemStaffCasting.carried(vise.clamped()).isEmpty(),
                "an empty setting casts nothing");
        set(h, vise, smith, gem(h, "snow_quartz", Purity.FLAWLESS));
        expect(h, vise.clamped(), "icicle", 5);

        vise.takeLast(smith);
        set(h, vise, smith, gem(h, "rose_quartz", Purity.PERFECT));
        h.assertTrue(GemStaffCasting.carried(vise.clamped()).isEmpty(), "a stat spell gem picks no bolt");
        vise.unclamp(smith);

        ItemStack copper = staff("tconstruct:copper", "tconstruct:electrum");
        h.assertTrue(vise.clamp(smith, copper), "the vise clamps a copper staff");
        set(h, vise, smith, gem(h, "citrine", Purity.NORMAL));
        h.assertTrue(GemStaves.bolt(vise.clamped()).isEmpty() && GemStaffCasting.carried(vise.clamped()).isEmpty(),
                "a spell gem rings only through electrum");
        h.succeed();
    }

    /** The staff's bolt, as read from its gem and as Iron's carries it, is {@code spell} at {@code level}. */
    private static void expect(GameTestHelper h, ItemStack staff, String spell, int level) {
        GemStaves.Bolt want = new GemStaves.Bolt(irons(spell), level);
        h.assertTrue(GemStaves.bolt(staff).equals(Optional.of(want)), "picked " + GemStaves.bolt(staff) + ", want " + want);
        h.assertTrue(GemStaffCasting.carried(staff).equals(Optional.of(want)),
                "carries " + GemStaffCasting.carried(staff) + ", want " + want);
    }

    /** Lays the gem on the clamped staff and strikes it home. */
    private static void set(GameTestHelper h, ViseBlockEntity vise, ServerPlayer smith, ItemStack gem) {
        h.assertTrue(vise.lay(smith, gem.copy()), "the vise refused " + gem);
        h.assertTrue(vise.strike(smith), "the vise did not set " + gem);
    }

    private static ItemStack gem(GameTestHelper h, String name, Purity purity) {
        Gem gem = GemRegistry.INSTANCE.getValue(ExileTinkers.id("spell/" + name));
        h.assertTrue(gem != null, "no spell gem " + name);
        return GemCut.stamp(GemRegistry.createGemStack(gem, purity));
    }

    /** A gem staff with a setting of {@code setting} on the given shaft, its socket written as on pickup. */
    private static ItemStack staff(String setting, String shaft) {
        ItemStack staff = ToolBuildHandler.buildItemFromMaterials(Jewels.GEM_STAFF.get(),
                new MaterialNBT(List.of(variant(setting), variant(shaft))));
        ApothBridge.sync(staff);
        return staff;
    }

    private static MaterialVariant variant(String id) {
        return MaterialVariant.of(MaterialVariantId.parse(id));
    }

    private static ResourceLocation irons(String spell) {
        return ResourceLocation.fromNamespaceAndPath("irons_spellbooks", spell);
    }
}
