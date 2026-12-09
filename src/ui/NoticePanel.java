package ui;

import dao.LogDAO;
import dao.NoticeDAO;
import model.Notice;
import model.User;
import util.Async;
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
    private final Async.Seq seq = new Async.Seq();

    private final DefaultListModel<Notice> listModel = new DefaultListModel<>();
    private JList<Notice> noticeList;
    private JLabel titleLabel;
    private JLabel metaLabel;
    private JTextArea contentArea;
    private JLabel listSub;
    private List<Notice> notices = new ArrayList<>();

    public NoticePanel(User user) {
        this.user = user;
        setLayout(new BorderLayout(12, 0));
        setOpaque(false);

        // 左：公告列表
        noticeList = new JList<>(listModel);
        Theme.styleList(noticeList);
        noticeList.setFixedCellHeight(56);
        noticeList.setCellRenderer(new Theme.TwoLineRenderer(v -> {
            Notice n = (Notice) v;
            String content = n.getContent() == null ? "" : n.getContent().replaceAll("\\s+", " ");
            String brief = content.length() > 18 ? content.substring(0, 18) + "…" : content;
            return new String[]{n.getTitle(), brief};
        }));
        noticeList.addListSelectionListener(e -> showDetail());
        Theme.CardPanel listCard = Theme.card("公告列表");
        listCard.add(Theme.scroll(noticeList), BorderLayout.CENTER);
        listSub = Theme.hint("共 0 条公告");
        listCard.add(listSub, BorderLayout.SOUTH);
        listCard.setPreferredSize(new Dimension(320, 0));
        add(listCard, BorderLayout.WEST);

        // 右：详情
        Theme.CardPanel detailCard = Theme.card(null);
        JPanel detail = new JPanel(new BorderLayout(0, 10));
        detail.setOpaque(false);

        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        titleLabel = new JLabel(" ");
        titleLabel.setFont(Theme.h2());
        titleLabel.setForeground(Theme.TEXT);
        titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        metaLabel = new JLabel(" ");
        metaLabel.setFont(Theme.small());
        metaLabel.setForeground(Theme.TEXT_SUB);
        metaLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        head.add(titleLabel);
        head.add(Box.createVerticalStrut(6));
        head.add(metaLabel);
        head.add(Box.createVerticalStrut(10));
        head.add(Theme.divider());
        detail.add(head, BorderLayout.NORTH);

        contentArea = Theme.textArea(8, 20);
        contentArea.setEditable(false);
        contentArea.setCaretPosition(0);
        contentArea.setFont(Theme.font(15, false));
        contentArea.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        contentArea.setBackground(new Color(0xF8FAFC));
        JScrollPane contentScroll = new JScrollPane(contentArea);
        contentScroll.setBorder(new Theme.FieldBorder(Theme.BORDER, 12, 1, new Insets(0, 0, 0, 0)));
        contentScroll.setOpaque(false);
        contentScroll.getViewport().setOpaque(false);
        Theme.styleScrollBar(contentScroll.getVerticalScrollBar());
        detail.add(contentScroll, BorderLayout.CENTER);

        detailCard.add(detail, BorderLayout.CENTER);
        add(detailCard, BorderLayout.CENTER);

        // 管理员操作
        if (user.isAdmin()) {
            JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
            bar.setOpaque(false);
            bar.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));
            JButton publish = Theme.primary("发布公告");
            ((Theme.RButton) publish).icon("plus");
            publish.addActionListener(e -> publishNotice());
            JButton del = Theme.danger("删除选中");
            ((Theme.RButton) del).icon("trash");
            del.addActionListener(e -> deleteNotice());
            bar.add(del);
            bar.add(publish);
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
        JDialog dlg = new JDialog(SwingUtilities.getWindowAncestor(this), "发布公告",
                JDialog.ModalityType.APPLICATION_MODAL);
        dlg.setSize(520, 500);
        dlg.setLocationRelativeTo(this);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        dlg.setContentPane(root);

        Theme.CardPanel card = new Theme.CardPanel(new BorderLayout(0, 14));
        card.padding(20, 22);
        root.add(card, BorderLayout.CENTER);

        // 头部：图标徽章 + 标题 + 说明（与其他弹窗风格保持一致）
        JPanel head = new JPanel(new BorderLayout(12, 0));
        head.setOpaque(false);
        head.add(Theme.iconBadge("bell", Theme.ACCENT, 44), BorderLayout.WEST);
        JPanel ht = new JPanel();
        ht.setOpaque(false);
        ht.setLayout(new BoxLayout(ht, BoxLayout.Y_AXIS));
        JLabel htTitle = new JLabel("发布系统公告");
        htTitle.setFont(Theme.h2());
        htTitle.setForeground(Theme.TEXT);
        JLabel htSub = new JLabel("公告将同步展示在首页与系统公告页，所有用户可见");
        htSub.setFont(Theme.small());
        htSub.setForeground(Theme.TEXT_SUB);
        ht.add(htTitle);
        ht.add(Box.createVerticalStrut(4));
        ht.add(htSub);
        head.add(ht, BorderLayout.CENTER);
        card.add(head, BorderLayout.NORTH);

        JTextField titleF = Theme.textField(20);
        JTextArea contentF = Theme.textArea(7, 26);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 0, 4, 0);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1;
        g.gridx = 0; g.gridy = 0;
        form.add(Theme.field("标题", titleF), g);
        g.gridy = 1;
        g.weighty = 1;
        g.anchor = GridBagConstraints.NORTH;
        form.add(Theme.field("内容", Theme.areaScroll(contentF, 190)), g);
        card.add(form, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btns.setOpaque(false);
        JButton cancel = Theme.ghost("取 消");
        cancel.addActionListener(e -> dlg.dispose());
        JButton ok = Theme.primary("发 布");
        ok.addActionListener(e -> {
            String title = titleF.getText().trim();
            String content = contentF.getText().trim();
            if (title.isEmpty() || content.isEmpty()) {
                JOptionPane.showMessageDialog(dlg, "标题和内容不能为空");
                return;
            }
            if (title.length() > 100) {
                JOptionPane.showMessageDialog(dlg, "标题不能超过 100 个字");
                return;
            }
            try {
                noticeDAO.insert(title, content, user.getId());
                LogDAO.insert(user.getId(), "发布公告【" + title + "】");
                Toast.show(dlg, "公告已发布");
                dlg.dispose();
                refresh();
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(dlg, DBUtil.friendly(ex), "数据库错误",
                        JOptionPane.ERROR_MESSAGE);
            }
        });
        btns.add(cancel);
        btns.add(ok);
        card.add(btns, BorderLayout.SOUTH);
        dlg.setVisible(true);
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
            Toast.show(this, "公告已删除");
            refresh();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    @Override public void refresh() {
        long ticket = seq.next();
        Async.run(() -> noticeDAO.list(),
                list -> {
                    if (!seq.current(ticket)) return;
                    notices = list;
                    listModel.clear();
                    for (Notice n : notices) listModel.addElement(n);
                    listSub.setText("共 " + notices.size() + " 条公告");
                    if (!notices.isEmpty()) {
                        noticeList.setSelectedIndex(0);
                    } else {
                        titleLabel.setText("暂无公告");
                        metaLabel.setText(" ");
                        contentArea.setText("");
                    }
                },
                ex -> {
                    if (!seq.current(ticket)) return;
                    JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                            JOptionPane.ERROR_MESSAGE);
                });
    }
}
