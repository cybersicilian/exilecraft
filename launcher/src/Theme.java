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
            INK = new Color(Dusk.EDGE), PANEL = new Color(0x131820), SLOT = new Color(0x0d121b),
            TEXT = new Color(Dusk.TEXT), DIM = new Color(0x525868), QUIET = new Color(0xb8c2d1),
            BUTTON = new Color(0x222c39), LIT = new Color(0x324153);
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
            setPreferredSize(new Dimension(960, 620));
            setBorder(new EmptyBorder(0, 32, 26, 32));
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
            g.setPaint(new GradientPaint(0, room/3, new Color(0,0,0,0), 0,h,new Color(7,4,3,210)));
            g.fillRect(0,0,w,h);
            int top=getComponentCount()>1 ? getComponent(1).getHeight()+8 : 8;
            int logoWidth = Math.min(w*57/100, Math.max(1,room-top-14)*logo.getWidth()/logo.getHeight());
            int logoHeight = logoWidth*logo.getHeight()/logo.getWidth();
            int y = top + (room-top-logoHeight)/2;
            g.drawImage(logo,(w-logoWidth)/2,y,logoWidth,logoHeight,null);
            g.dispose();
        }
    }

    static void diamond(Graphics g, int x, int y, int r) {
        g.fillPolygon(new int[]{x-r,x,x+r,x}, new int[]{y,y-r,y,y+r}, 4);
    }
    static JPanel frame() {
        var panel = new JPanel(new BorderLayout(0, 12)) {
            protected void paintComponent(Graphics graphics) {
                Graphics2D g=(Graphics2D)graphics.create();
                int w=getWidth(), h=getHeight();
                g.setPaint(new GradientPaint(0,0,new Color(27,35,48,251),0,h,new Color(12,17,26,253)));
                g.fillRect(0,0,w,h);
                g.setColor(new Color(135,117,77));
                g.drawRect(2,2,w-5,h-5);
                g.setColor(GOLD);
                for (int x:new int[]{3,w-4}) for(int y:new int[]{3,h-4}) {
                    diamond(g,x,y,4);
                    g.drawLine(x,y,x+(x==3?28:-28),y);
                    g.drawLine(x,y,x,y+(y==3?16:-16));
                }
                g.dispose();
            }
        };
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(20,24,16,24));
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
                boolean active = primary && isEnabled() && !Boolean.TRUE.equals(getClientProperty("secondary"));
                boolean over = isEnabled() && getModel().isRollover();
                int w=getWidth(), h=getHeight();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setPaint(active ? new GradientPaint(0,0,over ? PALE : new Color(0xf5d796),0,h,GOLD) : (over ? LIT : BUTTON));
                if (getModel().isPressed()) g.setColor(active ? QUIET : SLOT);
                g.fillRoundRect(0,0,w,h,7,7);
                g.setColor(active ? PALE : (over ? GOLD : DIM));
                g.drawRoundRect(0,0,w-1,h-1,7,7);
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
        b.setBorder(new EmptyBorder(primary ? 13 : 9,primary ? 23 : 12,primary ? 13 : 9,primary ? 23 : 12));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    static void styleScrollBar(JScrollPane scroll,int step) {
        scroll.getVerticalScrollBar().setUnitIncrement(step);
        scroll.getVerticalScrollBar().setUI(new BasicScrollBarUI() {
            protected void configureScrollBarColors() { thumbColor=DIM; trackColor=PANEL; }
            protected JButton createDecreaseButton(int orientation) { return spacer(); }
            protected JButton createIncreaseButton(int orientation) { return spacer(); }
            private JButton spacer() { var b=new JButton(); b.setPreferredSize(new Dimension()); return b; }
        });
    }

    static JToggleButton choiceButton(String text) {
        var toggle=new JToggleButton(text) {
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
        return toggle;
    }

    static JButton symbol(String glyph, String name) {
        JButton b=button(glyph,false);
        b.setPreferredSize(new Dimension(36,36));
        b.setToolTipText(name);
        b.getAccessibleContext().setAccessibleName(name);
        b.setFont(BASE.deriveFont(21f));
        return b;
    }

    static void combo(JComboBox<?> box) {
        box.setBackground(SLOT);
        box.setBorder(new LineBorder(DIM));
        box.setUI(new BasicComboBoxUI() {
            protected JButton createArrowButton() {
                return new JButton() {
                    { setBorder(null); setFocusable(false); setOpaque(false); }
                    protected void paintComponent(Graphics graphics) {
                        graphics.setColor(SLOT);
                        graphics.fillRect(0,0,getWidth(),getHeight());
                        graphics.setColor(GOLD);
                        int x=getWidth()/2, y=getHeight()/2;
                        for (int i=0;i<2;i++) {
                            graphics.drawLine(x-5,y-2+i,x,y+2+i);
                            graphics.drawLine(x,y+2+i,x+5,y-2+i);
                        }
                    }
                };
            }
        });
        box.setRenderer(new DefaultListCellRenderer() {
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                setBackground(selected && index>=0 ? LIT : SLOT);
                setForeground(selected && index>=0 ? PALE : TEXT);
                if (value instanceof Instances.Installed item) {
                    setFont(BASE.deriveFont(13f));
                    setText(item.title().replaceFirst("^Exilecraft ", ""));
                }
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
