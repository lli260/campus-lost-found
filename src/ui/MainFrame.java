package ui;

import dao.LogDAO;
import model.User;
import util.Icons;
import util.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.LinkedHashMap;
import java.util.Map;

/** 主窗口：左侧渐变导航栏 + 顶部标题栏 + 右侧内容区 */
public class MainFrame extends JFrame {

    private final User user;
    private final JPanel content = new JPanel(new CardLayout());
    private final Map<String, JPanel> cards = new LinkedHashMap<>();
    private final Map<String, NavItem> navMap = new LinkedHashMap<>();
    private final Map<String, String[]> meta = new LinkedHashMap<>();

    private JLabel pageTitle;
    private JLabel pageSub;

    public MainFrame(User user) {
        this.user = user;
        setTitle("校园失物招领系统 - " + user.displayName());
        setSize(1280, 800);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setMinimumSize(new Dimension(1100, 680));

        JPanel root = new JPanel(new BorderLayout());
        setContentPane(root);
        root.add(buildSidebar(), BorderLayout.WEST);

        JPanel right = new JPanel(new BorderLayout());
        right.setBackground(Theme.BG);
        right.add(buildTopBar(), BorderLayout.NORTH);
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(4, 20, 20, 20));
        right.add(content, BorderLayout.CENTER);
        root.add(right, BorderLayout.CENTER);

