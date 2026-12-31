package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.compat.CoreTrees;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Read-only field notes while carrying a Charter. Only the normal block interaction can found a town. */
final class CharterSurvey {
    private static final ResourceLocation CHARTER=ResourceLocation.fromNamespaceAndPath("exile_commons","charter");
    private final SurveyNotes notes=new SurveyNotes();
    private WeakReference<LocalPlayer> observer=new WeakReference<>(null);

    void render(GuiGraphics g) {
        var mc=Minecraft.getInstance();
        var player=mc.player;
        if (TacticalView.active || player==null || mc.level==null || mc.options.hideGui || mc.screen!=null
                || player!=mc.getCameraEntity() || player.isSpectator() || !player.isAlive()) {
            notes.clear();
            return;
        }
        var held=player.getMainHandItem();
        if (held.isEmpty() || !(held.getItem() instanceof BlockItem item)
                || !CHARTER.equals(BuiltInRegistries.ITEM.getKey(item))) {
            notes.clear();
            return;
        }
        if (observer.get()!=player) {
            notes.clear();
            observer=new WeakReference<>(player);
        }
        var eye=player.getEyePosition();
        long now=player.tickCount;
        if (mc.options.getCameraType().isFirstPerson() && notes.scan(now)) {
            // Two narrow off-axis samples and the crosshair. The central hit wins on the same material.
            float wing=Math.clamp(mc.options.fov().get()*.16f,4f,12f);
            sight(player,eye,-wing);
            sight(player,eye,wing);
            sight(player,eye,0);
        }
        var seen=notes.read(now,eye.x,eye.y,eye.z,player.getYRot());
        var label=held.getHoverName().getString();
        CharterSite.Aim aim=null;
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType()==HitResult.Type.BLOCK) {
            var at=new BlockPlaceContext(player,InteractionHand.MAIN_HAND,held,hit);
            var pos=at.getClickedPos();
            if (mc.level.hasChunkAt(pos) && !mc.level.isOutsideBuildHeight(pos)) {
                var floor=mc.level.getBlockState(pos.below());
                var state=item.getBlock().defaultBlockState();
                boolean dry=floor.getFluidState().isEmpty() && mc.level.getFluidState(pos).isEmpty();
                boolean clear=at.canPlace() && floor.isFaceSturdy(mc.level,pos.below(),Direction.UP)
                        && mc.level.getWorldBorder().isWithinBounds(pos)
                        && state.canSurvive(mc.level,pos)
                        && mc.level.isUnobstructed(state,pos,CollisionContext.of(player));
                aim=new CharterSite.Aim(floor.getBlock().getName().getString(),clear,dry,
                        mc.options.keyUse.getTranslatedKeyMessage().getString());
            }
        }
        CharterSite.render(g,mc.font,g.guiWidth(),g.guiHeight(),label,aim,seen);
    }

    private void sight(LocalPlayer player,Vec3 from,float offset) {
        var level=player.level();
        var to=from.add(Vec3.directionFromRotation(player.getXRot(),player.getYRot()+offset).scale(SurveyNotes.RANGE));
        var a=BlockPos.containing(from);
        var b=BlockPos.containing(to);
        if (!level.hasChunksAt(Math.min(a.getX(),b.getX()),Math.min(a.getZ(),b.getZ()),
                Math.max(a.getX(),b.getX()),Math.max(a.getZ(),b.getZ()))) return;
        var hit=level.clip(new ClipContext(from,to,ClipContext.Block.OUTLINE,ClipContext.Fluid.ANY,player));
        if (hit.getType()!=HitResult.Type.BLOCK || hit.isInside()) return;
        var pos=hit.getBlockPos();
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) return;
        var state=level.getBlockState(pos);
        var p=hit.getLocation();
        if (state.is(Blocks.STONE)) notes.rock(p.x,p.y,p.z);
        else {
            var log=state.is(BlockTags.LOGS)?state.getBlock():CoreTrees.visibleLog(state);
            if (log!=null) notes.timber(log.getName().getString(),p.x,p.y,p.z);
        }
    }
}
