package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile.rules.perf.*;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import static com.cybersicilian.exile.rules.perf.PerfTier.*;

public final class CheckGraphicsBudget {
    public static void main(String[] args) throws Exception {
        PerfProfiles profiles = PerfProfiles.parse(JsonParser.parseString(Files.readString(Path.of(args[0]))).getAsJsonObject());
        var rules = profiles.detection();
        for (var renderer : new String[]{"Radeon RX 580 Series", "NVIDIA GeForce RTX 4070",
                "Intel UHD Graphics 620", "Apple M5 Max", "AMD Radeon 780M", "", "Intel Arc A770 Graphics"}) {
            for (boolean compact : new boolean[]{true,false}) {
                var hw = new Hardware(renderer, "", compact ? 4 : 12, compact ? 4096 : 8192,
                        compact ? 8192 : 16384, 1920L * 1080);
                var split = GraphicsBudget.choose(rules, hw, compact);
                var level = split.quality();
                var actual = PerfClient.autoProfile(profiles.profile(level), profiles.profile(split.world().min(level)));
                boolean card = renderer.contains("RX 580") || renderer.contains("4070") || renderer.contains("A770");
                assert split.dedicated() == card : renderer;
                if (compact) {
                    assert level == (renderer.contains("4070") || renderer.contains("A770") ? HIGH : card ? MEDIUM : LOW) : split;
                    assert !actual.shaders() && actual.renderDistance() == 6 && actual.simulationDistance() == 5;
                    assert actual.mipmaps() == (card ? 4 : 2);
                } else {
                    assert level == rules.pick(hw).tier();
                    assert actual.equals(profiles.profile(level));
                }
            }
        }
        System.out.println("14 graphics and world profiles OK");
    }
}
