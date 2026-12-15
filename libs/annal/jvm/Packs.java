import com.dylibso.chicory.runtime.Instance;
import com.dylibso.chicory.wasm.Parser;
import java.nio.file.Path;
import java.util.HexFormat;

/** Each standard pack's vectors digest, computed by the WebAssembly module inside the JVM, one line per pack. */
public final class Packs {
    public static void main(String[] args) throws Exception {
        Instance wasm = Instance.builder(Parser.parse(Path.of(args[0]))).build();
        String[] names = {"geo", "ecology", "demography", "culture", "faith-tales", "artifacts", "economy", "kin-polity", "conflict", "sifting", "deeds", "building"};
        int out = (int) wasm.export("annal_alloc").apply(32)[0];
        for (int n = 0; n < names.length; n++) {
            if (wasm.export("annal_pack_digest").apply(n, out)[0] != 0) {
                throw new IllegalStateException("no pack " + n);
            }
            System.out.println(names[n] + " " + HexFormat.of().formatHex(wasm.memory().readBytes(out, 32)));
        }
    }
}
