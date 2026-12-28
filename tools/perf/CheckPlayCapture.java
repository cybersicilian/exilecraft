package com.cybersicilian.exile_core.client.perf;

import com.google.gson.JsonParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.zip.GZIPInputStream;
import java.nio.file.attribute.FileTime;
import java.util.Comparator;


/** Java 21 offline check with the game classpath. Does not initialize Minecraft. */
public final class CheckPlayCapture {
    private static boolean flushed(Path path) throws IOException {
        if (!Files.exists(path)) return false;
        try (var stream = new GZIPInputStream(Files.newInputStream(path));
             var lines = new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))) {
            for (String line; (line = lines.readLine()) != null; )
                if (line.contains("heapUsedBytes")) return true;
        } catch (EOFException partial) { /* The writer may still be filling its first block. */ }
        return false;
    }

    public static void main(String[] args) throws Exception {
        CheckWindowsMemory.run();
        var root = Files.createTempDirectory("play-capture");
        try {
            var game = Files.createDirectory(root.resolve("private-world"));
            var other = Files.createDirectory(root.resolve("other"));
            String build = "a".repeat(64);
            CheckTrial.run(game,build);
            assert PlayRequest.claim(game) == null;
            var marker = PlayRequest.arm(game,build,"101");
            Files.setLastModifiedTime(marker,FileTime.fromMillis(System.currentTimeMillis()-1_000_000));
            assert PlayRequest.claim(game) == null;
            Files.writeString(marker,"fake/path/chat@example");
            assert PlayRequest.claim(game) == null;
            PlayRequest.arm(game,build,"101");
            assert PlayRequest.claim(other) == null;
            var request = PlayRequest.claim(game);
            assert request != null && PlayRequest.claim(game) == null;
            assert request.build().equals(build) && request.options().equals("101");
            var f = new PlayFrames();
            long now = System.nanoTime();
            for (int i=0;i<=100;i++) {
                f.frame(now+i*10_000_000L,i*10L,1,"game",true,true,true,"remote",true);
                if (f.needsSettings()) f.settings(new PlayFrames.Settings(800,600,8,5,120,false,
                        "LOW","off",12,50,46,1,0,"RX580"));
            }
            var window = f.ready.peek();
            assert window.frames()==100 && window.p99Us()==10000 && window.moving()==100;
            assert window.settings().pingMs()==46;
            f.frame(now+1_500_000_000L,1500,1,"game",true,true,true,"remote",false);
            f.frame(now+2_500_000_000L,2500,1,"game",false,true,true,"remote",false);
            f.frame(now+3_500_000_000L,3500,1,"game",false,true,true,"remote",false);
            f.frame(now+4_000_000_000L,4000,0,"menu",true,false,true,"none",false);
            f.frame(now+4_010_000_000L,4010,2,"game",true,true,true,"remote",false);
            f.frame(now+5_010_000_000L,5010,2,"game",true,true,true,"remote",false);
            assert f.ready.size()==4;
            assert f.ready.stream().filter(w->w.view().focused() && w.view().visit()==1)
                    .mapToLong(PlayFrames.Window::elapsedUs).sum()==1_500_000;
            assert f.ready.stream().anyMatch(w->w.view().visit()==2 && w.over100Ms()==1);
            f.last = System.nanoTime()-500_000_000L;
            var recorder = new PlayRecorder(request,f);
            var worker = Thread.startVirtualThread(()->recorder.record(true,1));
            assert request.file().toString().endsWith(".jsonl.gz");
            for (int i=0;i<200 && !flushed(request.file());i++) Thread.sleep(10);
            assert flushed(request.file());
            worker.join(5000);
            assert !worker.isAlive() && recorder.stopped;
            String plain;
            try (var stream = new GZIPInputStream(Files.newInputStream(request.file()))) {
                plain = new String(stream.readAllBytes(),StandardCharsets.UTF_8);
            }
            var lines = plain.lines().toList();
            assert Files.size(request.file()) < plain.length();
            System.out.println("gzip fixture: "+plain.length()+" bytes to "+Files.size(request.file()));
            assert lines.size()==7 : lines;
            for (var line:lines) {
                assert !line.contains("private-world") && !line.contains("chat@") && !line.contains(root.toString());
                JsonParser.parseString(line).getAsJsonObject();
            }
            assert lines.getLast().contains("timeLimit") && lines.get(5).contains("gcMs");
            assert lines.get(5).contains("stall") && lines.get(5).contains("frameAgeMs");
            assert lines.get(0).contains(build);
            for (int i=0;i<100;i++) f.frame(now+i*2_000_000_000L,i,3,"game",true,true,true,"remote",false);
            assert f.ready.size()==64 && f.dropped>0;
            System.out.println("PASS single-use, expiry, privacy, focus, rejoin, stalls, bounded queue and live gzip");
        } finally {
            try (var paths = Files.walk(root)) {
                for (var path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }
}
