import com.cybersicilian.exile_core.client.perf.PackedMap;
import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.google.gson.Gson;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.LinkedHashMap;
import punchy.client.renderer.layer.VanillaFirstPersonItemLayer.ToolKind;
import punchy.config.PunchyTuningConfig.Data;
import punchy.config.PunchyTuningConfig.SpecificEntry;

/** Exercise the shared hooks without starting Minecraft. Run with -ea for each profile. */
public final class CheckSharedReload {
    private static Method hook(String type, String name, Class<?>... args) throws Exception {
        var owner = Class.forName("com.cybersicilian.exile_core.mixin.compat." + type);
        var method = owner.getDeclaredMethod("exile$" + name, args);
        method.setAccessible(true);
        return method;
    }

    public static void main(String[] args) throws Exception {
        if (!CheckSharedReload.class.desiredAssertionStatus()) throw new IllegalArgumentException("Use -ea");
        var tint = hook("sereneseasons.client.SeasonColorHandlersMixin", "colorOverrides",
                Multimap.class, Object.class, Operation.class);
        var values = HashMultimap.<String, Integer>create();
        Operation<Collection<?>> original = a -> {
            assert a[0] == values && values.containsKey(a[1]);
            return values.get((String) a[1]);
        };
        assert ((Collection<?>) tint.invoke(null, values, "leaf", original)).isEmpty();
        values.put("leaf", 7);
        var registered = (Collection<?>) tint.invoke(null, values, "leaf", original);
        assert registered.contains(7);
        values.put("leaf", 11);
        assert registered.contains(11);
        values.clear();
        assert ((Collection<?>) tint.invoke(null, values, "leaf", original)).isEmpty();

        String tuning = "punchy.CompactTuningMixin";
        var kind = hook(tuning, "lookupKind", String.class, Operation.class);
        Operation<ToolKind> unexpected = a -> { throw new AssertionError("unexpected lookup"); };
        for (var k : ToolKind.values()) assert kind.invoke(null, k.name(), unexpected) == k;
        assert kind.invoke(null, "unregistered-group", unexpected) == ToolKind.INGREDIENT;

        var snapshot = hook(tuning, "smallExport", Data.class, Operation.class);
        var json = new Gson();
        var data = json.fromJson("{}", Data.class);
        data.itemSpecific = new LinkedHashMap<>();
        Operation<Data> fallback = a -> (Data) a[0];
        assert snapshot.invoke(null, data, fallback) == data;
        for (int i = 0; i < 1024; i++) data.itemSpecific.put("test:" + i, json.fromJson("{}", SpecificEntry.class));
        var expected = json.toJson(data);
        var copy = (Data) snapshot.invoke(null, data, fallback);
        assert copy != data && copy.itemSpecific instanceof PackedMap<?>;
        data.itemSpecific.clear();
        assert expected.equals(json.toJson(copy));
        assert copy.itemSpecific.remove("test:1") != null;
        assert copy.itemSpecific.size() == 1023;
        System.out.println("PASS late tint overrides, tuning selectors and independent export, compact="
                + Boolean.getBoolean("exilecraft.compact"));
    }
}
