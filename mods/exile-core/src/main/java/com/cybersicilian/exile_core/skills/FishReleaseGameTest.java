package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A first angler can return a small fish. Check size, stance and sight of water in the same pool.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FishReleaseGameTest {
    private static final ResourceLocation ARAPAIMA = ResourceLocation.fromNamespaceAndPath(Fishing.TIDE, "arapaima");
    private static final ResourceLocation LENGTH = ResourceLocation.fromNamespaceAndPath(Fishing.TIDE, "fish_length");

    private FishReleaseGameTest() {}

    private static ServerPlayer angler(GameTestHelper h, int level, String name) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        for (int i = ExileSkills.level(p, Skill.FISHING); i < level; i++) ExileXp.of(p).progress().grantLevel(Skill.FISHING);
        Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
        p.moveTo(at.x, at.y, at.z, 0, 90); // looking straight down
        p.setShiftKeyDown(true);
        return p;
    }

    @SuppressWarnings("unchecked")
    private static ItemStack fish(double lengthCm) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ARAPAIMA));
        stack.set((DataComponentType<Double>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(LENGTH), lengthCm);
        return stack;
    }

    @GameTest(template = "empty")
    public static void facingWaterLetsAnUndersizedFishGoAndKeepsALegalOne(GameTestHelper h) {
        if (!ModList.get().isLoaded(Fishing.TIDE)) { h.succeed(); return; } // skipped without Tide
        h.setBlock(new BlockPos(1, 0, 1), Blocks.WATER);
        for (int y = 1; y <= 4; y++) h.setBlock(new BlockPos(1, y, 1), Blocks.AIR);
        ServerPlayer angler = angler(h, 1, "release_1");
        if (!FishRelease.facingWater(angler)) {
            h.fail("the angler should be facing the water below: eye " + h.relativeVec(angler.getEyePosition()) + " look "
                    + angler.getLookAngle() + " column " + h.getBlockState(new BlockPos(1, 3, 1)) + "/" + h.getBlockState(new BlockPos(1, 2, 1))
                    + "/" + h.getBlockState(new BlockPos(1, 1, 1)) + "/" + h.getLevel().getFluidState(h.absolutePos(new BlockPos(1, 0, 1))));
            return;
        }
        ItemStack small = fish(1.0);
        double legal = FishRelease.legal(small);
        if (legal <= 0) { h.fail("the arapaima has no legal length: is data_maps/item/legal_length.json loaded?"); return; }
        if (!FishRelease.undersized(small)) { h.fail("a 1 cm arapaima should be undersized (legal " + legal + ")"); return; }
        if (!FishRelease.release(angler, small) || !small.isEmpty()) { h.fail("a first angler can release a small fish"); return; }
        ItemStack big = fish(legal + 1);
        if (FishRelease.release(angler, big) || big.isEmpty()) { h.fail("a legal fish should be kept"); return; }
        ServerPlayer expert = angler(h, 99, "release_99");
        ItemStack another = fish(1.0);
        expert.setShiftKeyDown(false);
        h.assertTrue(!FishRelease.release(expert, another) && !another.isEmpty(), "keep it while standing");
        expert.setShiftKeyDown(true);
        expert.setXRot(-90);
        h.assertTrue(!FishRelease.release(expert, another) && !another.isEmpty(), "keep it when looking away");
        expert.setXRot(90);
        h.assertTrue(FishRelease.release(expert, another) && another.isEmpty(), "release over water");
        h.succeed();
    }
}
