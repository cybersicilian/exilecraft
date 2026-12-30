package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile.rules.LookAtRules.Need;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.jade.LookAtTable;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * An inspection is private to the player doing it. The physical panel, shared machine readings,
 * animation and command permissions never depend on a reader's training. As with Senses, this is
 * one small message to that player on first use and on change, independent of the panel delta.
 */
public record PanelKnowledge(List<Integer> levels,double ease,boolean unrestricted) {
    public static final List<String> SUBJECTS=List.of("observation","precision","engineering","smithing",
            "alchemy","mining","logistics","farming","cooking","construction","husbandry","trade");
    public static final PanelKnowledge NOVICE=new PanelKnowledge(java.util.Collections.nCopies(SUBJECTS.size(),0),0,false);
    private static volatile Sheet received;

    public PanelKnowledge {
        levels=List.copyOf(levels);
        if (levels.size()!=SUBJECTS.size() || levels.stream().anyMatch(n->n<0 || n>255)
                || !Double.isFinite(ease) || ease<0 || ease>1) throw new IllegalArgumentException("Invalid skill sheet");
    }

    public int level(String skill) {
        int i=SUBJECTS.indexOf(skill);
        return i<0?0:levels.get(i);
    }

    public boolean reads(Need need) {
        return unrestricted || level("observation")>=new Need("observation",99).eased(ease)
                || level(need.skill())>=need.eased(ease);
    }

    static PanelKnowledge of(ServerPlayer player) {
        var current=SUBJECTS.stream().map(id->Skill.byId(id)
                .map(skill->Math.clamp(ExileSkills.level(player,skill),0,255)).orElse(0)).toList();
        return new PanelKnowledge(current,Math.clamp(ExileSkills.bonus(player,LookAtTable.EASE),0,1),
                player.isCreative() || player.isSpectator());
    }

    record Sheet(UUID reader,PanelKnowledge profile) implements CustomPacketPayload {
        static final Type<Sheet> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,"instrument_reader"));
        static final StreamCodec<FriendlyByteBuf,Sheet> CODEC=StreamCodec.of((b,s)->{
            b.writeUUID(s.reader);
            int count=s.profile.levels.size();
            b.writeByte(count);
            for (int i=0;i<count;i++) b.writeByte(s.profile.levels.get(i));
            b.writeDouble(s.profile.ease);
            b.writeBoolean(s.profile.unrestricted);
        },b->{
            var who=b.readUUID();
            if (b.readUnsignedByte()!=SUBJECTS.size()) throw new IllegalArgumentException("Wrong skill list");
            var ranks=new java.util.ArrayList<Integer>();
            for (int i=0;i<SUBJECTS.size();i++) ranks.add((int)b.readUnsignedByte());
            return new Sheet(who,new PanelKnowledge(ranks,b.readDouble(),b.readBoolean()));
        });
        @Override public Type<Sheet> type() { return TYPE; }
    }

    /** Per-watch cache. Do not read XP on a tick with no viewer or once for every painted device. */
    static final class Delivery {
        private PanelKnowledge last;
        private int at;
        void send(ServerPlayer viewer) {
            int tick=viewer.serverLevel().getServer().getTickCount();
            if (last!=null && tick-at<20) return;
            at=tick;
            var sheet=of(viewer);
            if (!sheet.equals(last) && ToClient.send(viewer,new Sheet(viewer.getUUID(),sheet))) last=sheet;
        }
    }

    static void register(PayloadRegistrar registration) {
        registration.playToClient(Sheet.TYPE,Sheet.CODEC,(msg,ctx)->ctx.enqueueWork(()->{
            if (msg.reader.equals(ctx.player().getUUID())) received=msg;
        }));
    }

    public static PanelKnowledge viewer(UUID id) {
        var sheet=received;
        return sheet!=null && sheet.reader.equals(id)?sheet.profile:NOVICE;
    }

    public static void clear() { received=null; }
}
