package com.cybersicilian.exile_core.soil.reclaimer;

import static com.cybersicilian.exile_core.soil.reclaimer.Reclaimer.*;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Unconverted scraps keep their exact components. Settled sewage and fractions
 * are already material in the drum. Returning them must never issue more water. */
public final class ReclaimerReserve extends Item {
    private static final String SCRAPS="drum_scraps", BEAM="stored_beam";
    private static Supplier<ReclaimerReserve> reserve;
    private ReclaimerReserve() { super(new Properties().stacksTo(1)); }
    public static void register(DeferredRegister.Items items) {
        reserve=items.register("reclaimer_reserve",ReclaimerReserve::new);
    }

    static double balance(FormedMachine m) {
        double n=m.data().getDouble(SOLIDS);
        return Double.isFinite(n)?Math.max(0,n):0;
    }

    static void add(FormedMachine m,double n) {
        if (Double.isFinite(n) && n>0) m.data().putDouble(SOLIDS,balance(m)+n);
    }

    // Cap distinct receipts even when a datapack makes an input worth a tiny fraction.
    static boolean acceptsLot(FormedMachine m) {
        return m.data().getList(SCRAPS,Tag.TAG_COMPOUND).size()<256;
    }

    static void saveRaw(FormedMachine m,ItemStack removed,double value) {
        if (removed.isEmpty() || !Double.isFinite(value) || value<=0) return;
        var list=m.data().getList(SCRAPS,Tag.TAG_COMPOUND);
        var entry=new CompoundTag();
        entry.put("stock",removed.save(m.level().registryAccess()));
        entry.putDouble("unit",value);
        list.add(entry);
        m.data().put(SCRAPS,list);
        add(m,value*removed.getCount());
    }

    /** Use already settled material first. Keep the largest whole, untouched
     * suffix of the input lots. Any remainder belongs to the drum alone. */
    static void spend(FormedMachine m,int cost) {
        double left=Math.max(0,balance(m)-cost);
        m.data().putDouble(SOLIDS,left);
        var list=m.data().getList(SCRAPS,Tag.TAG_COMPOUND);
        for (int i=list.size()-1;i>=0;i--) {
            var lot=list.getCompound(i);
            var item=ItemStack.parseOptional(m.level().registryAccess(),lot.getCompound("stock"));
            double value=lot.getDouble("unit");
            if (item.isEmpty() || !(value>0) || !Double.isFinite(value)) { list.remove(i); continue; }
            int keep=Math.min(item.getCount(),(int)Math.floor(left/value));
            if (keep==0) list.remove(i);
            else {
                if (keep!=item.getCount()) lot.put("stock",item.copyWithCount(keep).save(m.level().registryAccess()));
                left=Math.max(0,left-value*keep);
            }
        }
    }

    static void release(FormedMachine m,ServerLevel level) {
        double residue=balance(m);
        var raw=m.data().getList(SCRAPS,Tag.TAG_COMPOUND);
        m.data().remove(SCRAPS);
        m.data().remove(SOLIDS);
        for (int i=raw.size()-1;i>=0;i--) {
            var lot=raw.getCompound(i);
            var item=ItemStack.parseOptional(level.registryAccess(),lot.getCompound("stock"));
            double value=lot.getDouble("unit");
            if (item.isEmpty() || !Double.isFinite(value) || value<=0) continue;
            int count=Math.min(item.getCount(),(int)Math.floor(residue/value));
            if (count>0) {
                residue=Math.max(0,residue-count*value);
                Block.popResource(level,m.controllerPos(),item.copyWithCount(count));
            }
        }
        int legacy=Math.max(0,m.data().getInt(SLUDGE));
        m.data().remove(SLUDGE);
        long beam=m instanceof BlockEntity be?BeamCharge.drain(be,charge(m)):0;
        if (residue>0 || legacy>0 || beam>0) {
            var stack=new ItemStack(reserve.get());
            store(stack,residue,legacy,beam);
            Block.popResource(level,m.controllerPos(),stack);
        }
    }

    private static void store(ItemStack stack,double residue,int legacy,long beam) {
        var tag=new CompoundTag();
        tag.putDouble(SOLIDS,residue);
        tag.putInt(SLUDGE,legacy);
        tag.putLong(BEAM,beam);
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
        stack.set(DataComponents.CUSTOM_NAME,Component.translatable("exile_core.reclaimer.reserve",
                String.format(java.util.Locale.ROOT,"%.3f",residue),legacy,beam));
    }

    @Override public InteractionResult onItemUseFirst(ItemStack stack,UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        var at=ctx.getClickedPos();
        if (!(ctx.getPlayer() instanceof ServerPlayer player) || !player.mayBuild() || player.isSpectator()
                || !player.isAlive() || stack!=player.getItemInHand(ctx.getHand()) || !stack.is(this)
                || stack.getCount()!=1 || !level.hasChunkAt(at) || !level.mayInteract(player,at)
                || !player.canInteractWithBlock(at,1)) return InteractionResult.FAIL;
        var m=FormedParts.loadedMaster(level,at).orElse(null);
        if (m==null || !ID.equals(m.definition()) || m.unforming() || !level.mayInteract(player,m.controllerPos()))
            return InteractionResult.FAIL;
        var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        double residue=tag.getDouble(SOLIDS);
        int legacy=tag.getInt(SLUDGE);
        long beam=tag.getLong(BEAM);
        if (!Double.isFinite(residue) || residue<0 || legacy<0 || beam<0) return InteractionResult.FAIL;
        double solids=Math.min(residue,Math.max(0,loadCap(m)-balance(m)));
        int sludge=Math.min(legacy,Math.max(0,ReclaimerSpec.of(m.definition()).load()-sludge(m)));
        stack.remove(DataComponents.CUSTOM_DATA);
        long accepted=BeamCharge.fill(m,beam,CHARGE_FE);
        add(m,solids);
        m.data().putInt(SLUDGE,m.data().getInt(SLUDGE)+sludge);
        if (solids==residue && legacy==sludge && accepted==beam) stack.shrink(1);
        else store(stack,residue-solids,legacy-sludge,beam-accepted);
        m.changed();
        return InteractionResult.CONSUME;
    }
}
