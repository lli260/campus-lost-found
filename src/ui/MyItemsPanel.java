package ui;

import dao.ItemDAO;
import dao.LogDAO;
import model.Item;
import model.User;
import util.DBUtil;
import util.Theme;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** 我的发布：查看 / 编辑 / 下架 / 删除 */
public class MyItemsPanel extends JPanel implements Refreshable {

    private final User user;
    private final JFrame frame;
    private final ItemDAO itemDAO = new ItemDAO();

    private DefaultTableModel model;
    private JTable table;
    private JLabel countLabel;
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
        bar.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));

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
        JButton close = Theme.ghost("下架");
        close.addActionListener(e -> closeSelected());
        JButton del = Theme.danger("删除");
        ((Theme.RButton) del).icon("trash");
        del.addActionListener(e -> deleteSelected());
        JButton refreshBtn = Theme.ghost("刷新");
        ((Theme.RButton) refreshBtn).icon("refresh");
        refreshBtn.addActionListener(e -> refresh());
        btns.add(detail);
        btns.add(edit);
        btns.add(close);
        btns.add(del);
        btns.add(refreshBtn);
        bar.add(btns, BorderLayout.WEST);

        countLabel = Theme.hint("编辑仅对待认领状态开放；删除会同时删除相关认领记录");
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
                "确定下架【" + it.getTitle() + "】吗？", "确认",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            int rejected = itemDAO.closeItem(it.getId());
            if (rejected < 0) { warn("该信息当前状态不允许下架"); refresh(); return; }
            LogDAO.insert(user.getId(), "下架信息【" + it.getTitle() + "】"
                    + (rejected > 0 ? "，同时拒绝 " + rejected + " 条待处理申请" : ""));
            Toast.show(this, rejected > 0 ? "已下架，并拒绝了 " + rejected + " 条待处理申请" : "已下架");
            refresh();
        } catch (SQLException ex) { dbErr(ex); }
    }

    private void deleteSelected() {
        Item it = selected();
        if (it == null) { warn("请先选择一条记录"); return; }
        if (JOptionPane.showConfirmDialog(this,
                "删除后相关认领记录也会一并删除，确定删除【" + it.getTitle() + "】吗？",
                "确认删除", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            itemDAO.delete(it.getId());
            LogDAO.insert(user.getId(), "删除信息【" + it.getTitle() + "】");
            Toast.show(this, "已删除");
            refresh();
        } catch (SQLException ex) { dbErr(ex); }
    }

    @Override public void refresh() {
        try {
            items = itemDAO.search(null, null, null, null, null, user.getId(), 200);
            model.setRowCount(0);
            for (Item it : items) {
                model.addRow(new Object[]{
                        it.getId(), it.getType(), it.getTitle(), it.getCategoryName(),
                        nz(it.getLocation()), it.getStatus(),
                        it.getCreatedAt() == null ? "" : it.getCreatedAt().format(Item.FMT)});
            }
            countLabel.setText("共 " + items.size() + " 条"
                    + (items.size() >= 200 ? "（已达查询上限，仅显示前 200 条）" : "")
                    + " · 编辑仅对待认领状态开放");
        } catch (SQLException ex) { dbErr(ex); }
    }

    private void warn(String m) { JOptionPane.showMessageDialog(this, m); }

    private void dbErr(SQLException ex) {
        JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                JOptionPane.ERROR_MESSAGE);
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
