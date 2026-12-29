package exile;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.regex.Pattern;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import static exile.Theme.*;

final class Changes {
    record Entry(String name,String date,String manifest,String archive,String versionId,List<String> items) {}
    record History(int build,String version,List<Entry> entries) {}
    static final History data=load();

    private static History load() {
        try {
            return Release.JSON.fromJson(Release.parse(Changes.class.getResourceAsStream("/changes.json"),65536),History.class);
        } catch (Exception error) { throw new IllegalStateException("Missing release history",error); }
    }
    // The first channel pointers and local release feeds shipped without a versionId.
    static String packVersion(String hash) {
        for (var entry:data.entries())
            if (hash.equals(entry.manifest()) || hash.equals(entry.archive())) return entry.versionId();
        return null;
    }

    // Match noteGroups in delivery/releases.mjs. Preserve plain notes and dashes in the body.
    private static final Pattern TOPIC=Pattern.compile("([^—\\n]{1,40}) — (\\S.*)");
    private static final String NOTICE="Before you play";
    private static final Color NOTICE_BG=new Color(0x302a23);

    private enum Filter {
        ALL("All"), PACK("Modpack"), LAUNCHER("Launcher");
        final String title;
        Filter(String title) { this.title=title; }
        static Filter kind(Entry entry) {
            return entry.name().startsWith("Launcher ")?LAUNCHER:PACK;
        }
    }

    // Measure wrapped notes at the viewport width, including after the scrollbar appears.
    private static final class Stories extends JPanel {
        Stories() {
            super(null);
            setBackground(PANEL);
        }
        private int rows(int width,boolean place) {
            int y=0;
            for (var row:getComponents()) {
                if (row instanceof JTextArea && row.getWidth()!=width) row.setSize(width,Short.MAX_VALUE);
                int height=row.getPreferredSize().height;
                if (place) row.setBounds(0,y,width,height);
                y+=height;
            }
            return y;
        }
        public Dimension getPreferredSize() {
            int width=getParent()==null || getParent().getWidth()==0 ? 540 : getParent().getWidth();
            return new Dimension(width,rows(width,false));
        }
        public void doLayout() { rows(getWidth(),true); }

        void release(Entry entry) {
            var header=band(label(entry.name(),BASE.deriveFont(Font.BOLD,16f),PALE),label(entry.date(),SMALL,QUIET));
            header.setBorder(new EmptyBorder(14,10,10,12));
            add(header);
            String previous="";
            for (String item:entry.items()) {
                var match=TOPIC.matcher(item);
                String topic=match.matches()?match.group(1):"";
                boolean notice=topic.equals(NOTICE);
                if (!topic.isEmpty() && !topic.equals(previous)) {
                    var heading=label(topic,BASE.deriveFont(Font.BOLD),notice?GOLD:TEXT);
                    if (notice) highlight(heading,10,3);
                    else heading.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createMatteBorder(previous.isEmpty() || previous.equals(NOTICE)?0:1,0,0,0,BUTTON),
                            new EmptyBorder(10,10,5,8)));
                    add(heading);
                }
                var line=new JTextArea(topic.isEmpty()?item:match.group(2)) {
                    protected void paintComponent(Graphics g) {
                        super.paintComponent(g);
                        if (!notice) { g.setColor(GOLD); diamond(g,14,12,3); }
                    }
                };
                line.setFont(BASE);
                line.setLineWrap(true);
                line.setWrapStyleWord(true);
                line.setEditable(false);
                line.setBackground(PANEL);
                line.setForeground(notice?TEXT:QUIET);
                if (notice) highlight(line,0,10);
                else line.setBorder(new EmptyBorder(2,26,8,12));
                line.getAccessibleContext().setAccessibleName(topic.isEmpty()?entry.name():topic);
                add(line);
                previous=topic;
            }
        }
        private static void highlight(JComponent row,int top,int bottom) {
            row.setOpaque(true);
            row.setBackground(NOTICE_BG);
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0,3,0,0,GOLD),new EmptyBorder(top,12,bottom,14)));
        }
    }

    private static Stories history(Filter filter) {
        var stories=new Stories();
        var latest=EnumSet.noneOf(Filter.class);
        var earlier=new ArrayList<Entry>();
        for (var entry:data.entries()) {
            var kind=Filter.kind(entry);
            if (filter!=Filter.ALL && filter!=kind) continue;
            if (latest.add(kind)) stories.release(entry);
            else earlier.add(entry);
        }
        if (!earlier.isEmpty()) {
            var heading=label("Earlier Releases",BASE.deriveFont(Font.BOLD,17f),TEXT);
            heading.setBorder(new EmptyBorder(16,10,8,0));
            heading.setOpaque(true);
            heading.setBackground(SLOT);
            stories.add(heading);
            earlier.forEach(stories::release);
        }
        return stories;
    }

    static JPanel page(Runnable close) {
        JPanel panel=Theme.frame();
        var back=button("Done",false);
        back.addActionListener(e->close.run());
        var scroll=new JScrollPane(history(Filter.ALL),JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createMatteBorder(1,0,1,0,DIM));
        styleScrollBar(scroll,20);
        scroll.getViewport().setBackground(PANEL);
        scroll.getAccessibleContext().setAccessibleName("Release Notes");
        var filters=new JPanel(new FlowLayout(FlowLayout.CENTER,3,2));
        filters.setOpaque(false);
        var group=new ButtonGroup();
        for (var filter:Filter.values()) {
            var toggle=choiceButton(filter.title);
            toggle.setPreferredSize(new Dimension(filter==Filter.ALL?48:84,30));
            toggle.setSelected(filter==Filter.ALL);
            toggle.addItemListener(e->{ if (toggle.isSelected()) scroll.setViewportView(history(filter)); });
            group.add(toggle);
            filters.add(toggle);
        }
        var top=band(filters,back);
        top.add(label("Changelog",BASE.deriveFont(Font.BOLD,21f),PALE),BorderLayout.WEST);
        panel.add(top,BorderLayout.NORTH);
        panel.add(scroll,BorderLayout.CENTER);
        panel.add(band(label("Launcher  "+data.version(),SMALL,GOLD),
                label(System.getProperty("exile.status",SelfUpdate.status),SMALL,QUIET)),BorderLayout.SOUTH);
        return panel;
    }
    static void open(Component owner) {
        var d=new JDialog(SwingUtilities.getWindowAncestor(owner),"Exilecraft • Changelog",Dialog.ModalityType.APPLICATION_MODAL);
        d.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        d.setContentPane(page(d::dispose));
        d.getRootPane().registerKeyboardAction(e->d.dispose(),KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE,0),JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.setSize(610,570);
        d.setMinimumSize(new Dimension(500,400));
        d.setLocationRelativeTo(owner);
        d.setVisible(true);
    }
}
