package com.cybersicilian.exile_core.client.perf;

import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;

/** Only long, infrequent sounds from the audited pack. Avoid streaming looping machinery per block. */
public final class LongSounds {
    private LongSounds() {}

    public static boolean candidate(ResourceLocation id) {
        String path = id.getPath();
        return switch (id.getNamespace()) {
            case "legendary_monsters" -> switch (path) {
                case "cloud_golem_music", "cloud_golem_music_stereo", "possessed_paladin_stereo",
                     "possessed_paladin_mono", "obliterator_mono", "obliterator_stereo" -> true;
                default -> false;
            };
            case "create_connected" -> path.equals("elevator_music") || path.equals("interlude_music");
            case "irons_spellbooks" -> path.equals("music/music_disc_whispers_of_ice")
                    || path.equals("music/music_disc_dead_king_lullaby") || path.equals("music/music_disc_flame_still_burns");
            case "farmers_spell" -> path.equals("bad_apple");
            case "goety" -> path.equals("apostle/shade");
            case "mowziesmobs" -> path.equals("music/petiole");
            default -> false;
        };
    }

    public static boolean bundled(Sound sound, ResourceProvider resources) {
        String ns = sound.getLocation().getNamespace();
        String pack = "mod/" + ns;
        return from(resources, sound.getPath(), pack)
                && from(resources, ResourceLocation.fromNamespaceAndPath(ns, "sounds.json"), pack);
    }

    private static boolean from(ResourceProvider resources, ResourceLocation id, String pack) {
        Resource file = resources.getResource(id).orElse(null);
        return file != null && file.source() != null && pack.equals(file.sourcePackId());
    }
}
