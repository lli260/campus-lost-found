package ui;

import dao.ClaimDAO;
import dao.ItemDAO;
import dao.NoticeDAO;
import dao.UserDAO;
import model.Item;
import model.Notice;
import model.User;
import util.DBUtil;
import util.Theme;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 首页：欢迎语 + 统计卡片 + 最新公告 + 最新发布信息 */
public class HomePanel extends JPanel implements Refreshable {

    private final User user;
    private final JFrame frame;
    private final ItemDAO itemDAO = new ItemDAO();
    private final UserDAO userDAO = new UserDAO();
    private final NoticeDAO noticeDAO = new NoticeDAO();
    private final ClaimDAO claimDAO = new ClaimDAO();

    private JPanel statRow;
    private DefaultListModel<Notice> noticeModel = new DefaultListModel<>();
    private JList<Notice> noticeList;
    private DefaultTableModel tableModel;
    private JTable table;
    private List<Item> items = new ArrayList<>();

    public HomePanel(User user, JFrame frame) {
        this.user = user;
        this.frame = frame;
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);
        add(buildWelcome(), BorderLayout.NORTH);
        add(buildCenter(), BorderLayout.CENTER);
    }

    private JPanel buildWelcome() {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        JLabel hello = new JLabel("你好，" + user.displayName()
                + "（" + (user.isAdmin() ? "管理员" : "学生") + "）");
        hello.setFont(Theme.title());
        hello.setForeground(Theme.TEXT);
        String day = LocalDate.now().format(
                DateTimeFormatter.ofPattern("yyyy年MM月dd日 EEEE", Locale.CHINESE));
        JLabel date = new JLabel(day);
        date.setFont(Theme.base());
        date.setForeground(Theme.TEXT_SUB);
        p.add(hello, BorderLayout.WEST);
        p.add(date, BorderLayout.EAST);
        return p;
    }

    private JPanel buildCenter() {
        // 顶部统计卡片行
        statRow = new JPanel(new GridLayout(1, 5, 12, 0));
        statRow.setOpaque(false);

        // 左：公告列表
        noticeList = new JList<>(noticeModel);
        noticeList.setFont(Theme.base());
        noticeList.setFixedCellHeight(42);
        noticeList.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(
                    JList<?> list, Object value, int index, boolean sel, boolean foc) {
                JLabel l = (JLabel) super.getListCellRendererComponent(list, value, index, sel, foc);
                Notice n = (Notice) value;
                String content = n.getContent() == null ? "" : n.getContent().replaceAll("\\s+", "");
                String brief = content.length() > 40 ? content.substring(0, 40) + "…" : content;
                String time = n.getCreatedAt() == null ? ""
                        : n.getCreatedAt().format(DateTimeFormatter.ofPattern("MM-dd"));
                l.setText("<html><b>【" + esc(n.getTitle()) + "】</b> " + esc(brief)
                        + "  <font color='#8A97A8'>" + time + "</font></html>");
                l.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
                return l;
            }
        });
        noticeList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    Notice n = noticeList.getSelectedValue();
                    if (n != null) JOptionPane.showMessageDialog(frame,
                            n.getContent(), n.getTitle(), JOptionPane.INFORMATION_MESSAGE);
                }
            }
        });
        JPanel noticeCard = Theme.card("最新公告（双击看全文）");
        noticeCard.add(new JScrollPane(noticeList), BorderLayout.CENTER);
        noticeCard.setPreferredSize(new Dimension(340, 0));

        // 右：最新发布信息表
        tableModel = new DefaultTableModel(
                new Object[]{"ID", "类型", "标题", "类别", "地点", "发布时间"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(tableModel);
        Theme.styleTable(table);
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) openDetail();
            }
        });
        JPanel tableCard = Theme.card("最新发布信息（双击查看详情）");
        tableCard.add(new JScrollPane(table), BorderLayout.CENTER);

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

    private void openDetail() {
        int vr = table.getSelectedRow();
        if (vr < 0) return;
        Item it = items.get(table.convertRowIndexToModel(vr));
        new ItemDetailDialog(frame, user, it.getId(), this::refresh).setVisible(true);
    }

    @Override public void refresh() {
        try {
            statRow.removeAll();
            statRow.add(Theme.statCard("物品总数", String.valueOf(itemDAO.countAll()), Theme.ACCENT));
            statRow.add(Theme.statCard("待认领", String.valueOf(itemDAO.countByStatus("OPEN")), Theme.WARNING));
            statRow.add(Theme.statCard("已找回", String.valueOf(itemDAO.countByStatus("RESOLVED")), Theme.SUCCESS));
            statRow.add(Theme.statCard("注册用户", String.valueOf(userDAO.count()), Theme.INFO));
            statRow.add(Theme.statCard("认领申请", String.valueOf(claimDAO.countAll()), Theme.DANGER));
            statRow.revalidate();
            statRow.repaint();

            noticeModel.clear();
            List<Notice> notices = noticeDAO.list();
            for (int i = 0; i < Math.min(6, notices.size()); i++) noticeModel.addElement(notices.get(i));

            tableModel.setRowCount(0);
            items = itemDAO.search(null, null, null, null, null, null, 8);
            for (Item it : items) {
                tableModel.addRow(new Object[]{
                        it.getId(), it.getType(), it.getTitle(), it.getCategoryName(),
                        nz(it.getLocation()),
                        it.getCreatedAt() == null ? "" : it.getCreatedAt().format(Item.FMT)});
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static String nz(String s) { return s == null ? "" : s; }

    private static String esc(String s) {
        return nz(s).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
