package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Only the player whose kit worked sees the mark. No page contents or new client requirement. */
public record SketchCue(Subject subject) implements CustomPacketPayload {
    public enum Subject { CREATURE, PLANT, MINERAL }

    private static final Type<SketchCue> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "sketch_cue"));
    private static final StreamCodec<FriendlyByteBuf, SketchCue> CODEC = StreamCodec.of(
            (buf, cue) -> buf.writeEnum(cue.subject()), buf -> new SketchCue(buf.readEnum(Subject.class)));

    public static volatile Consumer<Subject> onSketch = subject -> {};

    @Override
    public Type<SketchCue> type() { return TYPE; }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional().playToClient(TYPE, CODEC,
                (cue, ctx) -> ctx.enqueueWork(() -> onSketch.accept(cue.subject()))));
    }
}
