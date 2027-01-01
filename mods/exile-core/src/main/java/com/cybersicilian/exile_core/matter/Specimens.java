package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.matter.*;
import com.cybersicilian.exile.rules.matter.Laboratory.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;

/** A world owns its opaque specimen numbers. Manufacture requires current evidence even when a
 * record survived a rollback. Existing goods retain their physical grade and original identity. */
final class Specimens {
    private final CompoundTag rows;
    private final Runnable dirty;
    private final Map<String,UUID> byTrial=new HashMap<>();
    private final Map<UUID,Product> products=new HashMap<>();
    private boolean damaged;

    Specimens(CompoundTag rows,Runnable dirty) {
        this.rows=rows;
        this.dirty=dirty;
        try {
            if (rows.size()>WorldWeights.LIMIT) throw new IllegalArgumentException();
            for (String key:rows.getAllKeys()) {
                UUID id=UUID.fromString(key);
                var row=rows.getCompound(key);
                if (row.getInt("schema")!=1 || !row.hasUUID("author") || row.getString("trial").isEmpty()
                        || byTrial.put(row.getString("trial"),id)!=null) throw new IllegalArgumentException();
                products.put(id,new Product(List.of(row.getString("elements").split(" ")),
                        Material.Form.valueOf(row.getString("form")),Phase.valueOf(row.getString("phase")),row.getInt("grade")));
            }
        } catch (IllegalArgumentException ex) {
            damaged=true;
            products.clear();
            byTrial.clear();
            com.cybersicilian.exile_core.ExileCore.LOGGER.error("Unrecognized specimen register. Preserving original records.");
        }
    }
    CompoundTag save() { return rows.copy(); }
    Optional<Product> find(UUID id) { return Optional.ofNullable(products.get(id)); }

    private static String key(Discovery.Trial trial) {
        var input=trial.input();
        return input.context()+"|"+input.degree()+"|"+input.features();
    }

    Optional<UUID> existing(Discovery research,Run run) {
        if (damaged || research==null || research.read(run.trial()).result()!=WorldWeights.Response.STABLE)
            return Optional.empty();
        return Optional.ofNullable(byTrial.get(key(run.trial()))).filter(id->run.proposal().equals(products.get(id)));
    }

    Optional<UUID> confirm(Discovery research,Run run,UUID character,long tick) {
        var trial=run.trial();
        if (damaged || research==null || research.read(trial).result()!=WorldWeights.Response.STABLE)
            return Optional.empty();
        String key=key(trial);
        var product=run.proposal();
        UUID known=byTrial.get(key);
        if (known!=null) return Optional.of(known).filter(id->product.equals(products.get(id)));
        if (products.size()>=WorldWeights.LIMIT) return Optional.empty();
        UUID id=UUID.randomUUID();
        var row=new CompoundTag();
        row.putInt("schema",1);
        row.putInt("revision",research.revision());
        row.putLong("tick",tick);
        row.putUUID("author",character);
        row.putString("trial",key);
        row.putString("elements",String.join(" ",product.elements()));
        row.putString("form",product.form().name());
        row.putString("phase",product.phase().name());
        row.putInt("grade",product.grade());
        rows.put(id.toString(),row);
        byTrial.put(key,id);
        products.put(id,product);
        dirty.run();
        return Optional.of(id);
    }
}
