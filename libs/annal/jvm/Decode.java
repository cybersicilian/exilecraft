import com.dylibso.chicory.runtime.Instance;
import com.dylibso.chicory.wasm.Parser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** The bundled decoder, run from the JVM: prints a sealed segment as text, using only the WebAssembly module. */
public final class Decode {
    public static void main(String[] args) throws Exception {
        Instance wasm = Instance.builder(Parser.parse(Path.of(args[0]))).build();
        byte[] segment = Files.readAllBytes(Path.of(args[1]));
        int at = (int) wasm.export("annal_alloc").apply(segment.length)[0];
        int out = (int) wasm.export("annal_alloc").apply(8)[0];
        wasm.memory().write(at, segment);
        if (wasm.export("annal_decode").apply(at, segment.length, out)[0] != 0) {
            throw new IllegalStateException("not a segment: " + args[1]);
        }
        byte[] text = wasm.memory().readBytes(wasm.memory().readInt(out), wasm.memory().readInt(out + 4));
        System.out.write(text);
        System.out.flush();
    }
}
