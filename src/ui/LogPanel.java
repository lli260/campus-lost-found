package ui;

import dao.LogDAO;
import model.Item;
import model.OperLog;
import util.Theme;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;

/** 操作日志（管理员）：最近 200 条 */
public class LogPanel extends JPanel implements Refreshable {

    private DefaultTableModel model;
    private JTable table;

    public LogPanel() {
        setLayout(new BorderLayout(0, 10));
        setOpaque(false);

        model = new DefaultTableModel(new Object[]{"ID", "操作人", "操作", "时间"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JLabel tip = new JLabel("仅显示最近 200 条操作记录");
        tip.setFont(Theme.small());
        tip.setForeground(Theme.TEXT_SUB);
        tip.setBorder(BorderFactory.createEmptyBorder(4, 4, 0, 4));
        add(tip, BorderLayout.SOUTH);
    }

    @Override public void refresh() {
        try {
            model.setRowCount(0);
            for (OperLog log : new LogDAO().listRecent(200)) {
                model.addRow(new Object[]{
                        log.getId(), log.getUserName(), log.getAction(),
                        log.getCreatedAt() == null ? "" : log.getCreatedAt().format(Item.FMT)});
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "数据库错误", JOptionPane.ERROR_MESSAGE);
        }
    }
}
