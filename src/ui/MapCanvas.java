package ui;

import util.CampusMap;
import util.CampusMap.Poi;
import util.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/**
 * 校园地图画布：底图 + 地点图钉，支持滚轮缩放、拖拽平移、悬停提示、点击选中。
 * 图钉颜色含义：红 = 该处有失物登记，绿 = 该处有拾物招领，紫 = 两者都有，灰 = 暂无信息。
 */
public class MapCanvas extends JComponent {

    public interface PoiListener {
        void onPoiSelected(Poi poi);
    }

    private static final int PIN_R = 13;

    private final BufferedImage img;
    private double zoom = 1.0;          // 相对"适应窗口"的倍数
    private double offX, offY;          // 底图左上角在组件中的偏移
    private boolean userAdjusted;       // 用户是否手动缩放 / 平移过

    private final Map<String, int[]> stats = new HashMap<>();   // 地点名 -> {失物数, 拾物数}
    private String selected;
    private Poi hover;
    private boolean pickMode;
    private PoiListener listener;

    private Point pressAt;
    private boolean dragging;

    public MapCanvas() {
        img = CampusMap.image();
        setOpaque(true);
        setBackground(new Color(0xE9EFF6));
        setPreferredSize(new Dimension(640, 420));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        installMouse();
        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                if (!userAdjusted) fit(); else clamp();
                repaint();
            }
        });
    }

    /* ======================= 对外接口 ======================= */

    public void setPoiListener(PoiListener l) { this.listener = l; }

    /** 设置各地点的失物 / 拾物数量 */
    public void setStats(Map<String, int[]> s) {
        stats.clear();
        if (s != null) stats.putAll(s);
        repaint();
    }

    public void setSelected(String poiName) {
        this.selected = poiName;
        repaint();
    }

    public String getSelected() { return selected; }

    /** 选点模式：点击空白处也会吸附到最近的地点 */
    public void setPickMode(boolean b) { this.pickMode = b; }

    public boolean hasImage() { return img != null; }

    public void zoomIn() { zoomAt(center(), 1.2); }

    public void zoomOut() { zoomAt(center(), 1 / 1.2); }

    /** 适应窗口 */
    public void fit() {
        if (img == null) return;
        zoom = 1.0;
        userAdjusted = false;
        double s = scale();
        offX = (getWidth() - img.getWidth() * s) / 2;
        offY = (getHeight() - img.getHeight() * s) / 2;
        repaint();
    }

    /** 把某个地点移到视图中央并放大 */
    public void centerOn(Poi poi) {
        if (img == null || poi == null) return;
        if (zoom < 1.8) zoom = 1.8;
        userAdjusted = true;
        double s = scale();
        offX = getWidth() / 2.0 - poi.getX() * img.getWidth() * s;
        offY = getHeight() / 2.0 - poi.getY() * img.getHeight() * s;
        clamp();
        repaint();
    }

    /* ======================= 坐标换算 ======================= */

    private double baseScale() {
        if (img == null) return 1;
        return Math.min(getWidth() / (double) img.getWidth(),
                getHeight() / (double) img.getHeight());
    }

    private double scale() { return baseScale() * zoom; }

    private Point center() { return new Point(getWidth() / 2, getHeight() / 2); }

    private double sx(Poi p) { return offX + p.getX() * img.getWidth() * scale(); }

    private double sy(Poi p) { return offY + p.getY() * img.getHeight() * scale(); }

    private void clamp() {
        double s = scale();
        double dw = img.getWidth() * s, dh = img.getHeight() * s;
        offX = dw <= getWidth() ? (getWidth() - dw) / 2 : Math.min(0, Math.max(getWidth() - dw, offX));
        offY = dh <= getHeight() ? (getHeight() - dh) / 2 : Math.min(0, Math.max(getHeight() - dh, offY));
    }

    private void zoomAt(Point at, double factor) {
        if (img == null) return;
        double old = scale();
        zoom = Math.max(0.8, Math.min(6.0, zoom * factor));
        double now = scale();
        offX = at.x - (at.x - offX) * (now / old);
        offY = at.y - (at.y - offY) * (now / old);
        userAdjusted = true;
        clamp();
        repaint();
    }

    /* ======================= 交互 ======================= */

    private void installMouse() {
        MouseAdapter ma = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                pressAt = e.getPoint();
                dragging = false;
            }

            @Override public void mouseDragged(MouseEvent e) {
                if (pressAt == null || img == null) return;
                if (!dragging && pressAt.distance(e.getPoint()) > 4) dragging = true;
                if (dragging) {
                    offX += e.getX() - pressAt.x;
                    offY += e.getY() - pressAt.y;
                    pressAt = e.getPoint();
                    userAdjusted = true;
                    clamp();
                    repaint();
                }
            }

            @Override public void mouseReleased(MouseEvent e) {
                if (!dragging) handleClick(e.getPoint());
                pressAt = null;
                dragging = false;
            }

            @Override public void mouseMoved(MouseEvent e) {
                Poi p = poiAt(e.getPoint());
                if (p != hover) { hover = p; repaint(); }
                setToolTipText(p == null ? null : tipOf(p));
            }

            @Override public void mouseExited(MouseEvent e) {
                if (hover != null) { hover = null; repaint(); }
            }

            @Override public void mouseWheelMoved(MouseWheelEvent e) {
                zoomAt(e.getPoint(), e.getWheelRotation() < 0 ? 1.12 : 1 / 1.12);
            }
        };
        addMouseListener(ma);
        addMouseMotionListener(ma);
        addMouseWheelListener(ma);
    }

    private void handleClick(Point pt) {
        if (img == null) return;
        Poi hit = poiAt(pt);
        if (hit == null && pickMode) hit = nearestPoi(pt, 180);
        if (hit == null) return;
        selected = hit.getName();
        repaint();
        if (listener != null) listener.onPoiSelected(hit);
    }

    private Poi poiAt(Point pt) {
        if (img == null) return null;
        Poi best = null;
        double bestD = Double.MAX_VALUE;
        for (Poi p : CampusMap.pois()) {
            double d = distToPin(pt, p);
            if (d < bestD) { bestD = d; best = p; }
        }
        return bestD <= PIN_R + 6 ? best : null;
    }

    private Poi nearestPoi(Point pt, double maxDist) {
        Poi best = null;
        double bestD = Double.MAX_VALUE;
        for (Poi p : CampusMap.pois()) {
            double dx = sx(p) - pt.x, dy = sy(p) - pt.y;
            double d = Math.hypot(dx, dy);
            if (d < bestD) { bestD = d; best = p; }
        }
        return bestD <= maxDist ? best : null;
    }

    /** 点到图钉（圆头 + 尖尾）的近似距离 */
    private double distToPin(Point pt, Poi p) {
        double x = sx(p), y = sy(p);
        int[] st = stats.get(p.getName());
        int total = st == null ? 0 : st[0] + st[1];
        int r = pinRadius(total, p.getName().equals(selected), p == hover);
        double cy = y - r - 8;
        double dHead = Math.hypot(pt.x - x, pt.y - cy) - r;
        double dTail = Math.hypot(pt.x - x, pt.y - (y - 4));
        return Math.min(dHead, dTail);
    }

    private int pinRadius(int total, boolean sel, boolean hov) {
        return (total > 0 ? PIN_R : 9) + (sel ? 3 : 0) + (hov ? 2 : 0);
    }

    private String tipOf(Poi p) {
        int[] st = stats.get(p.getName());
        int lost = st == null ? 0 : st[0], found = st == null ? 0 : st[1];
        return "<html><b>" + p.getName() + "</b>　"
                + CampusMap.categoryLabel(p.getCategory()) + "<br>失物登记 " + lost
                + " 条　拾物招领 " + found + " 条</html>";
    }

    /* ======================= 绘制 ======================= */

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setColor(getBackground());
        g2.fillRect(0, 0, getWidth(), getHeight());

        if (img == null) {
            g2.setColor(Theme.TEXT_MUTE);
            g2.setFont(Theme.base());
            String msg = "未找到地图底图（resources/campus-map.jpg）";
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(msg, (getWidth() - fm.stringWidth(msg)) / 2f, getHeight() / 2f);
            g2.dispose();
            return;
        }

        double s = scale();
        int dw = (int) Math.round(img.getWidth() * s);
        int dh = (int) Math.round(img.getHeight() * s);
        int ox = (int) Math.round(offX), oy = (int) Math.round(offY);

        g2.setColor(new Color(15, 23, 42, 26));
        g2.fillRoundRect(ox + 3, oy + 5, dw, dh, 8, 8);
        g2.drawImage(img, ox, oy, dw, dh, null);
        g2.setColor(new Color(15, 23, 42, 40));
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(ox, oy, dw, dh, 8, 8);

        for (Poi p : CampusMap.pois()) drawPin(g2, p);
        // 名称标签放在图钉之后绘制，避免被遮住
        for (Poi p : CampusMap.pois()) {
            boolean sel = p.getName().equals(selected);
            if (sel || p == hover || !p.isTagged()) drawTag(g2, p, sel || p == hover);
        }
        g2.dispose();
    }

    private void drawPin(Graphics2D g2, Poi p) {
        double x = sx(p), y = sy(p);
        if (x < -40 || y < -40 || x > getWidth() + 40 || y > getHeight() + 60) return;
        int[] st = stats.get(p.getName());
        int lost = st == null ? 0 : st[0], found = st == null ? 0 : st[1];
        int total = lost + found;
        boolean sel = p.getName().equals(selected);
        boolean hov = p == hover;
        int r = pinRadius(total, sel, hov);
        double cy = y - r - 8;

        Color c = total == 0 ? Theme.GRAY
                : (lost > 0 && found > 0 ? Theme.ACCENT : (lost > 0 ? Theme.DANGER : Theme.SUCCESS));

        Area shape = new Area(new Ellipse2D.Double(x - r, cy - r, r * 2.0, r * 2.0));
        Path2D tail = new Path2D.Double();
        tail.moveTo(x, y);
        tail.lineTo(x - r * 0.62, cy + r * 0.72);
        tail.lineTo(x + r * 0.62, cy + r * 0.72);
        tail.closePath();
        shape.add(new Area(tail));

        if (sel) {                                   // 选中：外圈光环
            g2.setColor(Theme.alpha(c, 60));
            g2.fill(new Ellipse2D.Double(x - r - 7, cy - r - 7, (r + 7) * 2.0, (r + 7) * 2.0));
        }
        g2.setColor(new Color(15, 23, 42, 40));
        g2.translate(1, 2);
        g2.fill(shape);
        g2.translate(-1, -2);

        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(shape);
        g2.setColor(total == 0 ? Theme.alpha(c, 190) : c);
        g2.fill(shape);

        if (total > 0) {
            g2.setColor(Color.WHITE);
            g2.setFont(Theme.font(total > 99 ? 10 : 11, true));
            FontMetrics fm = g2.getFontMetrics();
            String t = String.valueOf(total);
            g2.drawString(t, (float) (x - fm.stringWidth(t) / 2.0),
                    (float) (cy + (fm.getAscent() - fm.getDescent()) / 2.0));
        } else {
            g2.setColor(Color.WHITE);
            g2.fill(new Ellipse2D.Double(x - 2.5, cy - 2.5, 5, 5));
        }
    }

    private void drawTag(Graphics2D g2, Poi p, boolean strong) {
        double x = sx(p), y = sy(p);
        if (x < -60 || y < -40 || x > getWidth() + 60 || y > getHeight() + 60) return;
        g2.setFont(Theme.smallBold());
        FontMetrics fm = g2.getFontMetrics();
        String text = p.getName();
        int w = fm.stringWidth(text) + 18, h = 22;
        int tx = (int) (x - w / 2.0);
        int ty = (int) (y + 7);
        tx = Math.max(4, Math.min(getWidth() - w - 4, tx));
        ty = Math.max(4, Math.min(getHeight() - h - 4, ty));

        g2.setColor(new Color(15, 23, 42, 30));
        g2.fill(new RoundRectangle2D.Float(tx + 1, ty + 2, w, h, 11, 11));
        g2.setColor(strong ? Theme.ACCENT : Color.WHITE);
        g2.fill(new RoundRectangle2D.Float(tx, ty, w, h, 11, 11));
        g2.setColor(strong ? Theme.ACCENT : Theme.BORDER);
        g2.setStroke(new BasicStroke(1f));
        g2.draw(new RoundRectangle2D.Float(tx + .5f, ty + .5f, w - 1f, h - 1f, 11, 11));
        g2.setColor(strong ? Color.WHITE : Theme.TEXT);
        g2.drawString(text, tx + 9, ty + (h + fm.getAscent() - fm.getDescent()) / 2f);
    }
}
