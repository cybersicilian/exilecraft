import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;

public class CheckSlotPins {
    private static final String MARKER="com.cybersicilian.exile_core.mixin.compat.neoforge.StateSlotsMixin";

    public static void main(String[] args) throws Exception {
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
            String traits=MARKER.replace("Slots","Traits");
            System.setProperty("exilecraft.experiment.stateTraits","lighting");
            assert !plugin.shouldApplyMixin("target",traits);
            for (String v:List.of("2.0.7","2.0.6")) {
                installed.put("the_sift",new ModFileInfo(List.of(CheckOptimizationOptions.mod("the_sift",v))));
                assert plugin.shouldApplyMixin("target",traits)==((flags&3)!=0 && v.equals("2.0.6"));
            }
            if ((flags&3)!=0) {
                for (boolean views:List.of(true,false)) {
                    System.setProperty("exilecraft.experiment.stateViews",String.valueOf(views));
                    var state=CheckTraits.original(); // No Sift hook here. Only the views fallback can apply.
                    plugin.postApply(CheckTraits.NAME,state,traits,null);
                    assert state.fields.stream().anyMatch(f->f.name.equals("exile$traits"))==views;
                }
                System.clearProperty("exilecraft.experiment.stateViews");
            }
            for (var m:pins.keySet()) {
                var right=installed.remove(m);
                assert !plugin.shouldApplyMixin("target",MARKER);
                installed.put(m,new ModFileInfo(List.of(CheckOptimizationOptions.mod(m,"0.1"))));
                assert !plugin.shouldApplyMixin("target",MARKER);
                if (m.equals("neoforge")) assert !plugin.shouldApplyMixin("target",traits);
                installed.put(m,right);
            }
            installed.remove("the_sift");
            System.clearProperty("exilecraft.experiment.stateTraits");
        }
        System.out.println("PASS both profiles, opt-in and provider pins and lighting fallback");
    }
}
