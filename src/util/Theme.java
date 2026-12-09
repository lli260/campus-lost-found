package util;

import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.geom.RoundRectangle2D;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 全局界面主题（前端样式库）：配色、字体、圆角按钮、输入框、徽章、
 * 卡片、表格、滚动条等。所有 UI 组件都从这里取样式，保证全站视觉统一。
 */
public class Theme {

    /* ======================= 配色 ======================= */
    public static final Color BG          = new Color(0xF4F6FB);
    public static final Color CARD        = Color.WHITE;
    public static final Color SIDEBAR     = new Color(0x171C33);
    public static final Color SIDEBAR_B   = new Color(0x252D50);
    public static final Color SIDE_ON     = new Color(0x4F46E5);
    public static final Color SIDE_OFF    = new Color(0x2B3358);
    public static final Color ACCENT      = new Color(0x4F46E5);
    public static final Color ACCENT_L    = new Color(0x6366F1);
    public static final Color ACCENT_D    = new Color(0x4338CA);
    public static final Color ACCENT_SOFT = new Color(0xEEF0FF);
    public static final Color SUCCESS     = new Color(0x10B981);
    public static final Color DANGER      = new Color(0xEF4444);
    public static final Color WARNING     = new Color(0xF59E0B);
    public static final Color INFO        = new Color(0x8B5CF6);
    public static final Color GRAY        = new Color(0x94A3B8);
    public static final Color TEXT        = new Color(0x0F172A);
    public static final Color TEXT_SUB    = new Color(0x64748B);
    public static final Color TEXT_MUTE   = new Color(0x94A3B8);
    public static final Color BORDER      = new Color(0xE2E8F0);
    public static final Color STRIPE      = new Color(0xFAFBFD);
    public static final Color HOVER       = new Color(0xF3F6FF);
    public static final Color SEL         = new Color(0xE7EAFF);

    /* ======================= 字体 ======================= */
    private static final String FAMILY = pickFamily();

    private static String pickFamily() {
        String[] want = {"Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC",
                "Noto Sans CJK SC", "Source Han Sans SC", "SimHei"};
        String[] have = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getAvailableFontFamilyNames();
        for (String w : want) {
            for (String h : have) {
                if (h.equalsIgnoreCase(w)) return w;
            }
        }
        return "SansSerif";
    }

    public static Font font(int size, boolean bold) {
        return new Font(FAMILY, bold ? Font.BOLD : Font.PLAIN, size);
    }

    public static Font base()      { return font(14, false); }
    public static Font bold()      { return font(14, true); }
    public static Font small()     { return font(12, false); }
    public static Font smallBold() { return font(12, true); }
    public static Font h1()        { return font(24, true); }
    public static Font h2()        { return font(18, true); }
    public static Font h3()        { return font(15, true); }
    public static Font num()       { return font(28, true); }
    public static Font title()     { return h1(); }

    /* ======================= 颜色工具 ======================= */
    /** 向白色混合 */
    public static Color tint(Color c, double a) {
        return new Color(
                (int) Math.round(c.getRed() + (255 - c.getRed()) * a),
                (int) Math.round(c.getGreen() + (255 - c.getGreen()) * a),
                (int) Math.round(c.getBlue() + (255 - c.getBlue()) * a));
    }

    /** 向黑色混合 */
    public static Color shade(Color c, double a) {
        return new Color(
                (int) Math.round(c.getRed() * (1 - a)),
                (int) Math.round(c.getGreen() * (1 - a)),
                (int) Math.round(c.getBlue() * (1 - a)));
    }

