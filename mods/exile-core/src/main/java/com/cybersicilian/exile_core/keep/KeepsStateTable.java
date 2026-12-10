package com.cybersicilian.exile_core.keep;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The keep-state rule for other mods' blocks (#207): block entity types that can't implement {@link KeepsState}
 * are named in {@code data/<ns>/exile/keeps_state/*.json} and travel on the item the same way:
 * <pre>{ "types": { "storagedrawers:standard_drawers_1": { "spilled": ["Drawers"], "drops_itself": false } } }</pre>
 * {@code spilled}: save keys holding contents that spill on breaking (never copied, so nothing dupes);
 * {@code drops_itself}: the block already drops its own item in code, so only creative is added. A type whose mod
 * isn't loaded is ignored. A block entity implementing {@link KeepsState} itself wins over the table, and a rule a
 * compat registers in code ({@link #code}, for state no key list can describe) wins over the files.
 */
public final class KeepsStateTable extends SimpleJsonResourceReloadListener {
    public static final KeepsStateTable INSTANCE = new KeepsStateTable();

    /** One named type's rule, as a {@link KeepsState}. */
    record Rule(Set<String> spilled, boolean dropsItself) implements KeepsState {
        @Override public Set<String> spilledKeys() { return spilled; }
        @Override public boolean dropsItselfInCode() { return dropsItself; }
        /** Other mods' code drops (drawers, gem cases) follow vanilla and drop nothing in creative; that's added. */
        @Override public boolean dropsInCreative() { return false; }
    }

    private volatile Map<ResourceLocation, Rule> types = Map.of();
    private static final Map<ResourceLocation, KeepsState> CODED = new ConcurrentHashMap<>();

    private KeepsStateTable() { super(new Gson(), "exile/keeps_state"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, Rule> out = new HashMap<>();
        files.forEach((file, json) -> {
            try {
                JsonObject types = GsonHelper.getAsJsonObject(json.getAsJsonObject(), "types");
                for (Map.Entry<String, JsonElement> e : types.entrySet()) {
                    JsonObject o = e.getValue().getAsJsonObject();
                    Set<String> spilled = new HashSet<>();
                    if (o.has("spilled")) o.getAsJsonArray("spilled").forEach(k -> spilled.add(k.getAsString()));
                    out.put(ResourceLocation.parse(e.getKey()),
                            new Rule(Set.copyOf(spilled), GsonHelper.getAsBoolean(o, "drops_itself", false)));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad keeps-state file {}: {}", file, ex.getMessage());
            }
        });
        types = Map.copyOf(out);
    }

    /** A rule in code for another mod's block entity type (Create's fluid tank shares, #2861); call it at mod setup. */
    public static void code(ResourceLocation type, KeepsState rule) { CODED.put(type, rule); }

    /** How this block entity keeps its state: its own {@link KeepsState}, a coded or table rule, or null (it doesn't). */
    @Nullable
    public static KeepsState of(BlockEntity be) {
        if (be instanceof KeepsState own) return own;
        ResourceLocation id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType());
        if (id == null) return null;
        KeepsState coded = CODED.get(id);
        return coded != null ? coded : INSTANCE.types.get(id);
    }
}
