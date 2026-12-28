package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.net.TrialInboxCheck;
import java.nio.file.*;
import java.util.Map;

/** No account, network, OS queries or desktop session required. */
final class CheckTrial {
    static void run(Path game, String build) throws Exception {
        String official = "play.mc.iancaltabiano.com";
        for (String name : new String[]{official, "mc.iancaltabiano.com:25565",official.toUpperCase(java.util.Locale.ROOT)}) {
            assert WindowsTrial.permitted(name,true,true);
            assert !WindowsTrial.permitted(name,false,true);
            assert !WindowsTrial.permitted(name,true,false);
        }
        for (String name : new String[]{null,"",official+".example",official+":25566","localhost","127.0.0.1"})
            assert !WindowsTrial.permitted(name,true,true);
        String id=PlayRequest.armTrial(game,build);
        var request = PlayRequest.claim(game);
        assert request.trial() && request.session().equals(id) && request.file()==null && PlayRequest.claim(game)==null;
        assert !WindowsTrial.matches(game,build);
        Files.writeString(game.resolveSibling(".exilecraft-release.json"),"{\"sha256\":\""+build+"\"}");
        assert WindowsTrial.matches(game,build) && !WindowsTrial.matches(game,"b".repeat(64));
        PlayRequest.armTrial(game,build);
        PlayRequest.arm(game,build,"11");
        assert !PlayRequest.claim(game).trial();

        var visit = new WindowsTrial.Visit(1);
        var r = new CompactPacing.Reading(3,210,1024,700,100,2,4,4,100);
        visit.add(r);
        visit.add(new CompactPacing.Reading(1,20,1,0,0,0,0,0,-1));
        for (int i=0;i<=100;i++) visit.frames.frame(10_000_000L*i,10L*i,1,"game",true,true,true,"remote",false);
        var sample=visit.take(build,91,1,10,Map.of("workingSetBytes",4000000000L,"peakWorkingSetBytes",6000000001L,
                "pagesInputPerSec",100L,"gpuDedicatedBytes",64000L,"secret","dummy"));
        assert sample.valid() && sample.pressure()==3 && sample.gcMs()==230 && sample.layers()==1025;
        assert sample.p99Ms()==10 && sample.pages()==100 && sample.shared()==-1 && !sample.summary().contains("dummy");
        var empty=visit.take(build,91,3,20,Map.of());
        assert empty.valid() && empty.layers()==0 && empty.pressure()==-1 && empty.p99Ms()==-1;
        var bad=visit.take("private",91,4,30,Map.of());
        assert !bad.valid();
        assert !visit.take(build,91,4,30,Map.of("workingSetBytes",2,"peakWorkingSetBytes",1)).valid();
        TrialInboxCheck.run(sample,empty,bad);
        System.out.println("PASS one-launch trial, receipt, exact hosts, channel, frame and pressure deltas");
    }
}
