package ui;

import dao.LogDAO;
import model.Item;
import model.OperLog;
import util.Async;
import util.DBUtil;
import util.Theme;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.util.List;

/**
 * 操作日志（管理员）：最近 200 条。
 *
 * 改进（BUG-12）：日志写入失败不再被静默吞掉——本页面会显示本次运行累计的失败次数，
 * 并把最近几条失败原因（含本地补偿文件位置）展示给管理员。
 */
public class LogPanel extends JPanel implements Refreshable {

    private final LogDAO logDAO = new LogDAO();
    private final Async.Seq seq = new Async.Seq();

    private DefaultTableModel model;
    private JTable table;
    private JLabel countLabel;
    private JLabel warnLabel;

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

        JPanel south = new JPanel(new BorderLayout(0, 6));
        south.setOpaque(false);
        warnLabel = new JLabel(" ");
        warnLabel.setFont(Theme.small());
        warnLabel.setForeground(Theme.DANGER);
        south.add(warnLabel, BorderLayout.NORTH);
        countLabel = Theme.hint("正在加载…");
        south.add(countLabel, BorderLayout.SOUTH);
        card.add(south, BorderLayout.SOUTH);
    }

    @Override public void refresh() {
        long ticket = seq.next();
        Async.run(() -> logDAO.listRecent(200),
                list -> {
                    if (!seq.current(ticket)) return;
                    model.setRowCount(0);
                    for (OperLog log : list) {
                        model.addRow(new Object[]{
                                log.getId(), log.getUserName(), log.getAction(),
                                log.getCreatedAt() == null ? ""
                                        : log.getCreatedAt().format(Item.FMT)});
                    }
                    countLabel.setText("共 " + list.size() + " 条记录");
                    renderWarning();
                },
                ex -> {
                    if (!seq.current(ticket)) return;
                    JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                            JOptionPane.ERROR_MESSAGE);
                });
    }

    private void renderWarning() {
        int failed = LogDAO.failureCount();
        if (failed == 0) {
            warnLabel.setText(" ");
            warnLabel.setToolTipText(null);
            return;
        }
        List<String> recent = LogDAO.recentFailures();
        String last = recent.isEmpty() ? "" : recent.get(recent.size() - 1);
        warnLabel.setText("⚠ 本次运行中有 " + failed + " 条操作日志写入失败，"
                + "补偿记录见 logs/audit-fallback.log");
        warnLabel.setToolTipText("<html>" + String.join("<br>", recent).replace("|", "｜")
                + "</html>");
        warnLabel.setForeground(new Color(0xEF4444));
        if (!last.isEmpty()) System.err.println("[日志写入失败] 最近一条: " + last);
    }
}
