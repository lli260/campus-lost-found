package util;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;

/** 全局界面主题：配色、字体、按钮、表格"状态徽章"渲染器、统计卡片等 */
public class Theme {

    /* ---------------- 配色 ---------------- */
    public static final Color BG        = new Color(0xF3F5F9);
    public static final Color CARD      = Color.WHITE;
    public static final Color SIDEBAR   = new Color(0x2B3A55);
    public static final Color SIDE_ON   = new Color(0x4A6CF7);
    public static final Color SIDE_OFF  = new Color(0x3A4C6E);
    public static final Color ACCENT    = new Color(0x4A6CF7);
    public static final Color ACCENT_D  = new Color(0x3B56C4);
    public static final Color SUCCESS   = new Color(0x27AE60);
    public static final Color DANGER    = new Color(0xE74C3C);
    public static final Color WARNING   = new Color(0xF39C12);
    public static final Color INFO      = new Color(0x9B59B6);
    public static final Color GRAY      = new Color(0x95A5A6);
    public static final Color TEXT      = new Color(0x2C3E50);
    public static final Color TEXT_SUB  = new Color(0x8A97A8);
    public static final Color BORDER    = new Color(0xE1E6EF);
    public static final Color STRIPE    = new Color(0xF7F9FC);

    public static Font base()   { return new Font("Microsoft YaHei UI", Font.PLAIN, 14); }
    public static Font bold()   { return new Font("Microsoft YaHei UI", Font.BOLD, 14); }
    public static Font title()  { return new Font("Microsoft YaHei UI", Font.BOLD, 20); }
    public static Font small()  { return new Font("Microsoft YaHei UI", Font.PLAIN, 12); }

    /* ---------------- 状态/类型 中文与配色 ---------------- */
    private static final Map<String, String> LABELS = new LinkedHashMap<>();
    private static final Map<String, Color>  COLORS = new LinkedHashMap<>();
    static {
        LABELS.put("LOST", "失物登记");   COLORS.put("LOST", DANGER);
        LABELS.put("FOUND", "拾物招领");  COLORS.put("FOUND", SUCCESS);
        LABELS.put("OPEN", "待认领");     COLORS.put("OPEN", WARNING);
        LABELS.put("CLAIMING", "认领中"); COLORS.put("CLAIMING", ACCENT);
        LABELS.put("RESOLVED", "已找回"); COLORS.put("RESOLVED", SUCCESS);
        LABELS.put("CLOSED", "已下架");   COLORS.put("CLOSED", GRAY);
        LABELS.put("PENDING", "待处理");  COLORS.put("PENDING", WARNING);
        LABELS.put("APPROVED", "已通过"); COLORS.put("APPROVED", SUCCESS);
        LABELS.put("REJECTED", "已拒绝"); COLORS.put("REJECTED", GRAY);
        LABELS.put("ACTIVE", "正常");     COLORS.put("ACTIVE", SUCCESS);
        LABELS.put("DISABLED", "已停用"); COLORS.put("DISABLED", GRAY);
        LABELS.put("STUDENT", "学生");    COLORS.put("STUDENT", INFO);
        LABELS.put("ADMIN", "管理员");    COLORS.put("ADMIN", ACCENT);
    }

    public static String chipText(String key) {
        String t = LABELS.get(key);
        return t == null ? key : t;
    }

    public static Color chipColor(String key) {
        return COLORS.get(key);
    }

