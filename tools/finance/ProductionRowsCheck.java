package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile_commons.finance.CheckProduction;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import static com.cybersicilian.exile_commons.world.FinanceAccess.*;

public final class ProductionRowsCheck {
    private static final UUID TOWN=UUID.fromString("00000000-0000-0000-0000-000000000012");
    private static final Set<UUID> CAPTURE=Set.of(TOWN,new UUID(1,7));

    @SuppressWarnings("unchecked")
    private static Map<String,Double> read(Object row,long parent,long expected) {
        var response=(Map<String,Object>)row;
        long next=EconomySync.num(response.get("checkpoint")).longValue();
        long time=EconomySync.num(response.get("time")).longValue();
        assert next==expected && EconomyLink.currentRound(CHECKPOINT,parent,parent,next);
        var figures=EconomySync.read((List<Map<String,Object>>)response.get("towns"),
            (List<Map<String,Object>>)response.get("markets"),(List<Map<String,Object>>)response.get("people"));
        var before=Map.copyOf(figures);
        var quantities=HarvestReceipts.production(response.get("production"),time,figures.keySet());
        assert before.equals(figures) && quantities.keySet().equals(Set.of(TOWN));
        return quantities.get(TOWN);
    }
    public static void main(String[] args) throws Exception {
        for(var access:FinanceAccess.values()) {
            assert EconomyLink.currentRound(access,7,7,9)==(access==CHECKPOINT);
            assert !EconomyLink.currentRound(access,8,7,9);
            assert !EconomyLink.currentRound(access,7,7,7);
            assert !EconomyLink.currentRound(access,7,7,6);
        }
        assert HarvestReceipts.production(null,24_000,CAPTURE).isEmpty();
        var row=Map.of("town",TOWN.toString(),"day",1,"made",Map.of("grain",3.75,"ore",11));
        assert HarvestReceipts.production(List.of(row),48_000,CAPTURE).equals(Map.of(TOWN,Map.of("grain",3.75)));
        assert HarvestReceipts.production(List.of(row,row),48_000,CAPTURE).isEmpty();
        assert HarvestReceipts.production(List.of(row),48_000,Set.of(new UUID(1,0))).isEmpty();
        for(long time:List.of(0L,24_000L,47_999L,72_000L))
            assert HarvestReceipts.production(List.of(row),time,CAPTURE).isEmpty();
        for(Object amount:List.of(-1,1e13,Double.NaN,Double.POSITIVE_INFINITY,"3",true)) {
            var invalid=Map.of("town",TOWN.toString(),"day",1,"made",Map.of("grain",amount));
            assert HarvestReceipts.production(List.of(invalid),48_000,CAPTURE).isEmpty();
        }
        System.out.println("PASS checkpoint binding, old adapter, missing day, wrong town, duplicate, malformed, rewind and hosted refusal");
        if(args.length>0) {
            String input=Files.readAllLines(Path.of(args[0])).stream().filter(s->s.startsWith("ANNAL_RECEIPTS ")).findFirst().orElseThrow();
            var rows=(List<?>)Json.parse(input.substring("ANNAL_RECEIPTS ".length()));
            var first=read(rows.getFirst(),0,5);
            var second=read(rows.getLast(),5,8);
            String report=CheckProduction.grain(first,second,true);
            assert report.contains("ANNAL") && !report.contains(TOWN.toString());
            System.out.println("PASS actual Rust towns through Annal JSON, paired production and wages, delayed physical futures and private register");
        }
    }
}
