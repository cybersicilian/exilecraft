package exile;

import java.awt.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;
import javax.swing.*;

final class CheckChanges {
    private static Stream<Component> tree(Component c) {
        if (!(c instanceof Container parent)) return Stream.of(c);
        return Stream.concat(Stream.of(c),Arrays.stream(parent.getComponents()).flatMap(CheckChanges::tree));
    }

    static void filter(JPanel page,String title) {
        var button=tree(page).filter(c->c instanceof JToggleButton b && b.getText().equals(title))
                .map(JToggleButton.class::cast).findFirst().orElseThrow();
        button.doClick(0);
        assert button.isSelected();
    }

    private static void check(JPanel page,String filter) {
        filter(page,filter);
        var scroll=tree(page).filter(JScrollPane.class::isInstance).map(JScrollPane.class::cast).findFirst().orElseThrow();
        var viewport=scroll.getViewport();
        var notes=(JPanel)viewport.getView();
        var labels=tree(notes).filter(JLabel.class::isInstance).map(c->((JLabel)c).getText()).toList();
        var lines=tree(notes).filter(JTextArea.class::isInstance).map(JTextArea.class::cast).toList();
        int split=labels.indexOf("Earlier Releases");
        var kinds=new HashSet<String>();
        var ordered=new ArrayList<Changes.Entry>();
        for (var entry:Changes.data.entries()) {
            assert entry.date()!=null && !entry.date().isBlank();
            String kind=entry.name().split(" ",2)[0];
            boolean shown=filter.equals("All") || kind.equals(filter);
            int start=labels.indexOf(entry.name());
            assert (start>=0)==shown;
            if (!shown) continue;
            boolean latest=kinds.add(kind);
            assert latest==(split<0 || start<split);
            assert labels.get(start+1).equals(entry.date());
            ordered.add(latest?kinds.size()-1:ordered.size(),entry);
        }
        int count=0;
        int heading=0;
        for (var entry:ordered) {
            if (heading==split) heading++;
            assert labels.get(heading).equals(entry.name());
            heading+=2;
            String previous="";
            for (String item:entry.items()) {
                int dash=item.indexOf(" — ");
                String topic=dash<0?"":item.substring(0,dash);
                if (!topic.isEmpty() && !topic.equals(previous)) {
                    assert labels.get(heading).equals(topic);
                    heading++;
                }
                previous=topic;
                var line=lines.get(count++);
                assert line.getText().equals(dash<0?item:item.substring(dash+3));
                boolean emphasized=!line.getBackground().equals(Theme.PANEL);
                assert emphasized==topic.equals("Before you play");
            }
        }
        assert heading==labels.size();
        assert lines.size()==count;
        for (int width:List.of(610,500,860)) {
            page.setSize(width,400);
            CheckPreview.layout(page);
            CheckPreview.layout(page);
            assert viewport.getViewPosition().equals(new Point());
            assert notes.getWidth()==viewport.getWidth();
            for (var line:lines) {
                assert line.getWidth()==notes.getWidth();
                assert line.getHeight()>=line.getPreferredSize().height;
                assert line.getY()+line.getHeight()<=notes.getHeight();
            }
        }
        viewport.setViewPosition(new Point(0,120));
    }

    static void run() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            var page=Changes.page(()->{});
            for (var filter:List.of("All","Launcher","Modpack","All")) check(page,filter);
        });
        System.out.println("PASS offline changelog, filters, notices, topic groups and wrapping");
    }
}
