package ui;

import dao.LogDAO;
import model.User;
import util.Theme;

import javax.swing.*;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;

/** 主窗口：左侧深色导航 + 右侧内容卡片 */
public class MainFrame extends JFrame {

    private final User user;
    private final JPanel content = new JPanel(new CardLayout());
    private final Map<String, JPanel> cards = new LinkedHashMap<>();
    private final Map<JButton, String> navMap = new LinkedHashMap<>();

    public MainFrame(User user) {
        this.user = user;
        setTitle("校园失物招领系统 - " + user.displayName());
        setSize(1180, 720);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setMinimumSize(new Dimension(1000, 620));

        JPanel root = new JPanel(new BorderLayout());
        setContentPane(root);
        root.add(buildSidebar(), BorderLayout.WEST);
        content.setBackground(Theme.BG);
        content.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        root.add(content, BorderLayout.CENTER);

        addCard("home", new HomePanel(user, this));
        addCard("hall", new HallPanel(user, this));
        addCard("myitems", new MyItemsPanel(user, this));
        addCard("myclaims", new MyClaimsPanel(user, this));
        addCard("notice", new NoticePanel(user));
        if (user.isAdmin()) {
            addCard("users", new UserManagePanel(user));
            addCard("stats", new StatsPanel());
            addCard("logs", new LogPanel());
        }
        show("home");
    }

    private void addCard(String key, JPanel panel) {
        cards.put(key, panel);
        content.add(key, panel);
    }

    /** 切换内容卡片，Refreshable 面板自动刷新数据 */
    public void show(String key) {
        JPanel p = cards.get(key);
        if (p == null) return;
        if (p instanceof Refreshable) ((Refreshable) p).refresh();
        ((CardLayout) content.getLayout()).show(content, key);
        highlight(key);
    }

    private void highlight(String key) {
        for (Map.Entry<JButton, String> e : navMap.entrySet()) {
            ((NavButton) e.getKey()).markSelected(e.getValue().equals(key));
        }
    }

    private void refreshCard(String key) {
        JPanel p = cards.get(key);
        if (p instanceof Refreshable) ((Refreshable) p).refresh();
    }

    /* ---------------- 左侧导航 ---------------- */

    private JPanel buildSidebar() {
        JPanel side = new JPanel();
        side.setPreferredSize(new Dimension(210, 0));
        side.setBackground(Theme.SIDEBAR);
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));

        JPanel brand = new JPanel();
        brand.setBackground(Theme.SIDEBAR);
        brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));
        brand.setBorder(BorderFactory.createEmptyBorder(26, 10, 20, 10));
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel logo = new JLabel("校园失物招领系统");
        logo.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 17));
        logo.setForeground(Color.WHITE);
        logo.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 0));
        JLabel sub = new JLabel("Lost & Found Platform");
        sub.setFont(Theme.small());
        sub.setForeground(new Color(0x8FA3C8));
        sub.setBorder(BorderFactory.createEmptyBorder(4, 15, 0, 0));
        brand.add(logo);
        brand.add(sub);
        side.add(brand);
        side.add(Box.createVerticalStrut(4));

        side.add(navButton("首  页", "home"));
        side.add(navButton("信息大厅", "hall"));
        NavButton pub = new NavButton("发布信息");
        pub.addActionListener(e -> openPublish());
        side.add(pub);
        side.add(navButton("我的发布", "myitems"));
        side.add(navButton("我的认领", "myclaims"));
        side.add(navButton("系统公告", "notice"));

        if (user.isAdmin()) {
            side.add(Box.createVerticalStrut(12));
            JLabel seg = new JLabel("管 理 功 能");
            seg.setFont(Theme.small());
            seg.setForeground(new Color(0x7E92B8));
            seg.setBorder(BorderFactory.createEmptyBorder(0, 16, 6, 0));
            seg.setAlignmentX(Component.LEFT_ALIGNMENT);
            side.add(seg);
            side.add(navButton("用户管理", "users"));
            side.add(navButton("数据统计", "stats"));
            side.add(navButton("操作日志", "logs"));
        }
        side.add(Box.createVerticalGlue());

        JPanel userBox = new JPanel();
        userBox.setBackground(Theme.SIDEBAR);
        userBox.setLayout(new BoxLayout(userBox, BoxLayout.Y_AXIS));
        userBox.setBorder(BorderFactory.createEmptyBorder(10, 16, 18, 16));
        userBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel name = new JLabel(user.displayName() + (user.isAdmin() ? "（管理员）" : "（学生）"));
        name.setFont(Theme.base());
        name.setForeground(Color.WHITE);
        name.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton logout = new JButton("〈 退出登录");
        logout.setFont(Theme.small());
        logout.setForeground(new Color(0xFFB4A8));
        logout.setContentAreaFilled(false);
        logout.setBorderPainted(false);
        logout.setFocusPainted(false);
        logout.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        logout.setHorizontalAlignment(SwingConstants.LEFT);
        logout.setAlignmentX(Component.LEFT_ALIGNMENT);
        logout.addActionListener(e -> {
            int ok = JOptionPane.showConfirmDialog(this, "确定退出登录吗？", "提示", JOptionPane.YES_NO_OPTION);
            if (ok == JOptionPane.YES_OPTION) {
                LogDAO.insert(user.getId(), "退出登录");
                new LoginFrame().setVisible(true);
                dispose();
            }
        });
        userBox.add(name);
        userBox.add(Box.createVerticalStrut(6));
        userBox.add(logout);
        side.add(userBox);
        return side;
    }

    private NavButton navButton(String text, String key) {
        NavButton b = new NavButton(text);
        navMap.put(b, key);
        b.addActionListener(e -> show(key));
        return b;
    }

    private void openPublish() {
        new PublishDialog(this, user, null, () -> {
            refreshCard("home");
            refreshCard("hall");
            refreshCard("myitems");
        }).setVisible(true);
    }

    /** 导航按钮：透明背景，悬停 SIDE_OFF，选中 SIDE_ON，左对齐 */
    private class NavButton extends JButton {
        private boolean selected;
        private boolean hovered;

        NavButton(String text) {
            super(text);
            setFont(Theme.base());
            setForeground(new Color(0xD5DEEE));
            setHorizontalAlignment(SwingConstants.LEFT);
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(0, 26, 0, 12));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
            setPreferredSize(new Dimension(210, 46));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseEntered(java.awt.event.MouseEvent e) { hovered = true; repaint(); }
                @Override public void mouseExited(java.awt.event.MouseEvent e)  { hovered = false; repaint(); }
            });
        }

        void markSelected(boolean s) {
            selected = s;
            setFont(s ? Theme.base().deriveFont(Font.BOLD) : Theme.base());
            setForeground(s ? Color.WHITE : new Color(0xD5DEEE));
            repaint();
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color bg = selected ? Theme.SIDE_ON : (hovered ? Theme.SIDE_OFF : null);
            if (bg != null) {
                g2.setColor(bg);
                g2.fillRoundRect(8, 4, getWidth() - 16, getHeight() - 8, 12, 12);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
