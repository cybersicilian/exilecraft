package exile;

import java.awt.*;
import exile.Optimization.Choice;
import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import static exile.Optimization.*;
import static exile.Theme.*;

/** Machine preferences. Opening, resizing and closing the panel never writes profile data. */
final class OptimizationPanel extends JPanel {
    private final Machine machine;
    private final MemoryMode mode;
    private final Path file;
    private final Consumer<Options> changed;
    private final EnumMap<Optimization,Runnable> refresh=new EnumMap<>(Optimization.class);
    private final JLabel status=label("",SMALL,QUIET);
    private Options options;

    OptimizationPanel(Machine machine, MemoryMode mode, Options options, Path file, Consumer<Options> changed) {
        super(new BorderLayout(0,10));
        this.machine=machine; this.mode=mode; this.options=options; this.file=file; this.changed=changed;
        setBackground(PANEL);
        setBorder(new EmptyBorder(14,16,12,16));
        String ram=machine.ramMiB()==0?"RAM unknown":Math.round(machine.ramMiB()/1024.0)+" GiB RAM";
        String profile=mode.resolve(machine.ramMiB())==MemoryMode.COMPACT?"Compact":"Standard";
        var heading=label(ram+"   ·   "+machine.threads()+" CPU threads   ·   GPU "+
                (machine.gpu()==Gpu.UNKNOWN?"unknown":machine.gpu().name().toLowerCase(java.util.Locale.ROOT))+"   ·   "+profile,BASE,TEXT);
        var reset=button("↺  All auto",false);
        reset.setToolTipText("Use hardware defaults for every optimization. Keep the memory profile and heap slider.");
        reset.addActionListener(e->save(Options.AUTO));
        add(band(heading,reset),BorderLayout.NORTH);

        var links=new JPanel(new GridLayout(1,0,5,0));
        links.setOpaque(false);
        var rows=new JPanel(new GridBagLayout());
        rows.setBackground(SLOT);
        var c=new GridBagConstraints();
        c.gridx=0; c.gridy=0; c.fill=GridBagConstraints.HORIZONTAL; c.weightx=1;
        for(var o:java.util.Arrays.stream(Optimization.values())
                .sorted(java.util.Comparator.comparingInt(v->v.rule==Rule.FEATURE?0:1)).toList()) {
            String group=switch(o) {
                case TITLE -> "Client mods";
                case CRITTERS -> "Extra detail";
                case PHYSICS -> "Sound & FX";
                case ARCHIVES -> "Memory";
                case MESHES -> "Rendering";
                case TEXTURES -> "Graphics";
                default -> "";
            };
            if(!group.isEmpty()) {
                var title=label(group.toUpperCase(java.util.Locale.ROOT)
                        +(o==TITLE?"     ·     OFF UNLOADS THE MOD ON THE NEXT LAUNCH":""),SMALL,GOLD);
                var link=button(group,false);
                link.addActionListener(e->{
                    var viewport=rows.getVisibleRect();
                    viewport.y=title.getY();
                    rows.scrollRectToVisible(viewport);
                });
                links.add(link);
                title.setBorder(new EmptyBorder(13,12,6,0));
                rows.add(title,c); c.gridy++;
            }
            rows.add(optionRow(o),c); c.gridy++;
        }
        c.weighty=1; rows.add(Box.createGlue(),c);
        JScrollPane scroll=new JScrollPane(rows);
        scroll.getVerticalScrollBar().setUnitIncrement(48);
        scroll.getVerticalScrollBar().setUI(new javax.swing.plaf.basic.BasicScrollBarUI() {
            protected void configureScrollBarColors() { thumbColor=DIM; trackColor=PANEL; }
            protected JButton createDecreaseButton(int orientation) { return spacer(); }
            protected JButton createIncreaseButton(int orientation) { return spacer(); }
            private JButton spacer() { var b=new JButton(); b.setPreferredSize(new Dimension()); return b; }
        });
        scroll.setBorder(BorderFactory.createLineBorder(DIM));
        scroll.getViewport().setBackground(SLOT);
        scroll.setPreferredSize(new Dimension(Math.max(725,rows.getPreferredSize().width+28),420));
        var center=new JPanel(new BorderLayout(0,8));
        center.setOpaque(false);
        center.add(links,BorderLayout.NORTH);
        center.add(scroll);
        add(center);
        var done=button("Done",true);
        done.addActionListener(e->SwingUtilities.getWindowAncestor(this).dispose());
        add(band(status,done),BorderLayout.SOUTH);
        sync();
    }

