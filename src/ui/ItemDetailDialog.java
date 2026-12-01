package ui;

import dao.ClaimDAO;
import dao.ItemDAO;
import dao.LogDAO;
import dao.UserDAO;
import model.Claim;
import model.Item;
import model.User;
import util.DBUtil;
import util.ImageUtil;
import util.Theme;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** 物品详情对话框：信息 + 图片 + 智能匹配推荐 + 按角色/状态显示的操作按钮（模态） */
public class ItemDetailDialog extends JDialog {

    private final User viewer;
    private final int itemId;
    private final Runnable onClose;

    private final ItemDAO itemDAO = new ItemDAO();
    private final ClaimDAO claimDAO = new ClaimDAO();
    private final UserDAO userDAO = new UserDAO();

    public ItemDetailDialog(Window owner, User viewer, int itemId, Runnable onClose) {
        super(owner, "信息详情", ModalityType.APPLICATION_MODAL);
        this.viewer = viewer;
        this.itemId = itemId;
        this.onClose = onClose;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(860, 680);
        setLocationRelativeTo(owner);
        reload();
    }

    /** 重新从数据库加载数据并重建界面（认领/编辑/下架后调用） */
    private void reload() {
        Item item;
        try {
            item = itemDAO.findById(itemId);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
            dispose();
            return;
        }
        if (item == null) {
            JOptionPane.showMessageDialog(this, "该信息不存在或已被删除");
            dispose();
            return;
        }
        setContentPane(buildUi(item));
        revalidate();
        repaint();
    }

