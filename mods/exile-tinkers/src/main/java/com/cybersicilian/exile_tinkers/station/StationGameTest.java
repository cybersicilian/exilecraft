package com.cybersicilian.exile_tinkers.station;

import com.cybersicilian.exile_core.worktop.Worktop;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/**
 * The fletching table and the grindstone, driven the way a player drives them: real uses through the game mode, so
 * the right-click events, the cancelled vanilla use and the {@link Worktop} displays are all in the path. The worker
 * is a survival fake player (it trains nothing; the XP door skips fake players).
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class StationGameTest {
    private static final BlockPos STATION = new BlockPos(1, 1, 1);
    private static final GameProfile WORKER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-00000000a412"), "station_test");

    private StationGameTest() {
    }

    /** Salvage on the bench (#2415): a pickaxe laid alone plans to come apart, and the plan gives all three parts. */
    @GameTest(template = "empty")
    public static void aPickaxeLaidAloneSalvagesIntoItsParts(GameTestHelper helper) {
        ItemStack pickaxe = pickaxe(helper);
        helper.assertTrue(Salvage.INSTANCE.starts(pickaxe), "a pickaxe starts a salvage on a bench");
        List<com.cybersicilian.exile_tinkers.assembly.Plan> plans = Salvage.INSTANCE.plans(helper.getLevel(), List.of(pickaxe));
        helper.assertTrue(plans.size() == 1, "one salvage plan, got " + plans);
        var plan = plans.getFirst();
        List<ItemStack> parts = new java.util.ArrayList<>();
        parts.add(plan.finish(com.cybersicilian.exile.rules.forging.ForgeQuality.values()[0]));
        parts.addAll(plan.byproducts());
        helper.assertTrue(parts.size() == 3, "head, handle and binding, got " + parts);
        assertPart(helper, parts, "pick_head", "tconstruct:copper");
        assertPart(helper, parts, "tool_handle", "tconstruct:wood");
        assertPart(helper, parts, "tool_binding", "tconstruct:string");
        helper.assertTrue(Salvage.INSTANCE.plans(helper.getLevel(), List.of(pickaxe, pickaxe.copy())).isEmpty(),
                "two pieces laid together are no salvage");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aBrokenPickaxeLosesItsHead(GameTestHelper helper) {
        ToolStack tool = ToolStack.copyFrom(pickaxe(helper));
        tool.setDamage(tool.getDamage() + tool.getCurrentDurability());
        ItemStack broken = tool.createStack();
        helper.assertTrue(ToolStack.from(broken).isBroken(), "the pickaxe is broken");
        helper.assertTrue(ToolBrace.rig(broken,true) && !ToolStack.from(broken).isBroken(),"one brace");
        helper.assertTrue(ToolBrace.spend(ToolStack.from(broken),1) && !ToolBrace.rig(broken,true),"a spent brace");
        List<ItemStack> parts = Salvage.parts(broken);
        helper.assertTrue(parts.size() == 2, "handle and binding only, got " + parts);
        assertPart(helper, parts, "tool_handle", "tconstruct:wood");
        assertPart(helper, parts, "tool_binding", "tconstruct:string");
        helper.succeed();
    }

    private static ServerPlayer worker(GameTestHelper helper) {
        // a FakePlayer, not makeMockServerPlayerInLevel: the mock's connection rejects NeoForge's attachment sync
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), WORKER);
        player.getInventory().clearContent();
        Vec3 feet = Vec3.atBottomCenterOf(helper.absolutePos(STATION.east(2)));
        player.moveTo(feet.x, feet.y, feet.z, 90F, 30F);
        return player;
    }

    private static void hold(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    /** A main-hand use on the station's top face. */
    private static void use(GameTestHelper helper, ServerPlayer player) {
        BlockPos pos = at(helper);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static BlockPos at(GameTestHelper helper) {
        return helper.absolutePos(STATION);
    }

    static ItemStack part(String item, String material, GameTestHelper helper) {
        ItemStack part = TinkersParts.part(tconstruct(item), material);
        helper.assertTrue(!part.isEmpty(), "a " + material + " " + item);
        return part;
    }

    static ItemStack pickaxe(GameTestHelper helper) {
        helper.assertTrue(BuiltInRegistries.ITEM.get(tconstruct("pickaxe")) instanceof IModifiable, "Tinkers' pickaxe");
        IModifiable pickaxe = (IModifiable) BuiltInRegistries.ITEM.get(tconstruct("pickaxe"));
        return ToolBuildHandler.buildItemFromMaterials(pickaxe, new MaterialNBT(List.of(variant("tconstruct:copper"),
                variant("tconstruct:wood"), variant("tconstruct:string"))));
    }

    private static MaterialVariant variant(String id) {
        return MaterialVariant.of(MaterialVariantId.parse(id));
    }

    /** Takes up every item popped out around the station. */
    private static List<ItemStack> dropped(GameTestHelper helper) {
        List<ItemEntity> items = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at(helper)).inflate(2));
        items.forEach(ItemEntity::discard);
        return items.stream().map(ItemEntity::getItem).toList();
    }

    static void assertPart(GameTestHelper helper, List<ItemStack> parts, String item, String material) {
        boolean found = parts.stream().anyMatch(stack -> stack.is(BuiltInRegistries.ITEM.get(tconstruct(item)))
                && IMaterialItem.getMaterialFromStack(stack).toString().equals(material));
        helper.assertTrue(found, "a " + material + " " + item + " in " + parts);
    }

    static void assertMaterials(GameTestHelper helper, MaterialNBT materials, String... expected) {
        helper.assertTrue(materials.size() == expected.length, "materials " + materials);
        for (int i = 0; i < expected.length; i++) {
            helper.assertTrue(materials.get(i).getVariant().toString().equals(expected[i]),
                    "material " + i + " is " + expected[i] + ", not " + materials.get(i).getVariant());
        }
    }

    static ResourceLocation tconstruct(String path) {
        return ResourceLocation.fromNamespaceAndPath("tconstruct", path);
    }
}
