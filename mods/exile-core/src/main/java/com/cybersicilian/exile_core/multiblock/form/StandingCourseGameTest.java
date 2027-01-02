package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A loaded old structure and a new pile of blocks can have identical geometry.
 * Only a saved course or a previously fitted, paid face can claim legacy ownership. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StandingCourseGameTest {
    @GameTest(template="annex20",batch="exile_machine_frame")
    public static void storehouseRestoresOnlySavedCourses(GameTestHelper h) {
        var level=h.getLevel();
        var root=h.absolutePos(new BlockPos(8,3,10));
        var id=ResourceLocation.parse("exile_core:storehouse");
        var historical=SiteFrames.variant(id);
        var normal=MultiblockTable.INSTANCE.get(id).orElseThrow();
        h.assertTrue(historical!=null && FrameDrawings.alternative(normal).isEmpty(),"wrong drawing policy");
        TestMultiblocks.build(level,historical.pattern(),root);
        var desk=(MultiblockControllerBlockEntity)level.getBlockEntity(root);
        var cells=MultiblockService.INSTANCE;
        desk.recheck();
        h.assertTrue(!desk.isFormed() && cells.check(level,root,id,Direction.SOUTH).isEmpty(),
                "new loose frames commissioned a retired storehouse");
        var old=desk.saveWithId(level.registryAccess());
        old.remove("framedCourse");
        old.putBoolean("formed",true);
        old.putInt("rotation",0);
        desk.loadWithComponents(old,level.registryAccess());
        desk.recheck();
        h.assertTrue(desk.isFormed() && SiteFrames.admitted(level,root,id,0)
                && !SiteFrames.admitted(level,root,id,1) && cells.check(level,root,id,Direction.SOUTH).isPresent(),
                "lost the loaded historical course or extended it to another rotation");
        var member=root.offset(-1,-1,0);
        var loose=level.getBlockState(member);
        level.removeBlock(member,false);
        desk.recheck();
        var damaged=desk.saveWithId(level.registryAccess());
        h.assertTrue(!desk.isFormed() && damaged.getBoolean("framedCourse"),"lost repair rights on damage");
        desk.loadWithComponents(damaged,level.registryAccess());
        level.setBlockAndUpdate(member,loose);
        desk.recheck();
        h.assertTrue(desk.isFormed(),"saved course failed to recover");

        // Converting to native floors retires the old right. A future remodel is a new installation.
        for (var cell:normal.pattern().cellsOf('F',0))
            level.setBlockAndUpdate(root.offset(cell.dx(),cell.dy(),cell.dz()),Blocks.COBBLESTONE.defaultBlockState());
        desk.recheck();
        var restored=desk.saveWithId(level.registryAccess());
        h.assertTrue(desk.isFormed() && restored.contains("framedCourse") && !restored.getBoolean("framedCourse"),
                "native floor was not recognized");
        desk.loadWithComponents(restored,level.registryAccess());
        for (var cell:normal.pattern().cellsOf('F',0))
            level.setBlockAndUpdate(root.offset(cell.dx(),cell.dy(),cell.dz()),loose);
        desk.recheck();
        h.assertTrue(!desk.isFormed(),"new native save incorrectly grandfathered");
        // A pre-survey paid panel is a second independent proof. The wrong origin cannot claim it.
        level.setBlockAndUpdate(member,loose.setValue(MachineFrame.STAGED,true));
        var part=(FormedPartBlockEntity)level.getBlockEntity(member);
        part.set(root.east(),loose,null);
        part.rack().replace(Direction.SOUTH,FacadeItem.stack(FrameSocket.Role.PANEL,PanelGrade.PRIMITIVE));
        h.assertTrue(!SiteFrames.admitted(level,root,id,0),"foreign fitting issued a claim");
        part.set(root,loose,null);
        desk.recheck();
        h.assertTrue(desk.isFormed() && part.rack().role(Direction.SOUTH)==FrameSocket.Role.PANEL,
                "paid fitting could not restore its own site");
        h.succeed();
    }
}
