package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Fault;
import com.cybersicilian.exile_core.ExileCore;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class UpgradePageGameTest {
    @GameTest(template="empty",batch="exile_machine_frame")
    public static void fullDirectoryAndTrailingPage(GameTestHelper h) {
        var root=h.absolutePos(BlockPos.ZERO);
        var bytes=new RegistryFriendlyByteBuf(Unpooled.buffer(),h.getLevel().registryAccess(),ConnectionType.NEOFORGE);
        try {
            int seen=0;
            for (int page=0;page<=UpgradePage.last(515);page++) {
                var rows=new ArrayList<UpgradePage.Entry>();
                for (int i=0;i<UpgradePage.LIMIT && seen<515;i++,seen++) {
                    var pos=seen<3?root:root.east(seen*4);
                    var fault=Fault.values()[seen%Fault.values().length];
                    rows.add(new UpgradePage.Entry(pos,Direction.from3DDataValue(seen%6),"Assembly "+seen,
                            seen%6,seen<3?0:seen*4,seen%2==0?-1:1532.5,fault,
                            QueueView.Status.values()[seen%QueueView.Status.values().length],
                            fault==Fault.NONE, fault!=Fault.OFF,seen%4,fault!=Fault.UNLOADED));
                }
                var frame=new UpgradePage(root,905L+page,page,515,512,512,3,true,true,rows,
                        Fault.UNLINKED,root.south(3),UpgradePage.Feedback.STALE);
                bytes.clear();
                UpgradePage.CODEC.encode(bytes,frame);
                h.assertTrue(bytes.readableBytes()<4096,"oversize table update");
                h.assertTrue(UpgradePage.CODEC.decode(bytes).equals(frame) && !bytes.isReadable(),"page "+page);
            }
            h.assertTrue(seen==515 && UpgradePage.last(0)==0 && UpgradePage.last(10)==0
                    && UpgradePage.last(100)==9 && UpgradePage.last(101)==10,"inaccessible page or trailing duplicate");
            boolean rejected=false;
            try {
                new UpgradePage(root,1L,1,10,8,8,2,true,false,List.of(),Fault.NONE,root,UpgradePage.Feedback.NONE);
            } catch (IllegalArgumentException expected) { rejected=true; }
            h.assertTrue(rejected,"accepted stale page after disconnect");
        } finally { bytes.release(); }
        h.succeed();
    }
}
