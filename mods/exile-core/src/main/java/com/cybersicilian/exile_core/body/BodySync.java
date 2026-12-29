package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.body.Sicknesses;
import com.cybersicilian.exile_core.ExileCore;
import java.util.Arrays;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * What the HUD needs to draw the body figure (Design tab: The UI kit, HUD), sent to the player when it changes.
 * {@code fractions} is each part's health share in {@link BodyPart} order; {@code bandaged} and {@code splinted}
 * are bit sets by part ordinal; {@code sick} is a bit set by sickness ordinal.
 */
public record BodySync(boolean present, float[] fractions, int bandaged, int splinted, int sick,
                       float blur, boolean noSprint, boolean nausea, int load, long medicines) implements CustomPacketPayload {
    public static final Type<BodySync> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "body"));

    public static final StreamCodec<FriendlyByteBuf, BodySync> CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeBoolean(s.present);
                for (int i = 0; i < BodyPart.values().length; i++) buf.writeFloat(s.fractions[i]);
                buf.writeVarInt(s.bandaged);
                buf.writeVarInt(s.splinted);
                buf.writeVarInt(s.sick);
                buf.writeFloat(s.blur);
                buf.writeBoolean(s.noSprint);
                buf.writeBoolean(s.nausea);
                buf.writeByte(s.load);
                buf.writeVarLong(s.medicines);
            },
            buf -> {
                boolean present = buf.readBoolean();
                float[] f = new float[BodyPart.values().length];
                for (int i = 0; i < f.length; i++) f[i] = buf.readFloat();
                return new BodySync(present, f, buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                        buf.readFloat(), buf.readBoolean(), buf.readBoolean(), buf.readUnsignedByte(), buf.readVarLong());
            });

    public static final BodySync EMPTY = new BodySync(false, filled(1f), 0, 0, 0, 0, false, false, 0, 0);

    // Preserve the low sickness bits. The upper half marks field care, with
    // no countdown traffic. An older save or packet has no relief flags.
    private static final int CARE_SHIFT = 16;

    static int conditions(Sicknesses illnesses) {
        int mask = 0;
        for (Sickness s : illnesses.active()) {
            int bit = 1 << s.ordinal();
            mask |= bit;
            if (illnesses.relieved(s)) mask |= bit << CARE_SHIFT;
        }
        return mask;
    }

    public boolean relieved(Sickness s) { return (sick & (1 << (CARE_SHIFT + s.ordinal()))) != 0; }

    private static float[] filled(float v) {
        float[] f = new float[BodyPart.values().length];
        Arrays.fill(f, v);
        return f;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Equal up to a small change in health, so the server does not resend every second. */
    public boolean sameAs(BodySync o) {
        if (o == null || present != o.present || bandaged != o.bandaged || splinted != o.splinted || sick != o.sick
                || load != o.load || medicines != o.medicines
                || noSprint != o.noSprint || nausea != o.nausea || Math.abs(blur - o.blur) > 0.01f) return false;
        for (int i = 0; i < fractions.length; i++) if (Math.abs(fractions[i] - o.fractions[i]) > 0.005f) return false;
        return true;
    }
}
