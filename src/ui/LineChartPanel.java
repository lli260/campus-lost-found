package ui;

import util.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;

/** 自绘折线图（无第三方库）：近 6 个月失物登记 / 拾物招领趋势 */
public class LineChartPanel extends JPanel {

    private List<Object[]> data = new ArrayList<>();   // [月份, 失物数, 拾物数]

    public LineChartPanel() {
        setOpaque(false);
        setPreferredSize(new Dimension(0, 300));
    }

    public void setData(List<Object[]> data) {
        this.data = data == null ? new ArrayList<>() : data;
        repaint();
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int left = 44, bottom = 34, top = 40, right = 18;
        int pw = getWidth() - left - right;
        int ph = getHeight() - top - bottom;
        if (pw <= 10 || ph <= 10) { g2.dispose(); return; }

        // 图例（右上角）
        g2.setFont(Theme.small());
        FontMetrics lfm = g2.getFontMetrics();
        String l1 = "失物登记", l2 = "拾物招领";
        int lw = 22 + lfm.stringWidth(l1) + 18 + 22 + lfm.stringWidth(l2);
        int lx = getWidth() - right - lw;
        legend(g2, lx, 16, Theme.DANGER, l1);
        legend(g2, lx + 22 + lfm.stringWidth(l1) + 18, 16, Theme.SUCCESS, l2);

        if (data.isEmpty()) {
            g2.setFont(Theme.base());
            g2.setColor(Theme.TEXT_MUTE);
            String t = "暂无数据";
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(t, (getWidth() - fm.stringWidth(t)) / 2f, getHeight() / 2f);
            g2.dispose();
            return;
        }

        int max = 1;
        for (Object[] d : data) {
            max = Math.max(max, ((Number) d[1]).intValue());
            max = Math.max(max, ((Number) d[2]).intValue());
        }
        double scaleMax = BarChartPanel.niceMax(max);

        // 虚线网格 + 纵轴刻度
        g2.setFont(Theme.small());
        g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10f, new float[]{4f, 4f}, 0f));
        for (int i = 0; i <= 4; i++) {
            int y = top + (int) (ph * i / 4.0);
            g2.setColor(new Color(0xE8EDF5));
            g2.drawLine(left, y, getWidth() - right, y);
            String lab = String.valueOf((int) Math.round(scaleMax * (1 - i / 4.0)));
            g2.setColor(Theme.TEXT_MUTE);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(lab, left - 8 - fm.stringWidth(lab), y + 4);
        }
        g2.setStroke(new BasicStroke(1f));
        g2.setColor(Theme.BORDER);
        g2.drawLine(left, top + ph, getWidth() - right, top + ph);

        int n = data.size();
        int[] xs = new int[n];
        int[] ysLost = new int[n];
        int[] ysFound = new int[n];
        for (int i = 0; i < n; i++) {
            xs[i] = n == 1 ? left + pw / 2 : left + (int) (pw * i / (double) (n - 1));
            int lost = ((Number) data.get(i)[1]).intValue();
            int found = ((Number) data.get(i)[2]).intValue();
            ysLost[i] = top + (int) (ph * (1 - lost / scaleMax));
            ysFound[i] = top + (int) (ph * (1 - found / scaleMax));
        }

        drawSeries(g2, xs, ysLost, Theme.DANGER);
        drawSeries(g2, xs, ysFound, Theme.SUCCESS);

        // 底部月份标签
        g2.setFont(Theme.small());
        g2.setColor(Theme.TEXT_SUB);
        FontMetrics fm = g2.getFontMetrics();
        for (int i = 0; i < n; i++) {
            String m = String.valueOf(data.get(i)[0]);
            g2.drawString(m, xs[i] - fm.stringWidth(m) / 2f, top + ph + 20);
        }
        g2.dispose();
    }

    private void legend(Graphics2D g2, int x, int y, Color color, String text) {
        g2.setColor(color);
        g2.fillRoundRect(x, y - 6, 16, 6, 6, 6);
        g2.setColor(Theme.TEXT_SUB);
        g2.drawString(text, x + 22, y);
    }

    /** 面积渐变 + 折线 + 数据圆点 */
    private void drawSeries(Graphics2D g2, int[] xs, int[] ys, Color color) {
        if (xs.length == 0) return;
        int baseY = getHeight() - 34;

        Path2D area = new Path2D.Double();
        area.moveTo(xs[0], baseY);
        for (int i = 0; i < xs.length; i++) area.lineTo(xs[i], ys[i]);
        area.lineTo(xs[xs.length - 1], baseY);
        area.closePath();
        g2.setPaint(new GradientPaint(0, 0, Theme.alpha(color, 46),
                0, baseY, Theme.alpha(color, 4)));
        g2.fill(area);

        g2.setColor(color);
        g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D line = new Path2D.Double();
        line.moveTo(xs[0], ys[0]);
        for (int i = 1; i < xs.length; i++) line.lineTo(xs[i], ys[i]);
        g2.draw(line);

        g2.setStroke(new BasicStroke(1f));
        for (int i = 0; i < xs.length; i++) {
            g2.setColor(Color.WHITE);
            g2.fillOval(xs[i] - 5, ys[i] - 5, 10, 10);
            g2.setColor(color);
            g2.fillOval(xs[i] - 3, ys[i] - 3, 6, 6);
        }
    }
}
