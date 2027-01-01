package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.matter.ResearchAgreements;
import com.cybersicilian.exile.rules.matter.ResearchAgreements.*;
import com.cybersicilian.exile_core.ExileCore;
import java.util.*;
import net.minecraft.nbt.*;

/** Preserve malformed contracts separately. No damaged record can authorize a disclosure. */
final class ResearchRegister {
    final ResearchAgreements agreements;
    private final CompoundTag damaged;

    ResearchRegister(CompoundTag tag,Runnable dirty) {
        ResearchAgreements loaded=null;
        try {
            var rows=new ArrayList<Agreement>();
            if (!tag.isEmpty()) {
                if (tag.getInt("version")!=1 || !(tag.get("terms") instanceof ListTag terms)
                        || terms.size()>ResearchAgreements.LIMIT) throw new IllegalArgumentException();
                for (Tag entry:terms) {
                    if (!(entry instanceof CompoundTag t) || !t.hasUUID("id") || !t.hasUUID("author") || !t.hasUUID("guest")
                            || !t.contains("until",Tag.TAG_LONG) || !t.contains("active",Tag.TAG_BYTE)
                            || (t.getByte("active")!=0 && t.getByte("active")!=1)) throw new IllegalArgumentException();
                    rows.add(new Agreement(t.getUUID("id"),member(t,"author"),member(t,"guest"),
                            t.getBoolean("active"),t.getLong("until")));
                }
            }
            loaded=new ResearchAgreements(rows,dirty);
        } catch (IllegalArgumentException invalid) {
            ExileCore.LOGGER.error("Research agreements quarantined. Restore the world backup to recover them.");
        }
        agreements=loaded;
        damaged=loaded==null?tag.copy():null;
    }
    private static Member member(CompoundTag t,String field) {
        return new Member(t.getUUID(field),t.getString(field+"Name"));
    }
    CompoundTag save() {
        if (damaged!=null) return damaged.copy();
        var tag=new CompoundTag();
        tag.putInt("version",1);
        var terms=new ListTag();
        for (var a:agreements.snapshot()) {
            var row=new CompoundTag();
            row.putUUID("id",a.id());
            row.putUUID("author",a.author().id());
            row.putString("authorName",a.author().name());
            row.putUUID("guest",a.guest().id());
            row.putString("guestName",a.guest().name());
            row.putLong("until",a.until());
            row.putBoolean("active",a.active());
            terms.add(row);
        }
        tag.put("terms",terms);
        return tag;
    }
}
