package exile;

import java.io.*;
import java.nio.file.*;
import java.util.Arrays;
import static exile.Instances.*;

final class CheckServers {
    private static final String ADDRESS = "192.0.2.5:25565";

    private static byte[] other(String address, boolean hidden) throws IOException {
        var buffer = new ByteArrayOutputStream();
        var out = new DataOutputStream(buffer);
        out.writeByte(10); out.writeUTF("");
        out.writeByte(9); out.writeUTF("servers"); out.writeByte(10); out.writeInt(1);
        out.writeByte(8); out.writeUTF("name"); out.writeUTF("☀ My favourite");
        out.writeByte(8); out.writeUTF("ip"); out.writeUTF(address);
        out.writeByte(8); out.writeUTF("icon"); out.writeUTF("abc123");
        out.writeByte(1); out.writeUTF("acceptTextures"); out.writeBoolean(false);
        out.writeByte(1); out.writeUTF("hidden"); out.writeBoolean(hidden);
        out.writeByte(10); out.writeUTF("mod");
        out.writeByte(11); out.writeUTF("ids"); out.writeInt(2); out.writeLong(12);
        out.writeByte(0); out.writeByte(0);
        out.writeByte(9); out.writeUTF("extra"); out.writeByte(8); out.writeInt(1); out.writeUTF("other");
        out.writeByte(0);
        return buffer.toByteArray();
    }

    private static void verify(byte[] bytes, byte[] previous) throws IOException {
        var in = new DataInputStream(new ByteArrayInputStream(bytes));
        assert in.readByte()==10 && in.readUTF().isEmpty();
        assert in.readByte()==9 && in.readUTF().equals("servers") && in.readByte()==10;
        assert in.readInt()==(previous==null ? 1 : 2);
        assert in.readByte()==8 && in.readUTF().equals("name") && in.readUTF().equals("Exilecraft");
        assert in.readByte()==8 && in.readUTF().equals("ip") && in.readUTF().equals(ADDRESS);
        assert in.readByte()==1 && in.readUTF().equals("hidden") && !in.readBoolean();
        assert in.readByte()==0;
        if (previous==null) assert in.readByte()==0 && in.available()==0;
        else assert Arrays.equals(in.readAllBytes(), Arrays.copyOfRange(previous,18,previous.length));
    }

    static void run(Path root) throws Exception {
        var t = Check.official(root.resolve("Server test"));
        var source = Files.createDirectories(root.resolve("Imported world"));
        Files.writeString(Files.createDirectories(source.resolve("mods")).resolve("dependency.jar"),"mod");
        byte[] custom=other("192.0.2.5",false);
        assert ServerList.merge(custom,ADDRESS)==custom;
        assert Arrays.equals(ServerList.merge(other("192.0.2.5",true),ADDRESS),custom);
        assert ServerList.merge(custom,"play.example.org",ADDRESS)==custom;
        var renamed=other("PLAY.EXAMPLE.ORG:25565",false);
        assert ServerList.merge(renamed,"play.example.org",ADDRESS)==renamed;
        byte[] old=other("192.0.2.5:25566",false);
        verify(ServerList.merge(old,ADDRESS),old);
        var initial=Check.sample(root,"new","mods/new.jar");
        var current=Check.apply(t,initial,source);
        var game=current.game();
        var file=game.resolve("servers.dat");
        verify(Files.readAllBytes(file),null);
        assert Files.notExists(t.root().resolve("servers.dat"));
        Files.delete(game.resolve(ServerList.MARKER));
        Files.write(file,old);
        var backup=Files.writeString(game.resolve("servers.dat_old"),"do not touch");
        ServerList.invite(new Target(t.root(),t.profiles(),()->true),game);
        assert Arrays.equals(Files.readAllBytes(file),old);
        assert current.equals(Check.apply(t,initial,null));
        verify(Files.readAllBytes(file),old);
        assert Files.readString(backup).equals("do not touch");
        try (var files=Files.list(current.dir())) {
            Path copy=files.filter(f->f.getFileName().toString().startsWith(".servers-before-")).findFirst().orElseThrow();
            assert Arrays.equals(Files.readAllBytes(copy),old);
        }
        Files.write(file,old); // Player removed our row.
        ServerList.invite(t,game);
        var next=Check.apply(t,Check.sample(root,"next","mods/next.jar"),game);
        assert Arrays.equals(Files.readAllBytes(next.game().resolve("servers.dat")),old);

        var prism=Files.createDirectories(root.resolve("Prism test"));
        Files.writeString(prism.resolve("prismlauncher.cfg"),"InstanceDir=Custom\n");
        var p=new Target(prism,null,()->false);
        Files.write(source.resolve("servers.dat"),old);
        var imported=Check.apply(p,initial,source);
        verify(Files.readAllBytes(imported.game().resolve("servers.dat")),old);
        assert Arrays.equals(Files.readAllBytes(source.resolve("servers.dat")),old);
        Files.delete(game.resolve(ServerList.MARKER));
        Files.write(file,Arrays.copyOf(old,old.length-1));
        try { ServerList.addOnce(t,game,ADDRESS); throw new AssertionError("Damaged list accepted"); }
        catch (IOException expected) { assert Files.size(file)==old.length-1; }
        assert Files.notExists(game.resolve(ServerList.MARKER));
        if (!Target.WIN) {
            Files.delete(file);
            Files.createSymbolicLink(file,source.resolve("servers.dat"));
            try { ServerList.addOnce(t,game,ADDRESS); throw new AssertionError("Linked list accepted"); }
            catch (IOException expected) { assert Files.isSymbolicLink(file); }
        }
        System.out.println("PASS multiplayer list: fresh, existing, hidden, backup, removal, migration, busy, damaged, linked");
    }
}
