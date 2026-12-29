package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_wilderness.world.atlas.AtlasContents;
import com.cybersicilian.exile_wilderness.world.places.PlaceAlbum.Site;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One reader's permission to look up photos. Contains no image data. */
final class PhotoIndex {
    // Keep the exact exposed decorations, including on maps another player drew.
    // A name alone cannot distinguish two villages or prove the map was explored.
    private record Sheet(String dimension, List<PlaceMaps.Placed> labels) {}
    private final Map<Integer, Sheet> maps = new LinkedHashMap<>(16, 0.75f, true);

    void lettered(int id, String dimension, List<PlaceMaps.Placed> visible) {
        if (visible.isEmpty()) maps.remove(id);
        else maps.put(id, new Sheet(dimension, List.copyOf(visible)));
        if (maps.size() > AtlasContents.MAX_MAPS) maps.remove(maps.keySet().iterator().next());
    }

    Site known(PlaceView view, int x, int z) {
        Site best = null;
        double distance = 32; // map coordinates are rounded to half a map pixel
        for (Sheet sheet : maps.values()) {
            if (!sheet.dimension.equals(view.dimension())) continue;
            for (var label : sheet.labels) {
                if (PlaceView.kind(label.label()) != view.kind()) continue;
                double d = Math.hypot((double)x - label.x(), (double)z - label.z());
                if (d <= distance && label.name().replaceFirst(" ↓[0-9]+$", "").equals(view.name())) {
                    best = new Site(view, label.id());
                    distance = d;
                }
            }
        }
        return best;
    }
}
