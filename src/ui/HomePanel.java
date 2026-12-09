package ui;

import dao.ClaimDAO;
import dao.ItemDAO;
import dao.NoticeDAO;
import dao.UserDAO;
import model.Item;
import model.Notice;
import model.User;
import util.Async;
import util.DBUtil;
import util.Theme;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 首页：欢迎横幅 + 统计卡片 + 最新公告 + 最新发布信息 */
public class HomePanel extends JPanel implements Refreshable {

    private final User user;
    private final JFrame frame;
    private final ItemDAO itemDAO = new ItemDAO();
    private final UserDAO userDAO = new UserDAO();
    private final NoticeDAO noticeDAO = new NoticeDAO();
    private final ClaimDAO claimDAO = new ClaimDAO();
    private final Async.Seq seq = new Async.Seq();

    private JPanel statRow;
    private final DefaultListModel<Notice> noticeModel = new DefaultListModel<>();
    private JList<Notice> noticeList;
    private DefaultTableModel tableModel;
    private JTable table;
    private List<Item> items = new ArrayList<>();

    public HomePanel(User user, JFrame frame) {
        this.user = user;
        this.frame = frame;
        setLayout(new BorderLayout(0, 14));
        setOpaque(false);
        add(buildHero(), BorderLayout.NORTH);
        add(buildCenter(), BorderLayout.CENTER);
    }

    /* ---------------- 欢迎横幅 ---------------- */

