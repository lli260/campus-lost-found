package ui;

import util.Theme;

import javax.swing.*;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/** 自绘柱状图（无第三方库）：各类别物品数量分布 */
public class BarChartPanel extends JPanel {

    private List<Object[]> data = new ArrayList<>();   // [标签, 数值]

    public BarChartPanel() {
        setBackground(Theme.CARD);
        TitledBorder tb = BorderFactory.createTitledBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(Theme.BORDER),
                        BorderFactory.createEmptyBorder(6, 10, 6, 10)),
                "各类别物品数量分布");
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
        for (Object[] d : data) max = Math.max(max, ((Number) d[1]).intValue());

        // 浅色横向网格线 + 纵轴刻度
        g2.setFont(Theme.small());
        for (int i = 0; i <= 4; i++) {
            int y = top + (int) (ph * i / 4.0);
            g2.setColor(Theme.BORDER);
            g2.drawLine(left, y, getWidth() - right, y);
            String lab = String.valueOf((int) Math.round(max * (1 - i / 4.0)));
            g2.setColor(Theme.TEXT_SUB);
            g2.drawString(lab, left - 6 - g2.getFontMetrics().stringWidth(lab), y + 4);
        }

        int n = data.size();
        double slot = pw / (double) n;
        int barW = (int) Math.max(8, Math.min(46, slot * 0.55));
        for (int i = 0; i < n; i++) {
            int v = ((Number) data.get(i)[1]).intValue();
            int bh = (int) (ph * v / (double) max);
            int x = left + (int) (slot * i + (slot - barW) / 2);
            int y = top + ph - bh;

            // 柱体：ACCENT 渐变
            g2.setPaint(new GradientPaint(x, y, Theme.ACCENT, x, top + (float) ph, Theme.ACCENT_D));
            if (bh > 0) g2.fillRoundRect(x, y, barW, bh, 6, 6);

            // 柱顶数值
            String num = String.valueOf(v);
            g2.setColor(Theme.TEXT);
            g2.drawString(num, x + barW / 2 - g2.getFontMetrics().stringWidth(num) / 2, y - 5);

            // 底部标签
            String lab = String.valueOf(data.get(i)[0]);
            if (lab.length() > 5) lab = lab.substring(0, 5);
            g2.setColor(Theme.TEXT_SUB);
            g2.drawString(lab, x + barW / 2 - g2.getFontMetrics().stringWidth(lab) / 2, top + ph + 20);
        }
    }
}
