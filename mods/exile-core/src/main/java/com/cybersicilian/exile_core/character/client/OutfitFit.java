package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile.rules.look.LookKit.Worn;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.stream.Stream;
import net.minecraft.client.player.AbstractClientPlayer;

/** Render-thread cuts only. No player, stacks, textures or meshes retained in a value. Restyles
 * can give the features a different look from the one used to fit the clothes. */
public final class OutfitFit {
    private static final Map<AbstractClientPlayer, OutfitFit> PLAYERS = new WeakHashMap<>();

    public static OutfitFit of(AbstractClientPlayer player) {
        return PLAYERS.computeIfAbsent(player, ignored -> new OutfitFit());
    }

    static void clear() { PLAYERS.clear(); }

    record Part(Worn worn, List<String> around) {}

    private List<Worn> features, body;
    private List<String> clothes = List.of(), cuts;
    private boolean backHidden;
    private List<Part> parts;

    /** SleeperSkins returns immutable, shared shape lists. Compare the live garment names by value. */
    List<Part> parts(List<Worn> shapes, boolean hideBack, List<String> garments) {
        if (features != shapes || backHidden != hideBack || !clothes.equals(garments)) {
            parts = fit(shapes, hideBack, garments);
            features = shapes;
            backHidden = hideBack;
            clothes = List.copyOf(garments);
        }
        return parts;
    }

    static List<Part> fit(List<Worn> shapes, boolean hideBack, List<String> garments) {
        List<Worn> drawn = hideBack ? shapes.stream().filter(w -> !w.slot().equals("back")).toList() : shapes;
        List<Worn> all = Stream.concat(drawn.stream(), garments.stream().map(LookKit::garment)).toList();
        return drawn.stream().map(w -> new Part(w, LookKit.around(w, all))).toList();
    }

    /** All garments have the same firmness, so they part around the same body shapes. */
    public List<String> garmentCuts(List<Worn> shapes) {
        if (body != shapes) {
            cuts = LookKit.around(LookKit.garment(""), shapes);
            body = shapes;
        }
        return cuts;
    }
}