    public static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }

    /* ======================= 状态 / 类型 映射 ======================= */
    private static final Map<String, String> LABELS = new LinkedHashMap<>();
    private static final Map<String, Color> COLORS = new LinkedHashMap<>();

    static {
        LABELS.put("LOST", "失物登记");      COLORS.put("LOST", DANGER);
        LABELS.put("FOUND", "拾物招领");     COLORS.put("FOUND", SUCCESS);
        LABELS.put("OPEN", "待认领");        COLORS.put("OPEN", WARNING);
        LABELS.put("CLAIMING", "认领中");    COLORS.put("CLAIMING", ACCENT);
        LABELS.put("RESOLVED", "已找回");    COLORS.put("RESOLVED", SUCCESS);
        LABELS.put("CLOSED", "已下架");      COLORS.put("CLOSED", GRAY);
        LABELS.put("PENDING", "待处理");     COLORS.put("PENDING", WARNING);
        LABELS.put("APPROVED", "已通过");    COLORS.put("APPROVED", SUCCESS);
        LABELS.put("REJECTED", "已拒绝");    COLORS.put("REJECTED", GRAY);
        LABELS.put("CANCELLED", "已撤销");   COLORS.put("CANCELLED", GRAY);
        LABELS.put("ACTIVE", "正常");        COLORS.put("ACTIVE", SUCCESS);
        LABELS.put("DISABLED", "已停用");    COLORS.put("DISABLED", GRAY);
        LABELS.put("STUDENT", "学生");       COLORS.put("STUDENT", INFO);
        LABELS.put("ADMIN", "管理员");       COLORS.put("ADMIN", ACCENT);
    }

    public static String chipText(String key) {
        String t = LABELS.get(key);
        return t == null ? key : t;
    }

    public static Color chipColor(String key) {
        return COLORS.get(key);
    }

    /* ======================= 全局初始化 ======================= */
    public static void initGlobal() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) { }

        Font f = base();
        UIManager.put("OptionPane.messageFont", f);
        UIManager.put("OptionPane.buttonFont", bold());
        UIManager.put("OptionPane.background", CARD);
        UIManager.put("OptionPane.messageForeground", TEXT);
        UIManager.put("OptionPane.yesButtonText", "确定");
        UIManager.put("OptionPane.noButtonText", "取消");
        UIManager.put("OptionPane.okButtonText", "确定");
        UIManager.put("OptionPane.cancelButtonText", "取消");
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("Table.focusCellHighlightBorder",
                BorderFactory.createEmptyBorder());
        UIManager.put("ToolTip.background", new Color(0x1E293B));
        UIManager.put("ToolTip.foreground", Color.WHITE);
        UIManager.put("ToolTip.font", small());
        UIManager.put("TextField.caretForeground", TEXT);
        UIManager.put("PasswordField.caretForeground", TEXT);

        for (Enumeration<Object> e = UIManager.getDefaults().keys(); e.hasMoreElements(); ) {
            Object key = e.nextElement();
            Object val = UIManager.get(key);
            if (val instanceof Font) UIManager.put(key, f);
        }
    }

    /* ======================= 圆角线条边框 ======================= */
    public static class FieldBorder extends AbstractBorder {
        private final Color line;
        private final int radius;
        private final int thick;
        private final Insets insets;

        public FieldBorder(Color line, int radius, int thick, Insets insets) {
            this.line = line;
            this.radius = radius;
            this.thick = thick;
            this.insets = insets;
        }

        @Override public Insets getBorderInsets(Component c) { return insets; }

        @Override public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(line);
            g2.setStroke(new BasicStroke(thick));
            float t = thick / 2f;
            g2.draw(new RoundRectangle2D.Float(x + t, y + t, w - thick, h - thick, radius, radius));
            g2.dispose();
        }
    }

    /* ======================= 卡片 ======================= */
    /** 圆角 + 柔和投影的白色卡片容器 */
    public static class CardPanel extends JPanel {
        private int radius = 16;
        private boolean shadow = true;
        private Color fill = CARD;
        private Color line = BORDER;
        private final int pad = 8;

        public CardPanel() { this(new BorderLayout()); }

        public CardPanel(LayoutManager lm) {
            super(lm);
            setOpaque(false);
        }

        public CardPanel radius(int r) { this.radius = r; return this; }
        public CardPanel fill(Color c) { this.fill = c; return this; }
        public CardPanel line(Color c) { this.line = c; return this; }
        public CardPanel noShadow() { this.shadow = false; return this; }

        public CardPanel padding(int v, int h) {
            int p = shadow ? pad : 0;
            setBorder(BorderFactory.createEmptyBorder(p + v, p + h, p + v, p + h));
            return this;
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            int p = shadow ? pad : 0;
            float x = p, y = p, w = getWidth() - 2f * p, h = getHeight() - 2f * p;
            if (shadow) {
                for (int i = 6; i >= 1; i--) {
                    g2.setColor(new Color(15, 23, 42, Math.max(1, (int) (6.5 * (7 - i) / 6.0))));
                    g2.fill(new RoundRectangle2D.Float(x - i, y - i + 2, w + 2 * i, h + 2 * i,
                            radius + i, radius + i));
                }
            }
            g2.setColor(fill);
            g2.fill(new RoundRectangle2D.Float(x, y, w, h, radius, radius));
            if (line != null) {
                g2.setColor(line);
                g2.setStroke(new BasicStroke(1f));
                g2.draw(new RoundRectangle2D.Float(x + .5f, y + .5f, w - 1f, h - 1f, radius, radius));
            }
            g2.dispose();
        }
    }

    /** 带标题的白色卡片（内容加到 CENTER） */
    public static CardPanel card(String title) { return card(title, null); }

    public static CardPanel card(String title, String sub) {
        CardPanel p = new CardPanel(new BorderLayout(0, 12));
        p.padding(16, 18);
        if (title != null) p.add(cardHeader(title, sub), BorderLayout.NORTH);
        return p;
    }

    /** 卡片标题栏：左侧强调色竖条 + 标题，右侧可放副标题 */
    public static JPanel cardHeader(String title, String sub) {
        JPanel h = new JPanel(new BorderLayout(10, 0));
        h.setOpaque(false);

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        JPanel bar = new JPanel();
        bar.setOpaque(false);
        bar.setPreferredSize(new Dimension(4, 18));
        bar.setMaximumSize(new Dimension(4, 18));
        bar.setBorder(new FieldBorder(ACCENT, 2, 4, new Insets(0, 0, 0, 0)));
        JLabel t = new JLabel(title);
        t.setFont(h3());
        t.setForeground(TEXT);
        left.add(bar);
        left.add(t);
        h.add(left, BorderLayout.WEST);

        if (sub != null) {
            JLabel s = new JLabel(sub);
            s.setFont(small());
            s.setForeground(TEXT_MUTE);
            h.add(s, BorderLayout.EAST);
        }
        return h;
    }

    /** 统计数字卡片：左侧数字 + 说明，右侧彩色图标 */
    public static CardPanel statCard(String label, String value, Color color, String iconKey) {
        CardPanel p = new CardPanel(new BorderLayout(10, 0));
        p.padding(14, 16);
        p.setPreferredSize(new Dimension(0, 96));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        JLabel v = new JLabel(value);
        v.setFont(num());
        v.setForeground(TEXT);
        v.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel l = new JLabel(label);
        l.setFont(small());
        l.setForeground(TEXT_SUB);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(v);
        left.add(Box.createVerticalStrut(2));
        left.add(l);

        p.add(left, BorderLayout.CENTER);
        p.add(iconBadge(iconKey, color, 46), BorderLayout.EAST);
        return p;
    }

    /** 圆角图标底板 */
    public static JPanel iconBadge(String iconKey, Color color, int size) {
        JPanel p = new JPanel(new GridBagLayout()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(tint(color, 0.86));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 14, 14));
                g2.dispose();
            }
        };
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(size, size));
        p.setMinimumSize(new Dimension(size, size));
        if (iconKey != null) {
            JLabel ic = new JLabel(Icons.of(iconKey, (int) (size * 0.5), color));
            p.add(ic);
        }
        return p;
    }

    /* ======================= 徽章 ======================= */
    /** 圆角胶囊徽章：浅色底 + 彩色文字 */
    public static class Chip extends JComponent {
        private String text;
        private Color color;

        public Chip(String key) {
            this(chipText(key), chipColor(key) == null ? GRAY : chipColor(key));
        }

        public Chip(String text, Color color) {
            this.text = text;
            this.color = color;
            setFont(smallBold());
        }

        public void setChip(String text, Color color) {
            this.text = text;
            this.color = color;
            repaint();
        }

        @Override public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(getFont());
            return new Dimension(fm.stringWidth(text) + 22, 24);
        }

        @Override public Dimension getMaximumSize() { return getPreferredSize(); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g2.setColor(tint(color, 0.87));
            g2.fill(new RoundRectangle2D.Float(0, 0, w, h, h, h));
            g2.setColor(color);
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text, (w - fm.stringWidth(text)) / 2f,
                    (h + fm.getAscent() - fm.getDescent()) / 2f);
            g2.dispose();
        }
    }

    public static Chip chip(String key) { return new Chip(key); }

    /* ======================= 按钮 ======================= */
    /** 圆角按钮：填充色 / 描边 / 纯文字三种形态，带悬停与按下反馈 */
    public static class RButton extends JButton {
        private Color fill;
        private Color textColor;
        private boolean outline;
        private int radius = 12;
        private Icon icon;

        public RButton(String text, Color fill, Color textColor, boolean outline, Icon icon, int radius) {
            super(text);
            this.fill = fill;
            this.textColor = textColor;
            this.outline = outline;
            this.icon = icon;
            this.radius = radius;
            setFont(bold());
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        }

        public RButton icon(String key) {
            this.icon = Icons.of(key, 16, textColor);
            return this;
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            boolean dis = !isEnabled();
            boolean over = getModel().isRollover();
            boolean press = getModel().isPressed();

            Color bg;
            if (fill == null) {                       // 纯文字按钮
                bg = over ? HOVER : null;
            } else if (outline) {
                bg = dis ? new Color(0xF8FAFC) : (press ? SEL : (over ? HOVER : fill));
            } else {
                bg = dis ? tint(fill, 0.55) : (press ? shade(fill, 0.14) : (over ? tint(fill, 0.12) : fill));
            }
            if (bg != null) {
                g2.setColor(bg);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), radius, radius));
            }
            if (outline) {
                g2.setColor(dis ? BORDER : (over ? tint(textColor, 0.45) : BORDER));
                g2.setStroke(new BasicStroke(1f));
                g2.draw(new RoundRectangle2D.Float(.5f, .5f, getWidth() - 1f, getHeight() - 1f,
                        radius, radius));
            }

            String text = getText();
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            int iconW = icon == null ? 0 : icon.getIconWidth() + 6;
            int total = iconW + fm.stringWidth(text);
            int x = (getWidth() - total) / 2;
            int cy = getHeight() / 2;
            Color tc = dis ? TEXT_MUTE : textColor;
            if (icon != null) {
                icon.paintIcon(this, g2, x, cy - icon.getIconHeight() / 2);
                x += iconW;
            }
            g2.setColor(tc);
            g2.drawString(text, x, cy + (fm.getAscent() - fm.getDescent()) / 2);
            g2.dispose();
        }
    }

    public static JButton primary(String t) { return new RButton(t, ACCENT, Color.WHITE, false, null, 12); }
    public static JButton danger(String t)  { return new RButton(t, DANGER, Color.WHITE, false, null, 12); }
    public static JButton success(String t) { return new RButton(t, SUCCESS, Color.WHITE, false, null, 12); }
    public static JButton ghost(String t)   { return new RButton(t, CARD, TEXT, true, null, 12); }
    public static JButton link(String t, Color c) { return new RButton(t, null, c, false, null, 10); }

    /* ======================= 输入控件 ======================= */
    public static void styleInput(JComponent c) {
        c.setFont(base());
        c.setForeground(TEXT);
        c.setBackground(Color.WHITE);
        Insets normal = new Insets(7, 12, 7, 12);
        Insets focus = new Insets(6, 11, 6, 11);
        c.setBorder(new FieldBorder(BORDER, 10, 1, normal));
        c.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) {
                c.setBorder(new FieldBorder(ACCENT_L, 10, 2, focus));
            }

            @Override public void focusLost(FocusEvent e) {
                c.setBorder(new FieldBorder(BORDER, 10, 1, normal));
            }
        });
    }

    public static JTextField textField(int cols) {
        JTextField f = new JTextField(cols);
        styleInput(f);
        return f;
    }

    public static JPasswordField passwordField(int cols) {
        JPasswordField f = new JPasswordField(cols);
        styleInput(f);
        return f;
    }

    public static JTextArea textArea(int rows, int cols) {
        JTextArea a = new JTextArea(rows, cols);
        a.setFont(base());
        a.setForeground(TEXT);
        a.setBackground(Color.WHITE);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        return a;
    }

    /** 带圆角边框的多行文本框（返回带边框的滚动面板） */
    public static JScrollPane areaScroll(JTextArea area, int height) {
        JScrollPane sp = new JScrollPane(area);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.setBorder(new FieldBorder(BORDER, 10, 1, new Insets(8, 12, 8, 12)));
        sp.setPreferredSize(new Dimension(0, height));
        // GridBagLayout 按最小尺寸分配行高，必须同时限定最小高度，否则文本框会被压扁
        sp.setMinimumSize(new Dimension(0, height));
        styleScrollBar(sp.getVerticalScrollBar());
        return sp;
    }

    public static JComboBox<String> comboBox(String[] items) {
        JComboBox<String> cb = new JComboBox<>(items);
        styleCombo(cb);
        return cb;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void styleCombo(JComboBox cb) {
        cb.setFont(base());
        cb.setForeground(TEXT);
        cb.setBackground(Color.WHITE);
        cb.setOpaque(false);
        cb.setBorder(new FieldBorder(BORDER, 10, 1, new Insets(4, 8, 4, 6)));
        cb.setUI(new BasicComboBoxUI() {
            @Override protected JButton createArrowButton() {
                JButton b = new JButton() {
                    @Override protected void paintComponent(Graphics g) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                RenderingHints.VALUE_ANTIALIAS_ON);
                        g2.setColor(TEXT_SUB);
                        g2.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND,
                                BasicStroke.JOIN_ROUND));
                        int cx = getWidth() / 2, cy = getHeight() / 2;
                        g2.drawLine(cx - 4, cy - 2, cx, cy + 2);
                        g2.drawLine(cx, cy + 2, cx + 4, cy - 2);
                        g2.dispose();
                    }
                };
                b.setOpaque(false);
                b.setContentAreaFilled(false);
                b.setBorderPainted(false);
                b.setFocusPainted(false);
                b.setPreferredSize(new Dimension(28, 0));
                return b;
            }

            @Override public void paintCurrentValueBackground(Graphics g, Rectangle bounds,
                                                              boolean hasFocus) { }
        });
        cb.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value,
                                                                    int index, boolean sel, boolean foc) {
                Component c = super.getListCellRendererComponent(list, value, index, sel, foc);
                ((JLabel) c).setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));
                if (sel) {
                    c.setBackground(SEL);
                    c.setForeground(TEXT);
                } else {
                    c.setBackground(Color.WHITE);
                    c.setForeground(TEXT);
                }
                return c;
            }
        });
    }

    /** 日期时间选择器 */
    public static JSpinner dateSpinner(java.util.Date value) {
        JSpinner sp = new JSpinner(new SpinnerDateModel(value, null, null,
                java.util.Calendar.MINUTE));
        sp.setEditor(new JSpinner.DateEditor(sp, "yyyy-MM-dd HH:mm"));
        JFormattedTextField tf = ((JSpinner.DateEditor) sp.getEditor()).getTextField();
        styleInput(tf);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        return sp;
    }

    /* ======================= 滚动条 ======================= */
    public static void styleScrollBar(JScrollBar bar) {
        bar.setUI(new BasicScrollBarUI() {
            @Override protected void configureScrollBarColors() {
                thumbColor = new Color(0xC8D2E0);
                trackColor = new Color(0, 0, 0, 0);
            }

            @Override protected Dimension getMinimumThumbSize() { return new Dimension(8, 36); }

            @Override protected JButton createDecreaseButton(int orientation) { return zero(); }

            @Override protected JButton createIncreaseButton(int orientation) { return zero(); }

            @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) { }

            @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(isThumbRollover() ? new Color(0xA3B0C4) : new Color(0xC8D2E0));
                g2.fill(new RoundRectangle2D.Float(r.x + 2, r.y + 2, r.width - 4,
                        r.height - 4, 8, 8));
                g2.dispose();
            }

            private JButton zero() {
                JButton b = new JButton();
                b.setPreferredSize(new Dimension(0, 0));
                b.setMinimumSize(new Dimension(0, 0));
                b.setMaximumSize(new Dimension(0, 0));
                return b;
            }
        });
        bar.setOpaque(false);
        bar.setPreferredSize(new Dimension(10, 10));
        bar.setUnitIncrement(18);
    }

    /** 无边框滚动面板 */
    public static JScrollPane scroll(Component c) {
        JScrollPane sp = new JScrollPane(c);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        styleScrollBar(sp.getVerticalScrollBar());
        styleScrollBar(sp.getHorizontalScrollBar());
        return sp;
    }

    /* ======================= 表格 ======================= */
    public static void styleTable(JTable table) {
        table.setFont(base());
        table.setRowHeight(42);
        table.setFillsViewportHeight(true);
        table.setBackground(Color.WHITE);
        table.setOpaque(true);
        table.setSelectionBackground(SEL);
        table.setSelectionForeground(TEXT);
        table.setGridColor(BORDER);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setAutoCreateRowSorter(true);
        table.setFocusable(false);
        table.setBorder(BorderFactory.createEmptyBorder());
        table.setDefaultRenderer(Object.class, new CellRenderer());

        JTableHeader header = table.getTableHeader();
        header.setPreferredSize(new Dimension(0, 40));
        header.setReorderingAllowed(false);
        header.setBackground(new Color(0xF8FAFC));
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER));
        header.setDefaultRenderer(new HeaderRenderer());

        table.putClientProperty("hoverRow", -1);
        table.addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                int r = table.rowAtPoint(e.getPoint());
                Object cur = table.getClientProperty("hoverRow");
                if (cur == null || (int) cur != r) {
                    table.putClientProperty("hoverRow", r);
                    table.repaint();
                }
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseExited(MouseEvent e) {
                table.putClientProperty("hoverRow", -1);
                table.repaint();
            }
        });
    }

    /** 指定各列首选宽度（按比例撑满表格） */
    public static void columnWidths(JTable table, int... widths) {
        for (int i = 0; i < widths.length && i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
    }

    private static String fit(String s, FontMetrics fm, int maxW) {
        if (fm.stringWidth(s) <= maxW) return s;
        String dots = "…";
        int w = fm.stringWidth(dots);
        int i = 0;
        while (i < s.length() && fm.stringWidth(s.substring(0, i + 1)) + w <= maxW) i++;
        return s.substring(0, Math.max(0, i)) + dots;
    }

    /** 数据单元格：枚举值渲染成彩色胶囊，数字居中，其余左对齐 */
    public static class CellRenderer extends JComponent implements TableCellRenderer {
        private Object value;
        private boolean sel;
        private int row;
        private boolean hover;

        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean isSel,
                                                                 boolean foc, int r, int c) {
            value = v;
            sel = isSel;
            row = r;
            Object h = t.getClientProperty("hoverRow");
            hover = h instanceof Integer && (Integer) h == r;
            return this;
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g2.setColor(sel ? SEL : (hover ? HOVER : (row % 2 == 0 ? Color.WHITE : STRIPE)));
            g2.fillRect(0, 0, w, h);
            g2.setClip(0, 0, w, h);

            String s = value == null ? "" : value.toString();
            Color chip = chipColor(s);
            if (chip != null) {
                g2.setFont(smallBold());
                FontMetrics fm = g2.getFontMetrics();
                String text = chipText(s);
                int cw = fm.stringWidth(text) + 20, ch = 22;
                int x = (w - cw) / 2, y = (h - ch) / 2;
                g2.setColor(tint(chip, 0.87));
                g2.fill(new RoundRectangle2D.Float(x, y, cw, ch, ch, ch));
                g2.setColor(chip);
                g2.drawString(text, x + 10, y + (ch + fm.getAscent() - fm.getDescent()) / 2f);
            } else {
                g2.setFont(base());
                FontMetrics fm = g2.getFontMetrics();
                g2.setColor(TEXT);
                boolean center = value instanceof Number;
                String text = fit(s, fm, w - 24);
                float baseline = (h + fm.getAscent() - fm.getDescent()) / 2f;
                if (center) {
                    g2.drawString(text, (w - fm.stringWidth(text)) / 2f, baseline);
                } else {
                    g2.drawString(text, 12, baseline);
                }
            }
            g2.dispose();
        }
    }

    /** 表头渲染器：浅灰底 + 次要色文字 + 排序箭头 */
    public static class HeaderRenderer extends JComponent implements TableCellRenderer {
        private String text;

        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                                 boolean foc, int r, int c) {
            String arrow = "";
            if (t.getRowSorter() != null) {
                List<? extends RowSorter.SortKey> keys = t.getRowSorter().getSortKeys();
                for (RowSorter.SortKey k : keys) {
                    if (k.getColumn() == c) {
                        arrow = k.getSortOrder() == SortOrder.ASCENDING ? "  ▲"
                                : (k.getSortOrder() == SortOrder.DESCENDING ? "  ▼" : "");
                    }
                }
            }
            text = (v == null ? "" : v.toString()) + arrow;
            return this;
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g2.setColor(new Color(0xF8FAFC));
            g2.fillRect(0, 0, w, h);
            g2.setColor(BORDER);
            g2.drawLine(0, h - 1, w, h - 1);
            g2.setFont(smallBold());
            g2.setColor(TEXT_SUB);
            FontMetrics fm = g2.getFontMetrics();
            String t = fit(text, fm, w - 20);
            g2.drawString(t, 12, (h + fm.getAscent() - fm.getDescent()) / 2f);
            g2.dispose();
        }
    }

    /* ======================= 列表 ======================= */
    public static void styleList(JList<?> list) {
        list.setFont(base());
        list.setBackground(Color.WHITE);
        list.setSelectionBackground(SEL);
        list.setSelectionForeground(TEXT);
        list.setBorder(BorderFactory.createEmptyBorder());
    }

    /** 两行列表渲染器：主标题 + 次要信息，选中项为圆角高亮 */
    public static class TwoLineRenderer extends JComponent implements ListCellRenderer<Object> {
        private final Function<Object, String[]> text;
        private String[] cur = new String[0];
        private boolean sel;

        public TwoLineRenderer(Function<Object, String[]> text) { this.text = text; }

        @Override public Component getListCellRendererComponent(JList<?> l, Object value, int index,
                                                                boolean isSel, boolean foc) {
            String[] t = text.apply(value);
            cur = t == null ? new String[0] : t;
            sel = isSel;
            return this;
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            if (sel) {
                g2.setColor(SEL);
                g2.fill(new RoundRectangle2D.Float(4, 3, w - 8, h - 6, 10, 10));
            }
            g2.setClip(0, 0, w, h);
            String main = cur.length > 0 ? cur[0] : "";
            String sub = cur.length > 1 ? cur[1] : null;
            if (sub == null || sub.isEmpty()) {
                g2.setFont(base());
                FontMetrics fm = g2.getFontMetrics();
                g2.setColor(TEXT);
                g2.drawString(fit(main, fm, w - 28), 14, (h + fm.getAscent() - fm.getDescent()) / 2f);
            } else {
                g2.setFont(bold());
                FontMetrics fm = g2.getFontMetrics();
                g2.setColor(TEXT);
                g2.drawString(fit(main, fm, w - 28), 14, h / 2f - 3);
                g2.setFont(small());
                FontMetrics fm2 = g2.getFontMetrics();
                g2.setColor(TEXT_SUB);
                g2.drawString(fit(sub, fm2, w - 28), 14, h / 2f + fm2.getAscent() + 1);
            }
            g2.dispose();
        }
    }

    /* ======================= 小组件 ======================= */
    public static JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setFont(bold());
        l.setForeground(TEXT);
        return l;
    }

    public static JLabel hint(String text) {
        JLabel l = new JLabel(text);
        l.setFont(small());
        l.setForeground(TEXT_MUTE);
        return l;
    }

    /** 表单字段：标题 + 控件，垂直排列 */
    public static JPanel field(String title, JComponent input) {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setOpaque(false);
        JLabel l = new JLabel(title);
        l.setFont(smallBold());
        l.setForeground(TEXT_SUB);
        p.add(l, BorderLayout.NORTH);
        p.add(input, BorderLayout.CENTER);
        return p;
    }

    /** 空数据占位 */
    public static JLabel empty(String text) {
        JLabel l = new JLabel(text, SwingConstants.CENTER);
        l.setFont(base());
        l.setForeground(TEXT_MUTE);
        l.setBorder(BorderFactory.createEmptyBorder(26, 0, 26, 0));
        return l;
    }

    /** 水平分隔线 */
    public static JPanel divider() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(0, 1));
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        p.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER));
        return p;
    }
}
