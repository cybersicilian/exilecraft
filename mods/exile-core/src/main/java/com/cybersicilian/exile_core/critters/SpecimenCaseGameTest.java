package com.cybersicilian.exile_core.critters;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.storage.StorageRegistry;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The specimen case ({@link SpecimenCase}): a netted bee pins and the net comes back; the same species is refused, and
 * so is a netted frog (no insect). A string stands in for the net, as in the bait test. Every crate wood has its case.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SpecimenCaseGameTest {
    private static final ResourceLocation BEE = ResourceLocation.withDefaultNamespace("bee");

    private SpecimenCaseGameTest() {}

    @GameTest(template = "empty")
    public static void colourFormsShareStudiesButKeepTheirNets(GameTestHelper helper) {
        var red = ResourceLocation.parse("butterflies:clipperred");
        var blue = ResourceLocation.parse("butterflies:clipperblue");
        var wet = ResourceLocation.parse("butterflies:peacock-pansy-wet");
        var registry = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        var full = registry.getOptional(ResourceLocation.parse("butterflies:fireproof_butterfly_net_peacock-pansy-wet"));
        if (full.isPresent()) {
            var held = SpecimenCase.held(new ItemStack(full.get())).orElseThrow();
            helper.assertTrue(held.entity().equals(wet), "hyphenated species must keep their form");
            helper.assertTrue(registry.getKey(held.net().getItem()).getPath().equals("fireproof_butterfly_net"), "wrong net");
            var old = new CompoundTag();
            old.putInt(red.toString(), 2);
            old.putInt(blue.toString(), 3);
            var notes = new com.cybersicilian.exile_core.bestiary.BestiaryStudies();
            notes.deserializeNBT(helper.getLevel().registryAccess(), old);
            helper.assertTrue(notes.add(red, 1) == 6 && notes.count(blue) == 6 && notes.count(wet) == 0, "study grouping");
            var bottle = ResourceLocation.parse("butterflies:bottled_butterfly_peacock-pansy-wet");
            var pos = helper.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1));
            var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(bottle).orElseThrow();
            helper.getLevel().setBlockAndUpdate(pos, block.defaultBlockState());
            var kept = KeptCreatures.kept(helper.getLevel(), pos).orElseThrow();
            helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(kept).equals(wet), "wrong occupant");
        }
        helper.succeed();
    }

    static ItemStack netted(String entity) {
        CompoundTag saved = new CompoundTag();
        saved.putString("id", entity);
        ItemStack full = new ItemStack(CritterNet.NETTED_CRITTER.get());
        full.set(CritterNet.NETTED.get(), new NettedCritterItem.Netted(CustomData.of(saved), Component.literal(entity), new ItemStack(Items.STRING)));
        return full;
    }

    @GameTest(template = "empty")
    public static void aNettedBeePinsOnceAndAFrogNever(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, SpecimenCase.BLOCK.get());
        if (!(helper.getBlockEntity(at) instanceof SpecimenCaseBlockEntity be)) {
            helper.fail("the specimen case has no block entity");
            return;
        }
        BlockPos pos = helper.absolutePos(at);
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "case-test"));
        p.setItemInHand(InteractionHand.MAIN_HAND, netted("minecraft:bee"));
        helper.assertTrue(SpecimenCase.family(BEE).isPresent(), "the bee is an insect with a family (Apidae)");
        helper.assertTrue(SpecimenCase.pin(p, InteractionHand.MAIN_HAND, pos, be) && be.holds(BEE), "a netted bee should pin");
        helper.assertTrue(p.getMainHandItem().is(Items.STRING), "the empty net comes back");
        p.setItemInHand(InteractionHand.MAIN_HAND, netted("minecraft:bee"));
        SpecimenCase.pin(p, InteractionHand.MAIN_HAND, pos, be);
        helper.assertTrue(be.pinned().size() == 1 && p.getMainHandItem().is(CritterNet.NETTED_CRITTER.get()), "a second bee is refused and kept");
        p.setItemInHand(InteractionHand.MAIN_HAND, netted("minecraft:frog"));
        SpecimenCase.pin(p, InteractionHand.MAIN_HAND, pos, be);
        helper.assertTrue(be.pinned().size() == 1, "a frog is no insect");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyCrateWoodHasACaseThatHoldsPins(GameTestHelper helper) {
        helper.assertTrue(SpecimenCase.CASES.keySet().equals(StorageRegistry.CRATES.keySet()), "one case per crate wood");
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, SpecimenCase.CASES.get("spruce").get());
        helper.assertTrue(helper.getBlockEntity(at) instanceof SpecimenCaseBlockEntity, "the spruce case has the case's block entity");
        helper.succeed();
    }
}
