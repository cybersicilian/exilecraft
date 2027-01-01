package com.cybersicilian.exile_core.matter;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;

/** Party Trade can exchange an opaque edition for payment without revealing the contents in its preview.
 * A buyer, apprentice or thief with the paper can learn it. No scientific privileges accompany it. */
final class ResearchPapers {
    private ResearchPapers() {}
    private static final String KEY="exile_core:edition";

    static String use(ServerPlayer p,int page) {
        var archive=MaterialArchive.get(p.serverLevel().getServer());
        var held=p.getMainHandItem();
        if (!held.is(Items.PAPER) || archive.research()==null) return "Hold a sheet of paper.";
        var tag=held.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        if (tag.hasUUID(KEY)) {
            String text=archive.readEdition(tag.getUUID(KEY));
            if (text.isEmpty()) return "This volume has no local record.";
            archive.record(p,text);
            return text;
        }
        if (!held.getComponentsPatch().isEmpty()) return "Use plain paper for a new edition.";
        var id=archive.publish(p,page);
        if (id.isEmpty()) return "Check your notebook page and publication capacity.";
        var record=new ItemStack(Items.PAPER);
        record.set(DataComponents.CUSTOM_NAME,Component.literal("Sealed Research · "+id.get().toString().substring(0,8)));
        CustomData.update(DataComponents.CUSTOM_DATA,record,t->t.putUUID(KEY,id.get()));
        held.shrink(1);
        if (!p.addItem(record)) p.drop(record,false);
        return "Sealed copy made. Anyone holding this sheet can read it at a Lab Bench.";
    }
}
