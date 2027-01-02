package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PropulsionLidarGameTest {
    private PropulsionLidarGameTest() {}

    @GameTest(template="empty", batch="equipment_readout")
    public static void nativeSignalIsPassive(GameTestHelper h) throws ReflectiveOperationException {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        var id = ResourceLocation.parse("createpropulsion:lidar");
        var state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
        h.assertTrue(!state.isAir() && EquipmentInstruments.supports(id.getNamespace()), "Lidar unavailable");
        level.setBlock(pos, state, 2);
        var owner = level.getBlockEntity(pos);
        h.assertTrue(owner != null, "Missing lidar entity");
        var getter = owner.getClass().getMethod("getSignal");
        var setter = owner.getClass().getDeclaredMethod("setSignal", int.class);
        setter.setAccessible(true); // Establish two native states; the reader never calls this method.
        for (int value : new int[]{0, 11}) {
            setter.invoke(owner, value);
            var before = owner.saveWithoutMetadata(level.registryAccess());
            h.assertTrue(((Integer)getter.invoke(owner)) == value, "Fixture did not set native signal");
            for (Direction side : Direction.values()) {
                String line = EquipmentInstruments.read(level, pos, side, id, owner);
                h.assertTrue(("Lidar • Signal " + value + "/15").equals(line), "Wrong native signal");
            }
            h.assertTrue(before.equals(owner.saveWithoutMetadata(level.registryAccess())), "Read mutated lidar");
        }
        h.assertTrue(EquipmentInstruments.read(level, pos, null, id, owner) == null, "Accepted absent side");
        h.assertTrue(EquipmentInstruments.read(level, pos, Direction.UP, ResourceLocation.parse("minecraft:air"), owner) == null,
                "Accepted wrong block");
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(pos, state, 2);
        h.assertTrue(EquipmentInstruments.read(level, pos, Direction.UP, id, owner) == null, "Accepted stale owner");
        h.succeed();
    }
}
