package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.gametest.Arena;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.EntityBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rearth.oritech.util.MultiblockMachineController;

/** Compare the installed blocks to the independently maintained asset list.
 * An EntityBlock can return null for one of its block states. Record it as
 * unresolved instead of treating it as proof of a single-block design. */
@GameTestHolder("exile_registry")
@PrefixGameTestTemplate(false)
public final class NativeRegistryTest {
    private static final Set<String> INTEREST=Set.of("oritech","celestech","irons_artifice","create",
            "createaddition","createbigcannons","hbm","tconstruct","manifold","tfmg","alloyed","ae2","botania");

    @GameTest(template="empty",batch="footprints",timeoutTicks=1400)
    public static void footprints(GameTestHelper h) {
        var centre=new BlockPos(72,168,72);
        var relative=centre.subtract(h.absolutePos(BlockPos.ZERO));
        Arena.whenLoaded(h,relative.offset(-14,-16,-14),relative.offset(14,20,14),()->{
            int count=0;
            var found=new java.util.TreeSet<String>();
            for (var block:BuiltInRegistries.BLOCK) {
                var id=BuiltInRegistries.BLOCK.getKey(block);
                if (!INTEREST.contains(id.getNamespace())) continue;
                String entity="-";
                if (block instanceof EntityBlock factory) {
                    try {
                        var be=factory.newBlockEntity(centre,block.defaultBlockState());
                        entity=be==null?"null":be.getClass().getName();
                        if (be instanceof MultiblockMachineController) found.add(id.toString());
                    } catch (RuntimeException ex) {
                        entity="unresolved-"+ex.getClass().getSimpleName();
                    }
                }
                count++;
                System.out.println("M3845-BLOCK "+id+" "+block.getClass().getName()+" "+entity);
            }
            System.out.println("M3845-BLOCKS "+count+" "+String.join(",",found));
            NativeFrameTest.join(h);
            try {
                NativeOritech.enumerate(h,centre,found);
                NativeCelestech.enumerate(h,centre);
            } finally {
                NativeFrameTest.leave();
            }
            System.out.println("M3845-REGISTRY complete");
            h.succeed();
        });
    }
}
