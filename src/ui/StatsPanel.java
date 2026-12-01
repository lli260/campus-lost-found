package ui;

import dao.ClaimDAO;
import dao.ItemDAO;
import dao.UserDAO;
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
        center.add(barChart);
        center.add(lineChart);
        add(center, BorderLayout.CENTER);
    }

    @Override public void refresh() {
        try {
            statRow.removeAll();
            statRow.add(Theme.statCard("物品总数", String.valueOf(itemDAO.countAll()), Theme.ACCENT));
            statRow.add(Theme.statCard("待认领", String.valueOf(itemDAO.countByStatus("OPEN")), Theme.WARNING));
            statRow.add(Theme.statCard("已找回", String.valueOf(itemDAO.countByStatus("RESOLVED")), Theme.SUCCESS));
            statRow.add(Theme.statCard("注册用户", String.valueOf(userDAO.count()), Theme.INFO));
            statRow.add(Theme.statCard("认领申请", String.valueOf(claimDAO.countAll()), Theme.DANGER));
            statRow.revalidate();
            statRow.repaint();

            barChart.setData(itemDAO.categoryStats());     // [类别名, 数量]
            lineChart.setData(itemDAO.monthlyStats(6));    // [月份, 失物数, 拾物数]
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
        }
    }
}
