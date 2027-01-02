package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Persistence of a staged chamber fitting; does not claim native formation or operation. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRestore23GameTest {
    private static final String DRAWING = "celestech:supernova_chamber/camara_supernova/horizontal/0";
    private FitRestore23GameTest() {}

    @GameTest(template="empty", batch="fitrestore23")
    public static void stagedPanelDeserializesWithoutDuplication(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(3, 3, 3));
        var at = root.east();
        var chamber = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("celestech:supernova_chamber"))
                .orElseThrow();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                .orElseThrow().defaultBlockState();
        level.setBlockAndUpdate(root, chamber.defaultBlockState());
        level.setBlockAndUpdate(at, frame.setValue(MachineFrame.STAGED, true));
        var owner = level.getBlockEntity(root);
        h.assertTrue(owner != null && owner.getClass().getName().equals(
                "com.crist.celestech.supernova.CamaraSupernovaBE"), "native chamber missing");
        h.assertTrue(NativeFrames.get(DRAWING) != null, "chamber drawing missing");
        var part = (FormedPartBlockEntity) level.getBlockEntity(at);
        part.set(root, frame, null);
        part.nativeDesign(DRAWING);
        var panel = FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.STEEL);
        part.rack().replace(Direction.EAST, panel);
        for (int i = 0; i < 2; i++) {
            var saved = part.saveWithFullMetadata(level.registryAccess());
            var loaded = BlockEntity.loadStatic(at, level.getBlockState(at), saved, level.registryAccess());
            h.assertTrue(loaded instanceof FormedPartBlockEntity && loaded != part, "part deserialization failed");
            level.removeBlockEntity(at);
            level.setBlockEntity(loaded);
            part = (FormedPartBlockEntity) loaded;
            var restored = part.rack().item(Direction.EAST);
            h.assertTrue(level.getBlockEntity(root) == owner && root.equals(part.masterPos())
                    && DRAWING.equals(part.nativeDesign()), "chamber ownership changed");
            h.assertTrue(part.rack().role(Direction.EAST) == FrameSocket.Role.PANEL
                    && ItemStack.isSameItemSameComponents(panel, restored) && restored.getCount() == 1,
                    "panel lost or duplicated after reload");
            h.assertTrue(NativeAccess.link(part, Direction.EAST) == null,
                    "incomplete chamber became accessible after reload");
        }
        h.succeed();
    }
}
