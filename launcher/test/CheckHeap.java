package exile;

import java.nio.file.*;
import javax.swing.SwingUtilities;
import static exile.MemoryMode.*;

final class CheckHeap {
    static void run(Path root) throws Exception {
        for (int gib : new int[]{0,4,6,8,12,32}) {
            for(var mode : new MemoryMode[]{STANDARD,COMPACT}) {
                var choice=new HeapLimit(mode,gib);
                assert HeapLimit.generated(choice.official());
                assert HeapLimit.managedPrism(choice.prismSettings()).equals(choice);
                assert choice.official().contains("-Dexilecraft.compact=true")== (mode==COMPACT);
                assert !HeapLimit.generated(choice.official().replaceFirst("-Xmx[0-9]+G","-Xmx7G"));
                assert HeapLimit.managedPrism(choice.prismSettings().replaceFirst("MaxMemAlloc=[0-9]+","MaxMemAlloc=7100"))==null;
            }
        }
        assert HeapLimit.ceiling(8192)==6 && HeapLimit.ceiling(131072)==32;
        Path path=root.resolve("heap-test/setting");
        SwingUtilities.invokeAndWait(()->{
            var panel=new HeapSlider(path,STANDARD,16384,s->{});
            assert panel.selection()==0 && panel.slider.getValue()==8;
            panel.slider.setValueIsAdjusting(true);
            panel.slider.setValue(9);
            assert !Files.exists(path);
            panel.slider.setValueIsAdjusting(false);
            assert panel.selection()==9;
            var loaded=new HeapSlider(path,COMPACT,16384,s->{});
            assert loaded.selection()==9;
            loaded.reset.doClick();
            assert loaded.selection()==0 && loaded.slider.getValue()==4;
            loaded.profile(STANDARD);
            assert loaded.slider.getValue()==8;
            assert new HeapSlider(path,COMPACT,8192,s->{}).selection()==0;
        });
        System.out.println("PASS RAM slider persistence, defaults, managed heap markers and manual edits");
    }
}
