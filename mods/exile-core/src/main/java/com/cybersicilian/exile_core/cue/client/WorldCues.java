package com.cybersicilian.exile_core.cue.client;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Handed;
import com.cybersicilian.exile_core.cue.Made;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.cue.Tells;
import com.cybersicilian.exile_core.cue.Words;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Bind every packet before login. Only the first packet of each kind needs its renderer.
 * Packet delivery, rendering and logout all run on the client thread. */
public final class WorldCues {
    private boolean cues, tells, made, handed, speech;

    public static void init() {
        if (!Boolean.parseBoolean(System.getProperty("exilecraft.optimize.worldCues", "true"))) {
            CueRenderer.init();
            TellRenderer.init();
            MadeRenderer.init();
            HandedRenderer.init();
            SpeechRenderer.init();
            TalkScreen.install();
            return;
        }
        var state = new WorldCues();
        state.bind();
        NeoForge.EVENT_BUS.addListener(state::render);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> state.clear());
    }

    void bind() {
        Cue.onShow = msg -> { cues = true; CueRenderer.show(msg); };
        Tells.onShow = msg -> { tells = true; TellRenderer.show(msg); };
        Tells.onRefresh = TellRenderer::refresh;
        Made.onShow = msg -> { made = true; MadeRenderer.show(msg); };
        Handed.onFly = msg -> { handed = true; HandedRenderer.add(msg); };
        Words.onSay = msg -> { speech = true; SpeechRenderer.say(msg); };
        Words.onRead = msg -> SpeechRenderer.read(msg);
        Talk.onOpen = msg -> TalkScreen.open(msg);
    }

    private void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        if (cues) CueRenderer.render(event);
        if (tells) TellRenderer.render(event);
        if (made) MadeRenderer.render(event);
        if (handed) HandedRenderer.render(event);
        if (speech) SpeechRenderer.render(event);
    }

    void clear() {
        if (cues) {
            CueRenderer.LIVE.clear();
            CueRenderer.shudderUntil = 0;
        }
        if (tells) TellRenderer.clear();
        if (made) MadeRenderer.LIVE.clear();
        if (handed) HandedRenderer.clear();
        if (speech) SpeechRenderer.LIVE.clear();
        cues = tells = made = handed = speech = false;
    }
}