    private JPanel buildUi(Item item) {
        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(Theme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        // 北：标题 + 状态徽章
        JPanel north = new JPanel(new BorderLayout(12, 0));
        north.setOpaque(false);
        JLabel title = new JLabel("【" + item.typeText() + "】" + item.getTitle());
        title.setFont(Theme.title());
        title.setForeground(Theme.TEXT);
        north.add(title, BorderLayout.CENTER);
        north.add(statusChip(item.getStatus()), BorderLayout.EAST);
        root.add(north, BorderLayout.NORTH);

        // 中：上（信息 + 图片） 下（智能匹配）
        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.setOpaque(false);

        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        top.add(buildInfoCard(item), BorderLayout.CENTER);
        top.add(buildImageCard(item), BorderLayout.EAST);
        center.add(top, BorderLayout.NORTH);
        center.add(buildMatchCard(item), BorderLayout.CENTER);

        JScrollPane scroll = new JScrollPane(center);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        root.add(scroll, BorderLayout.CENTER);

        root.add(buildButtons(item), BorderLayout.SOUTH);
        return root;
    }

    /* ---------------- 信息卡 ---------------- */

    private JPanel buildInfoCard(Item item) {
        JPanel card = Theme.card("物品信息");
        card.setLayout(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 2, 5, 8);
        g.anchor = GridBagConstraints.NORTHWEST;
        int y = 0;

        y = addRow(card, g, y, "类型", Theme.chipText(item.getType()));
        y = addRow(card, g, y, "类别", nz(item.getCategoryName()));
        y = addRow(card, g, y, "地点", nz(item.getLocation()).isEmpty() ? "—" : nz(item.getLocation()));
        y = addRow(card, g, y, "发生时间",
                item.getEventTime() == null ? "—" : item.getEventTime().format(Item.FMT));
        y = addRow(card, g, y, "发布人", nz(item.getPublisherName()));
        y = addRow(card, g, y, "发布时间",
                item.getCreatedAt() == null ? "—" : item.getCreatedAt().format(Item.FMT));

        // 描述（多行文本）
        g.gridx = 0; g.gridy = y;
        g.weightx = 0;
        g.fill = GridBagConstraints.NONE;
        JLabel dl = new JLabel("描述");
        dl.setFont(Theme.bold());
        dl.setForeground(Theme.TEXT_SUB);
        card.add(dl, g);
        g.gridx = 1;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weighty = 1;
        JTextArea desc = new JTextArea(nz(item.getDescription()).isEmpty() ? "（无描述）" : item.getDescription());
        desc.setEditable(false);
        desc.setLineWrap(true);
        desc.setWrapStyleWord(true);
        desc.setFont(Theme.base());
        desc.setForeground(Theme.TEXT);
        desc.setBackground(Theme.CARD);
        card.add(desc, g);
        return card;
    }

    private int addRow(JPanel card, GridBagConstraints g, int y, String key, String val) {
        g.gridx = 0; g.gridy = y;
        g.weightx = 0;
        g.fill = GridBagConstraints.NONE;
        JLabel k = new JLabel(key);
        k.setFont(Theme.bold());
        k.setForeground(Theme.TEXT_SUB);
        card.add(k, g);
        g.gridx = 1;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        JLabel v = new JLabel(val);
        v.setFont(Theme.base());
        v.setForeground(Theme.TEXT);
        card.add(v, g);
        return y + 1;
    }

    /* ---------------- 图片卡 ---------------- */

    private JPanel buildImageCard(Item item) {
        JPanel card = Theme.card("图片");
        card.setPreferredSize(new Dimension(290, 0));
        ImageIcon icon = ImageUtil.load(item.getImagePath(), 240, 190);
        JComponent img;
        if (icon != null) {
            JLabel l = new JLabel(icon);
            img = l;
        } else {
            JLabel l = new JLabel("暂无图片", SwingConstants.CENTER);
            l.setFont(Theme.base());
            l.setForeground(Theme.TEXT_SUB);
            l.setPreferredSize(new Dimension(250, 190));
            img = l;
        }
        JPanel wrap = new JPanel(new GridBagLayout());
        wrap.setBackground(Theme.CARD);
        wrap.add(img);
        card.add(wrap, BorderLayout.CENTER);
        return card;
    }

    /* ---------------- 智能匹配推荐 ---------------- */

    private JPanel buildMatchCard(Item item) {
        JPanel card = Theme.card("智能匹配推荐（同类 · 地点相近 · ±7天）");
        card.setPreferredSize(new Dimension(0, 200));
        DefaultListModel<Item> model = new DefaultListModel<>();
        JList<Item> list = new JList<>(model);
        list.setFont(Theme.base());
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(
                    JList<?> l, Object value, int i, boolean sel, boolean foc) {
                JLabel lab = (JLabel) super.getListCellRendererComponent(l, value, i, sel, foc);
                Item it = (Item) value;
                lab.setText("【" + it.typeText() + "】" + it.getTitle() + " · " + nz(it.getLocation())
                        + " · " + (it.getEventTime() == null ? "" : it.getEventTime().format(Item.FMT)));
                lab.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
                return lab;
            }
        });
        try {
            List<Item> matches = itemDAO.findMatches(item, 5);
            for (Item m : matches) model.addElement(m);
            if (matches.isEmpty()) {
                JLabel empty = new JLabel("  暂无匹配的相反类型信息");
                empty.setFont(Theme.small());
                empty.setForeground(Theme.TEXT_SUB);
                card.add(empty, BorderLayout.SOUTH);
            }
        } catch (SQLException ex) {
            JLabel err = new JLabel("  匹配信息加载失败: " + ex.getMessage());
            err.setForeground(Theme.DANGER);
            card.add(err, BorderLayout.SOUTH);
        }
        list.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) {
                    Item m = list.getSelectedValue();
                    if (m != null) {
                        new ItemDetailDialog(ItemDetailDialog.this, viewer, m.getId(), onClose).setVisible(true);
                    }
                }
            }
        });
        card.add(new JScrollPane(list), BorderLayout.CENTER);
        return card;
    }

    /* ---------------- 操作按钮区 ---------------- */

    private JPanel buildButtons(Item item) {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        bar.setOpaque(false);
        boolean isPublisher = item.getPublisherId() == viewer.getId();
        boolean isAdmin = viewer.isAdmin();

        if (isPublisher || isAdmin) {
            int pending = 0;
            try {
                for (Claim cl : claimDAO.findByItem(item.getId())) {
                    if ("PENDING".equals(cl.getStatus())) pending++;
                }
            } catch (SQLException ignored) { }
            JButton manage = Theme.primary("管理认领(" + pending + ")");
            manage.addActionListener(e ->
                    new ClaimsManageDialog(this, item, this::reload).setVisible(true));
            bar.add(manage);
        }
        if (isPublisher && "OPEN".equals(item.getStatus())) {
            JButton edit = Theme.ghost("编辑信息");
            edit.addActionListener(e ->
                    new PublishDialog(this, viewer, item, this::reload).setVisible(true));
            bar.add(edit);
        }
        if ((isPublisher || isAdmin)
                && ("OPEN".equals(item.getStatus()) || "CLAIMING".equals(item.getStatus()))) {
            JButton close = Theme.ghost("下架");
            close.addActionListener(e -> {
                if (JOptionPane.showConfirmDialog(this,
                        "确定下架该信息吗？下架后不再展示在信息大厅。",
                        "确认", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                    try {
                        itemDAO.updateStatus(item.getId(), "CLOSED");
                        LogDAO.insert(viewer.getId(), "下架信息【" + item.getTitle() + "】");
                        onClose.run();
                        dispose();
                    } catch (SQLException ex) { dbErr(ex); }
                }
            });
            bar.add(close);
        }
        if (isPublisher || isAdmin) {
            JButton del = Theme.danger("删除");
            del.addActionListener(e -> {
                if (JOptionPane.showConfirmDialog(this,
                        "删除后该信息的认领记录也会一并删除，确定删除？",
                        "确认删除", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                    try {
                        itemDAO.delete(item.getId());
                        LogDAO.insert(viewer.getId(), "删除信息【" + item.getTitle() + "】");
                        onClose.run();
                        dispose();
                    } catch (SQLException ex) { dbErr(ex); }
                }
            });
            bar.add(del);
        }
        if (!isPublisher && "FOUND".equals(item.getType()) && "OPEN".equals(item.getStatus())) {
            JButton apply = Theme.success("申请认领");
            apply.addActionListener(e ->
                    new ClaimApplyDialog(this, viewer, item, this::reload).setVisible(true));
            bar.add(apply);
        }
        if (!isPublisher && "LOST".equals(item.getType())) {
            try {
                User pub = userDAO.findById(item.getPublisherId());
                String phone = pub == null ? "" : nz(pub.getPhone());
                JButton contact = Theme.ghost("联系发布人");
                contact.addActionListener(e -> JOptionPane.showMessageDialog(this,
                        "如你捡到该物品，请直接联系发布人：" + (phone.isEmpty() ? "（未留联系方式）" : phone),
                        "联系方式", JOptionPane.INFORMATION_MESSAGE));
                bar.add(contact);
            } catch (SQLException ignored) { }
        }
        JButton closeBtn = Theme.ghost("关闭");
        closeBtn.addActionListener(e -> dispose());
        bar.add(closeBtn);
        return bar;
    }

    /* ---------------- 小工具 ---------------- */

    private JLabel statusChip(String status) {
        JLabel l = new JLabel(Theme.chipText(status), SwingConstants.CENTER);
        Color c = Theme.chipColor(status);
        l.setBackground(c == null ? Theme.GRAY : c);
        l.setForeground(Color.WHITE);
        l.setOpaque(true);
        l.setFont(Theme.bold());
        l.setBorder(BorderFactory.createEmptyBorder(5, 14, 5, 14));
        return l;
    }

    private void dbErr(SQLException ex) {
        JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
