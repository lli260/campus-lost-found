package ui;

import dao.ClaimDAO;
import dao.ItemDAO;
import dao.Result;
import dao.UserDAO;
import model.Claim;
import model.Item;
import model.User;
import util.Async;
import util.CampusMap;
import util.DBUtil;
import util.Icons;
import util.ImageUtil;
import util.Theme;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.sql.SQLException;
import java.util.List;

/**
 * 物品详情对话框：信息 + 图片 + 智能匹配推荐 + 按角色 / 状态显示的操作按钮（模态）。
 *
 * 改进：
 * - BUG-01：物品处于"认领中"时其他用户仍可提交申请（DAO 本就支持多条待处理申请）；
 * - BUG-07：图片可点击放大，支持缩放 / 拖拽查看原图；
 * - BUG-08：区分"暂无图片"与"图片缺失 / 损坏"；
 * - BUG-09：全部数据库读写放到后台线程，界面不再因数据库变慢而冻结。
 */
public class ItemDetailDialog extends JDialog {

    private final User viewer;
    private final int itemId;
    private final Runnable onClose;

    private final ItemDAO itemDAO = new ItemDAO();
    private final ClaimDAO claimDAO = new ClaimDAO();
    private final UserDAO userDAO = new UserDAO();
    private final Async.Seq seq = new Async.Seq();

    private JPanel root;

    public ItemDetailDialog(Window owner, User viewer, int itemId, Runnable onClose) {
        super(owner, "信息详情", ModalityType.APPLICATION_MODAL);
        this.viewer = viewer;
        this.itemId = itemId;
        this.onClose = onClose;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(920, 720);
        setLocationRelativeTo(owner);

        root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        setContentPane(root);
        showLoading();
        reload();
    }