    private JPanel buildHero() {
        JPanel hero = new JPanel(new BorderLayout(20, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, new Color(0x3730A3),
                        getWidth(), getHeight(), new Color(0x6366F1)));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 18, 18));
                g2.setColor(new Color(255, 255, 255, 20));
                g2.fillOval(getWidth() - 190, -70, 240, 240);
                g2.fillOval(getWidth() - 330, getHeight() - 60, 150, 150);
                g2.dispose();
            }
        };
        hero.setOpaque(false);
        hero.setBorder(BorderFactory.createEmptyBorder(22, 26, 22, 26));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        JLabel hello = new JLabel("你好，" + user.displayName());
        hello.setFont(Theme.font(22, true));
        hello.setForeground(Color.WHITE);
        hello.setAlignmentX(Component.LEFT_ALIGNMENT);
        String day = LocalDate.now().format(
                DateTimeFormatter.ofPattern("yyyy 年 MM 月 dd 日  EEEE", Locale.CHINESE));
        JLabel date = new JLabel(day + " · " + (user.isAdmin() ? "管理员" : "学生"));
        date.setFont(Theme.small());
        date.setForeground(new Color(0xC7D2FE));
        date.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(hello);
        left.add(Box.createVerticalStrut(8));
        left.add(date);
        hero.add(left, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);

        JButton lost = new Theme.RButton("我丢了东西", new Color(255, 255, 255, 40),
                Color.WHITE, false, util.Icons.of("search", 16, Color.WHITE), 12);
        lost.addActionListener(e -> openPublish("LOST"));
        JButton found = new Theme.RButton("我捡到东西", Color.WHITE, Theme.ACCENT_D,
                false, util.Icons.of("plus", 16, Theme.ACCENT_D), 12);
        found.addActionListener(e -> openPublish("FOUND"));
        actions.add(lost);
        actions.add(found);
        hero.add(actions, BorderLayout.EAST);
        return hero;
    }

    private void openPublish(String type) {
        new PublishDialog(frame, user, null, this::refresh, type).setVisible(true);
    }

    /* ---------------- 中部 ---------------- */

    private JPanel buildCenter() {
        statRow = new JPanel(new GridLayout(1, 5, 12, 0));
        statRow.setOpaque(false);

        noticeList = new JList<>(noticeModel);
        Theme.styleList(noticeList);
        noticeList.setFixedCellHeight(54);
        noticeList.setCellRenderer(new Theme.TwoLineRenderer(v -> {
            Notice n = (Notice) v;
            String content = n.getContent() == null ? "" : n.getContent().replaceAll("\\s+", " ");
            String brief = content.length() > 26 ? content.substring(0, 26) + "…" : content;
            String time = n.getCreatedAt() == null ? ""
                    : n.getCreatedAt().format(DateTimeFormatter.ofPattern("MM-dd HH:mm"));
            return new String[]{n.getTitle(), brief + (time.isEmpty() ? "" : "   ·   " + time)};
        }));
        noticeList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    Notice n = noticeList.getSelectedValue();
                    if (n != null) showNotice(n);
                }
            }
        });
        Theme.CardPanel noticeCard = Theme.card("最新公告", "双击查看全文");
        noticeCard.add(Theme.scroll(noticeList), BorderLayout.CENTER);
        noticeCard.setPreferredSize(new Dimension(360, 0));

        tableModel = new DefaultTableModel(
                new Object[]{"ID", "类型", "标题", "类别", "地点", "发布时间"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(tableModel);
        Theme.styleTable(table);
        Theme.columnWidths(table, 50, 90, 200, 100, 110, 140);
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) openDetail();
            }
        });
        Theme.CardPanel tableCard = Theme.card("最新发布信息", "双击查看详情");
        tableCard.add(Theme.scroll(table), BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(statRow, BorderLayout.NORTH);
        JPanel mid = new JPanel(new BorderLayout(12, 0));
        mid.setOpaque(false);
        mid.add(noticeCard, BorderLayout.WEST);
        mid.add(tableCard, BorderLayout.CENTER);
        center.add(mid, BorderLayout.CENTER);
        return center;
    }

    private void showNotice(Notice n) {
        JTextArea area = Theme.textArea(10, 38);
        area.setText(n.getContent() == null ? "" : n.getContent());
        area.setEditable(false);
        area.setCaretPosition(0);
        String meta = "发布人：" + (n.getAdminName() == null || n.getAdminName().isEmpty()
                ? "系统" : n.getAdminName())
                + (n.getCreatedAt() == null ? "" : "    " + n.getCreatedAt()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setBackground(Color.WHITE);
        p.add(Theme.hint(meta), BorderLayout.NORTH);
        p.add(Theme.scroll(area), BorderLayout.CENTER);
        p.setPreferredSize(new Dimension(480, 260));
        JOptionPane.showMessageDialog(frame, p, n.getTitle(), JOptionPane.PLAIN_MESSAGE);
    }

    private void openDetail() {
        int vr = table.getSelectedRow();
        if (vr < 0) return;
        Item it = items.get(table.convertRowIndexToModel(vr));
        new ItemDetailDialog(frame, user, it.getId(), this::refresh).setVisible(true);
    }

    @Override public void refresh() {
        long ticket = seq.next();
        Async.run(this::load,
                d -> {
                    if (!seq.current(ticket)) return;
                    render(d);
                },
                ex -> {
                    if (!seq.current(ticket)) return;
                    JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                            JOptionPane.ERROR_MESSAGE);
                });
    }

    /** 后台线程：一次性取回首页需要的全部数据（合并多次独立查询） */
    private HomeData load() throws SQLException {
        HomeData d = new HomeData();
        d.itemTotal = itemDAO.countAll();
        d.openCount = itemDAO.countByStatus("OPEN");
        d.resolvedCount = itemDAO.countByStatus("RESOLVED");
        d.userCount = userDAO.count();
        d.claimCount = claimDAO.countAll();
        d.notices = noticeDAO.list();
        // BUG-04：已下架信息不再占据首页位置
        d.latest = itemDAO.search(null, null, null, null, null, null, 8, true);
        return d;
    }

    private void render(HomeData d) {
        statRow.removeAll();
        statRow.add(Theme.statCard("物品总数", String.valueOf(d.itemTotal),
                Theme.ACCENT, "box"));
        statRow.add(Theme.statCard("待认领", String.valueOf(d.openCount),
                Theme.WARNING, "clock"));
        statRow.add(Theme.statCard("已找回", String.valueOf(d.resolvedCount),
                Theme.SUCCESS, "checkCircle"));
        statRow.add(Theme.statCard("注册用户", String.valueOf(d.userCount),
                Theme.INFO, "users"));
        statRow.add(Theme.statCard("认领申请", String.valueOf(d.claimCount),
                Theme.DANGER, "check"));
        statRow.revalidate();
        statRow.repaint();

        noticeModel.clear();
        for (int i = 0; i < Math.min(6, d.notices.size()); i++) noticeModel.addElement(d.notices.get(i));

        tableModel.setRowCount(0);
        items = d.latest;
        for (Item it : items) {
            tableModel.addRow(new Object[]{
                    it.getId(), it.getType(), it.getTitle(), it.getCategoryName(),
                    nz(it.getLocation()),
                    it.getCreatedAt() == null ? "" : it.getCreatedAt().format(Item.FMT)});
        }
    }

    /** 首页一次性加载的数据包 */
    private static class HomeData {
        int itemTotal, openCount, resolvedCount, userCount, claimCount;
        List<Notice> notices = new ArrayList<>();
        List<Item> latest = new ArrayList<>();
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
