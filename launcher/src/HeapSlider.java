package exile;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.function.Consumer;
import static exile.Theme.*;

/** Local preference. Only a managed profile is updated at install or launch. */
final class HeapSlider extends JPanel {
    final JSlider slider;
    final JButton reset = symbol("↺","Use the profile’s default Java heap");
    final JLabel amount = label("",SMALL,TEXT);
    private final Path file;
    private final Consumer<String> notify;
    private MemoryMode mode;
    private int chosen;
    private boolean syncing;

    HeapSlider(Path file, MemoryMode mode, long physicalMiB, Consumer<String> notify) {
        super(new BorderLayout(10,0));
        this.file=file;
        this.notify=notify;
        slider=new JSlider(HeapLimit.MIN,HeapLimit.ceiling(physicalMiB),4);
        slider.setOpaque(false);
        slider.setUI(new javax.swing.plaf.basic.BasicSliderUI(slider) {
            protected Dimension getThumbSize() { return new Dimension(16,18); }
            public void paintTrack(Graphics g) {
                int y=trackRect.y+trackRect.height/2;
                g.setColor(BUTTON);
                g.fillRect(trackRect.x,y-2,trackRect.width,4);
                g.setColor(slider.isEnabled()?GOLD:QUIET);
                g.fillRect(trackRect.x,y-2,thumbRect.x+thumbRect.width/2-trackRect.x,4);
            }
            public void paintThumb(Graphics g) {
                int x=thumbRect.x+thumbRect.width/2, y=thumbRect.y+thumbRect.height/2;
                g.setColor(slider.isEnabled()?GOLD:QUIET);
                diamond(g,x,y,8);
                g.setColor(PANEL);
                diamond(g,x,y,4);
                if(slider.hasFocus()) {
                    g.setColor(TEXT);
                    g.drawRect(thumbRect.x-2,thumbRect.y-1,thumbRect.width+3,thumbRect.height+1);
                }
            }
            public void paintFocus(Graphics g) { }
        });
        slider.setForeground(GOLD);
        slider.setPreferredSize(new Dimension(180,26));
        slider.getAccessibleContext().setAccessibleName("Maximum Java heap in GiB");
        slider.setToolTipText("Java heap limit in GiB. Leave room for graphics, native memory and your system.");
        amount.setPreferredSize(new Dimension(126,28));
        var title=label("RAM  ·  JAVA HEAP",SMALL,GOLD);
        title.setLabelFor(slider);
        setOpaque(false);
        add(title,BorderLayout.WEST);
        add(slider,BorderLayout.CENTER);
        add(row(amount,reset),BorderLayout.EAST);
        try {
            if(Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS) && Files.size(file)<12) {
                int n=Integer.parseInt(Files.readString(file).strip());
                if(n>=HeapLimit.MIN && n<=HeapLimit.ceiling(physicalMiB)) chosen=n;
            }
        } catch(IOException | NumberFormatException ignored) { }
        this.mode=mode;
        sync();
        reset.addActionListener(e->save(0));
        slider.addChangeListener(e->{
            if(syncing) return;
            int n=slider.getValue();
            if(slider.getValueIsAdjusting()) display(n);
            else save(n);
        });
    }
    int selection() { return chosen; }
    void profile(MemoryMode next) { mode=next; sync(); }
    private void display(int n) {
        String text=(n==0?"Default · ":"")+new HeapLimit(mode,n).size()+" GiB";
        amount.setText(text);
        slider.getAccessibleContext().setAccessibleDescription(text+" Java heap, applied on next launch");
    }
    private void sync() {
        syncing=true;
        slider.setValue(new HeapLimit(mode,chosen).size());
        display(chosen);
        syncing=false;
    }
    private void save(int n) {
        try {
            MemoryMode.write(file,Integer.toString(n));
            chosen=n;
            notify.accept("Java heap "+new HeapLimit(mode,n).size()+" GiB · applies on next launch");
        } catch(IOException e) { notify.accept("Could not save the RAM setting"); }
        sync();
    }
}
