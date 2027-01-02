package com.cybersicilian.exile_core.vanity;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.workshop.BottledLeatherRecipe;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The clothes (docs/characters.md, The Clothes page): cosmetics for every vanity place but the cape, one item each, registered from the table beside them in the jar ({@code exile_core/clothes.json}, written by
 * tools/skins/build.py with their art). Each is cloth a dye colours, trim that keeps its colour, or both.
 */
public final class Clothes {
    private static final String TABLE = "/exile_core/clothes.json";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ExileCore.MODID);

    /**
     * One piece: its place, the colour its cloth is undyed ({@link #NO_COLOUR} when it has none), whether it has cloth
     * and trim, whether it covers the crown of the head (hair that stands up is left out under it), and the colour its
     * second cloth is undyed (a pointed hat's stars), {@link #NO_SECOND} when it has none, and whether its icon shows it.
     */
    public record Piece(String id, Place place, int natural, boolean cloth, boolean trim, boolean covers, int secondNatural,
                        boolean secondIcon) {
        /** Whether it has a second cloth, which a second dye colours ({@link ClothesItem#second}). */
        public boolean second() { return secondNatural != NO_SECOND; }

        /** The tint index of its second cloth in its item model, after the cloth's layer; -1 when its icon has none. */
        public int secondLayer() { return !secondIcon ? -1 : cloth ? 1 : 0; }

        /** The shape its boxes are kept under ({@code exile_shapes}), which is its item's id too. */
        public String shape() { return ExileCore.MODID + ":clothes/" + id; }

        /** A texture of it, on the slim or wide-armed body: {@code kind} {@code ""} the cloth, {@code "_second"} the second cloth, {@code "_trim"} the trim. */
        public String texture(String kind, boolean slim) {
            return ExileCore.MODID + ":textures/entity/clothes/" + id + kind + (slim && armed() ? "_slim" : "") + ".png";
        }

        /** Whether it is drawn on the arms, so differs with their build (tools/skins/clothes.py SLIM). */
        public boolean armed() { return place == Place.CHEST || place == Place.HANDS;
        }
    }

    public static final int NO_COLOUR = 0xFFFFFF, NO_SECOND = -1;
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    /** The dye a piece's second cloth is in (as {@code base_color} is its cloth's); absent, its own colour. */
    public static final Supplier<DataComponentType<DyeColor>> SECOND_COLOUR = COMPONENTS.registerComponentType("second_colour",
            b -> b.persistent(DyeColor.CODEC).networkSynchronized(DyeColor.STREAM_CODEC));
    /** Every piece's item, in the table's order. */
    public static final List<DeferredItem<ClothesItem>> ALL = read().values().stream()
            .map(p -> ITEMS.register("clothes/" + p.id(), () -> new ClothesItem(p, new Item.Properties().stacksTo(1)))).toList();
    public static final Supplier<RecipeSerializer<DyeClothesRecipe>> DYE_RECIPE =
            SERIALIZERS.register("dye_clothes", () -> new SimpleCraftingRecipeSerializer<>(DyeClothesRecipe::new));

    public static final Supplier<RecipeSerializer<BottledLeatherRecipe>> BOTTLED_LEATHER =
            SERIALIZERS.register("bottled_leather", () -> new SimpleCraftingRecipeSerializer<>(BottledLeatherRecipe::new));

    private Clothes() {}

    static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        SERIALIZERS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.APPAREL) ALL.forEach(i -> e.accept(new ItemStack(i.get())));
        });
    }

    private static Map<String, Piece> read() {
        Map<String, Piece> out = new LinkedHashMap<>();
        try (InputStream in = Clothes.class.getResourceAsStream(TABLE)) {
            if (in == null) throw new IOException("missing");
            Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8);
            for (JsonElement el : JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("clothes")) {
                Piece p = piece(el.getAsJsonObject());
                out.put(p.id(), p);
            }
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Exile Core's clothes table " + TABLE + " can't be read", e);
        }
        return out;
    }

    private static Piece piece(JsonObject o) {
        int natural = o.has("natural") ? Integer.parseInt(o.get("natural").getAsString().substring(1), 16) : NO_COLOUR;
        int second = o.has("second") ? Integer.parseInt(o.get("second").getAsString().substring(1), 16) : NO_SECOND;
        return new Piece(o.get("id").getAsString(), Place.valueOf(o.get("place").getAsString().toUpperCase(Locale.ROOT)), natural,
                o.get("cloth").getAsBoolean(), o.get("trim").getAsBoolean(), o.has("covers") && o.get("covers").getAsBoolean(), second,
                o.has("second_icon") && o.get("second_icon").getAsBoolean());
    }
}
