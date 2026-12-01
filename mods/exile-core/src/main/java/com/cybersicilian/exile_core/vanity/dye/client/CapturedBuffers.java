package com.cybersicilian.exile_core.vanity.dye.client;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.neoforged.fml.ModList;

/**
 * Armour models that ignore the buffer the armour layer hands them and draw through one they captured themselves.
 * Tinkers' Construct keeps {@code RenderLivingEvent.Pre}'s buffer in {@code AbstractArmorModel.buffer} and its armour
 * model's {@code renderToBuffer} draws every layer (and the wings) through that. While a dyed row draws, those fields
 * hold the dyed buffer, and they are put back after. Found by reflection; no compile dependency.
 */
final class CapturedBuffers {
    private CapturedBuffers() {}

    /** Mod id, class, public static {@code MultiBufferSource} field. */
    private static final String[][] KNOWN = {
            {"tconstruct", "slimeknights.tconstruct.library.client.armor.AbstractArmorModel", "buffer"},
    };

    private static List<Field> fields;
    private static final List<Object> saved = new ArrayList<>();

    /** Points every captured buffer at {@code to}, remembering what was there. */
    static void swap(MultiBufferSource to) {
        saved.clear();
        for (Field f : fields()) {
            try {
                saved.add(f.get(null));
                f.set(null, to);
            } catch (IllegalAccessException e) {
                saved.add(null);
            }
        }
    }

    /** Puts back what {@link #swap} replaced. */
    static void restore() {
        List<Field> fs = fields();
        for (int i = 0; i < Math.min(fs.size(), saved.size()); i++) {
            try {
                fs.get(i).set(null, saved.get(i));
            } catch (IllegalAccessException ignored) {
                // left as the dyed buffer until the mod sets it again on the next entity
            }
        }
        saved.clear();
    }

    private static List<Field> fields() {
        if (fields != null) return fields;
        fields = new ArrayList<>();
        for (String[] k : KNOWN) {
            if (!ModList.get().isLoaded(k[0])) continue;
            try {
                Field f = Class.forName(k[1]).getField(k[2]);
                if (Modifier.isStatic(f.getModifiers()) && f.getType() == MultiBufferSource.class) fields.add(f);
            } catch (ReflectiveOperationException | LinkageError e) {
                ExileCore.LOGGER.warn("Dyes: {}'s armour buffer {}.{} not found, its armour draws undyed", k[0], k[1], k[2]);
            }
        }
        return fields;
    }
}
