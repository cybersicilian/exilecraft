package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.form.FormSearch;
import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Installation before the hammer strike. A paid part may wait on a complete frame,
 * but cannot advertise a capability until the controller takes ownership. */
final class FrameAssembly {
    private FrameAssembly() {}

    /** A controller-relative mounting site, indexed by the clicked outward direction on reload. */
    record Site(ResourceLocation identity,InterfacePlan plan, MultiblockPattern pattern, int turn, BlockPos offset,
                MultiblockPattern.Bounds bounds, List<BlockMatcher> controllers) {
        boolean accepts(BlockPos at,ServerPlayer actor,Direction face,Role role) {
            if (!allows(plan,offset,turn,face,role)) return false;
            var level=actor.serverLevel();
            var origin=at.subtract(offset);
            if (!level.isLoaded(origin)) return false;
            var lookup=MultiblockService.lookup(level,origin);
            if (!BlockMatcher.anyMatches(controllers,lookup.at(0,0,0))) return false;
            var spec=FormTable.INSTANCE.get(identity).orElse(null);
            if (spec==null || FramePlans.get(identity,spec)!=plan) return false;
            if (!level.hasChunksAt(origin.offset(bounds.minX(),0,bounds.minZ()),
                    origin.offset(bounds.maxX(),0,bounds.maxZ())) || !level.mayInteract(actor,origin)) return false;
            return FormSearch.missing(pattern,lookup,turn).isEmpty();
        }
    }

    private static boolean allows(InterfacePlan plan,BlockPos offset,int turn,Direction face,Role role) {
        return plan.allows(FramePlans.offset(offset),turn,role.getSerializedName(),face.getStepX(),face.getStepZ());
    }

    static boolean fits(FormedPartBlockEntity part,InterfacePlan plan,BlockPos offset,int turn) {
        if (!part.fitted() || !part.masterPos().equals(part.getBlockPos())) return false;
        var rack=part.rack();
        if (rack.annex()) return false;
        for (var side:rack.faces()) {
            var role=rack.role(side);
            if (role!=Role.FRAME && !allows(plan,offset,turn,side,role)) return false;
        }
        return true;
    }

    private static boolean available(BlockPos at, ServerPlayer actor,Direction face,Role role) {
        if (role==Role.OPTICAL && !com.cybersicilian.exile_core.compat.laser.DirectBeams.lensesAvailable()) return false;
        for (var site:FramePlans.sites(face)) if (site.accepts(at,actor,face,role)) return true;
        return false;
    }

