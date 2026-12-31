package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.role.growth.Stamps;
import com.cybersicilian.exile.rules.command.StreetPlan;
import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.Item;

/** Read-only first-stage quantities sent immediately after the authorised stamp catalogue. No changes to its wire. */
public record PlanCosts(UUID town, List<Quote> choices) implements CustomPacketPayload {
    static final int MAX = 64, LINES = 24;
    public record Line(String item, int count, int free) {
        // This leaf must load independently of the outer catalogue and its list of quotes.
        private static final StreamCodec<ByteBuf,String> KEY = ByteBufCodecs.stringUtf8(128);
        static final StreamCodec<ByteBuf,Line> CODEC = StreamCodec.composite(
            KEY,Line::item,ByteBufCodecs.VAR_INT,Line::count,ByteBufCodecs.VAR_INT,Line::free,Line::new);
        public int cost(int lots) { return (int)Math.min(Integer.MAX_VALUE,(long)count*Math.clamp(lots,1,StreetPlan.LIMIT)); }
    }

    public record Quote(String plan, String variant, List<Line> lines, int beds) {
        public int futureBeds(int lots) {
            return (int)Math.min(Integer.MAX_VALUE, (long)Math.max(0,beds)*Math.clamp(lots,1,StreetPlan.LIMIT));
        }
        static final StreamCodec<ByteBuf,Quote> CODEC = StreamCodec.composite(Line.KEY,Quote::plan,Line.KEY,Quote::variant,
                Line.CODEC.apply(ByteBufCodecs.list(LINES)),Quote::lines,ByteBufCodecs.VAR_INT,Quote::beds,Quote::new);
        public int shortage(int lots) {
            return (int)Math.min(Integer.MAX_VALUE,lines.stream().mapToLong(x->Math.max(0L,(long)x.cost(lots)-x.free())).sum());
        }
    }

    static final Type<PlanCosts> TYPE = new Type<>(ExileCommand.id("plan_costs"));
    static final StreamCodec<ByteBuf,PlanCosts> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC,PlanCosts::town,
            Quote.CODEC.apply(ByteBufCodecs.list(MAX)),PlanCosts::choices,PlanCosts::new);
    @Override public Type<PlanCosts> type() { return TYPE; }

    /** Omit an unusually large or unrepresentable quote in full, leaving the ordinary estimate available. */
    static void append(List<Quote> quotes, Stamps.Template template, Map<Item,Integer> cost, Stamps.Inventory stock) {
        if (quotes==null || quotes.size()>=MAX || cost.isEmpty() || cost.size()>LINES) return;
        String plan=template.blueprint().id().toString();
        String variant=template.variant().name();
        if (plan.length()>128 || variant.length()>128) return;
        var lines=new java.util.ArrayList<Line>();
        for (var e:cost.entrySet()) {
            String key=BuiltInRegistries.ITEM.getKey(e.getKey()).toString();
            if (key.length()>128 || e.getValue()<1 || e.getValue()>Integer.MAX_VALUE/StreetPlan.LIMIT) return;
            lines.add(new Line(key,e.getValue(),(int)Math.min(Integer.MAX_VALUE,stock.free(e.getKey()))));
        }
        lines.sort(Comparator.comparingInt(Line::count).reversed().thenComparing(Line::item));
        quotes.add(new Quote(plan,variant,List.copyOf(lines),template.first().beds()));
    }
}