    /* ---------------- 全局初始化 ---------------- */
    public static void initGlobal() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) { }
        Font f = base();
        UIManager.put("OptionPane.messageFont", f);
        UIManager.put("OptionPane.buttonFont", f);
        UIManager.put("OptionPane.yesButtonText", "确定");
        UIManager.put("OptionPane.noButtonText", "取消");
        UIManager.put("OptionPane.okButtonText", "确定");
        UIManager.put("OptionPane.cancelButtonText", "取消");
        for (Enumeration<Object> e = UIManager.getDefaults().keys(); e.hasMoreElements(); ) {
            Object key = e.nextElement();
            Object val = UIManager.get(key);
            if (val instanceof Font) UIManager.put(key, f);
        }
    }

    /* ---------------- 按钮 ---------------- */
    /** 圆角按钮，outline=true 时为白底描边次按钮 */
    public static JButton button(String text, Color bg, boolean outline) {
        final Color baseBg = bg;
        final Color hoverBg = outline ? STRIPE : bg.darker();
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                g2.dispose();
                super.paintComponent(g);
            }
            @Override protected void paintBorder(Graphics g) { }
            @Override public void updateUI() { super.updateUI(); setOpaque(false); }
        };
        b.setFont(bold());
        b.setBackground(baseBg);
        b.setForeground(outline ? TEXT : Color.WHITE);
        b.setFocusPainted(false);
        b.setContentAreaFilled(false);
        b.setOpaque(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createEmptyBorder(8, 18, 8, 18));
        if (outline) {
            b.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(BORDER, 1, true),
                    BorderFactory.createEmptyBorder(7, 17, 7, 17)));
        }
        b.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { b.setBackground(hoverBg); }
            @Override public void mouseExited(MouseEvent e)  { b.setBackground(baseBg); }
        });
        return b;
    }

    public static JButton primary(String t) { return button(t, ACCENT, false); }
    public static JButton danger(String t)  { return button(t, DANGER, false); }
    public static JButton success(String t) { return button(t, SUCCESS, false); }
    public static JButton ghost(String t)   { return button(t, CARD, true); }

    /* ---------------- 面板/标签 ---------------- */
    /** 带标题的白色卡片 */
    public static JPanel card(String title) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(CARD);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)));
        if (title != null) {
            JLabel t = new JLabel(title);
            t.setFont(bold());
            t.setForeground(TEXT);
            t.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
            p.add(t, BorderLayout.NORTH);
        }
        return p;
    }

    /** 统计数字卡片 */
    public static JPanel statCard(String label, String value, Color color) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(CARD);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(14, 18, 14, 18)));
        JLabel v = new JLabel(value);
        v.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 26));
        v.setForeground(color);
        v.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel l = new JLabel(label);
        l.setFont(small());
        l.setForeground(TEXT_SUB);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(v);
        p.add(Box.createVerticalStrut(2));
        p.add(l);
        return p;
    }

    /* ---------------- 表格样式 ---------------- */
    public static void styleTable(JTable table) {
        table.setFont(base());
        table.setRowHeight(34);
        table.setFillsViewportHeight(true);
        table.setBackground(Color.WHITE);
        table.setSelectionBackground(new Color(0xE8EEFC));
        table.setSelectionForeground(TEXT);
        table.setGridColor(STRIPE);
        table.setShowGrid(true);
        table.setAutoCreateRowSorter(true);
        table.setDefaultRenderer(Object.class, new ChipRenderer());
        JTableHeader header = table.getTableHeader();
        header.setPreferredSize(new Dimension(0, 36));
        header.setBackground(new Color(0xEEF1F7));
        header.setFont(bold());
        header.setForeground(TEXT);
        header.setReorderingAllowed(false);
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(
                    JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                Component comp = super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                comp.setBackground(new Color(0xEEF1F7));
                comp.setForeground(TEXT);
                comp.setFont(bold());
                ((JLabel) comp).setHorizontalAlignment(CENTER);
                ((JLabel) comp).setBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, ACCENT));
                return comp;
            }
        });
    }

    /** 单元格渲染器：枚举值显示为彩色徽章，其余正常显示（斑马纹） */
    public static class ChipRenderer extends DefaultTableCellRenderer {
        public ChipRenderer() { setOpaque(true); }
        @Override public Component getTableCellRendererComponent(
                JTable table, Object value, boolean sel, boolean foc, int row, int col) {
            super.getTableCellRendererComponent(table, value, sel, foc, row, col);
            String s = value == null ? "" : value.toString();
            Color chip = chipColor(s);
            if (chip != null) {
                setText(chipText(s));
                setBackground(sel ? table.getSelectionBackground() : chip);
                setForeground(Color.WHITE);
                setHorizontalAlignment(CENTER);
                setFont(base().deriveFont(Font.BOLD, 12f));
            } else {
                setBackground(sel ? table.getSelectionBackground()
                                  : (row % 2 == 0 ? Color.WHITE : STRIPE));
                setForeground(sel ? table.getSelectionForeground() : TEXT);
                setHorizontalAlignment(LEFT);
                setFont(base());
            }
            setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
            return this;
        }
    }
}
