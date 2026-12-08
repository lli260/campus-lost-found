package ui;

import util.Icons;
import util.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/** 轻量提示条：操作成功后右上角浮出，2.4 秒后自动消失（不阻塞用户操作） */
public class Toast {

    public static final int INFO = 0;
    public static final int SUCCESS = 1;
    public static final int WARN = 2;
    public static final int ERROR = 3;

    public static void show(Component parent, String msg) { show(parent, msg, SUCCESS); }

    public static void show(Component parent, String msg, int kind) {
        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        Color color = colorOf(kind);
        String icon = iconOf(kind);

        JPanel panel = new JPanel(new BorderLayout(10, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(0x1E293B));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(),
                        getHeight(), getHeight()));
                g2.dispose();
            }
        };
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(11, 16, 11, 18));

        JLabel ic = new JLabel(Icons.of(icon, 18, color));
        JLabel text = new JLabel(msg);
        text.setFont(Theme.base());
        text.setForeground(Color.WHITE);
        panel.add(ic, BorderLayout.WEST);
        panel.add(text, BorderLayout.CENTER);

        JWindow win = new JWindow(owner);
        win.setFocusableWindowState(false);
        win.setBackground(new Color(0, 0, 0, 0));
        win.setContentPane(panel);
        win.pack();

        int w = win.getWidth(), h = win.getHeight();
        int y = 74;
        // 多条提示同时存在时纵向错开，避免重叠
        for (JWindow other : ACTIVE) y += other.getHeight() + 8;
        if (owner != null && owner.isShowing()) {
            win.setLocation(owner.getX() + owner.getWidth() - w - 28,
                    owner.getY() + y);
        } else {
            Dimension sc = Toolkit.getDefaultToolkit().getScreenSize();
            win.setLocation(sc.width - w - 28, y);
        }
        win.setVisible(true);
        ACTIVE.add(win);

        Timer timer = new Timer(2400, e -> {
            ACTIVE.remove(win);
            win.dispose();
        });
        timer.setRepeats(false);
        timer.start();
    }

    /** 当前仍在展示的提示条（仅 EDT 访问），用于多条提示纵向错开 */
    private static final java.util.List<JWindow> ACTIVE = new java.util.ArrayList<>();

    private static Color colorOf(int kind) {
        switch (kind) {
            case SUCCESS: return new Color(0x34D399);
            case WARN:    return new Color(0xFBBF24);
            case ERROR:   return new Color(0xF87171);
            default:      return new Color(0xA5B4FC);
        }
    }

    private static String iconOf(int kind) {
        switch (kind) {
            case SUCCESS: return "checkCircle";
            case WARN:    return "info";
            case ERROR:   return "close";
            default:      return "info";
        }
    }
}
