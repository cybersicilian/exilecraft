package com.cybersicilian.exile_core.scene.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.music.ExileMusic;
import com.cybersicilian.exile_core.scene.SceneSpec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

/** Score the received scene on its own clock. Never change a cached spec or a server gameplay cue. */
final class AmbientScenes {
    private AmbientScenes() {}

    static SceneSpec arrange(ResourceLocation id, SceneSpec spec, int length, SoundManager sounds) {
        if (!ModList.get().isLoaded("exile_ambient")) return spec;
        String scene = id.toString();
        String theme = switch (scene) {
            case "exile_frontier:boss_fall" -> switch (Minecraft.getInstance().level.dimension().location().toString()) {
                case "exile_frontier:stillwork" -> "f04.reach1";
                case "exile_frontier:glassmelt" -> "f04.reach2";
                case "exile_frontier:strikefields" -> "f04.reach3";
                case "exile_frontier:long_noon" -> "f04.reach4";
                default -> "f04";
            };
            case "exile_frontier:tolling_ring_fall" -> "f04";
            case "exile_frontier:hollow_star_fall" -> "f05.scene";
            case "exile_frontier:seal_breaks" -> "f07.scene";
            case "exile_frontier:archon_reveal" -> "f09.reveal";
            case "exile_frontier:eleven_names" -> "f10";   // S1 (#3250): the ledger's eleven strikes are in the track
            default -> vista(id);
        };
        List<SceneSpec.Cue> cues = new ArrayList<>();
        // A seen reveal is three seconds. Leave that to the fight's own opening.
        boolean add = theme != null && (theme.startsWith("f04") || length == spec.length())
                && sounds.getSoundEvent(ExileMusic.track(theme)) != null
                && spec.cues().stream().noneMatch(c -> c instanceof SceneSpec.Sound s && s.music());
        if (add) {
            cues.add(new SceneSpec.Sound(theme.startsWith("f04") ? 40 : 0, ExileMusic.track(theme),
                    1, 1, true, false, "music"));
        }
        for (SceneSpec.Cue cue : spec.cues()) {
            if (cue instanceof SceneSpec.Sound s && s.sound().getNamespace().equals("minecraft")) {
                String path = s.sound().getPath();
                if (add && (theme.equals("f05.scene") || theme.equals("f10")) && path.startsWith("block.bell.")) continue;
                String foley = switch (scene + "/" + path) {
                    case "exile_frontier:wake/block.glass.step" -> "frost";
                    case "exile_frontier:wake/block.copper_bulb.turn_off" -> "lamp_buzz";
                    case "exile_frontier:wake/block.copper_bulb.turn_on",
                         "exile_frontier:engine_wakes/block.iron_trapdoor.close" -> "lamp_clunk";
                    case "exile_frontier:archivist/item.book.page_turn",
                         "exile_frontier:eleven_names/item.book.page_turn" -> "page";
                    case "exile_frontier:archon_reveal/block.glass.hit" -> "glass_hand";
                    case "exile_frontier:engine_wakes/block.anvil.land" -> "metal_groan";
                    case "exile_frontier:engine_wakes/block.gravel.fall" -> "dust";
                    case "exile_frontier:seal_breaks/block.glass.break" -> "shard_crack";
                    case "exile_frontier:tolling_ring_reveal/block.bell.use" -> "ring_toll";
                    case "exile_core:mother_reveal/entity.warden.heartbeat" -> "heartbeat";
                    default -> null;
                };
                if (foley != null) {
                    ResourceLocation sound = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "foley." + foley);
                    if (sounds.getSoundEvent(sound) != null) {
                        cue = new SceneSpec.Sound(s.tick(), sound, s.volume(), 1, false, s.atAnchor(), s.source());
                    }
                }
            }
            cues.add(cue);
        }
        return new SceneSpec(spec.length(), spec.barIn(), spec.barOut(), spec.letterbox(), spec.bars(), spec.skippable(),
                spec.clip(), spec.needsSky(), spec.seenLength(), spec.track(), spec.black(), spec.frost(), List.copyOf(cues),
                spec.audience());
    }

    /**
     * An act vista's cue: the opening section of its act's ground piece, O05 for Act 1 up to O14 for Act 10
     * ({@code exile_core:act_vista_<act>} plays {@code music.o<04 + act>.vista}), or null for any other scene. A vista
     * whose section has not been cut has no such sound, and plays without one (#3254). Arrival vistas take no cue: the
     * dimension's ground track is already the Ground layer when the player arrives ({@code music/GroundMusic}).
     */
    private static String vista(ResourceLocation id) {
        String prefix = "act_vista_";
        if (!id.getNamespace().equals(ExileCore.MODID) || !id.getPath().startsWith(prefix)) return null;
        try {
            int act = Integer.parseInt(id.getPath().substring(prefix.length()));
            return act >= 1 && act <= 10 ? String.format(java.util.Locale.ROOT, "o%02d.vista", 4 + act) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
