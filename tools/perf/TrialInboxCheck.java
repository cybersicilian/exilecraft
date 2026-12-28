package com.cybersicilian.exile_core.net;

import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;

public final class TrialInboxCheck {
    public static void run(TrialSample first, TrialSample next, TrialSample bad) {
        var wire = new FriendlyByteBuf(Unpooled.buffer());
        try {
            TrialSample.CODEC.encode(wire,first);
            assert wire.readableBytes()<256;
            assert TrialSample.CODEC.decode(wire).equals(first) && wire.readableBytes()==0;
        } finally { wire.release(); }
        var history = new TrialInbox.History();
        var sender = UUID.randomUUID();
        long s=1_000_000_000L;
        assert history.accept(sender,0,first);
        assert !history.accept(sender,s,next);
        assert !history.accept(sender,3*s,first);
        assert !history.accept(sender,4*s,bad);
        assert history.accept(sender,5*s,next);
        var v=history.recent.get(sender);
        assert v.samples==2 && v.gaps==1 && v.layers==1025 && v.spares==700 && v.meshes==100;
        for(int i=0;i<16;i++) assert history.accept(UUID.randomUUID(),6*s,first);
        assert history.recent.size()==16 && !history.recent.containsKey(sender);
        history.expire(3606*s);
        assert history.recent.isEmpty();
        System.out.println("PASS packet round trip, bounds, replay, rate, missed samples and history limits");
    }
}
