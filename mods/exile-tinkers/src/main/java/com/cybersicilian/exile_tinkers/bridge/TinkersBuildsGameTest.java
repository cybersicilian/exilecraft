package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile_core.compat.GoggleSight;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.modifier.GoggleLens;
import com.cybersicilian.exile_tinkers.modifier.Spectralibur;
import com.cybersicilian.exile_tinkers.vessel.Vessels;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apotheosis.tiers.WorldTier;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** #2503's hooks: affix loot and elites' gear as Tinkers builds, goggles in a helmet, and Spectralibur's souls. */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class TinkersBuildsGameTest {
    private static final GameProfile WEARER = new GameProfile(UUID.fromString("7c1e2f0a-2503-4b1e-9a51-0c5a2b7d2503"), "exile_wearer");

    private TinkersBuildsGameTest() {}

    @GameTest(template = "empty")
    public static void aBareAffixFindIsBuiltOfItsTiersMetal(GameTestHelper h) {
        ItemStack bare = new ItemStack(tinkers(h, "sword"));
        h.assertTrue(TinkersBuilds.bare(bare), "an affix loot entry's sword comes bare");
        ItemStack found = TinkersBuilds.built(bare, WorldTier.SUMMIT);
        h.assertFalse(TinkersBuilds.bare(found), "it is built before its affixes go on");
        h.assertTrue(ToolStack.from(found).getMaterials().get(0).getId().toString().equals("tconstruct:cobalt"),
                "of the summit's metal where it bites");
        h.assertTrue(TinkersBuilds.built(found, WorldTier.SUMMIT) == found, "a built tool goes through untouched");

        ItemStack bareBow = new ItemStack(tinkers(h, "longbow"));
        ItemStack builtBow = TinkersBuilds.built(bareBow, WorldTier.SUMMIT);
        h.assertFalse(TinkersBuilds.bare(builtBow), "a found longbow is built");
        h.assertTrue(ToolStack.from(builtBow).getMaterials().get(0).getId().toString().equals("tconstruct:cobalt"),
                "bow limbs take the summit's metal");

        ItemStack bareWand = new ItemStack(Vessels.WAND.get());
        bareWand.set(Vessels.FOUND_DECK.get(), Unit.INSTANCE);
        ItemStack havenWand = TinkersBuilds.built(bareWand, WorldTier.HAVEN);
        h.assertFalse(TinkersBuilds.bare(havenWand), "a found wand is built");
        h.assertTrue(havenWand.has(Vessels.FOUND_DECK.get()), "found_deck survives vessel building");
        h.assertTrue(ToolStack.from(havenWand).getMaterials().get(0).getId().toString().equals("exile_tinkers:starglass"),
                "haven vessels take starglass");

        ItemStack frontierWand = TinkersBuilds.built(bareWand.copy(), WorldTier.FRONTIER);
        h.assertTrue(ToolStack.from(frontierWand).getMaterials().get(0).getId().toString().equals("exile_tinkers:shardglass"),
                "frontier vessels upgrade to shardglass");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void anElitesVanillaGearBecomesTinkersBuilds(GameTestHelper h) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Grudge"));
        z.setItemSlot(EquipmentSlot.MAINHAND, sword);
        z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        z.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
        z.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.BOW));
        h.assertTrue(TinkersBuilds.dress(z) == 3, "the sword, helmet and boots are swapped; the bow is not");
        h.assertTrue(z.getMainHandItem().is(tinkers(h, "sword")) && !TinkersBuilds.bare(z.getMainHandItem()), "a built Tinkers sword");
        h.assertTrue("Grudge".equals(z.getMainHandItem().getHoverName().getString()), "it keeps its name (and affixes)");
        h.assertTrue(z.getItemBySlot(EquipmentSlot.HEAD).is(tinkers(h, "plate_helmet")), "iron armour is plate");
        h.assertTrue(z.getItemBySlot(EquipmentSlot.FEET).is(tinkers(h, "travelers_boots")), "leather armour is travelers'");
        h.assertTrue(z.getOffhandItem().is(Items.BOW), "a bow stays, so its AI still shoots");
        h.assertTrue(TinkersBuilds.dress(z) == 0, "a second pass changes nothing");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void gogglesInAHelmetReadMachines(GameTestHelper h) {
        ServerPlayer p = wearer(h);
        p.setItemSlot(EquipmentSlot.HEAD, with(h, "plate_helmet", GoggleLens.GOGGLES));
        h.assertTrue(GoggleSight.sees(p), "a helmet with goggles set in sees as goggles");
        p.setItemSlot(EquipmentSlot.HEAD, TinkersBuilds.built(new ItemStack(tinkers(h, "plate_helmet")), null));
        h.assertFalse(GoggleSight.sees(p), "a plain helmet doesn't");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void spectraliburLetsItsSoulsOutAsSpectres(GameTestHelper h) {
        ServerPlayer p = wearer(h);
        ItemStack blade = with(h, "sword", Spectralibur.SPECTRALIBUR);
        Spectralibur.setSouls(blade, Spectralibur.MOST_SOULS + 4);
        h.assertTrue(Spectralibur.souls(blade) == Spectralibur.MOST_SOULS, "it holds at most " + Spectralibur.MOST_SOULS + " souls");
        Spectralibur.setSouls(blade, 3);
        h.assertTrue(Spectralibur.release(p, blade, null) == 3, "three souls come out as three spectres");
        h.assertTrue(Spectralibur.souls(blade) == 0, "and the sword is empty");
        h.assertTrue(Spectralibur.release(p, blade, null) == 0, "an empty sword lets nothing out");
        h.succeed();
    }

    /** #3021: Immersive Armors' chests and mob armour give prefab legendaries, graded. */
    @GameTest(template = "empty")
    public static void immersiveArmorsLootGivesGradedPrefabs(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        LootTable table = level.getServer().reloadableRegistries().getLootTable(
                ResourceKey.create(Registries.LOOT_TABLE, ExileTinkers.id("legendary/immersive_armors/heavy")));
        List<ItemStack> drops = table.getRandomItems(new LootParams.Builder(level).create(LootContextParamSets.EMPTY));
        h.assertTrue(drops.size() == 1, "one heavy piece: " + drops);
        ItemStack piece = drops.get(0);
        h.assertTrue(BuiltInRegistries.ITEM.getKey(piece.getItem()).getPath().startsWith("heavy_"), "a heavy prefab: " + piece);
        h.assertTrue(graded(piece), "a found legendary is graded: " + ToolStack.from(piece).getModifiers());

        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        Item helmet = BuiltInRegistries.ITEM.get(ExileTinkers.id("heavy_helmet"));
        h.assertTrue(helmet instanceof IModifiable, "the heavy helmet is a Tinkers piece");
        z.setItemSlot(EquipmentSlot.HEAD, ToolBuildHandler.buildItemRandomMaterials((IModifiable) helmet, level.random));
        h.assertTrue(TinkersBuilds.gradeLegendaries(z) == 1, "a prefab a mob spawns in is graded");
        h.assertTrue(graded(z.getItemBySlot(EquipmentSlot.HEAD)), "and it keeps the grade");
        h.assertTrue(TinkersBuilds.gradeLegendaries(z) == 0, "a graded piece is left alone");
        h.succeed();
    }

    private static boolean graded(ItemStack stack) {
        return ToolStack.from(stack).getModifiers().getModifiers().stream()
                .anyMatch(m -> m.getId().getPath().startsWith("quality_"));
    }

    private static Item tinkers(GameTestHelper h, String path) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tconstruct", path));
        h.assertTrue(item != Items.AIR, "Tinkers' " + path);
        return item;
    }

    /** A built Tinkers {@code path} with {@code modifier} on it. */
    private static ItemStack with(GameTestHelper h, String path, ModifierId modifier) {
        ToolStack tool = ToolStack.from(TinkersBuilds.built(new ItemStack(tinkers(h, path)), null));
        tool.addModifier(modifier, 1);
        return tool.createStack();
    }

    /** A fake player standing in the test's space, wearing nothing. */
    private static ServerPlayer wearer(GameTestHelper h) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), WEARER);
        for (EquipmentSlot slot : EquipmentSlot.values()) p.setItemSlot(slot, ItemStack.EMPTY);
        Vec3 at = h.absoluteVec(new Vec3(2.5, 1, 2.5));
        p.moveTo(at.x, at.y, at.z);
        return p;
    }
}
