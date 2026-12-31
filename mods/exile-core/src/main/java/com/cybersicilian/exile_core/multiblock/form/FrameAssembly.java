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
        if (!part.fitted()) return false;
        var rack=part.rack();
        for (var side:rack.faces()) {
            var role=rack.role(side);
            if (role!=Role.FRAME && !allows(plan,offset,turn,side,role)) return false;
        }
        return true;
    }

    private static boolean available(BlockPos at, ServerPlayer actor,Direction face,Role role) {
        for (var site:FramePlans.sites(face)) if (site.accepts(at,actor,face,role)) return true;
        return false;
    }

    static ItemInteractionResult use(ItemStack stack,BlockState state,Level level,BlockPos at,
                                     Player player,InteractionHand hand,Direction side) {
        boolean install=stack.getItem() instanceof FacadeItem;
        boolean staged=MachineFrame.staged(state);
        if (!(state.getBlock() instanceof MachineFrame) || hand!=InteractionHand.MAIN_HAND
                || !install && (!staged || !stack.isEmpty() && !FormService.isTool(stack)))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(player instanceof ServerPlayer actor)) return ItemInteractionResult.SUCCESS;
        if (!actor.isAlive() || actor.isSpectator() || !actor.canInteractWithBlock(at,1)
                || !level.mayInteract(actor,at) || stack!=actor.getItemInHand(hand)) return ItemInteractionResult.FAIL;
        var old=level.getBlockEntity(at) instanceof FormedPartBlockEntity be && be.fitted()
                ? be.rack().item(side) : ItemStack.EMPTY;
        if (stack.isEmpty()) {
            if (!old.isEmpty()) actor.displayClientMessage(old.getHoverName(),true);
            return ItemInteractionResult.SUCCESS;
        }
        if (install) {
            var item=(FacadeItem)FacadeItem.recovered(stack).getItem();
            if (!FrameSocket.clear(level,at,side) || !available(at,actor,side,item.role())) {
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
        if (!staged) part.set(at,state,null);
        var rack=part.rack();
        rack.replace(side,install?FacadeItem.recovered(stack):ItemStack.EMPTY);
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
