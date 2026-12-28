package exile;

import java.io.IOException;
import java.nio.file.*;

final class CheckCompactMod {
    static void run(Path root) throws Exception {
        var pin=CompactMod.pinned();
        assert pin.name().startsWith("DistantHorizons-");
        Path game=Files.createDirectories(root.resolve("mod-mode/.minecraft"));
        var active=Files.createDirectory(game.resolve("mods")).resolve(pin.name());
        var target=new Target(root,null,()->false);
        Files.writeString(active,"fixture");
        var mod=new CompactMod(pin.name(),Release.sha(active,"SHA-512"));
        var saved=mod.parked(game);
        CompactMod.Register ok=()->Target.Registration.MANAGED;
        for(int i=0;i<2;i++) {
            mod.configure(target,game,true,ok);
            assert !Files.exists(active) && Files.readString(saved).equals("fixture");
            mod.configure(target,game,true,ok);
            mod.configure(target,game,false,ok);
            assert !Files.exists(saved) && Files.readString(active).equals("fixture");
        }
        assert mod.configure(target,game,true,()->Target.Registration.CUSTOM)==Target.Registration.CUSTOM;
        assert Files.isRegularFile(active) && Files.notExists(saved) : "Custom profile lost active DH";
        mod.configure(target,game,true,ok);
        assert mod.configure(target,game,false,()->Target.Registration.CUSTOM)==Target.Registration.CUSTOM;
        assert Files.isRegularFile(saved) && Files.notExists(active) : "Custom profile regained parked DH";
        mod.configure(target,game,false,ok);
        try { mod.configure(target,game,true,()->{throw new IOException("busy");}); throw new AssertionError(); }
        catch(IOException ex) { assert ex.getMessage().equals("busy"); }
        try { mod.configure(new Target(root,null,()->true),game,true,ok); throw new AssertionError(); }
        catch(IOException ex) { assert ex.getMessage().contains("Close Minecraft"); }
        assert !Files.exists(saved) && Files.readString(active).equals("fixture");
        try { pin.configure(target,game,true,ok); throw new AssertionError(); }
        catch(IOException ex) { assert ex.getMessage().contains("changed"); }
        Files.writeString(saved,"other");
        try { mod.configure(target,game,true,ok); throw new AssertionError(); }
        catch(IOException ex) { assert ex.getMessage().contains("conflict"); }
        assert Files.readString(saved).equals("other") && Files.readString(active).equals("fixture");
        System.out.println("PASS optional mod exclusion, restore, rollback, busy guard, modified and conflicting files");
    }
}
