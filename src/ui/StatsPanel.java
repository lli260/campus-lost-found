package ui;

import dao.ClaimDAO;
import dao.ItemDAO;
import dao.UserDAO;
import util.Async;
import util.DBUtil;
import util.Theme;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;

/** 数据统计（管理员）：统计卡片 + 自绘柱状图 + 自绘折线图 */
public class StatsPanel extends JPanel implements Refreshable {

    private final ItemDAO itemDAO = new ItemDAO();
    private final UserDAO userDAO = new UserDAO();
    private final ClaimDAO claimDAO = new ClaimDAO();
    private final Async.Seq seq = new Async.Seq();

    private final JPanel statRow = new JPanel(new GridLayout(1, 5, 12, 0));
    private final BarChartPanel barChart = new BarChartPanel();
    private final LineChartPanel lineChart = new LineChartPanel();

    public StatsPanel() {
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);
        statRow.setOpaque(false);
        add(statRow, BorderLayout.NORTH);

        JPanel center = new JPanel(new GridLayout(1, 2, 12, 0));
        center.setOpaque(false);

        Theme.CardPanel barCard = Theme.card("各类别物品数量分布", "柱状图");
        barCard.add(barChart, BorderLayout.CENTER);
        center.add(barCard);

        Theme.CardPanel lineCard = Theme.card("近 6 个月发布趋势", "折线图");
        lineCard.add(lineChart, BorderLayout.CENTER);
        center.add(lineCard);

        add(center, BorderLayout.CENTER);
    }

    @Override public void refresh() {
        long ticket = seq.next();
        Async.run(this::load,
                d -> {
                    if (!seq.current(ticket)) return;
                    statRow.removeAll();
                    statRow.add(Theme.statCard("物品总数", String.valueOf(d.itemTotal),
                            Theme.ACCENT, "box"));
                    statRow.add(Theme.statCard("待认领", String.valueOf(d.openCount),
                            Theme.WARNING, "clock"));
                    statRow.add(Theme.statCard("已找回", String.valueOf(d.resolvedCount),
                            Theme.SUCCESS, "checkCircle"));
                    statRow.add(Theme.statCard("注册用户", String.valueOf(d.userCount),
                            Theme.INFO, "users"));
                    statRow.add(Theme.statCard("认领申请", String.valueOf(d.claimCount),
                            Theme.DANGER, "check"));
                    statRow.revalidate();
                    statRow.repaint();
                    barChart.setData(d.byCategory);
                    lineChart.setData(d.byMonth);
                },
                ex -> {
                    if (!seq.current(ticket)) return;
                    JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                            JOptionPane.ERROR_MESSAGE);
                });
    }

    /** 后台线程：合并统计页的多次独立查询 */
    private Stats load() throws SQLException {
        Stats d = new Stats();
        d.itemTotal = itemDAO.countAll();
        d.openCount = itemDAO.countByStatus("OPEN");
        d.resolvedCount = itemDAO.countByStatus("RESOLVED");
        d.userCount = userDAO.count();
        d.claimCount = claimDAO.countAll();
        d.byCategory = itemDAO.categoryStats();
        d.byMonth = itemDAO.monthlyStats(6);
        return d;
    }

    private static class Stats {
        int itemTotal, openCount, resolvedCount, userCount, claimCount;
        java.util.List<Object[]> byCategory = java.util.Collections.emptyList();
        java.util.List<Object[]> byMonth = java.util.Collections.emptyList();
    }
}
