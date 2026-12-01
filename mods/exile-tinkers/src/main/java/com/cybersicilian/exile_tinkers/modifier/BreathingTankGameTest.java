package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile.rules.body.AirTank;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import static slimeknights.tconstruct.library.tools.capability.fluid.ToolTankHelper.TANK_HELPER;

/**
 * #1299, the Deep's tank of air: a Tinkers helmet with Tinkers' tank modifier gives back lost breath from the gas it
 * holds, spending it a millibucket at a time, and gives nothing from a fluid that isn't the gas. The dev run has no
 * ChemLib oxygen, so water stands in as the gas ({@link BreathingTank#breathe}'s tag); the pack's tag is
 * {@code #exile_tinkers:breathable}.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class BreathingTankGameTest {
    private static final GameProfile DIVER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-00000000e299"), "breathing_tank_test");
    private static final ModifierId TANK = new ModifierId(ResourceLocation.fromNamespaceAndPath("tconstruct", "tank"));

    private BreathingTankGameTest() {
    }

    @GameTest(template = "empty")
    public static void aTankOfAirGivesBackLostBreath(GameTestHelper helper) {
        ServerPlayer diver = diver(helper, Fluids.WATER, 1000);
        int lost = 60;  // a second at the Abyssal Chasm's floor in the dark: drowning plus ten bands twice over
        diver.setAirSupply(diver.getMaxAirSupply() - lost);
        int spent = BreathingTank.breathe(diver, FluidTags.WATER);
        helper.assertTrue(spent == lost / AirTank.TICKS_PER_MB, "a millibucket per five ticks, spent " + spent);
        helper.assertTrue(diver.getAirSupply() == diver.getMaxAirSupply(), "breath back to full");
        int left = TANK_HELPER.getFluid(ToolStack.from(diver.getItemBySlot(EquipmentSlot.HEAD))).getAmount();
        helper.assertTrue(left == 1000 - spent, "the tank on the worn helmet drained, holds " + left);
        helper.assertTrue(BreathingTank.breathe(diver, FluidTags.WATER) == 0, "a full breath bar spends nothing");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aTankOfTheWrongFluidGivesNoBreath(GameTestHelper helper) {
        ServerPlayer diver = diver(helper, Fluids.LAVA, 1000);
        diver.setAirSupply(100);
        helper.assertTrue(BreathingTank.breathe(diver, FluidTags.WATER) == 0, "lava is no breathing gas");
        helper.assertTrue(diver.getAirSupply() == 100, "no breath given");
        ServerPlayer dry = diver(helper, Fluids.WATER, 2);
        dry.setAirSupply(100);
        helper.assertTrue(BreathingTank.breathe(dry, FluidTags.WATER) == 2, "a nearly dry tank gives what it holds");
        helper.assertTrue(dry.getAirSupply() == 100 + 2 * AirTank.TICKS_PER_MB, "two millibuckets of breath");
        helper.succeed();
    }

    /** A fake player wearing a travelers' helmet with a tank holding {@code mb} of {@code fluid}, nothing else worn. */
    private static ServerPlayer diver(GameTestHelper helper, Fluid fluid, int mb) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), DIVER);
        for (EquipmentSlot slot : EquipmentSlot.values()) player.setItemSlot(slot, ItemStack.EMPTY);
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tconstruct", "travelers_helmet"));
        helper.assertTrue(item instanceof IModifiable, "Tinkers' travelers' helmet");
        List<MaterialVariant> parts = List.of(MaterialVariant.of(MaterialVariantId.parse("tconstruct:rose_gold")),
                MaterialVariant.of(MaterialVariantId.parse("tconstruct:leather")));
        ToolStack helmet = ToolStack.from(ToolBuildHandler.buildItemFromMaterials((IModifiable) item, new MaterialNBT(parts)));
        helmet.addModifier(TANK, 1);
        helper.assertTrue(TANK_HELPER.getCapacity(helmet) >= mb, "the tank holds " + mb + " mB");
        TANK_HELPER.setFluid(helmet, new FluidStack(fluid, mb));
        player.setItemSlot(EquipmentSlot.HEAD, helmet.createStack());
        return player;
    }
}
