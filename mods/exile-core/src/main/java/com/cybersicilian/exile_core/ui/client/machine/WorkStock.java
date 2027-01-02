package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Job;
import com.cybersicilian.exile_core.multiblock.panel.BatchClock;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Public shape data only. A bed can already hold the next batch while the previous
 * one is crossing the mesh. Never treat a recipe preview or a refill as a payment.
 * Stored stacks are the server's complete item/component snapshots, read only.
 */
final class WorkStock {
    private WorkStock() {}

    static WorkingParts.Load load(WorkingBook.Site site,Goods material,@Nullable Job job,@Nullable StrokeStock stock,int light) {
        var feed=chip(material.sample(),light);
        var wire=stock==null?null:chip(stock.screen().sample(),light);
        List<BodyMesh.Finish> charges=List.of();
        if (site.drive() instanceof WorkingBook.Press && !material.empty() && stock!=null)
            charges=stock.inputs().stream().map(g->chip(g.sample(),light)).toList();
        var product=stock!=null && stock.cooling().occupied() ? stock.cooling().lots().getFirst()
                : job!=null && !job.unshipped().isEmpty() ? job.unshipped().getFirst() : Goods.EMPTY;
        return new WorkingParts.Load(feed,material.units(),chip(product.sample(),light),product.units(),charges,wire);
    }

    static Goods material(FormedMasterBlockEntity master,WorkingBook.Site site,WorkingParts.Frame frame,
                          @Nullable Job job,@Nullable Goods bed) {
        if (site.drive() instanceof WorkingBook.Press) {
            if (job==null || job.inputs().isEmpty() || frame.fraction()<site.stroke().approach()
                    || frame.fraction()>site.stroke().clear()) return Goods.EMPTY;
            return job.inputs().getFirst();
        }
        if (!frame.recovering()) return bed==null?Goods.EMPTY:bed;
        var data=master.data();
        if (data.getBoolean("stroke_free") || data.getCompound("process_view").getBoolean("free")) return Goods.EMPTY;
        long started=BatchClock.started(data);
        if (started==BatchClock.UNKNOWN) return Goods.EMPTY;
        if (job!=null && job.start()==started && job.period()==data.getInt("stroke_period")
                && !job.inputs().isEmpty()) return job.inputs().getFirst();
        // Old saves may only have the individual stroke receipt. A refill is never a fallback.
        if (!data.contains("stroke_input",10) || master.getLevel()==null) return Goods.EMPTY;
        var legacy=ItemStack.parseOptional(master.getLevel().registryAccess(),data.getCompound("stroke_input"));
        return legacy.isEmpty()?Goods.EMPTY:new Goods(legacy,legacy.getCount());
    }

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