    static ItemInteractionResult use(ItemStack stack,BlockState state,Level level,BlockPos at,
                                     Player player,InteractionHand hand,Direction side) {
        boolean install=stack.getItem() instanceof FacadeItem;
        boolean staged=MachineFrame.staged(state);
        boolean sample=staged && !install && !stack.isEmpty() && !FormService.isTool(stack)
                && com.cybersicilian.exile_core.api.ExileServices.itemSelectors().compile(level,stack).isPresent();
        if (!(state.getBlock() instanceof MachineFrame) || hand!=InteractionHand.MAIN_HAND
                || !install && !sample && (!staged || !stack.isEmpty() && !FormService.isTool(stack)))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(player instanceof ServerPlayer actor)) return ItemInteractionResult.SUCCESS;
        if (!actor.isAlive() || actor.isSpectator() || !actor.canInteractWithBlock(at,1)
                || !level.mayInteract(actor,at) || stack!=actor.getItemInHand(hand)) return ItemInteractionResult.FAIL;
        var old=level.getBlockEntity(at) instanceof FormedPartBlockEntity be && be.fitted()
                ? be.rack().item(side) : ItemStack.EMPTY;
        if (install && stack.getItem() instanceof FrameTool tool && tool.rack()
                || staged && level.getBlockEntity(at) instanceof FormedPartBlockEntity existing
                && existing.fitted() && existing.rack().annex())
            return annex(actor,state,at,side,stack,old,install);
        if ((sample || stack.isEmpty()) && level.getBlockEntity(at) instanceof FormedPartBlockEntity target && target.fitted()) {
            var rack=target.rack();
            var role=rack.role(side);
            var site=SiteFrames.resolve(actor.serverLevel(),at,side,role);
            boolean controlled=site!=null && target.masterPos().equals(site.origin())
                    && (role==Role.INPUT || role==Role.OUTPUT);
            var link=role.rated() || !sample && role==Role.SIGNAL ? NativeAccess.link(target,side):null;
            boolean bound=link!=null && ControllerRights.permits(actor,link.root(),ControllerRights.Action.OPERATE)
                    && (!link.design().service()
                    || ServicePosts.permitted(actor,target.masterPos(),link.design()));
            if ((controlled || bound) && actor.mayBuild() && level.mayInteract(actor,target.masterPos())) {
                if (sample) {
                    if (!rack.teach(side,stack,actor.isShiftKeyDown())) return ItemInteractionResult.FAIL;
                    actor.displayClientMessage(Component.translatable(actor.isShiftKeyDown()
                            ?"exile_core.face.denied":"exile_core.face.allowed",stack.getHoverName()),true);
                    return ItemInteractionResult.SUCCESS;
                }
                if (stack.isEmpty() && (DockInterlock.toggle(actor,link) || AssemblerCells.toggle(actor,link)))
                    return ItemInteractionResult.SUCCESS;
                if (!actor.isShiftKeyDown()) {
                    if (bound && role==Role.SIGNAL && !link.design().service())
                        NativeSignals.describe(actor,link);
                    else FaceConsole.open(actor,null,target,side);
                    return ItemInteractionResult.SUCCESS;
                }
            }
        }
        if (sample) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (stack.isEmpty()) {
            if (level.getBlockEntity(at) instanceof FormedPartBlockEntity part
                    && (SiteFrames.open(actor,part,side) || NativeAccess.panel(actor,part,side)
                    || ServicePosts.explain(actor,part,side)))
                return ItemInteractionResult.SUCCESS;
            if (!old.isEmpty()) actor.displayClientMessage(old.getHoverName(),true);
            return ItemInteractionResult.SUCCESS;
        }
        BlockPos owner=at;
        String nativeKey="";
        if (install) {
            var item=(FacadeItem)FacadeItem.recovered(stack).getItem();
            var site=SiteFrames.prepare(actor.serverLevel(),at,side,item.role());
            var nativeSite=site==null?NativeFrames.prepare(actor.serverLevel(),at,side,item.role()):null;
            if (nativeSite!=null && !StagingDeck.permits(actor.serverLevel(),nativeSite,at,side)) {
                actor.displayClientMessage(Component.translatable("exile_core.frame.clearance"),true);
                return ItemInteractionResult.FAIL;
            }
            if (nativeSite!=null) {
                if (!ControllerRights.permits(actor,nativeSite.at(),ControllerRights.Action.FIT))
                    return ItemInteractionResult.FAIL;
                if (nativeSite.layout().service() && !ServicePosts.permitted(actor,nativeSite.at(),nativeSite.layout()))
                    return ItemInteractionResult.FAIL;
                nativeKey=nativeSite.layout().key();
                site=nativeSite.at();
            }
            if (site!=null) owner=site;
            if (item instanceof FrameTool tool && site!=null
                    && !(nativeSite!=null && nativeSite.layout().service()
                          ? StationTools.accepts(nativeSite.layout().drawing().block(),tool)
                          : RackFit.accepts(actor.serverLevel(),site,tool))) {
                actor.displayClientMessage(Component.literal("This installation cannot use "+stack.getHoverName().getString()),true);
                return ItemInteractionResult.SUCCESS;
            }
            if (!FrameSocket.clear(level,at,side) || !level.mayInteract(actor,owner)
                    || staged && level.getBlockEntity(at) instanceof FormedPartBlockEntity prior
                        && (!prior.masterPos().equals(owner) || !prior.nativeDesign().equals(nativeKey))
                    || site==null && !available(at,actor,side,item.role())) {
                actor.displayClientMessage(Component.translatable(FrameSocket.clear(level,at,side)
                        ? "exile_core.frame.assembly" : "exile_core.frame.clearance"),true);
                return ItemInteractionResult.SUCCESS;
            }
            if (actor.isShiftKeyDown() || ItemStack.isSameItemSameComponents(old,stack)) {
                actor.displayClientMessage(stack.getHoverName(),true);
                return ItemInteractionResult.SUCCESS;
            }
        } else if (old.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!actor.mayBuild()) return ItemInteractionResult.FAIL;
        if (!staged && !level.setBlock(at,state.setValue(MachineFrame.STAGED,true),FormService.QUIET))
            return ItemInteractionResult.FAIL;
        if (!(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)) {
            if (!staged) level.setBlock(at,state,FormService.QUIET);
            return ItemInteractionResult.FAIL;
        }
        if (!staged) {
            part.nativeDesign(nativeKey);
            part.set(owner,state,null);
        }
        if (staged && (!level.mayInteract(actor,part.masterPos()) || !part.nativeDesign().isEmpty()
                && !ControllerRights.permits(actor,part.masterPos(),ControllerRights.Action.FIT))) return ItemInteractionResult.FAIL;
        var rack=part.rack();
        rack.replace(side,install?FacadeItem.recovered(stack):ItemStack.EMPTY);
        pay(actor,at,stack,old,install);
        if (!install && rack.faces().stream().allMatch(f->rack.role(f)==Role.FRAME))
            level.setBlock(at,MachineFrame.loose(state),FormService.QUIET);
        return ItemInteractionResult.SUCCESS;
    }

    /** A rack is a player-built structure. Recovery never depends on an unbroken link. */
    private static ItemInteractionResult annex(ServerPlayer actor,BlockState state,BlockPos at,Direction side,
                                                ItemStack stack,ItemStack old,boolean install) {
        var level=actor.serverLevel();
        if (side==null || !side.getAxis().isHorizontal()) return ItemInteractionResult.FAIL;
        var prior=level.getBlockEntity(at) instanceof FormedPartBlockEntity part && part.fitted()?part.rack():null;
        if (MachineFrame.staged(state) && (prior==null || !prior.annex())) return ItemInteractionResult.FAIL;
        if (stack.isEmpty() || install && (actor.isShiftKeyDown() || ItemStack.isSameItemSameComponents(stack,old))) {
            if (prior!=null) RackGrid.inspect(actor,at,side,prior);
            return ItemInteractionResult.SUCCESS;
        }
        if (!actor.mayBuild() || prior!=null && !prior.canRefit(actor,!install))
            return ItemInteractionResult.FAIL;
        if (install) {
            if (!(stack.getItem() instanceof FrameTool tool) || !FrameSocket.clear(level,at,side))
                return ItemInteractionResult.FAIL;
            var bracket=prior==null?null:prior.bracket();
            boolean replacing=prior!=null && prior.module(side) instanceof FrameTool previous && previous.rack();
            if (tool.rack() ? bracket!=null && !replacing : bracket==null || replacing
                    || tool.grade().compareTo(bracket.grade())>0) {
                actor.displayClientMessage(Component.literal("Fit one Upgrade Rack first. Match or exceed the assembly's grade."),true);
                return ItemInteractionResult.SUCCESS;
            }
        } else if (!FormService.isTool(stack) || old.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (prior==null && !level.setBlock(at,state.setValue(MachineFrame.STAGED,true),FormService.QUIET))
            return ItemInteractionResult.FAIL;
        if (!(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)) {
            if (prior==null) level.setBlock(at,state,FormService.QUIET);
            return ItemInteractionResult.FAIL;
        }
        if (prior==null) {
            part.set(at,state,null);
            part.rack().commission(actor);
        }
        var rack=part.rack();
        rack.replace(side,install?stack:ItemStack.EMPTY);
        pay(actor,at,stack,old,install);
        if (!install && rack.faces().stream().allMatch(f->rack.role(f)==Role.FRAME))
            level.setBlock(at,MachineFrame.loose(state),FormService.QUIET);
        return ItemInteractionResult.SUCCESS;
    }

    static void pay(ServerPlayer actor,BlockPos pos,ItemStack stack,ItemStack previous,boolean install) {
        if (!actor.getAbilities().instabuild) {
            if (install) stack.shrink(1);
            previous=FacadeItem.recovered(previous);
            if (!previous.isEmpty() && !actor.addItem(previous)) actor.drop(previous,false);
        }
        actor.level().playSound(null,pos,SoundEvents.LEVER_CLICK,SoundSource.BLOCKS,.35f,install?1.15f:.85f);
    }
}
