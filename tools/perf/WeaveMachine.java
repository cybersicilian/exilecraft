import java.nio.file.*;
import java.util.Arrays;

public final class WeaveMachine {
    public static void main(String[] args) throws Exception {
        var transformer = OfflineMixin.start("machines.json");
        String name = "com.crist.celestech.cliente.comun.MallasMaquina" + (args.length == 0 ? "$Pieza" : "");
        String file = name.replace('.', '/') + ".class";
        try (var in = WeaveMachine.class.getClassLoader().getResourceAsStream(file)) {
            var raw = in.readAllBytes();
            var woven = transformer.transformClassBytes(name, name, raw);
            assert !Arrays.equals(raw, woven);
            var path = Path.of("woven", file);
            Files.createDirectories(path.getParent());
            Files.write(path, woven);
            System.out.println("Wove " + name);
        }
    }
}
