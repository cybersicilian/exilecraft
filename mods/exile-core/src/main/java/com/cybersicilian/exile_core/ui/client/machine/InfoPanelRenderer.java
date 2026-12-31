package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.InfoPanelBlock;
import com.cybersicilian.exile_core.multiblock.panel.InfoPanelEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** The remote renderer never looks up a source position or creates a PlateOperator. */
public final class InfoPanelRenderer implements BlockEntityRenderer<InfoPanelEntity> {
    private final Map<InfoPanelEntity,DisplayMotion> motion = new WeakHashMap<>();

    public InfoPanelRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public int getViewDistance() { return (int)MachinePlates.SEEN; }

    @Override public void render(InfoPanelEntity receiver, float partial, PoseStack pose, MultiBufferSource out,
                                 int packedLight, int overlay) {
        if (!(receiver.getLevel() instanceof net.minecraft.client.multiplayer.ClientLevel level)
                || receiver.isRemoved() || !(receiver.getBlockState().getBlock() instanceof InfoPanelBlock)) return;
        var pos=receiver.getBlockPos();
        var face=receiver.getBlockState().getValue(InfoPanelBlock.FACING);
        var book=InstrumentAssets.current();
        var drive=motion.computeIfAbsent(receiver,key -> new DisplayMotion());
        var view=receiver.view();
        double now=level.getGameTime()+partial;
        drive.sample(book,face,view,now);
        WorldCabinet.project(level,pos,drive.plate,pose,out,book,false,(ink,distant) -> {
            drive.feedback(now,clip -> {
                if(ink.close && clip.volume()>0 && Minecraft.getInstance().screen==null)
                    PlateOperator.play(level,pos,clip);
            });
            drive.tick(now,clip -> {
                // One bell for the wall, only on a confirmed edge. Don't repeat the
                // source machine's operating noises at every remote gauge.
                if (clip!=null && clip.volume()>0 && ink.close && view.index()==0 && drive.alert()
                        && Minecraft.getInstance().screen==null) PlateOperator.play(level,pos,clip);
            });
            DisplayFace.render(ink,drive,distant);
            if(ink.close && !distant) InstrumentFocus.receiver(pos,face,drive);
        });
    }
}