        addCard("home", new HomePanel(user, this), "首页", "概览与最新动态");
        addCard("hall", new HallPanel(user, this), "信息大厅", "失物登记与拾物招领");
        addCard("map", new CampusMapPanel(user, this), "校园地图", "失物与拾物在校园中的位置分布");
        addCard("myitems", new MyItemsPanel(user, this), "我的发布", "我发布的信息");
        addCard("myclaims", new MyClaimsPanel(user, this), "我的认领", "我提交的认领申请");
        addCard("notice", new NoticePanel(user), "系统公告", "校园通知与公告");
        if (user.isAdmin()) {
            addCard("users", new UserManagePanel(user), "用户管理", "账号、状态与角色");
            addCard("stats", new StatsPanel(), "数据统计", "平台运营数据");
            addCard("logs", new LogPanel(), "操作日志", "最近 200 条操作记录");
        }
        show("home");
    }

    private void addCard(String key, JPanel panel, String title, String sub) {
        cards.put(key, panel);
        meta.put(key, new String[]{title, sub});
        content.add(key, panel);
    }

    /** 当前正在显示的卡片 key */
    private String currentKey = "home";

    /** 切换内容卡片，Refreshable 面板自动刷新数据 */
    public void show(String key) {
        JPanel p = cards.get(key);
        if (p == null) return;
        currentKey = key;
        if (p instanceof Refreshable) ((Refreshable) p).refresh();
        ((CardLayout) content.getLayout()).show(content, key);
        for (Map.Entry<String, NavItem> e : navMap.entrySet()) {
            e.getValue().markSelected(e.getKey().equals(key));
        }
        String[] m = meta.get(key);
        if (m != null) {
            pageTitle.setText(m[0]);
            pageSub.setText(m[1]);
        }
        recheckAccountAsync();
    }

    /**
     * 重新读取账号状态与角色（对应"登录后重新校验账号状态与角色"）。
     * 长时间持有登录时的 User 对象时，账号可能被另一客户端停用或降权。
     * 检查在后台线程执行，不阻塞界面。
     */
    private void recheckAccountAsync() {
        final int id = user.getId();
        util.Async.run(() -> new dao.UserDAO().findById(id),
                fresh -> {
                    if (fresh == null || "DISABLED".equals(fresh.getStatus())) {
                        JOptionPane.showMessageDialog(this, "当前账号已被停用，请联系管理员",
                                "账号不可用", JOptionPane.WARNING_MESSAGE);
                        new LoginFrame().setVisible(true);
                        dispose();
                        return;
                    }
                    if (!java.util.Objects.equals(fresh.getRole(), user.getRole())) {
                        user.setRole(fresh.getRole());
                        JOptionPane.showMessageDialog(this,
                                "你的账号角色已变更为" + (user.isAdmin() ? "管理员" : "学生")
                              + "，部分功能需要重新登录后生效", "角色变更",
                                JOptionPane.INFORMATION_MESSAGE);
                    }
                },
                ex -> { /* 网络抖动时不应把用户踢出登录，交由具体业务操作报错 */ });
    }

    private void refreshCard(String key) {
        JPanel p = cards.get(key);
        if (p instanceof Refreshable) ((Refreshable) p).refresh();
    }

    /** 只刷新当前可见面板（避免一次点击触发所有页面查询） */
    public void refreshAll() {
        refreshCard(currentKey);
    }

    /* ---------------- 顶部标题栏 ---------------- */

    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout(16, 0));
        bar.setBackground(Color.WHITE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(16, 24, 16, 24)));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        pageTitle = new JLabel("首页");
        pageTitle.setFont(Theme.h2());
        pageTitle.setForeground(Theme.TEXT);
        pageSub = new JLabel(" ");
        pageSub.setFont(Theme.small());
        pageSub.setForeground(Theme.TEXT_SUB);
        left.add(pageTitle);
        left.add(Box.createVerticalStrut(3));
        left.add(pageSub);
        bar.add(left, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.setOpaque(false);

        JButton publish = Theme.primary("发布信息");
        ((Theme.RButton) publish).icon("plus");
        publish.addActionListener(e -> openPublish());
        right.add(publish);

        JButton pwd = Theme.ghost("修改密码");
        ((Theme.RButton) pwd).icon("key");
        pwd.addActionListener(e ->
                new ChangePasswordDialog(this, user, false).setVisible(true));
        right.add(pwd);

        JButton refresh = Theme.ghost("刷新");
        ((Theme.RButton) refresh).icon("refresh");
        refresh.addActionListener(e -> refreshAll());
        right.add(refresh);

        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    /* ---------------- 左侧导航 ---------------- */

    private JPanel buildSidebar() {
        JPanel side = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setPaint(new GradientPaint(0, 0, Theme.SIDEBAR,
                        0, getHeight(), Theme.SIDEBAR_B));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(new Color(255, 255, 255, 10));
                g2.fillOval(-80, getHeight() - 180, 240, 240);
                g2.dispose();
            }
        };
        side.setOpaque(false);
        side.setPreferredSize(new Dimension(236, 0));
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBorder(BorderFactory.createEmptyBorder(22, 14, 16, 14));

        side.add(buildBrand());
        side.add(Box.createVerticalStrut(22));
        side.add(sectionLabel("主 导 航"));
        side.add(Box.createVerticalStrut(6));

        side.add(navItem("首页", "home", "home"));
        side.add(navItem("信息大厅", "hall", "search"));
        side.add(navItem("校园地图", "map", "map"));
        side.add(navItem("我的发布", "myitems", "box"));
        side.add(navItem("我的认领", "myclaims", "checkCircle"));
        side.add(navItem("系统公告", "notice", "bell"));

        if (user.isAdmin()) {
            side.add(Box.createVerticalStrut(16));
            side.add(sectionLabel("管 理 功 能"));
            side.add(Box.createVerticalStrut(6));
            side.add(navItem("用户管理", "users", "users"));
            side.add(navItem("数据统计", "stats", "chart"));
            side.add(navItem("操作日志", "logs", "logs"));
        }

        side.add(Box.createVerticalGlue());
        side.add(buildUserCard());
        return side;
    }

    private JPanel buildBrand() {
        JPanel brand = new JPanel(new BorderLayout(12, 0));
        brand.setOpaque(false);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));

        JPanel logo = new JPanel(new GridBagLayout()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, Theme.ACCENT_L,
                        getWidth(), getHeight(), Theme.ACCENT_D));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 14, 14));
                g2.dispose();
            }
        };
        logo.setOpaque(false);
        logo.setPreferredSize(new Dimension(44, 44));
        logo.add(new JLabel(Icons.of("search", 22, Color.WHITE)));

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel name = new JLabel("校园失物招领");
        name.setFont(Theme.font(16, true));
        name.setForeground(Color.WHITE);
        JLabel sub = new JLabel("Lost & Found Platform");
        sub.setFont(Theme.font(11, false));
        sub.setForeground(new Color(0x93A0C8));
        text.add(name);
        text.add(Box.createVerticalStrut(3));
        text.add(sub);

        brand.add(logo, BorderLayout.WEST);
        brand.add(text, BorderLayout.CENTER);
        return brand;
    }

    private JLabel sectionLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.font(11, true));
        l.setForeground(new Color(0x6B769E));
        l.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private NavItem navItem(String text, String key, String icon) {
        NavItem b = new NavItem(text, icon);
        navMap.put(key, b);
        b.addActionListener(e -> show(key));
        return b;
    }

    private JPanel buildUserCard() {
        JPanel card = new JPanel(new BorderLayout(10, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(255, 255, 255, 16));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 14, 14));
                g2.dispose();
            }
        };
        card.setOpaque(false);
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));
        card.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 10));

        String display = user.displayName();
        String initial = display.isEmpty() ? "U" : display.substring(0, 1).toUpperCase();
        JLabel avatar = new JLabel(initial, SwingConstants.CENTER) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, Theme.ACCENT_L,
                        getWidth(), getHeight(), new Color(0xA78BFA)));
                g2.fillOval(0, 0, getWidth(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        avatar.setOpaque(false);
        avatar.setFont(Theme.h3());
        avatar.setForeground(Color.WHITE);
        avatar.setPreferredSize(new Dimension(40, 40));

        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        JLabel name = new JLabel(display);
        name.setFont(Theme.bold());
        name.setForeground(Color.WHITE);
        JLabel role = new JLabel(user.isAdmin() ? "管理员" : "学生");
        role.setFont(Theme.small());
        role.setForeground(new Color(0xA5B4FC));
        info.add(name);
        info.add(Box.createVerticalStrut(2));
        info.add(role);

        JButton logout = new JButton(Icons.of("logout", 18, new Color(0xFDA4AF))) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                if (getModel().isRollover()) {
                    g2.setColor(new Color(255, 255, 255, 22));
                    g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 10, 10));
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        logout.setOpaque(false);
        logout.setContentAreaFilled(false);
        logout.setBorderPainted(false);
        logout.setFocusPainted(false);
        logout.setToolTipText("退出登录");
        logout.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        logout.setPreferredSize(new Dimension(34, 34));
        logout.addActionListener(e -> {
            int ok = JOptionPane.showConfirmDialog(this, "确定退出登录吗？", "提示",
                    JOptionPane.YES_NO_OPTION);
            if (ok == JOptionPane.YES_OPTION) {
                LogDAO.insert(user.getId(), "退出登录");
                new LoginFrame().setVisible(true);
                dispose();
            }
        });

        card.add(avatar, BorderLayout.WEST);
        card.add(info, BorderLayout.CENTER);
        card.add(logout, BorderLayout.EAST);
        return card;
    }

    private void openPublish() {
        new PublishDialog(this, user, null, this::refreshAll).setVisible(true);
    }

    /** 导航项：图标 + 文字，选中为渐变胶囊，悬停浅底 */
    private class NavItem extends JButton {
        private final String iconKey;
        private boolean selected;
        private boolean hovered;

        NavItem(String text, String iconKey) {
            super(text);
            this.iconKey = iconKey;
            setFont(Theme.base());
            setHorizontalAlignment(SwingConstants.LEFT);
            setIconTextGap(12);
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 12));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            setPreferredSize(new Dimension(208, 44));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setIcon(Icons.of(iconKey, 18, new Color(0xA9B4D6)));
            setForeground(new Color(0xC6CFE8));
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseEntered(java.awt.event.MouseEvent e) { hovered = true; repaint(); }

                @Override public void mouseExited(java.awt.event.MouseEvent e) { hovered = false; repaint(); }
            });
        }

        void markSelected(boolean s) {
            selected = s;
            setFont(s ? Theme.bold() : Theme.base());
            setForeground(s ? Color.WHITE : new Color(0xC6CFE8));
            setIcon(Icons.of(iconKey, 18, s ? Color.WHITE : new Color(0xA9B4D6)));
            repaint();
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            if (selected) {
                g2.setPaint(new GradientPaint(0, 0, Theme.ACCENT_L,
                        getWidth(), 0, Theme.ACCENT));
                g2.fill(new RoundRectangle2D.Float(0, 3, getWidth(), getHeight() - 6, 12, 12));
            } else if (hovered) {
                g2.setColor(new Color(255, 255, 255, 18));
                g2.fill(new RoundRectangle2D.Float(0, 3, getWidth(), getHeight() - 6, 12, 12));
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
