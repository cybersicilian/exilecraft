package exile;

import java.nio.file.*;
import static exile.Instances.*;

public class CheckDelivery {
    public static void main(String[] args) throws Exception {
        Path base = Path.of(args[0]);
        Delivery delivery = new Delivery(base.resolve("delivery.json"));
        delivery.login.signIn(uri -> {
            assert uri.getHost().equals("login.microsoftonline.com");
            assert uri.getQuery().contains("code_challenge_method=S256");
            var params=new java.util.HashMap<String,String>();
            for (String pair:uri.getQuery().split("&")) {
                String[] kv=pair.split("=",2);
                params.put(kv[0],kv[1]);
            }
            var callback=params.get("redirect_uri")+"?code=approved&state=";
            for (String state:java.util.List.of("wrong",params.get("state"))) {
                var req=java.net.http.HttpRequest.newBuilder(java.net.URI.create(callback+state)).GET().build();
                var res=java.net.http.HttpClient.newHttpClient().send(req,java.net.http.HttpResponse.BodyHandlers.discarding());
                assert res.statusCode()==(state.equals("wrong")?400:200);
            }
        });
        assert delivery.login.signedIn();
        Target t = Check.official(base.resolve("test profile"));
        var seed = Files.createDirectories(base.resolve("old game"));
        Files.writeString(Files.createDirectories(seed.resolve("mods")).resolve("pinned.jar"),"mod");
        if (args.length>1) {
            Check.reuseOnly(t,Path.of(args[1]));
            // Count the entire delivered roster independently of the test host's RAM.
            var real = Check.apply(t.withMemory(MemoryMode.STANDARD), delivery.check("stable"), null);
            try (var mods = Files.list(real.game().resolve("mods"))) {
                long count=mods.count();
                assert count==445;
                System.out.println("PASS real client via local Worker: "+count+" mods, "+delivery.receivedFiles+
                        " private objects, "+delivery.receivedBytes+" bytes");
            }
            return;
        }
        var stable = delivery.check("stable");
        assert stable.title().equals("0.1.0");
        var first = Check.apply(t,stable,seed);
        assert first.title().equals("Exilecraft 0.1.0");
        assert delivery.receivedBytes==70003 && delivery.receivedFiles==3;
        markGood(t,first);
        Files.writeString(first.game().resolve("options.txt"),"keys");
        Files.writeString(Files.createDirectories(first.game().resolve("saves")).resolve("world"),"before");
        var second = Check.apply(t,delivery.check("beta"),first.game());
        assert second.title().equals("Exilecraft 0.2.0");
        assert delivery.receivedBytes==70010 && delivery.receivedFiles==4;
        assert Files.readString(second.game().resolve("config/duplicate")).equals("revised");
        assert Files.readString(second.game().resolve("options.txt")).equals("keys");
        Files.writeString(second.game().resolve("saves/world"),"after");
        String profiles = Files.readString(t.profiles());
        Check.refuse(t,delivery.check("nightly"),second.game(),"Verification failed");
        assert profiles.equals(Files.readString(t.profiles()));
        assert pointed(t,ACTIVE,list(t)).equals(second);
        assert rollback(t).equals(first) && pointed(t,ACTIVE,list(t)).equals(first);
        assert Files.readString(first.game().resolve("saves/world")).equals("before");
        assert Files.readString(second.game().resolve("saves/world")).equals("after");
        delivery.login.logout();
        assert !delivery.login.signedIn();
        System.out.println("PASS launcher downloaded 70003 then 7 payload bytes, rejected corruption, preserved active profile and both worlds, restored known-good instance");
    }
}
