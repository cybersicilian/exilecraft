package com.cybersicilian.exile_legends.world;

import com.cybersicilian.exile.rules.annals.Event;
import com.cybersicilian.exile_core.api.ChronicleAccess;
import com.cybersicilian.exile_legends.chronicle.Chronicle;
import java.util.List;
import net.minecraft.server.MinecraftServer;

/** The Chronicle as Exile Core's History skill reads it. */
public final class ChronicleRecord implements ChronicleAccess {
    public static final ChronicleRecord INSTANCE = new ChronicleRecord();

    private ChronicleRecord() {}

    @Override
    public List<? extends Event> events(MinecraftServer server) {
        return ChronicleData.get(server).chronicle.all();
    }

    @Override
    public String line(MinecraftServer server, Event event) {
        return event instanceof Chronicle.Entry e ? ChronicleTemplates.INSTANCE.render(e) : "";
    }
}
