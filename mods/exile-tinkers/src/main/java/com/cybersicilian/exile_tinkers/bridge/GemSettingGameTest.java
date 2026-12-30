package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile_tinkers.lapidary.GemCut;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.vise.Vise;
import com.cybersicilian.exile_tinkers.vise.ViseBlockEntity;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;

/**
 * Gem setting at the vise (#685, {@link GemSetting}): a socketed Tinkers sword is clamped, a gem is set and pried out
 * (gem dust below Gemcutting 20, the gem itself at 20), the Sigil of Socketing adds a socket up to Apotheosis's cap,
 * the Sigil of Withdrawal lifts every gem whole, and the smithing table no longer sockets.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class GemSettingGameTest {
    private GemSettingGameTest() {
    }

    @GameTest(template = "empty")
    public static void practiceSuppliesNeedTheRealSequence(GameTestHelper helper) {
        var files = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("exile_core", "tools/files"));
        helper.assertTrue(ViseSamples.file().is(files), "the file must work in the vise");
        ItemStack sword = ViseSamples.sword();
        ItemStack stone = ViseSamples.matchingStone(sword);
        helper.assertTrue(!stone.isEmpty() && GemCut.is(stone), "a cut stone that matches the sword");
        helper.assertTrue(SocketHelper.getSockets(sword) == 0 && Vise.fitter(sword, stone).isEmpty(),
                "no pre-applied socket or gem");
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Vise.VISE.get());
        var vise = (ViseBlockEntity) helper.getBlockEntity(at);
        ServerPlayer smith = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "[SocketKit]"));
        helper.assertTrue(vise.clamp(smith, sword), "clamp the kit sword");
        helper.assertTrue(vise.lay(smith, new ItemStack(Apoth.Items.SIGIL_OF_SOCKETING)) && vise.strike(smith),
                "seat the socket first");
        set(helper, vise, smith, stone);
        helper.assertTrue(gems(vise) == 1, "socket and cut stone both set");
        helper.assertTrue(vise.lay(smith, new ItemStack(Apoth.Items.SIGIL_OF_WITHDRAWAL)) && vise.strike(smith),
                "strike the withdrawal sigil");
        helper.assertTrue(gems(vise) == 0 && smith.getInventory().countItem(stone.getItem()) == 1,
                "sigil releases the stone");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void viseSetsAndPriesGems(GameTestHelper helper) {
        ServerPlayer smith = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "[GemSetter]"));
        helper.assertTrue(!GemSetting.whole(smith), "a new smith is below Gemcutting " + GemSetting.WHOLE_PRY_LEVEL);
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Vise.VISE.get());
        ViseBlockEntity vise = (ViseBlockEntity) helper.getBlockEntity(at);
        ItemStack sword = sword(helper);
        SocketHelper.setSockets(sword, 1);
        helper.assertTrue(vise.clamp(smith, sword.copy()), "the vise clamps a socketed Tinkers sword");
        ItemStack gem = gemFor(helper, vise.clamped());

        set(helper, vise, smith, gem);
        // Below Gemcutting 20 the first pry only warns that the gem would crack and takes nothing; the second, within
        // three seconds, goes ahead (#2677).
        ItemStack warned = vise.takeLast(smith);
        helper.assertTrue(warned.isEmpty() && gems(vise) == 1, "the first pry below 20 warns and leaves the gem, got " + warned);
        ItemStack cracked = vise.takeLast(smith);
        helper.assertTrue(cracked.is(Apoth.Items.GEM_DUST), "below 20 a pried gem cracks to gem dust, got " + cracked);
        helper.assertTrue(gems(vise) == 0, "the pried socket is open again");

        while (!GemSetting.whole(smith)) {
            ExileXp.of(smith).progress().grantLevel(GemSetting.GEMCUTTING);
        }
        set(helper, vise, smith, gem);
        ItemStack whole = vise.takeLast(smith);
        helper.assertTrue(ItemStack.isSameItemSameComponents(whole, gem), "at 20 the gem comes out whole, got " + whole);

        ItemStack socketing = new ItemStack(Apoth.Items.SIGIL_OF_SOCKETING);
        helper.assertTrue(vise.lay(smith, socketing.copy()) && vise.strike(smith), "a Sigil of Socketing is struck in");
        helper.assertTrue(SocketHelper.getSockets(vise.clamped()) == GemSetting.SIGIL_SOCKETS, "the sigil adds a socket");
        // Past Apotheosis's cap a sigil still lays (Gemcutting's Socketwright strikes in one more, #2421), but without
        // the perk the blow is refused and the sigil comes back whole.
        helper.assertTrue(vise.lay(smith, socketing.copy()) && !vise.strike(smith)
                && SocketHelper.getSockets(vise.clamped()) == GemSetting.SIGIL_SOCKETS, "no sigil socket past Apotheosis's cap");
        helper.assertTrue(vise.takeLast(smith).is(Apoth.Items.SIGIL_OF_SOCKETING), "the refused sigil comes back");

        set(helper, vise, smith, gem);
        set(helper, vise, smith, gemFor(helper, vise.clamped())); // a different gem: Apotheosis takes each once
        smith.getInventory().clearContent();
        helper.assertTrue(vise.lay(smith, new ItemStack(Apoth.Items.SIGIL_OF_WITHDRAWAL)) && vise.strike(smith),
                "a Sigil of Withdrawal is struck in");
        int lifted = smith.getInventory().countItem(gem.getItem());
        helper.assertTrue(gems(vise) == 0 && lifted == 2, "withdrawal lifts both gems whole, got " + lifted);
        helper.assertTrue(vise.unclamp(smith).getItem() == sword.getItem(), "the sword comes out of the jaws");

        var adapter = GemSetting.INSTANCE;
        var test = sword.copy();
        SocketHelper.setSockets(test, GemSetting.SIGIL_SOCKETS);
        var sigil = new ItemStack(Apoth.Items.SIGIL_OF_SOCKETING);
        ExileXp.of(smith).progress().restorePerk(GemSetting.SOCKETWRIGHT);
        helper.assertTrue(adapter.seat(test, sigil, smith) && SocketHelper.getSockets(test) == 3
                && !adapter.fits(test, sigil), "Socketwright adds one past the normal cap");
        SocketHelper.setSockets(test, 1);
        var first = gemFor(helper, test);
        var copy = test.copy();
        adapter.preview(smith, test, first);
        helper.assertTrue(ItemStack.isSameItemSameComponents(test, copy), "preview leaves gear alone");
        helper.assertTrue(adapter.seat(test, first.copy(), smith), "socket accepts the first stone");
        String facet = adapter.recut(test);
        var actual = SocketHelper.getGems(test).gems().getFirst().gemStack();
        helper.assertTrue(!facet.isEmpty() && !ItemStack.isSameItemSameComponents(actual, first),
                "the socket contains a changed gem");
        var recut = actual.copy();
        var next = gemFor(helper, test);
        smith.getInventory().clearContent();
        ExileXp.of(smith).progress().restorePerk(GemSetting.SWAP_SETTING);
        helper.assertTrue(adapter.seat(test, next.copy(), smith)
                && smith.getInventory().contains(s -> ItemStack.isSameItemSameComponents(s, recut)),
                "swapping a full socket returns the whole recut stone");
        var kept = adapter.withdraw(test);
        helper.assertTrue(kept.size() == 1 && ItemStack.isSameItemSameComponents(kept.getFirst(), next)
                && adapter.withdraw(test).isEmpty(), "Bezel recovers each gem exactly once");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void smithingTableRefusesSocketing(GameTestHelper helper) {
        RecipeManager recipes = helper.getLevel().getRecipeManager();
        for (String gone : List.of("apotheosis:socketing", "apotheosis:widthdrawal", "apotheosis:sigil_add_sockets")) {
            helper.assertTrue(recipes.byKey(ResourceLocation.parse(gone)).isEmpty(), gone + " should be removed");
        }
        ItemStack sword = sword(helper);
        SocketHelper.setSockets(sword, 1);
        ItemStack gem = gemFor(helper, sword);
        for (ItemStack addition : List.of(gem, new ItemStack(Apoth.Items.SIGIL_OF_SOCKETING),
                new ItemStack(Apoth.Items.SIGIL_OF_WITHDRAWAL))) {
            List<SmithingRecipeInput> inputs = List.of(new SmithingRecipeInput(ItemStack.EMPTY, sword, addition),
                    new SmithingRecipeInput(addition, sword, ItemStack.EMPTY));
            for (SmithingRecipeInput input : inputs) {
                helper.assertTrue(recipes.getRecipeFor(RecipeType.SMITHING, input, helper.getLevel()).isEmpty(),
                        "the smithing table took " + addition + " on a sword");
            }
        }
        helper.succeed();
    }

    /** Lays the gem and strikes it home. */
    private static void set(GameTestHelper helper, ViseBlockEntity vise, ServerPlayer smith, ItemStack gem) {
        int before = gems(vise);
        String state = " (gems " + before + ", sockets " + SocketHelper.getSockets(vise.clamped()) + ", "
                + SocketHelper.getGems(vise.clamped()) + ")";
        helper.assertTrue(vise.lay(smith, gem.copy()), "the gem could not be laid" + state);
        helper.assertTrue(vise.strike(smith), "the hammer did not set the laid gem" + state);
        helper.assertTrue(gems(vise) == before + 1, "the gem is not in a socket" + state);
    }

    private static int gems(ViseBlockEntity vise) {
        return (int) SocketHelper.getGems(vise.clamped()).streamValidGems().count();
    }

    /** An Apotheosis gem the vise will set in this item. */
    private static ItemStack gemFor(GameTestHelper helper, ItemStack held) {
        ItemStack gem = GemRegistry.INSTANCE.getValues().stream()
                .map(g -> GemCut.stamp(GemRegistry.createGemStack(g, Purity.max(g.getMinPurity(), Purity.NORMAL))))
                .filter(s -> Vise.fitter(held, s).isPresent()).findFirst().orElse(ItemStack.EMPTY);
        helper.assertTrue(!gem.isEmpty(), "no Apotheosis gem fits " + held);
        return gem;
    }

    private static ItemStack sword(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("tconstruct", "sword");
        helper.assertTrue(BuiltInRegistries.ITEM.get(id) instanceof IModifiable, "Tinkers' sword");
        return ToolBuildHandler.buildItemFromMaterials((IModifiable) BuiltInRegistries.ITEM.get(id),
                new MaterialNBT(List.of(variant("tconstruct:iron"), variant("tconstruct:wood"),
                        variant("tconstruct:wood"))));
    }

    private static MaterialVariant variant(String id) {
        return MaterialVariant.of(MaterialVariantId.parse(id));
    }
}
