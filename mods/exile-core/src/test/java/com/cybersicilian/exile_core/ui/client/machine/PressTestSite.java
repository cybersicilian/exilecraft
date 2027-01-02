package com.cybersicilian.exile_core.ui.client.machine;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;

/** Access to the authored dimensions without opening up the renderer API. */
public final class PressTestSite {
    private PressTestSite() {}

    public static PressTransfer shoe() throws Exception {
        String asset="/assets/exile_core/exile_instruments/assemblies/sintering_furnace.json";
        try (var in=new InputStreamReader(Objects.requireNonNull(PressTestSite.class.getResourceAsStream(asset)),
                                          StandardCharsets.UTF_8)) {
            var doc=JsonParser.parseReader(in).getAsJsonObject();
            var site=WorkingBook.parse(Map.of("test",doc)).sites().get("test");
            return new PressTransfer(site.metals(),(WorkingBook.Press)site.drive());
        }
    }
}
