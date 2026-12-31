package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.panel.BatchClock;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Public shape data only. A bed can already hold the next batch while the previous
 * one is crossing the mesh. Never treat a recipe preview or a refill as a payment.
 * Stored stacks are the server's complete item/component snapshots, read only.
 */
record WorkStock(ItemStack feed,int amount,ItemStack tray,ItemStack paid) {
    static final WorkStock EMPTY=new WorkStock(ItemStack.EMPTY,0,ItemStack.EMPTY,ItemStack.EMPTY);
    private record Entry(CompoundTag packet,WorkStock view) {}
    private static final Map<FormedMasterBlockEntity,Entry> views=new WeakHashMap<>();

    static WorkStock of(FormedMasterBlockEntity master,boolean sieve) {
        var data=master.data();
        if (master.getLevel()==null || sieve!=data.getBoolean("hand_process")
                || !sieve && !data.contains("sinter",10)) return EMPTY;
        // Client loadAdditional replaces the compound on every received packet.
        var previous=views.get(master);
        if (previous!=null && previous.packet()==data) return previous.view();
        var registries=master.getLevel().registryAccess();
        var bin=FormedStock.read(data,sieve?"stroke_stock":"sinter",sieve?1:6,registries);
        var next=bin.count()>0?bin.kind():ItemStack.EMPTY;
        var out=bin.table().isEmpty()?ItemStack.EMPTY:bin.table().getFirst();
        boolean paid=sieve && !data.getBoolean("stroke_free") && BatchClock.started(data)!=BatchClock.UNKNOWN;
        var input=paid?ItemStack.parseOptional(registries,data.getCompound("stroke_input")):ItemStack.EMPTY;
        var result=new WorkStock(next,bin.count(),out,input);
        views.put(master,new Entry(data,result));
        return result;
    }

    /** A missing receipt during recovery is unknown, even if the bed is full. */
    ItemStack onMesh(boolean recovering) { return recovering?paid:feed; }

    /** Loose fragments inherit the particle sprite of the resolved model. Prominent
     * stacks use Minecraft's own item renderer, including component-driven overrides. */
    static BodyMesh.Finish chip(ItemStack stack,int light) {
        if (stack.isEmpty()) return null;
        var mc=Minecraft.getInstance();
        var model=mc.getItemRenderer().getModel(stack,mc.level,null,0);
        if (model==null || model.isCustomRenderer()) return null;
        var sprite=model.getParticleIcon(ModelData.EMPTY);
        if (sprite==null || sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation())) return null;
        int tint=mc.getItemColors().getColor(stack,0)|0xff000000;
        return new BodyMesh.Finish(InventoryMenu.BLOCK_ATLAS,sprite.getU0(),sprite.getV0(),
                sprite.getU1()-sprite.getU0(),sprite.getV1()-sprite.getV0(),tint,light);
    }
}
