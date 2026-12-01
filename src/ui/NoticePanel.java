package ui;

import dao.LogDAO;
import dao.NoticeDAO;
import model.Notice;
import model.User;
import util.DBUtil;
import util.Theme;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** 系统公告页：左侧列表 + 右侧详情，管理员可发布/删除 */
public class NoticePanel extends JPanel implements Refreshable {

    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final User user;
    private final NoticeDAO noticeDAO = new NoticeDAO();

    private DefaultListModel<Notice> listModel = new DefaultListModel<>();
    private JList<Notice> noticeList;
    private JLabel titleLabel;
    private JLabel metaLabel;
    private JTextArea contentArea;
    private List<Notice> notices = new ArrayList<>();

    public NoticePanel(User user) {
        this.user = user;
        setLayout(new BorderLayout(12, 0));
        setOpaque(false);

        // 左：公告列表
        noticeList = new JList<>(listModel);
        noticeList.setFont(Theme.base());
        noticeList.setFixedCellHeight(40);
        noticeList.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(
                    JList<?> l, Object value, int i, boolean sel, boolean foc) {
                JLabel lab = (JLabel) super.getListCellRendererComponent(l, value, i, sel, foc);
                lab.setText("  " + ((Notice) value).getTitle());
                lab.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
                return lab;
            }
        });
        noticeList.addListSelectionListener(e -> showDetail());
        JPanel listCard = Theme.card("公告列表");
        listCard.add(new JScrollPane(noticeList), BorderLayout.CENTER);
        listCard.setPreferredSize(new Dimension(280, 0));
        add(listCard, BorderLayout.WEST);

        // 右：详情
        JPanel detailCard = Theme.card(null);
        JPanel detail = new JPanel(new BorderLayout(0, 8));
        detail.setBackground(Theme.CARD);
        detail.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        titleLabel = new JLabel(" ");
        titleLabel.setFont(Theme.title());
        titleLabel.setForeground(Theme.TEXT);
        metaLabel = new JLabel(" ");
        metaLabel.setFont(Theme.small());
        metaLabel.setForeground(Theme.TEXT_SUB);
        contentArea = new JTextArea();
        contentArea.setEditable(false);
        contentArea.setLineWrap(true);
        contentArea.setWrapStyleWord(true);
        contentArea.setFont(Theme.base());
        contentArea.setForeground(Theme.TEXT);
        contentArea.setBackground(Theme.CARD);
        detail.add(titleLabel, BorderLayout.NORTH);
        detail.add(metaLabel, BorderLayout.CENTER);
        detail.add(new JScrollPane(contentArea), BorderLayout.SOUTH);
        detailCard.add(detail, BorderLayout.CENTER);
        add(detailCard, BorderLayout.CENTER);

        // 管理员操作
        if (user.isAdmin()) {
            JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
            bar.setOpaque(false);
            JButton publish = Theme.primary("发布公告");
            publish.addActionListener(e -> publishNotice());
            JButton del = Theme.danger("删除选中");
            del.addActionListener(e -> deleteNotice());
            bar.add(publish);
            bar.add(del);
            detailCard.add(bar, BorderLayout.SOUTH);
        }
    }

    private void showDetail() {
        Notice n = noticeList.getSelectedValue();
        if (n == null) return;
        titleLabel.setText(n.getTitle());
        metaLabel.setText("发布人：" + (n.getAdminName() == null || n.getAdminName().isEmpty()
                ? "系统" : n.getAdminName())
                + (n.getCreatedAt() == null ? "" : "    " + n.getCreatedAt().format(DF)));
        contentArea.setText(n.getContent());
        contentArea.setCaretPosition(0);
    }

    private void publishNotice() {
        JTextField titleF = new JTextField(20);
        JTextArea contentF = new JTextArea(7, 26);
        contentF.setLineWrap(true);
        contentF.setWrapStyleWord(true);
        contentF.setFont(Theme.base());

        JPanel top = new JPanel(new BorderLayout(0, 4));
        top.setOpaque(false);
        top.add(new JLabel("标题："), BorderLayout.NORTH);
        top.add(titleF, BorderLayout.CENTER);
        JPanel body = new JPanel(new BorderLayout(0, 4));
        body.setOpaque(false);
        body.add(new JLabel("内容："), BorderLayout.NORTH);
        body.add(new JScrollPane(contentF), BorderLayout.CENTER);
        JPanel all = new JPanel(new BorderLayout(0, 10));
        all.setOpaque(false);
        all.add(top, BorderLayout.NORTH);
        all.add(body, BorderLayout.CENTER);

        int ok = JOptionPane.showConfirmDialog(this, all, "发布公告",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;
        String title = titleF.getText().trim();
        String content = contentF.getText().trim();
        if (title.isEmpty() || content.isEmpty()) {
            JOptionPane.showMessageDialog(this, "标题和内容不能为空");
            return;
        }
        try {
            noticeDAO.insert(title, content, user.getId());
            LogDAO.insert(user.getId(), "发布公告【" + title + "】");
            refresh();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deleteNotice() {
        Notice n = noticeList.getSelectedValue();
        if (n == null) {
            JOptionPane.showMessageDialog(this, "请先选择要删除的公告");
            return;
        }
        if (JOptionPane.showConfirmDialog(this,
                "确定删除公告【" + n.getTitle() + "】吗？", "确认",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            noticeDAO.delete(n.getId());
            LogDAO.insert(user.getId(), "删除公告【" + n.getTitle() + "】");
            refresh();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
        }
    }

    @Override public void refresh() {
        try {
            notices = noticeDAO.list();
            listModel.clear();
            for (Notice n : notices) listModel.addElement(n);
            if (!notices.isEmpty()) {
                noticeList.setSelectedIndex(0);
            } else {
                titleLabel.setText("暂无公告");
                metaLabel.setText(" ");
                contentArea.setText("");
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
        }
    }
}
