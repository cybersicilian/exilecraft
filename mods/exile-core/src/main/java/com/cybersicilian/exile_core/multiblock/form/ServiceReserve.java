package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Single-use dismantling receipt for a real balance. Only the physical receiving
 * face can restore it. A partial transfer leaves exactly the unpaid remainder. */
public final class ServiceReserve extends Item {
    private static Supplier<ServiceReserve> reserve;
    private ServiceReserve() { super(new Properties().stacksTo(1)); }
    static void register(DeferredRegister.Items items) {
        reserve=items.register("service_reserve",ServiceReserve::new);
    }

    private static void label(ItemStack stack,CompoundTag tag,String text) {
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
        stack.set(DataComponents.CUSTOM_NAME,Component.translatable(tag.getBoolean("return_to_tank") ? "exile_core.reserve.return" : "item.exile_core.service_reserve")
                .append(" • "+text+" • "+tag.getString("source")));
    }

    public static void recover(FormedMachine machine,String charge,String... fluids) {
        if (!(machine.level() instanceof ServerLevel level)) return;
        String family=machine.definition().toString();
        var root=machine.controllerPos();
        if (charge!=null) {
            int fe=FormedEnergyFaces.Charge.stored(machine,charge);
            machine.data().remove(charge);
            if (fe>0) release(level,root,family,fe,FluidStack.EMPTY);
        }
        for (String key:fluids) {
            var held=FormedFluidFaces.Tank.use(machine,key,Integer.MAX_VALUE);
            if (!held.isEmpty()) release(level,root,family,0,held);
        }
        machine.changed();
    }

    static void release(ServerLevel level,BlockPos at,String family,int fe,FluidStack fluid) {
        release(level,at,family,fe,fluid,false);
    }

    /** Unexpected fluid actually debited by a supplier goes back only to a real supply tank.
     * It must never be relabelled or silently fed into the process. */
    public static void returnToTank(FormedMachine machine, FluidStack fluid) {
        if (machine.level() instanceof ServerLevel level && !fluid.isEmpty())
            release(level,machine.controllerPos(),machine.definition().toString(),0,fluid,true);
    }
    private static void release(ServerLevel level,BlockPos at,String family,int fe,FluidStack fluid,boolean tankOnly) {
        if (family.isBlank() || fe<0 || (fe>0)==!fluid.isEmpty()) return;
        var tag=new CompoundTag();
        tag.putString("source",family);
        if (tankOnly) tag.putBoolean("return_to_tank",true);
        var stack=new ItemStack(reserve.get());
        if (fe>0) {
            tag.putInt("charge",fe);
            label(stack,tag,(fe*EnergyUnits.JOULES_PER_FE)+" J");
        } else {
            tag.put("contents",fluid.save(level.registryAccess()));
            label(stack,tag,fluid.getHoverName().getString()+" "+fluid.getAmount()+" mB");
        }
        Block.popResource(level,at,stack);
    }

    @Override public InteractionResult onItemUseFirst(ItemStack stack,UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        var pos=ctx.getClickedPos();
        if (!(ctx.getPlayer() instanceof ServerPlayer player) || player.isSpectator() || !player.isAlive()
                || !player.mayBuild() || !level.hasChunkAt(pos) || !level.mayInteract(player,pos)
                || !player.canInteractWithBlock(pos,1) || !stack.is(this) || stack.getCount()!=1 || stack!=player.getItemInHand(ctx.getHand()))
            return InteractionResult.FAIL;
        var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        String family=tag.getString("source");
        if (family.isBlank()) return InteractionResult.FAIL;
        var part=level.getBlockEntity(pos);
        boolean tankOnly=tag.getBoolean("return_to_tank");
        if (tankOnly) {
            if (part==null || part.isRemoved() || !ServiceTanks.accepts(level.getBlockState(pos)))
                return InteractionResult.FAIL;
        } else if (part instanceof FormedPartBlockEntity socket && !socket.stationFamily().isBlank()) {
            var access=NativeAccess.link(socket,ctx.getClickedFace());
            if (!family.equals(socket.stationFamily()) || access==null
                    || !ServicePosts.permitted(player,access.root(),access.design())) return InteractionResult.FAIL;
        } else {
            var master=FormedParts.loadedMaster(level,pos).orElse(null);
            if (master==null || !family.equals(master.definition().toString())
                    || !level.mayInteract(player,master.controllerPos())) return InteractionResult.FAIL;
        }
        int fe=tag.getInt("charge");
        var fluid=FluidStack.parseOptional(level.registryAccess(),tag.getCompound("contents"));
        if (fe<0 || (fe>0)==!fluid.isEmpty() || tankOnly && fe!=0) return InteractionResult.FAIL;
        // Consume the claim before the capability callback. A reentrant click cannot replay it.
        stack.remove(DataComponents.CUSTOM_DATA);
        int accepted=0;
        if (fe>0) {
            var sink=level.getCapability(Capabilities.EnergyStorage.BLOCK,pos,ctx.getClickedFace());
            if (sink!=null && sink.canReceive()) accepted=Math.clamp(sink.receiveEnergy(fe,false),0,fe);
            fe-=accepted;
        } else {
            var sink=level.getCapability(Capabilities.FluidHandler.BLOCK,pos,ctx.getClickedFace());
            if (sink!=null) accepted=Math.clamp(sink.fill(fluid.copy(),IFluidHandler.FluidAction.EXECUTE),0,fluid.getAmount());
            fluid.shrink(accepted);
        }
        if (fe>0) {
            tag.putInt("charge",fe);
            label(stack,tag,(fe*EnergyUnits.JOULES_PER_FE)+" J");
        } else if (!fluid.isEmpty()) {
            tag.put("contents",fluid.save(level.registryAccess()));
            label(stack,tag,fluid.getHoverName().getString()+" "+fluid.getAmount()+" mB");
        } else stack.shrink(1);
        if (accepted==0) player.displayClientMessage(Component.translatable(tankOnly?"exile_core.reserve.tank":"exile_core.reserve.closed"),true);
        return InteractionResult.CONSUME;
    }
}
