package ui;

import util.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/** 自绘柱状图（无第三方库）：各类别物品数量分布 */
public class BarChartPanel extends JPanel {

    private List<Object[]> data = new ArrayList<>();   // [标签, 数值]

    public BarChartPanel() {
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

        int left = 44, top = 22, right = 16;
        int pw = getWidth() - left - right;
        if (pw <= 10) { g2.dispose(); return; }

        if (data.isEmpty()) {
            g2.setFont(Theme.base());
            g2.setColor(Theme.TEXT_MUTE);
            String t = "暂无数据";
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(t, (getWidth() - fm.stringWidth(t)) / 2f, getHeight() / 2f);
            g2.dispose();
            return;
        }

        int n = data.size();
        double slot = pw / (double) n;

        // 标签放不下时改为斜排，并预留更多底部空间
        g2.setFont(Theme.small());
        FontMetrics lfm = g2.getFontMetrics();
        boolean rotate = false;
        for (Object[] d : data) {
            if (lfm.stringWidth(String.valueOf(d[0])) > slot - 6) { rotate = true; break; }
        }
        int bottom = rotate ? 64 : 34;
        int ph = getHeight() - top - bottom;
        if (ph <= 10) { g2.dispose(); return; }

        int max = 1;
        for (Object[] d : data) max = Math.max(max, ((Number) d[1]).intValue());
        int niceMax = niceMax(max);

        // 虚线网格 + 纵轴刻度
        g2.setFont(Theme.small());
        g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10f, new float[]{4f, 4f}, 0f));
        for (int i = 0; i <= 4; i++) {
            int y = top + (int) (ph * i / 4.0);
            g2.setColor(new Color(0xE8EDF5));
            g2.drawLine(left, y, getWidth() - right, y);
            String lab = String.valueOf((int) Math.round(niceMax * (1 - i / 4.0)));
            g2.setColor(Theme.TEXT_MUTE);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(lab, left - 8 - fm.stringWidth(lab), y + 4);
        }
        g2.setStroke(new BasicStroke(1f));
        g2.setColor(Theme.BORDER);
        g2.drawLine(left, top + ph, getWidth() - right, top + ph);

        int barW = (int) Math.max(10, Math.min(48, slot * 0.5));
        for (int i = 0; i < n; i++) {
            int v = ((Number) data.get(i)[1]).intValue();
            int bh = (int) (ph * v / (double) niceMax);
            int x = left + (int) (slot * i + (slot - barW) / 2);
            int y = top + ph - bh;

            if (bh > 0) {
                g2.setPaint(new GradientPaint(x, y, Theme.ACCENT_L, x, top + (float) ph,
                        Theme.ACCENT));
                g2.fill(new RoundRectangle2D.Float(x, y, barW, bh, 10, 10));
                g2.setColor(Theme.ACCENT);
                g2.fillRect(x, top + ph - 8, barW, 8);
            }

            // 柱顶数值
            g2.setFont(Theme.smallBold());
            FontMetrics fm = g2.getFontMetrics();
            String num = String.valueOf(v);
            g2.setColor(Theme.TEXT);
            g2.drawString(num, x + barW / 2f - fm.stringWidth(num) / 2f, y - 7);

            // 底部标签
            g2.setFont(Theme.small());
            FontMetrics fm2 = g2.getFontMetrics();
            String full = String.valueOf(data.get(i)[0]);
            g2.setColor(Theme.TEXT_SUB);
            if (rotate) {
                AffineTransform old = g2.getTransform();
                g2.translate(x + barW / 2.0 - 4, top + ph + 14);
                g2.rotate(Math.toRadians(40));
                g2.drawString(full, 0, 0);
                g2.setTransform(old);
            } else {
                g2.drawString(full, x + barW / 2f - fm2.stringWidth(full) / 2f, top + ph + 20);
            }
        }
        g2.dispose();
    }

    /** 把最大值向上取整到"好看"的刻度（1/2/5/10/20/50... × 4） */
    static int niceMax(int max) {
        if (max <= 4) return 4;
        double step = max / 4.0;
        int[] nice = {1, 2, 5, 10, 20, 25, 50, 100, 200, 500, 1000};
        int s = nice[nice.length - 1];
        for (int c : nice) {
            if (c >= step) { s = c; break; }
        }
        while (s * 4 < max) s *= 2;
        return s * 4;
    }
}
