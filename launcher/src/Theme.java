package exile;

import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Objects;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.plaf.basic.*;

final class Theme {
    static final Color GOLD = new Color(Dusk.GILT), PALE = new Color(Dusk.GILT_HI),
            INK = new Color(Dusk.EDGE), PANEL = new Color(Dusk.PANEL), SLOT = new Color(Dusk.SLOT),
            TEXT = new Color(Dusk.TEXT), DIM = new Color(Dusk.GILT_DIM), QUIET = new Color(0xc3b494),
            BUTTON = new Color(Dusk.BUTTON), LIT = new Color(Dusk.BUTTON_LIT);
    static final Font BASE = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
    static final Font SMALL = BASE.deriveFont(Font.BOLD, 12f);

    static BufferedImage art(String name) {
        try { return ImageIO.read(Objects.requireNonNull(Theme.class.getResourceAsStream("/" + name))); }
        catch (IOException e) { throw new IllegalStateException(e); }
    }

    static void use() {
        for (String type : new String[]{"Panel","OptionPane","Label","CheckBox","ComboBox","List","TextField","Button"}) {
            UIManager.put(type + ".background", PANEL);
            UIManager.put(type + ".foreground", TEXT);
            UIManager.put(type + ".font", BASE);
        }
        UIManager.put("OptionPane.messageForeground", TEXT);
        UIManager.put("TextField.background", SLOT);
        UIManager.put("TextField.caretForeground", PALE);
        UIManager.put("CheckBox.disabledText", QUIET);
        UIManager.put("Button.background", BUTTON);
        UIManager.put("Button.select", LIT);
        UIManager.put("Button.disabledText", QUIET);
        UIManager.put("ComboBox.disabledBackground", SLOT);
        UIManager.put("ComboBox.disabledForeground", QUIET);
        UIManager.put("ComboBox.selectionBackground", LIT);
        UIManager.put("ComboBox.selectionForeground", PALE);
        UIManager.put("ProgressBar.foreground", GOLD);
        UIManager.put("ProgressBar.background", SLOT);
    }

    static class Landscape extends JPanel {
        final BufferedImage scene = art("exilecraft_title.jpg"), logo = art("exilecraft_logo.png");
        Landscape() {
            super(new BorderLayout());
            setPreferredSize(new Dimension(960, 650));
            setBorder(new EmptyBorder(0, 42, 30, 42));
        }
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            int w = getWidth(), h = getHeight();
            double scale = Math.max((double) w / scene.getWidth(), (double) h / scene.getHeight());
            int width = (int)Math.ceil(scene.getWidth()*scale), height = (int)Math.ceil(scene.getHeight()*scale);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(scene, (w-width)/2, (h-height)/3, width, height, null);
            int room = h - getComponent(0).getHeight() - 30;
            g.setPaint(new GradientPaint(0, room/2, new Color(0,0,0,0), 0,h,new Color(7,4,3,210)));
            g.fillRect(0,0,w,h);
            int logoWidth = Math.min(w*60/100, (room-58)*3);
            int logoHeight = logoWidth*logo.getHeight()/logo.getWidth();
            int y = (room-logoHeight)/2;
            g.drawImage(logo,(w-logoWidth)/2,y,logoWidth,logoHeight,null);
            g.dispose();
        }
    }

    static void diamond(Graphics g, int x, int y, int r) {
        g.fillPolygon(new int[]{x-r,x,x+r,x}, new int[]{y,y-r,y,y+r}, 4);
    }
    static JPanel frame() {
        var panel = new JPanel(new BorderLayout(0, 14)) {
            protected void paintComponent(Graphics g) {
                int right=getWidth()-6, bottom=getHeight()-6;
                g.setColor(new Color(8,5,4,196));
                g.fillRect(1,1,getWidth()-2,getHeight()-2);
                g.setColor(new Color(27,21,16,243));
                g.fillRect(5,5,right-5,bottom-5);
                g.setColor(GOLD);
                g.drawRect(5,5,right-5,bottom-5);
                for (int x : new int[]{5,right}) for (int y : new int[]{5,bottom}) diamond(g,x,y,5);
            }
        };
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(26,32,24,32));
        return panel;
    }
    static JLabel label(String text, Font font, Color color) {
        var label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        label.putClientProperty("html.disable", true);
        return label;
    }
    static JPanel row(Component... items) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
        row.setOpaque(false);
        for (var item : items) row.add(item);
        return row;
    }
    static JPanel band(Component left, Component right) {
        var row = new JPanel(new BorderLayout(12,0));
        row.setOpaque(false);
        row.add(left,BorderLayout.CENTER);
        row.add(right,BorderLayout.EAST);
        return row;
    }
    static JButton button(String text, boolean primary) {
        JButton b = new JButton(text) {
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                boolean active = primary && isEnabled();
                boolean over = isEnabled() && getModel().isRollover();
                int w=getWidth(), h=getHeight();
                g.setColor(active ? (over ? PALE : GOLD) : (over ? LIT : BUTTON));
                if (getModel().isPressed()) g.setColor(active ? QUIET : SLOT);
                g.fillRect(0,0,w,h);
                g.setColor(active ? PALE : (over ? GOLD : DIM));
                g.drawRect(0,0,w-1,h-1);
                if (hasFocus()) {
                    g.setColor(active ? SLOT : PALE);
                    g.drawRect(3,3,w-7,h-7);
                }
                g.setColor(isEnabled() ? (active ? INK : TEXT) : QUIET);
                var fm = g.getFontMetrics();
                g.drawString(getText(), (w-fm.stringWidth(getText()))/2, (h-fm.getHeight())/2+fm.getAscent());
                g.dispose();
            }
        };
        b.setFont(BASE.deriveFont(Font.BOLD, primary ? 16f : 13f));
        b.setRolloverEnabled(true);
        b.setContentAreaFilled(false);
        b.setBorder(new EmptyBorder(primary ? 15 : 10,primary ? 30 : 16,primary ? 15 : 10,primary ? 30 : 16));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }
    static void combo(JComboBox<?> box) {
        box.setBackground(SLOT);
        box.setBorder(new LineBorder(DIM));
        box.setUI(new BasicComboBoxUI() {
            protected JButton createArrowButton() {
                return new BasicArrowButton(SwingConstants.SOUTH, SLOT, SLOT, GOLD, SLOT);
            }
        });
        box.setRenderer(new DefaultListCellRenderer() {
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                if (value instanceof Target t) setText((t.prism() ? "Prism Launcher" : "Minecraft Launcher") +
                        (index < 0 ? "" : "    ·    " + t.root()));
                if (value == null && index < 0) setText(box.getAccessibleContext().getAccessibleName().startsWith("Installed")
                        ? "Fresh instance" : "Choose a launcher");
                setBorder(new EmptyBorder(8,12,8,8));
                return this;
            }
        });
    }
}
