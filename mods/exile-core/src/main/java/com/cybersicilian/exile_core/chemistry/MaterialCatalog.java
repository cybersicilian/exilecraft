package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile.rules.chemistry.Makeup;
import com.cybersicilian.exile.rules.matter.Assembly;
import com.cybersicilian.exile.rules.matter.Material;
import com.google.gson.*;
import java.io.IOException;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** Published as one snapshot on reload. Explicit block rows win over tag-derived stock aliases. */
final class MaterialCatalog {
    private final Map<String,Material.Form> forms=new HashMap<>();
    private final Map<String,String> stock=new HashMap<>();
    private final Map<String,Assembly> bills=new HashMap<>();

    void read(JsonElement json) {
        if (json==null || !json.isJsonObject()) return;
        var root=json.getAsJsonObject();
        if (root.has("forms")) root.getAsJsonObject("forms").entrySet().forEach(e ->
                forms.put(ResourceLocation.parse(e.getKey()).toString(),Material.Form.valueOf(e.getValue().getAsString())));
        if (root.has("stock")) root.getAsJsonObject("stock").entrySet().forEach(e ->
                stock.put(ResourceLocation.parse(e.getKey()).toString(),ResourceLocation.parse(e.getValue().getAsString()).toString()));
        if (root.has("assemblies")) root.getAsJsonObject("assemblies").entrySet().forEach(e->{
            var bill=e.getValue().getAsJsonObject();
            Map<String,Integer> inputs=new TreeMap<>();
            bill.getAsJsonObject("fixed").entrySet().forEach(v->inputs.put(v.getKey(),v.getValue().getAsInt()));
            bills.put(e.getKey(),new Assembly(bill.get("slots").getAsInt(),inputs));
        });
    }

    /** Reject removed, replaced, disabled or ambiguous bills. Do not infer anything from alternatives or tags. */
    void checkRecipes(ResourceManager manager) {
        Set<String> valid=new HashSet<>(), duplicate=new HashSet<>();
        for (var entry:manager.listResources("recipe/working_part",p->p.getPath().endsWith(".json")).entrySet()) {
            String id=null;
            try (var reader=entry.getValue().openAsReader()) {
                var recipe=JsonParser.parseReader(reader).getAsJsonObject();
                id=recipe.getAsJsonObject("result").get("id").getAsString();
                if (!bills.containsKey(id)) continue;
                if (valid.contains(id)) duplicate.add(id);
                String type=recipe.get("type").getAsString();
                if (recipe.has("neoforge:conditions") || !Set.of("exile_core:shaped","minecraft:crafting_shaped").contains(type)) {
                    duplicate.add(id);
                    continue;
                }
                int slots=0;
                Map<String,Integer> inputs=new TreeMap<>();
                for (var row:recipe.getAsJsonArray("pattern")) for (char symbol:row.getAsString().toCharArray()) {
                    if (symbol==' ') continue;
                    slots++;
                    var input=recipe.getAsJsonObject("key").get(String.valueOf(symbol));
                    if (input.isJsonObject() && input.getAsJsonObject().size()==1 && input.getAsJsonObject().has("item"))
                        inputs.merge(input.getAsJsonObject().get("item").getAsString(),1,Integer::sum);
                }
                if (!bills.get(id).equals(new Assembly(slots,inputs))) duplicate.add(id);
                else valid.add(id);
            } catch (IOException | RuntimeException ex) {
                if (id!=null) duplicate.add(id);
                com.cybersicilian.exile_core.ExileCore.LOGGER.warn("Cannot verify material bill {}",entry.getKey(),ex);
            }
        }
        valid.removeAll(duplicate);
        bills.keySet().retainAll(valid);
    }

    Optional<Material> material(String id) {
        Makeup m=MakeupData.table().of(id);
        if (m.isEmpty() && stock.containsKey(id)) m=MakeupData.table().of(stock.get(id));
        return Material.resolve(id,m,forms.get(id));
    }
    private Assembly bill(String id) {
        var exact=bills.get(id);
        if (exact!=null || !id.startsWith("exile_core:tuned_")) return exact;
        // A tuning operation retains its paid frame. Do not normalize identifiers for other hosts.
        var block=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
        if (!(block instanceof com.cybersicilian.exile_core.multiblock.form.FrameComponent)) return null;
        return bills.get("exile_core:"+id.substring("exile_core:tuned_".length()));
    }

    Assembly.Response response(String id) {
        var bill=bill(id);
        return bill==null?Assembly.Response.UNKNOWN:bill.evaluate(this::material);
    }

    List<String> constituents(String id) {
        var bill=bill(id);
        if (bill==null) return material(id).map(m->m.makeup().elements()).orElse(List.of());
        Set<String> symbols=new LinkedHashSet<>();
        for (var part:new TreeSet<>(bill.fixed().keySet())) {
            var makeup=MakeupData.table().of(part);
            if (makeup.isEmpty() && stock.containsKey(part)) makeup=MakeupData.table().of(stock.get(part));
            symbols.addAll(makeup.elements());
        }
        return List.copyOf(symbols);
    }
}
