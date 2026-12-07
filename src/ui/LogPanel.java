package ui;

import dao.LogDAO;
import model.Item;
import model.OperLog;
import util.DBUtil;
import util.Theme;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;

/** 操作日志（管理员）：最近 200 条 */
public class LogPanel extends JPanel implements Refreshable {

    private DefaultTableModel model;
    private JTable table;
    private JLabel countLabel;

    public LogPanel() {
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        Theme.CardPanel card = Theme.card("操作日志", "仅显示最近 200 条记录");
        add(card, BorderLayout.CENTER);

        model = new DefaultTableModel(new Object[]{"ID", "操作人", "操作", "时间"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        Theme.columnWidths(table, 60, 120, 520, 150);
        card.add(Theme.scroll(table), BorderLayout.CENTER);

        countLabel = Theme.hint("共 0 条记录");
        card.add(countLabel, BorderLayout.SOUTH);
    }

    @Override public void refresh() {
        try {
            model.setRowCount(0);
            int n = 0;
            for (OperLog log : new LogDAO().listRecent(200)) {
                model.addRow(new Object[]{
                        log.getId(), log.getUserName(), log.getAction(),
                        log.getCreatedAt() == null ? "" : log.getCreatedAt().format(Item.FMT)});
                n++;
            }
            countLabel.setText("共 " + n + " 条记录");
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}
