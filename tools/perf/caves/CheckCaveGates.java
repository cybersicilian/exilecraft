import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;

/** Exercise the production plugin separately from the forced GL weave. */
final class CheckCaveGates {
    private static ModFileInfo mod(String id, String version) {
        return new ModFileInfo(List.of(CheckOptimizationOptions.mod(id,version)));
    }

    private static boolean applied(String hook) {
        return new CompatMixinPlugin().shouldApplyMixin("unused",
                "com.cybersicilian.exile_core.mixin.compat.alexscaves.Cave"+hook+"Mixin");
    }

    private static boolean flag(int flags, int bit, String name) {
        boolean on = (flags & bit) != 0;
        System.setProperty("exilecraft."+name, Boolean.toString(on));
        return on;
    }

    public static void main(String[] args) {
        for (int i=0; i<128; i++) {
            boolean compact = flag(i,1,"compact");
            boolean shared = flag(i,2,"experiment.shared");
            boolean warm = flag(i,4,"experiment.warmCaves");
            boolean defer = flag(i,8,"optimize.caveEffects");
            boolean swap = flag(i,16,"optimize.caveSwap");
            boolean platform = (i & 32) != 0;
            boolean caves = (i & 64) != 0;
            LoadingModList.installed = Map.of(
                    "neoforge", mod("neoforge", platform ? "21.1.267" : "21.1.268"),
                    "alexscaves", mod("alexscaves", caves ? "1.1.3" : "1.1.4"));
            boolean slim = swap && platform && caves;
            assert applied("PostChain") == (slim || defer && caves) : i;
            assert applied("Target") == (slim && warm && (compact || shared) || defer && caves) : i;
            assert applied("Swap") == slim : i;
        }
        System.out.println("PASS 128 cave gate combinations");
    }
}
