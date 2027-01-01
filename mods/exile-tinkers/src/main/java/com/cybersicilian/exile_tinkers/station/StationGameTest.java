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

    /** #3859. The enabled run must exercise all assertions. Also checks the unmodified salvage control on .10. */
    @GameTest(template="empty",batch="material_interactions")
    public static void bondedPickHeadSurvivesSalvage(GameTestHelper h) {
        ItemStack stack=pickaxe(h);
        var plain=Salvage.parts(stack);
        h.assertTrue(plain.size()==3,"plain copper control");
        if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED) {
            var facing=new com.cybersicilian.exile_tinkers.forge.HeadFacings();
            var nativePick=(IModifiable)stack.getItem();
            var grip=ToolBuildHandler.buildItemFromMaterials(nativePick,new MaterialNBT(List.of(
                    variant("tconstruct:stone"),variant("tconstruct:copper"),variant("tconstruct:string"))));
            h.assertTrue(facing.backing(grip).isEmpty(),"a conductive handle is not a metal head");
            var conductor=com.cybersicilian.exile_tinkers.modifier.Conduction.MATERIALS;
            h.assertTrue(!com.cybersicilian.exile_tinkers.compat.HeadMaterials.anyHeadIn(grip,conductor),
                    "material tag stays scoped to the head");
            var both=ToolBuildHandler.buildItemFromMaterials(nativePick,new MaterialNBT(List.of(
                    variant("tconstruct:iron"),variant("tconstruct:copper"),variant("tconstruct:string"))));
            h.assertTrue(com.cybersicilian.exile_tinkers.modifier.Conduction.conducts(both),
                    "two conductive parts still expose a single item");
            var worker=worker(h);
            hold(worker,both);
            h.assertTrue(com.cybersicilian.exile_tinkers.modifier.Conduction.metalPieces(worker)==1,
                    "one worn or held piece");
            hold(worker,ItemStack.EMPTY);
            var rust=com.cybersicilian.exile_tinkers.chem.ToolCorrosion.kind(ToolStack.from(both));
            h.assertTrue(rust!=com.cybersicilian.exile.rules.chemistry.Corrosion.Kind.RUSTS,
                    "one of two rusting metal parts is not a majority");
            var glass=com.cybersicilian.exile_core.matter.MaterialBlocks.of(
                    net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState()).orElseThrow();
            h.assertTrue(facing.backing(stack).isPresent(),"copper head eligible");
            h.assertTrue(facing.apply(stack,glass) && !facing.apply(stack,glass),"apply exactly once");
            var lookup=h.getLevel().registryAccess();
            var loaded=ItemStack.parseOptional(lookup,(net.minecraft.nbt.CompoundTag)stack.save(lookup));
            h.assertTrue(facing.backing(loaded).isEmpty(),"facing after stack reload");
            var pieces=Salvage.parts(loaded);
            h.assertTrue(!ItemStack.isSameItemSameComponents(plain.getFirst(),pieces.getFirst()),"head carries facing");
            for (int i=1;i<3;i++) h.assertTrue(ItemStack.isSameItemSameComponents(plain.get(i),pieces.get(i)),
                    "handle and binding unchanged");
            var rebuilt=ToolStack.copyFrom(pickaxe(h));
            com.cybersicilian.exile_tinkers.forge.ForgedTools.apply(rebuilt,pieces,java.util.Optional.empty());
            h.assertTrue(facing.backing(rebuilt.createStack()).isEmpty(),"rebuilt head retains facing");
            com.cybersicilian.exile_tinkers.forge.PartGrades.swap(rebuilt,1,plain.get(1));
            h.assertTrue(facing.backing(rebuilt.createStack()).isEmpty(),"handle swap leaves head alone");
            com.cybersicilian.exile_tinkers.forge.PartGrades.swap(rebuilt,0,plain.getFirst());
            h.assertTrue(facing.backing(rebuilt.createStack()).isPresent(),"same-metal replacement loses facing");
            var broken=ToolStack.copyFrom(loaded);
            broken.setDamage(broken.getDamage()+broken.getCurrentDurability());
            h.assertTrue(Salvage.parts(broken.createStack()).size()==2,"no salvaged broken head");
        }
        h.succeed();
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
