package exile;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.List;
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

    static JPanel page(Runnable close) {
        JPanel panel=Theme.frame();
        var back=button("Done",false);
        back.addActionListener(e->close.run());
        panel.add(band(label("Changelog",BASE.deriveFont(Font.BOLD,23f),PALE), back),BorderLayout.NORTH);
        JPanel stories=new JPanel();
        stories.setBackground(PANEL);
        stories.setLayout(new BoxLayout(stories,BoxLayout.Y_AXIS));
        for (var entry:data.entries()) {
            var header=band(label(entry.name(),BASE.deriveFont(Font.BOLD,16f),TEXT), label(entry.date(),SMALL,GOLD));
            header.setBorder(new EmptyBorder(14,0,7,4));
            header.setMaximumSize(new Dimension(Integer.MAX_VALUE,44));
            header.setAlignmentX(0);
            stories.add(header);
            for (String item:entry.items()) {
                var line=new JTextArea(item,0,40);
                line.setFont(BASE);
                line.setLineWrap(true);
                line.setWrapStyleWord(true);
                line.setEditable(false);
                line.setForeground(QUIET);
                line.setOpaque(false);
                line.setBorder(new EmptyBorder(2,0,6,8));
                var point=new JPanel(new BorderLayout(10,0));
                point.setOpaque(false);
                point.add(line,BorderLayout.CENTER);
                var icon=label("◆",BASE.deriveFont(10f),GOLD);
                icon.setVerticalAlignment(JLabel.TOP);
                icon.setBorder(new EmptyBorder(4,1,0,0));
                point.add(icon,BorderLayout.WEST);
                point.setAlignmentX(0);
                stories.add(point);
            }
            stories.add(Box.createRigidArea(new Dimension(0,9)));
        }
        var scroll=new JScrollPane(stories,JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createMatteBorder(1,0,1,0,DIM));
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        scroll.getViewport().setBackground(PANEL);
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