    /** 重新从数据库加载数据并重建界面（认领 / 编辑 / 下架后调用） */
    private void reload() {
        long ticket = seq.next();
        Async.run(this::load, d -> {
            if (!seq.current(ticket)) return;
            if (d.item == null) {
                JOptionPane.showMessageDialog(this, "该信息不存在或已被删除");
                dispose();
                return;
            }
            root.removeAll();
            root.add(buildUi(d));
            root.revalidate();
            root.repaint();
        }, ex -> {
            if (!seq.current(ticket)) return;
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                    JOptionPane.ERROR_MESSAGE);
            dispose();
        });
    }

    /** 后台线程：一次性把详情页需要的数据全部取回 */
    private Detail load() throws SQLException {
        Detail d = new Detail();
        d.item = itemDAO.findById(itemId);
        if (d.item == null) return d;
        d.matches = itemDAO.findMatches(d.item, 5);
        if (d.item.getPublisherId() != viewer.getId()) {
            for (Claim cl : claimDAO.findByItem(itemId)) {
                if ("PENDING".equals(cl.getStatus())) d.pending++;
            }
        }
        if ("LOST".equals(d.item.getType())) {
            User pub = userDAO.findById(d.item.getPublisherId());
            d.publisherPhone = pub == null ? "" : nz(pub.getPhone());
        }
        d.imageState = ImageUtil.state(d.item.getImagePath());
        if (d.imageState == ImageUtil.State.OK) {
            d.thumb = ImageUtil.load(d.item.getImagePath(), 250, 210);
        }
        return d;
    }

    private void showLoading() {
        root.removeAll();
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        p.add(Theme.empty("正在加载信息…"));
        root.add(p, BorderLayout.CENTER);
        root.revalidate();
        root.repaint();
    }

    private JPanel buildUi(Detail d) {
        Item item = d.item;
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);

        panel.add(buildHeader(item), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);

        JPanel top = new JPanel(new BorderLayout(12, 0));
        top.setOpaque(false);
        top.add(buildInfoCard(item), BorderLayout.CENTER);
        top.add(buildImageCard(d), BorderLayout.EAST);
        center.add(top, BorderLayout.NORTH);
        center.add(buildMatchCard(d), BorderLayout.CENTER);

        JScrollPane scroll = Theme.scroll(center);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        panel.add(scroll, BorderLayout.CENTER);

        panel.add(buildButtons(d), BorderLayout.SOUTH);
        return panel;
    }

    /* ---------------- 头部 ---------------- */

    private JPanel buildHeader(Item item) {
        JPanel head = new JPanel(new BorderLayout(16, 0));
        head.setOpaque(false);

        JPanel left = new JPanel(new BorderLayout(12, 0));
        left.setOpaque(false);
        left.add(Theme.iconBadge("FOUND".equals(item.getType()) ? "box" : "search",
                "FOUND".equals(item.getType()) ? Theme.SUCCESS : Theme.DANGER, 48),
                BorderLayout.WEST);

        JPanel text = new JPanel(new BorderLayout(0, 6));
        text.setOpaque(false);
        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        titleRow.setOpaque(false);
        JLabel title = new JLabel(item.getTitle());
        title.setFont(Theme.h2());
        title.setForeground(Theme.TEXT);
        titleRow.add(new Theme.Chip(item.getType()));
        titleRow.add(title);
        String meta = "编号 #" + item.getId()
                + "   ·   " + nz(item.getCategoryName())
                + "   ·   发布于 " + (item.getCreatedAt() == null ? "—"
                : item.getCreatedAt().format(Item.FMT));
        JLabel sub = new JLabel(meta);
        sub.setFont(Theme.small());
        sub.setForeground(Theme.TEXT_SUB);
        text.add(titleRow, BorderLayout.NORTH);
        text.add(sub, BorderLayout.CENTER);
        left.add(text, BorderLayout.CENTER);

        head.add(left, BorderLayout.CENTER);
        head.add(new Theme.Chip(item.getStatus()), BorderLayout.EAST);
        return head;
    }

    /* ---------------- 信息卡 ---------------- */

    private JPanel buildInfoCard(Item item) {
        Theme.CardPanel card = Theme.card("物品信息");
        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);

        JPanel grid = new JPanel(new GridLayout(2, 3, 14, 12));
        grid.setOpaque(false);
        grid.add(kv("类型", item.typeText()));
        grid.add(kv("类别", nz(item.getCategoryName())));
        grid.add(kv("地点", nz(item.getLocation()).isEmpty() ? "—" : nz(item.getLocation())));
        grid.add(kv("发生时间",
                item.getEventTime() == null ? "—" : item.getEventTime().format(Item.FMT)));
        grid.add(kv("发布人", nz(item.getPublisherName())));
        grid.add(kv("发布时间",
                item.getCreatedAt() == null ? "—" : item.getCreatedAt().format(Item.FMT)));
        body.add(grid, BorderLayout.NORTH);

        JPanel descBox = new JPanel(new BorderLayout(0, 8));
        descBox.setOpaque(false);
        JLabel dl = new JLabel("详细描述");
        dl.setFont(Theme.smallBold());
        dl.setForeground(Theme.TEXT_SUB);
        descBox.add(dl, BorderLayout.NORTH);

        JTextArea desc = Theme.textArea(4, 20);
        desc.setText(nz(item.getDescription()).isEmpty() ? "（无描述）" : item.getDescription());
        desc.setEditable(false);
        desc.setCaretPosition(0);
        desc.setBackground(new Color(0xF8FAFC));
        desc.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        JScrollPane sp = new JScrollPane(desc);
        sp.setBorder(new Theme.FieldBorder(Theme.BORDER, 10, 1, new Insets(0, 0, 0, 0)));
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.setPreferredSize(new Dimension(0, 110));
        Theme.styleScrollBar(sp.getVerticalScrollBar());
        descBox.add(sp, BorderLayout.CENTER);

        body.add(descBox, BorderLayout.CENTER);
        card.add(body, BorderLayout.CENTER);
        return card;
    }

    private JPanel kv(String key, String val) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setOpaque(false);
        JLabel k = new JLabel(key);
        k.setFont(Theme.small());
        k.setForeground(Theme.TEXT_MUTE);
        JLabel v = new JLabel(val);
        v.setFont(Theme.bold());
        v.setForeground(Theme.TEXT);
        p.add(k, BorderLayout.NORTH);
        p.add(v, BorderLayout.CENTER);
        return p;
    }

    /* ---------------- 图片卡（点击放大） ---------------- */

    private JPanel buildImageCard(Detail d) {
        Theme.CardPanel card = Theme.card("图片", "点击可放大查看");
        card.setPreferredSize(new Dimension(300, 0));

        JComponent img;
        if (d.imageState == ImageUtil.State.OK && d.thumb != null) {
            JLabel label = new JLabel(d.thumb);
            label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            label.setToolTipText("点击查看原图（支持缩放与拖拽）");
            label.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    ImageViewerDialog.open(ItemDetailDialog.this,
                            d.item.getImagePath(), d.item.getTitle());
                }
            });
            img = label;
        } else {
            boolean broken = d.imageState == ImageUtil.State.BROKEN;
            JPanel empty = new JPanel(new GridBagLayout());
            empty.setOpaque(false);
            JPanel inner = new JPanel();
            inner.setOpaque(false);
            inner.setLayout(new javax.swing.BoxLayout(inner, javax.swing.BoxLayout.Y_AXIS));
            JLabel ic = new JLabel(Icons.of("image", 34, broken ? Theme.DANGER : Theme.BORDER));
            ic.setAlignmentX(Component.CENTER_ALIGNMENT);
            JLabel t = new JLabel(broken ? "图片缺失或已损坏" : "暂无图片");
            t.setFont(Theme.small());
            t.setForeground(broken ? Theme.DANGER : Theme.TEXT_MUTE);
            t.setAlignmentX(Component.CENTER_ALIGNMENT);
            inner.add(ic);
            inner.add(javax.swing.Box.createVerticalStrut(8));
            inner.add(t);
            empty.add(inner);
            img = empty;
        }

        JPanel wrap = new JPanel(new GridBagLayout()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(0xF8FAFC));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 12, 12));
                g2.setColor(Theme.BORDER);
                g2.draw(new RoundRectangle2D.Float(.5f, .5f, getWidth() - 1f, getHeight() - 1f,
                        12, 12));
                g2.dispose();
            }
        };
        wrap.setOpaque(false);
        wrap.add(img);
        card.add(wrap, BorderLayout.CENTER);
        return card;
    }

    /* ---------------- 智能匹配推荐 ---------------- */

    private JPanel buildMatchCard(Detail d) {
        Theme.CardPanel card = Theme.card("智能匹配推荐",
                "类型相反 · 同类别 · 地点相近 · ±7 天");
        DefaultListModel<Item> model = new DefaultListModel<>();
        JList<Item> list = new JList<>(model);
        Theme.styleList(list);
        list.setFixedCellHeight(52);
        list.setCellRenderer(new Theme.TwoLineRenderer(v -> {
            Item it = (Item) v;
            return new String[]{
                    "【" + it.typeText() + "】" + it.getTitle(),
                    nz(it.getLocation()) + "   ·   "
                            + (it.getEventTime() == null ? "—" : it.getEventTime().format(Item.FMT))};
        }));
        for (Item m : d.matches) model.addElement(m);

        list.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    Item m = list.getSelectedValue();
                    if (m != null) {
                        new ItemDetailDialog(ItemDetailDialog.this, viewer, m.getId(), onClose)
                                .setVisible(true);
                    }
                }
            }
        });

        if (d.matches.isEmpty()) {
            JPanel holder = new JPanel(new BorderLayout());
            holder.setOpaque(false);
            holder.add(Theme.empty("暂无匹配的相反类型信息"), BorderLayout.NORTH);
            card.add(holder, BorderLayout.CENTER);
        } else {
            card.add(Theme.scroll(list), BorderLayout.CENTER);
        }
        card.setPreferredSize(new Dimension(0, 230));
        return card;
    }

    /* ---------------- 操作按钮区 ---------------- */

    private JPanel buildButtons(Detail d) {
        Item item = d.item;
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        bar.setOpaque(false);
        boolean isPublisher = item.getPublisherId() == viewer.getId();
        boolean isAdmin = viewer.isAdmin();

        if (isPublisher || isAdmin) {
            JButton manage = Theme.primary("管理认领（待处理 " + d.pending + "）");
            ((Theme.RButton) manage).icon("checkCircle");
            manage.addActionListener(e ->
                    new ClaimsManageDialog(this, item, viewer, this::reload).setVisible(true));
            bar.add(manage);
        }
        if (isPublisher && "OPEN".equals(item.getStatus())) {
            JButton edit = Theme.ghost("编辑信息");
            ((Theme.RButton) edit).icon("edit");
            edit.addActionListener(e ->
                    new PublishDialog(this, viewer, item, this::reload).setVisible(true));
            bar.add(edit);
        }
        if ((isPublisher || isAdmin)
                && ("OPEN".equals(item.getStatus()) || "CLAIMING".equals(item.getStatus()))) {
            JButton close = Theme.ghost("下架");
            close.addActionListener(e -> closeItem(item, close));
            bar.add(close);
        }
        if (isPublisher || isAdmin) {
            JButton del = Theme.danger("删除");
            ((Theme.RButton) del).icon("trash");
            del.addActionListener(e -> deleteItem(item, del));
            bar.add(del);
        }
        // BUG-01：认领中（CLAIMING）时其他用户依然可以提交申请，由发布者择优通过
        if (!isPublisher && "FOUND".equals(item.getType())
                && ("OPEN".equals(item.getStatus()) || "CLAIMING".equals(item.getStatus()))) {
            JButton apply = Theme.success("申请认领");
            ((Theme.RButton) apply).icon("check");
            apply.setToolTipText("已有其他人申请也不影响你提交，发布者会核验凭证后择优通过");
            apply.addActionListener(e ->
                    new ClaimApplyDialog(this, viewer, item, this::reload).setVisible(true));
            bar.add(apply);
        }
        if (!isPublisher && "LOST".equals(item.getType())) {
            String phone = d.publisherPhone;
            JButton contact = Theme.ghost("联系发布人");
            ((Theme.RButton) contact).icon("phone");
            contact.addActionListener(e -> JOptionPane.showMessageDialog(this,
                    "如你捡到该物品，请直接联系发布人：" + (phone.isEmpty() ? "（未留联系方式）" : phone),
                    "联系方式", JOptionPane.INFORMATION_MESSAGE));
            bar.add(contact);
        }
        if (CampusMap.match(item.getLocation()) != null) {
            JButton mapBtn = Theme.ghost("查看地图");
            ((Theme.RButton) mapBtn).icon("map");
            mapBtn.setToolTipText("在校园地图上查看该物品的登记位置");
            mapBtn.addActionListener(e -> LocationPickerDialog.show(this, item.getLocation()));
            bar.add(mapBtn);
        }
        JButton closeBtn = Theme.ghost("关闭");
        closeBtn.addActionListener(e -> dispose());
        bar.add(closeBtn);
        return bar;
    }

    private void closeItem(Item item, JButton btn) {
        if (JOptionPane.showConfirmDialog(this,
                "确定下架该信息吗？下架后不再展示在信息大厅与首页。",
                "确认", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        btn.setEnabled(false);
        Async.run(() -> itemDAO.closeItem(item.getId(), viewer.getId()),
                r -> {
                    btn.setEnabled(true);
                    if (!r.isOk()) {
                        JOptionPane.showMessageDialog(this, "下架失败：" + r.message());
                        reload();
                        return;
                    }
                    Toast.show(this, r.value() > 0
                            ? "已下架，并拒绝了 " + r.value() + " 条待处理申请" : "已下架");
                    onClose.run();
                    dispose();
                },
                ex -> {
                    btn.setEnabled(true);
                    dbErr(ex);
                });
    }

    private void deleteItem(Item item, JButton btn) {
        if (JOptionPane.showConfirmDialog(this,
                "删除后该信息的认领记录也会一并删除，确定删除？",
                "确认删除", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        btn.setEnabled(false);
        String imagePath = item.getImagePath();
        Async.run(() -> {
                    Result r = itemDAO.delete(item.getId(), viewer.getId());
                    // 数据库删除成功后再清理不再被引用的图片文件
                    if (r.isOk() && imagePath != null && !imagePath.trim().isEmpty()
                            && !itemDAO.isImageReferenced(imagePath)) {
                        ImageUtil.delete(imagePath);
                    }
                    return r;
                },
                r -> {
                    btn.setEnabled(true);
                    if (!r.isOk()) {
                        JOptionPane.showMessageDialog(this, "删除失败：" + r.message());
                        reload();
                        return;
                    }
                    onClose.run();
                    dispose();
                },
                ex -> {
                    btn.setEnabled(true);
                    dbErr(ex);
                });
    }

    private void dbErr(Throwable ex) {
        JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                JOptionPane.ERROR_MESSAGE);
    }

    private static String nz(String s) { return s == null ? "" : s; }

    /** 后台一次性取回的详情页数据 */
    private static class Detail {
        Item item;
        List<Item> matches = java.util.Collections.emptyList();
        int pending;
        String publisherPhone = "";
        ImageUtil.State imageState = ImageUtil.State.NONE;
        ImageIcon thumb;
    }
}
