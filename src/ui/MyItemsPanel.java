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
    private List<Item> items = new ArrayList<>();

    public MyItemsPanel(User user, JFrame frame) {
        this.user = user;
        this.frame = frame;
        setLayout(new BorderLayout(0, 10));
        setOpaque(false);

        model = new DefaultTableModel(new Object[]{
                "ID", "类型", "标题", "类别", "地点", "状态", "发布时间"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        bar.setOpaque(false);
        JButton detail = Theme.primary("查看详情");
        detail.addActionListener(e -> {
            Item it = selected();
            if (it == null) { warn("请先选择一条记录"); return; }
            new ItemDetailDialog(frame, user, it.getId(), this::refresh).setVisible(true);
        });
        JButton edit = Theme.ghost("编辑");
        edit.addActionListener(e -> {
            Item it = selected();
            if (it == null) { warn("请先选择一条记录"); return; }
            if (!"OPEN".equals(it.getStatus())) { warn("只有" + Theme.chipText("OPEN") + "状态的信息可以编辑"); return; }
            new PublishDialog(frame, user, it, this::refresh).setVisible(true);
        });
        JButton close = Theme.ghost("下架");
        close.addActionListener(e -> closeSelected());
        JButton del = Theme.danger("删除");
        del.addActionListener(e -> deleteSelected());
        JButton refreshBtn = Theme.ghost("刷新");
        refreshBtn.addActionListener(e -> refresh());
        bar.add(detail);
        bar.add(edit);
        bar.add(close);
        bar.add(del);
        bar.add(refreshBtn);

        JLabel tip = new JLabel("提示：编辑仅对待认领状态开放；删除会同时删除相关认领记录");
        tip.setFont(Theme.small());
        tip.setForeground(Theme.TEXT_SUB);
        bar.add(Box.createHorizontalStrut(12));
        bar.add(tip);

        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        south.add(bar, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);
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
            itemDAO.updateStatus(it.getId(), "CLOSED");
            LogDAO.insert(user.getId(), "下架信息【" + it.getTitle() + "】");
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
        } catch (SQLException ex) { dbErr(ex); }
    }

    private void warn(String m) { JOptionPane.showMessageDialog(this, m); }

    private void dbErr(SQLException ex) {
        JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
