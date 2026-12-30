import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.ManagementFactory;
import java.util.List;

/** Each VM sizes the same exported fields and inheritance without a game classpath. */
final class ReadLayouts {
    public static void main(String[] args) throws Exception {
        int feature = Runtime.version().feature();
        var type = Class.forName("com.cybersicilian.exile_core.client.perf.StateOccupancy");
        var header = type.getDeclaredMethod("headerBytes");
        header.setAccessible(true);
        if (args[0].equals("unsupported")) {
            assert header.invoke(null).equals(0);
            System.out.println("PASS unsupported alignment");
            return;
        }
        assert feature == Integer.parseInt(args[0]);
        var bean = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
        assert bean.getVMOption("UseCompressedOops").getValue().equals("true");
        assert bean.getVMOption("ObjectAlignmentInBytes").getValue().equals("8");
        boolean compact = feature == 25 && Boolean.parseBoolean(bean.getVMOption("UseCompactObjectHeaders").getValue());
        assert compact == Boolean.parseBoolean(args[1]);
        assert header.invoke(null).equals(compact ? 8 : 12);
        System.out.println("VM " + Runtime.version() + " compact=" + compact);
        for (String kind : List.of("Stock", "Reactions", "Full", "Lighting")) {
            for (String extra : List.of("", "Slots")) {
                String key = kind + extra;
                long plain = size(key + "Holder"), views = size(key + "Views");
                int expected = switch (kind) {
                    case "Stock" -> compact ? 120 : 128;
                    case "Reactions" -> 120;
                    case "Full" -> 88;
                    case "Lighting" -> compact ? 80 : 88;
                    default -> throw new AssertionError(kind);
                };
                assert plain == expected - (extra.isEmpty() ? 0 : 8) : key + " " + plain;
                assert views == plain + (!compact && kind.equals("Full") ? 8 : 0);
                System.out.printf("%s %d %d%n", key, plain, views);
            }
        }
        assert size("StateTraits") == 48 && size("StateTraits$Lit") == 24 && size("StateSlots") == 24;
        assert size("PropertyView") == 16 && size("Face") == 48 && size("PackedFace") == 40;
        assert Sizes.size(new int[32]) == 144;
        System.out.println("PASS traits=48 light=24 slots=24 view=16 face=48 packed=40 vertices=144");
    }

    private static long size(String name) throws Exception {
        return Sizes.size(Class.forName(name).getConstructor().newInstance());
    }
}