    private JPanel optionRow(Optimization option) {
        var text=new JPanel(new GridLayout(2,1,0,2));
        text.setOpaque(false);
        text.add(label(option.title,BASE.deriveFont(Font.BOLD),TEXT));
        var hint=label(option.hint,BASE.deriveFont(12f),QUIET);
        text.add(hint);
        var controls=new JPanel(new GridLayout(1,3,3,0));
        controls.setOpaque(false);
        var buttons=new ButtonGroup();
        var choices=new EnumMap<Choice,JToggleButton>(Choice.class);
        for(Choice choice:Choice.values()) {
            var toggle=new JToggleButton(switch(choice) {
                case AUTO -> options.automatic(option,mode,machine)?"Auto · On":"Auto · Off";
                case ON -> "On";
                case OFF -> "Off";
            }) {
                protected void paintComponent(Graphics g) {
                    g.setColor(!isEnabled()?PANEL:isSelected()?GOLD:BUTTON);
                    g.fillRoundRect(0,0,getWidth(),getHeight(),7,7);
                    g.setColor(!isEnabled()?QUIET:isSelected()?INK:TEXT);
                    if(isSelected()) g.fillOval(5,getHeight()/2-2,5,5);
                    if(hasFocus()) g.drawRect(3,3,getWidth()-7,getHeight()-7);
                    var fm=g.getFontMetrics();
                    g.drawString(getText(),(getWidth()-fm.stringWidth(getText()))/2+3,
                            (getHeight()+fm.getAscent()-fm.getDescent())/2);
                }
            };
            toggle.setPreferredSize(new Dimension(92,30));
            toggle.setBorderPainted(false);
            toggle.setOpaque(false);
            toggle.setFont(SMALL);
            toggle.setToolTipText(option.hint);
            toggle.getAccessibleContext().setAccessibleName(option.title+" · "+toggle.getText());
            toggle.addActionListener(e->save(options.with(option,choice)));
            toggle.addFocusListener(new java.awt.event.FocusAdapter() {
                public void focusGained(java.awt.event.FocusEvent e) {
                    var row=toggle.getParent().getParent();
                    if(row instanceof JComponent panel) panel.scrollRectToVisible(new Rectangle(panel.getSize()));
                }
            });
            buttons.add(toggle); choices.put(choice,toggle); controls.add(toggle);
        }
        refresh.put(option,()->{
            boolean profileOk=option!=LIGHT || mode.resolve(machine.ramMiB())==MemoryMode.COMPACT;
            boolean active=profileOk && (option.requires()==null || options.enabled(option.requires(),mode,machine));
            for(var toggle:choices.values()) toggle.setEnabled(active);
            hint.setText(!profileOk?"Requires Compact. Your preference is saved.":active?option.hint:"Requires "+option.requires().title+". Your preference is saved.");
            choices.get(Choice.AUTO).setText(!active?"Inactive":options.automatic(option,mode,machine)?"Auto · On":"Auto · Off");
            choices.get(Choice.AUTO).getAccessibleContext().setAccessibleName(option.title+" · "+choices.get(Choice.AUTO).getText());
            var selected=choices.get(options.choice(option));
            if(!selected.isSelected()) selected.setSelected(true);
        });
        var row=band(text,controls);
        row.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0,0,1,0,PANEL),
                new EmptyBorder(7,12,7,12)));
        return row;
    }

    private void sync() {
        refresh.values().forEach(Runnable::run);
        int n=options.overrides().size();
        status.setForeground(QUIET);
        if(!Options.valid(file)) {
            status.setForeground(GOLD);
            status.setText("Check unknown or conflicting settings in ~/.exilecraft/optimizations");
            return;
        }
        status.setText((n==0?"All auto":n+" manual")+"   ·   Applies on next managed launch with a supported build");
    }
    private void save(Options next) {
        try {
            next.save(file);
            options=next;
            changed.accept(next);
            sync();
        } catch(IOException error) {
            sync();
            status.setForeground(GOLD);
            if(Options.valid(file)) status.setText("Could not save changes. Your previous settings are still active.");
        }
    }
    static void open(Component owner, MemoryMode mode, Options options, Path file, Consumer<Options> changed) {
        JDialog dialog=new JDialog(SwingUtilities.getWindowAncestor(owner),"Optimizations",Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        var content=new OptimizationPanel(Machine.detect(),mode,options,file,changed);
        dialog.setContentPane(content);
        dialog.getRootPane().registerKeyboardAction(e->dialog.dispose(),KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.pack();
        var area=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        dialog.setSize(Math.min(area.width,dialog.getWidth()),Math.min(area.height,dialog.getHeight()));
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }
}
