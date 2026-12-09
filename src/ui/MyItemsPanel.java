package ui;

import dao.ItemDAO;
import dao.Result;
import model.Item;
import model.User;
import util.Async;
import util.DBUtil;
import util.ImageUtil;
import util.Theme;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * 我的发布：查看 / 编辑 / 下架 / 删除。
 *
 * 写操作全部经由 {@code ItemDAO} 在事务内校验操作者与物品归属（权限不再只在 UI 层），
 * 并在数据库操作成功后再清理不再被引用的图片文件。
 */
public class MyItemsPanel extends JPanel implements Refreshable {

    private static final int LIMIT = 200;

    private final User user;
    private final JFrame frame;
    private final ItemDAO itemDAO = new ItemDAO();
    private final Async.Seq seq = new Async.Seq();

    private DefaultTableModel model;
    private JTable table;
    private JLabel countLabel;
    private JButton closeBtn;
    private JButton delBtn;
    private List<Item> items = new ArrayList<>();

    public MyItemsPanel(User user, JFrame frame) {
        this.user = user;
        this.frame = frame;
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        Theme.CardPanel card = Theme.card("我发布的信息", "双击行查看详情");
        add(card, BorderLayout.CENTER);

        model = new DefaultTableModel(new Object[]{
                "ID", "类型", "标题", "类别", "地点", "状态", "发布时间"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        Theme.columnWidths(table, 50, 90, 240, 100, 120, 90, 140);
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) {
                    Item it = selected();
                    if (it != null) {
                        new ItemDetailDialog(frame, user, it.getId(), MyItemsPanel.this::refresh)
                                .setVisible(true);
                    }
                }
            }
        });
        card.add(Theme.scroll(table), BorderLayout.CENTER);

        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        bar.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 0, 0, 0));

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        btns.setOpaque(false);
        JButton detail = Theme.primary("查看详情");
        ((Theme.RButton) detail).icon("eye");
        detail.addActionListener(e -> {
            Item it = selected();
            if (it == null) { warn("请先选择一条记录"); return; }
            new ItemDetailDialog(frame, user, it.getId(), this::refresh).setVisible(true);
        });
        JButton edit = Theme.ghost("编辑");
        ((Theme.RButton) edit).icon("edit");
        edit.addActionListener(e -> {
            Item it = selected();
            if (it == null) { warn("请先选择一条记录"); return; }
            if (!"OPEN".equals(it.getStatus())) {
                warn("只有" + Theme.chipText("OPEN") + "状态的信息可以编辑");
                return;
            }
            new PublishDialog(frame, user, it, this::refresh).setVisible(true);
        });
        closeBtn = Theme.ghost("下架");
        closeBtn.addActionListener(e -> closeSelected());
        delBtn = Theme.danger("删除");
        ((Theme.RButton) delBtn).icon("trash");
        delBtn.addActionListener(e -> deleteSelected());
        JButton refreshBtn = Theme.ghost("刷新");
        ((Theme.RButton) refreshBtn).icon("refresh");
        refreshBtn.addActionListener(e -> refresh());
        btns.add(detail);
        btns.add(edit);
        btns.add(closeBtn);
        btns.add(delBtn);
        btns.add(refreshBtn);
        bar.add(btns, BorderLayout.WEST);

        countLabel = Theme.hint("正在加载…");
        bar.add(countLabel, BorderLayout.EAST);
        card.add(bar, BorderLayout.SOUTH);
    }

    private Item selected() {
        int vr = table.getSelectedRow();
        if (vr < 0) return null;
        return items.get(table.convertRowIndexToModel(vr));
    }

    private void closeSelected() {
        Item it = selected();
        if (it == null) { warn("请先选择一条记录"); return; }
        if (!"OPEN".equals(it.getStatus()) && !"CLAIMING".equals(it.getStatus())) {
            warn("只有待认领 / 认领中状态的信息可以下架");
            return;
        }
        if (JOptionPane.showConfirmDialog(this,
                "确定下架【" + it.getTitle() + "】吗？下架后不再展示在信息大厅与首页。", "确认",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;

        closeBtn.setEnabled(false);
        Async.run(() -> itemDAO.closeItem(it.getId(), user.getId()),
                r -> {
                    closeBtn.setEnabled(true);
                    if (!r.isOk()) {
                        warn("下架失败：" + r.message());
                        refresh();
                        return;
                    }
                    Toast.show(this, r.value() > 0
                            ? "已下架，并拒绝了 " + r.value() + " 条待处理申请" : "已下架");
                    refresh();
                },
                ex -> {
                    closeBtn.setEnabled(true);
                    dbErr(ex);
                });
    }

    private void deleteSelected() {
        Item it = selected();
        if (it == null) { warn("请先选择一条记录"); return; }
        if (JOptionPane.showConfirmDialog(this,
                "删除后相关认领记录也会一并删除，确定删除【" + it.getTitle() + "】吗？",
                "确认删除", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;

        String imagePath = it.getImagePath();
        delBtn.setEnabled(false);
        Async.run(() -> {
                    Result r = itemDAO.delete(it.getId(), user.getId());
                    if (r.isOk() && imagePath != null && !imagePath.trim().isEmpty()
                            && !itemDAO.isImageReferenced(imagePath)) {
                        ImageUtil.delete(imagePath);
                    }
                    return r;
                },
                r -> {
                    delBtn.setEnabled(true);
                    if (!r.isOk()) {
                        warn("删除失败：" + r.message());
                        refresh();
                        return;
                    }
                    Toast.show(this, "已删除");
                    refresh();
                },
                ex -> {
                    delBtn.setEnabled(true);
                    dbErr(ex);
                });
    }

    @Override public void refresh() {
        long ticket = seq.next();
        Async.run(() -> {
                    List<Item> list = itemDAO.search(null, null, null, null, null,
                            user.getId(), LIMIT, false);
                    int total = list.size() >= LIMIT
                            ? itemDAO.countSearch(null, null, null, null, null, user.getId(), false)
                            : list.size();
                    return new Object[]{list, total};
                },
                res -> {
                    if (!seq.current(ticket)) return;
                    @SuppressWarnings("unchecked")
                    List<Item> list = (List<Item>) res[0];
                    int total = (Integer) res[1];
                    items = list;
                    model.setRowCount(0);
                    for (Item it : items) {
                        model.addRow(new Object[]{
                                it.getId(), it.getType(), it.getTitle(), it.getCategoryName(),
                                nz(it.getLocation()), it.getStatus(),
                                it.getCreatedAt() == null ? "" : it.getCreatedAt().format(Item.FMT)});
                    }
                    countLabel.setText("共 " + total + " 条"
                            + (total > LIMIT ? "（仅显示最新 " + LIMIT + " 条）" : "")
                            + " · 编辑仅对待认领状态开放");
                },
                ex -> {
                    if (!seq.current(ticket)) return;
                    dbErr(ex);
                });
    }

    private void warn(String m) { JOptionPane.showMessageDialog(this, m); }

    private void dbErr(Throwable ex) {
        JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                JOptionPane.ERROR_MESSAGE);
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
