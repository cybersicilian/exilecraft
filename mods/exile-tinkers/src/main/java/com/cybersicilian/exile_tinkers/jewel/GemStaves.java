package com.cybersicilian.exile_tinkers.jewel;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.bridge.gembonus.ResonantBonus;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.gem.GemInstance;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Gem staves (#1515; docs/gemstones.md, "Wearing them"; Terraria's gem staffs): the spell gem set in a staff picks a
 * starter bolt of its school, cast at a level its purity sets. This class only knows the map, from data
 * ({@code data/<ns>/exile_tinkers/gem_staff_spells/*.json}, merged in id order, a later file's keys winning):
 *
 * <pre>{@code {"gems":    {"exile_tinkers:spell/citrine": "irons_spellbooks:fire", ...},
 *  "schools": {"irons_spellbooks:fire": "irons_spellbooks:firebolt", ...},
 *  "levels":  {"cracked": 1, ..., "perfect": 6}}}</pre>
 *
 * A gem with no school (the stat spell gems: Rose Quartz, Smoky Quartz, Agate, Jasper, Onyx) picks no bolt and gives
 * only its stat, through Apotheosis as in any socket. The first set gem that picks a bolt wins. A staff is any item in
 * {@link #STAVES}; the spell mod's adapter ({@code compat/irons/GemStaffCasting}) listens through {@link #onRefresh}
 * and writes the bolt onto the staff, so the item carries its spell the way an imbued weapon does. Whatever changes a
 * staff's gems calls {@link #refresh}: the vise's setting and prying. A staff is a Tinkers tool ({@link Jewels#GEM_STAFF})
 * and comes off the bench with no gem, so seating it needs no refresh; using it re-reads the gem anyway.
 */
public final class GemStaves extends SimpleJsonResourceReloadListener {
    public static final GemStaves INSTANCE = new GemStaves();
    /** Items that cast the bolt of the gem set in them. */
    public static final TagKey<Item> STAVES = TagKey.create(Registries.ITEM, ExileTinkers.id("gem_staves"));

    /** The spell a set gem picks and the level its purity asks for; the spell mod clamps it to the spell's range. */
    public record Bolt(ResourceLocation spell, int level) {
    }

    /** The loaded map: gem to school, school to bolt, purity name to level. */
    record Table(Map<ResourceLocation, ResourceLocation> gems, Map<ResourceLocation, ResourceLocation> schools,
                 Map<String, Integer> levels) {
        static final Table EMPTY = new Table(Map.of(), Map.of(), Map.of());

        Optional<Bolt> bolt(ResourceLocation gem, String purity) {
            return Optional.ofNullable(gems.get(gem)).map(schools::get)
                    .map(spell -> new Bolt(spell, levels.getOrDefault(purity, 1)));
        }
    }

    private static final List<Consumer<ItemStack>> REFRESH = new CopyOnWriteArrayList<>();
    private volatile Table table = Table.EMPTY;

    private GemStaves() {
        super(new Gson(), "exile_tinkers/gem_staff_spells");
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, ResourceLocation> gems = new HashMap<>();
        Map<ResourceLocation, ResourceLocation> schools = new HashMap<>();
        Map<String, Integer> levels = new HashMap<>();
        for (JsonElement file : new TreeMap<>(files).values()) {
            JsonObject json = file.getAsJsonObject();
            ids(json, "gems", gems);
            ids(json, "schools", schools);
            if (json.has("levels")) {
                json.getAsJsonObject("levels").entrySet().forEach(e -> levels.put(e.getKey(), e.getValue().getAsInt()));
            }
        }
        table = new Table(Map.copyOf(gems), Map.copyOf(schools), Map.copyOf(levels));
        ExileTinkers.LOGGER.info("Gem staves: {} gems over {} schools", gems.size(), schools.size());
    }

    private static void ids(JsonObject json, String key, Map<ResourceLocation, ResourceLocation> into) {
        if (!json.has(key)) return;
        json.getAsJsonObject(key).entrySet().forEach(e ->
                into.put(ResourceLocation.parse(e.getKey()), ResourceLocation.parse(e.getValue().getAsString())));
    }

    /** The map as loaded. */
    Table table() {
        return table;
    }

    public static boolean isStaff(ItemStack stack) {
        return !stack.isEmpty() && stack.is(STAVES);
    }

    /**
     * The bolt the first set gem with a school picks, if the stack is a staff that carries Resonance (an electrum
     * setting, {@link ResonantBonus#carries}) and holds one. A spell gem rings only through electrum; in a staff of
     * another metal it sets, but the staff casts nothing.
     */
    public static Optional<Bolt> bolt(ItemStack staff) {
        if (!isStaff(staff) || !ResonantBonus.carries(staff)) return Optional.empty();
        return SocketHelper.getGems(staff).streamValidGems().map(GemStaves::bolt).flatMap(Optional::stream).findFirst();
    }

    /** The bolt one gem picks: its school's, at its purity's level; none for a gem without a school. */
    public static Optional<Bolt> bolt(GemInstance gem) {
        return INSTANCE.table.bolt(gem.gem().getId(), gem.purity().getSerializedName());
    }

    /** Called with a staff whenever its bolt may have changed; the spell mod's adapter writes it onto the item. */
    public static void onRefresh(Consumer<ItemStack> listener) {
        REFRESH.add(listener);
    }

    /** Tells the listeners a staff's gems changed. Does nothing for an item that isn't a staff. */
    public static void refresh(ItemStack stack) {
        if (isStaff(stack)) REFRESH.forEach(l -> l.accept(stack));
    }
}
