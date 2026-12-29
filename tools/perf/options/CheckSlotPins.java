import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;

public class CheckSlotPins {
    private static final String MARKER="com.cybersicilian.exile_core.mixin.compat.neoforge.StateSlotsMixin";

    public static void main(String[] args) {
        var pins=Map.of("neoforge","21.1.267","modernfix","5.28.0+mc1.21.1",
                "framedblocks","10.6.3","moreculling","1.0.11");
        var plugin=new CompatMixinPlugin();
        var installed=new HashMap<String,ModFileInfo>();
        pins.forEach((m,v)->installed.put(m,new ModFileInfo(List.of(CheckOptimizationOptions.mod(m,v)))));
        LoadingModList.installed=installed;
        for (int flags=0;flags<8;flags++) {
            System.setProperty("exilecraft.compact",String.valueOf((flags&1)!=0));
            System.setProperty("exilecraft.experiment.shared",String.valueOf((flags&2)!=0));
            System.setProperty("exilecraft.experiment.stateSlots",String.valueOf((flags&4)!=0));
            assert plugin.shouldApplyMixin("target",MARKER)==((flags&3)!=0 && (flags&4)!=0);
            for (var m:pins.keySet()) {
                var right=installed.remove(m);
                assert !plugin.shouldApplyMixin("target",MARKER);
                installed.put(m,new ModFileInfo(List.of(CheckOptimizationOptions.mod(m,"0.1"))));
                assert !plugin.shouldApplyMixin("target",MARKER);
                installed.put(m,right);
            }
        }
        System.out.println("PASS both profiles, opt-in and all four provider pins");
    }
}
