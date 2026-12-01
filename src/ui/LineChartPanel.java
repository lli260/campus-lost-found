package ui;

import util.Theme;

import javax.swing.*;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/** 自绘折线图（无第三方库）：近 6 个月失物登记 / 拾物招领趋势 */
public class LineChartPanel extends JPanel {

    private List<Object[]> data = new ArrayList<>();   // [月份, 失物数, 拾物数]

    public LineChartPanel() {
        setBackground(Theme.CARD);
        TitledBorder tb = BorderFactory.createTitledBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(Theme.BORDER),
                        BorderFactory.createEmptyBorder(6, 10, 6, 10)),
                "近 6 个月发布趋势");
        tb.setTitleFont(Theme.bold());
        tb.setTitleColor(Theme.TEXT);
        setBorder(tb);
    }

    public void setData(List<Object[]> data) {
        this.data = data == null ? new ArrayList<>() : data;
        repaint();
    }

    @Override protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int left = 50, bottom = 40, top = 48, right = 20;
        int pw = getWidth() - left - right;
        int ph = getHeight() - top - bottom;
        if (pw <= 10 || ph <= 10 || data.isEmpty()) return;

        int max = 1;
        for (Object[] d : data) {
            max = Math.max(max, ((Number) d[1]).intValue());
            max = Math.max(max, ((Number) d[2]).intValue());
        }
        double scaleMax = max * 1.2;                   // 纵轴留出 20% 空间
        int n = data.size();

        // 网格线 + 纵轴刻度
        g2.setFont(Theme.small());
        for (int i = 0; i <= 4; i++) {
            int y = top + (int) (ph * i / 4.0);
            g2.setColor(Theme.BORDER);
            g2.drawLine(left, y, getWidth() - right, y);
            String lab = String.valueOf((int) Math.round(scaleMax * (1 - i / 4.0)));
            g2.setColor(Theme.TEXT_SUB);
            g2.drawString(lab, left - 6 - g2.getFontMetrics().stringWidth(lab), y + 4);
        }

        // 两组折线
        int[] xs = new int[n];
        int[] ysLost = new int[n];
        int[] ysFound = new int[n];
        for (int i = 0; i < n; i++) {
            xs[i] = n == 1 ? left + pw / 2 : left + (int) (pw * i / (double) (n - 1));
            int lost = ((Number) data.get(i)[1]).intValue();
            int found = ((Number) data.get(i)[2]).intValue();
            ysLost[i]  = top + (int) (ph * (1 - lost / scaleMax));
            ysFound[i] = top + (int) (ph * (1 - found / scaleMax));
        }
        drawPolyline(g2, xs, ysLost, Theme.DANGER);
        drawPolyline(g2, xs, ysFound, Theme.SUCCESS);

        // 底部月份标签
        g2.setColor(Theme.TEXT_SUB);
        for (int i = 0; i < n; i++) {
            String m = String.valueOf(data.get(i)[0]);
            g2.drawString(m, xs[i] - g2.getFontMetrics().stringWidth(m) / 2, top + ph + 20);
        }

        // 右上角图例
        FontMetrics fm = g2.getFontMetrics(Theme.small());
        int ly = top - 12;
        int x1 = getWidth() - right - fm.stringWidth("失物登记拾物招领") - 56;
        g2.setColor(Theme.DANGER);
        g2.fillRect(x1, ly - 4, 18, 4);
        g2.setColor(Theme.TEXT);
        g2.drawString("失物登记", x1 + 24, ly);
        int x2 = x1 + 24 + fm.stringWidth("失物登记") + 16;
        g2.setColor(Theme.SUCCESS);
        g2.fillRect(x2, ly - 4, 18, 4);
        g2.setColor(Theme.TEXT);
        g2.drawString("拾物招领", x2 + 24, ly);
    }

    /** 画一条折线 + 数据圆点 */
    private void drawPolyline(Graphics2D g2, int[] xs, int[] ys, Color color) {
        g2.setColor(color);
        for (int i = 0; i < xs.length - 1; i++) {
            g2.drawLine(xs[i], ys[i], xs[i + 1], ys[i + 1]);
        }
        for (int i = 0; i < xs.length; i++) {
            g2.setColor(color);
            g2.fillOval(xs[i] - 4, ys[i] - 4, 8, 8);
            g2.setColor(Color.WHITE);
            g2.fillOval(xs[i] - 2, ys[i] - 2, 4, 4);
        }
    }
}
