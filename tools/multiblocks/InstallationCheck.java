package com.cybersicilian.exile_core.multiblock.installation;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/** Use actual decoded pack JSON. Check the very same pass the server runs before recipe deserialization. */
public final class InstallationCheck {
    public static void main(String[] args) throws Exception {
        for (String path : args) {
            var recipes = JsonParser.parseString(Files.readString(Path.of(path))).getAsJsonObject();
            var data = new HashMap<ResourceLocation, JsonElement>();
            Map<ResourceLocation,Installation> plans = new HashMap<>();
            int bills = 0;
            for (var plan : Installation.ALL) {
                if (plan.host() != null) {
                    if (Installation.find(plan.host()) != plan || plan.count() < 1) throw new AssertionError(plan);
                    if (plan.host().equals("celestech:launch_platform")) {
                        String pipe = "celestech:insulated_pipe";
                        if (!plan.includes(pipe,12) || plan.includes(pipe,11) || plan.includes(pipe,13)
                                || plan.includes("celestech:iron_pipe",12)) throw new AssertionError(plan);
                    } else if (plan.included() != null) throw new AssertionError(plan);
                    bills++;
                    continue;
                }
                plan.recipes().forEach((rid,item) -> {
                    var id = ResourceLocation.parse(rid);
                    if (!recipes.has(rid) || Installation.find(item) != plan) throw new AssertionError(id);
                    data.put(id,recipes.get(rid));
                    plans.put(id,plan);
                });
            }
            Installation.apply(data);
            for (var e : data.entrySet()) {
                var id = e.getKey();
                var r = e.getValue().getAsJsonObject();
                var plan = plans.get(id);
                var original = recipes.getAsJsonObject(id.toString());
                if (r.equals(original)) throw new AssertionError("Missed " + id);
                var restored = r.deepCopy();
                switch (plan.key()) {
                    case "fluid" -> {
                        if (r.getAsJsonObject("fluid").get("amount").getAsInt() != plan.amount())
                            throw new AssertionError(id);
                        restored.getAsJsonObject("fluid").add("amount",original.getAsJsonObject("fluid").get("amount"));
                    }
                    case "+" -> {
                        var last = restored.getAsJsonArray("ingredients").remove(plan.slots()).getAsJsonObject();
                        if (!plan.extra().equals(last.get("item").getAsString())) throw new AssertionError(id);
                    }
                    default -> {
                        boolean fusion = "catalyst".equals(plan.key());
                        var container = fusion ? restored : restored.getAsJsonObject("key");
                        if (!container.getAsJsonObject(plan.key()).get("item").getAsString().equals(plan.itemId()))
                            throw new AssertionError(id);
                        container.add(plan.key(), (fusion ? original : original.getAsJsonObject("key")).get(plan.key()));
                    }
                }
                if (!restored.equals(original)) throw new AssertionError("Unexpected edit " + id);
                var changed = original.deepCopy();
                changed.addProperty("result", "other:product");
                if (plan.fit(changed,plan.recipes().get(id.toString()))) throw new AssertionError(id);
            }
            var once = new HashMap<>(data);
            Installation.apply(data);
            if (!once.equals(data)) throw new AssertionError("Repeated charge");
            data.clear();
            Installation.apply(data);
            if (!data.isEmpty()) throw new AssertionError("Restored removed recipe");
            System.out.println(once.size()+" bindings, "+bills+" bills, preservation, reload and exclusions passed");
        }
    }
}
