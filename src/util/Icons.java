package util;

import javax.swing.Icon;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * 矢量图标库（纯 Java2D 绘制，零外部资源）。
 * 坐标使用 0~1 归一化空间，绘制时按目标尺寸缩放。
 */
public class Icons {

    public static Icon of(String key, int size, Color color) {
        return new Vec(key, size, color);
    }

    private static class Vec implements Icon {
        private final String key;
        private final int size;
        private final Color color;

        Vec(String key, int size, Color color) {
            this.key = key;
            this.size = size;
            this.color = color;
        }

        @Override public int getIconWidth() { return size; }

        @Override public int getIconHeight() { return size; }

        @Override public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,
                    RenderingHints.VALUE_STROKE_PURE);
            g2.translate(x, y);
            g2.scale(size, size);
            g2.setColor(color);
            g2.setStroke(new BasicStroke(0.09f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            draw(g2, key);
            g2.dispose();
        }
    }

    private static void line(Graphics2D g, double x1, double y1, double x2, double y2) {
        g.draw(new Line2D.Double(x1, y1, x2, y2));
    }

    private static void circle(Graphics2D g, double cx, double cy, double r) {
        g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
    }

    private static void dot(Graphics2D g, double cx, double cy, double r) {
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
    }

    private static void rrect(Graphics2D g, double x, double y, double w, double h, double r) {
        g.draw(new RoundRectangle2D.Double(x, y, w, h, r * 2, r * 2));
    }

    private static void draw(Graphics2D g, String key) {
        switch (key) {
            case "home": {
                line(g, 0.12, 0.48, 0.5, 0.15);
                line(g, 0.5, 0.15, 0.88, 0.48);
                line(g, 0.22, 0.44, 0.22, 0.85);
                line(g, 0.78, 0.44, 0.78, 0.85);
                line(g, 0.22, 0.85, 0.78, 0.85);
                line(g, 0.42, 0.85, 0.42, 0.6);
                line(g, 0.42, 0.6, 0.58, 0.6);
                line(g, 0.58, 0.6, 0.58, 0.85);
                break;
            }
            case "search": {
                circle(g, 0.42, 0.42, 0.27);
                line(g, 0.61, 0.61, 0.87, 0.87);
                break;
            }
            case "plus": {
                line(g, 0.5, 0.17, 0.5, 0.83);
                line(g, 0.17, 0.5, 0.83, 0.5);
                break;
            }
            case "box": {
                rrect(g, 0.15, 0.27, 0.7, 0.58, 0.1);
                line(g, 0.15, 0.45, 0.85, 0.45);
                line(g, 0.42, 0.36, 0.58, 0.36);
                break;
            }
            case "check": {
                line(g, 0.18, 0.52, 0.41, 0.75);
                line(g, 0.41, 0.75, 0.83, 0.28);
                break;
            }
            case "checkCircle": {
                circle(g, 0.5, 0.5, 0.38);
                line(g, 0.33, 0.51, 0.45, 0.63);
                line(g, 0.45, 0.63, 0.69, 0.39);
                break;
            }
            case "bell": {
                Path2D p = new Path2D.Double();
                p.moveTo(0.24, 0.68);
                p.curveTo(0.24, 0.28, 0.76, 0.28, 0.76, 0.68);
                p.lineTo(0.85, 0.75);
                p.lineTo(0.15, 0.75);
                p.closePath();
                g.draw(p);
                line(g, 0.44, 0.86, 0.56, 0.86);
                line(g, 0.5, 0.18, 0.5, 0.26);
                break;
            }
            case "users": {
                circle(g, 0.37, 0.33, 0.15);
                Path2D p = new Path2D.Double();
                p.moveTo(0.13, 0.82);
                p.curveTo(0.13, 0.56, 0.61, 0.56, 0.61, 0.82);
                g.draw(p);
                circle(g, 0.72, 0.35, 0.11);
                Path2D p2 = new Path2D.Double();
                p2.moveTo(0.68, 0.58);
                p2.curveTo(0.8, 0.56, 0.89, 0.65, 0.89, 0.8);
                g.draw(p2);
                break;
            }
            case "chart": {
                g.fill(new RoundRectangle2D.Double(0.15, 0.52, 0.17, 0.32, 0.06, 0.06));
                g.fill(new RoundRectangle2D.Double(0.41, 0.26, 0.17, 0.58, 0.06, 0.06));
                g.fill(new RoundRectangle2D.Double(0.67, 0.42, 0.17, 0.42, 0.06, 0.06));
                line(g, 0.1, 0.87, 0.9, 0.87);
                break;
            }
            case "logs": {
                dot(g, 0.2, 0.28, 0.05);
                dot(g, 0.2, 0.5, 0.05);
                dot(g, 0.2, 0.72, 0.05);
                line(g, 0.34, 0.28, 0.84, 0.28);
                line(g, 0.34, 0.5, 0.84, 0.5);
                line(g, 0.34, 0.72, 0.66, 0.72);
                break;
            }
            case "logout": {
                line(g, 0.5, 0.18, 0.22, 0.18);
                line(g, 0.22, 0.18, 0.22, 0.82);
                line(g, 0.22, 0.82, 0.5, 0.82);
                line(g, 0.42, 0.5, 0.84, 0.5);
                line(g, 0.68, 0.34, 0.84, 0.5);
                line(g, 0.68, 0.66, 0.84, 0.5);
                break;
            }
            case "user": {
                circle(g, 0.5, 0.33, 0.17);
                Path2D p = new Path2D.Double();
                p.moveTo(0.19, 0.85);
                p.curveTo(0.19, 0.57, 0.81, 0.57, 0.81, 0.85);
                g.draw(p);
                break;
            }
            case "refresh": {
                g.draw(new Arc2D.Double(0.18, 0.18, 0.64, 0.64, 30, 290, Arc2D.OPEN));
                line(g, 0.8, 0.61, 0.62, 0.52);
                line(g, 0.8, 0.61, 0.7, 0.76);
                break;
            }
            case "edit": {
                line(g, 0.2, 0.8, 0.28, 0.6);
                line(g, 0.28, 0.6, 0.7, 0.18);
                line(g, 0.7, 0.18, 0.82, 0.3);
                line(g, 0.82, 0.3, 0.4, 0.72);
                line(g, 0.4, 0.72, 0.2, 0.8);
                break;
            }
            case "trash": {
                line(g, 0.16, 0.3, 0.84, 0.3);
                line(g, 0.4, 0.3, 0.4, 0.2);
                line(g, 0.4, 0.2, 0.6, 0.2);
                line(g, 0.6, 0.2, 0.6, 0.3);
                Path2D p = new Path2D.Double();
                p.moveTo(0.25, 0.3);
                p.lineTo(0.3, 0.85);
                p.lineTo(0.7, 0.85);
                p.lineTo(0.75, 0.3);
                g.draw(p);
                line(g, 0.43, 0.45, 0.43, 0.7);
                line(g, 0.57, 0.45, 0.57, 0.7);
                break;
            }
            case "eye": {
                Path2D p = new Path2D.Double();
                p.moveTo(0.08, 0.5);
                p.quadTo(0.5, 0.12, 0.92, 0.5);
                p.quadTo(0.5, 0.88, 0.08, 0.5);
                p.closePath();
                g.draw(p);
                circle(g, 0.5, 0.5, 0.13);
                break;
            }
            case "close": {
                line(g, 0.24, 0.24, 0.76, 0.76);
                line(g, 0.76, 0.24, 0.24, 0.76);
                break;
            }
            case "image": {
                rrect(g, 0.13, 0.2, 0.74, 0.6, 0.1);
                dot(g, 0.33, 0.37, 0.06);
                Path2D p = new Path2D.Double();
                p.moveTo(0.18, 0.72);
                p.lineTo(0.4, 0.48);
                p.lineTo(0.54, 0.62);
                p.lineTo(0.64, 0.53);
                p.lineTo(0.82, 0.7);
                g.draw(p);
                break;
            }
            case "phone": {
                rrect(g, 0.32, 0.11, 0.36, 0.78, 0.09);
                dot(g, 0.5, 0.79, 0.04);
                break;
            }
            case "calendar": {
                rrect(g, 0.13, 0.22, 0.74, 0.62, 0.09);
                line(g, 0.13, 0.42, 0.87, 0.42);
                line(g, 0.32, 0.13, 0.32, 0.28);
                line(g, 0.68, 0.13, 0.68, 0.28);
                break;
            }
            case "location": {
                Path2D p = new Path2D.Double();
                p.moveTo(0.5, 0.9);
                p.curveTo(0.18, 0.6, 0.2, 0.13, 0.5, 0.13);
                p.curveTo(0.8, 0.13, 0.82, 0.6, 0.5, 0.9);
                g.draw(p);
                circle(g, 0.5, 0.42, 0.11);
                break;
            }
            case "tag": {
                Path2D p = new Path2D.Double();
                p.moveTo(0.13, 0.5);
                p.lineTo(0.5, 0.13);
                p.lineTo(0.87, 0.13);
                p.lineTo(0.87, 0.5);
                p.lineTo(0.5, 0.87);
                p.closePath();
                g.draw(p);
                dot(g, 0.66, 0.34, 0.06);
                break;
            }
            case "key": {
                circle(g, 0.31, 0.5, 0.17);
                line(g, 0.48, 0.5, 0.87, 0.5);
                line(g, 0.7, 0.5, 0.7, 0.67);
                line(g, 0.83, 0.5, 0.83, 0.63);
                break;
            }
            case "star": {
                Path2D p = new Path2D.Double();
                double cx = 0.5, cy = 0.52, ro = 0.4, ri = 0.17;
                for (int i = 0; i < 10; i++) {
                    double a = -Math.PI / 2 + i * Math.PI / 5;
                    double r = (i % 2 == 0) ? ro : ri;
                    double x = cx + Math.cos(a) * r, y = cy + Math.sin(a) * r;
                    if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
                }
                p.closePath();
                g.draw(p);
                break;
            }
            case "filter": {
                Path2D p = new Path2D.Double();
                p.moveTo(0.12, 0.2);
                p.lineTo(0.88, 0.2);
                p.lineTo(0.58, 0.54);
                p.lineTo(0.58, 0.84);
                p.lineTo(0.42, 0.75);
                p.lineTo(0.42, 0.54);
                p.closePath();
                g.draw(p);
                break;
            }
            case "arrowRight": {
                line(g, 0.16, 0.5, 0.82, 0.5);
                line(g, 0.6, 0.28, 0.82, 0.5);
                line(g, 0.6, 0.72, 0.82, 0.5);
                break;
            }
            case "shield": {
                Path2D p = new Path2D.Double();
                p.moveTo(0.5, 0.12);
                p.lineTo(0.83, 0.25);
                p.lineTo(0.83, 0.5);
                p.curveTo(0.83, 0.72, 0.66, 0.83, 0.5, 0.89);
                p.curveTo(0.34, 0.83, 0.17, 0.72, 0.17, 0.5);
                p.lineTo(0.17, 0.25);
                p.closePath();
                g.draw(p);
                break;
            }
            case "clock": {
                circle(g, 0.5, 0.5, 0.38);
                line(g, 0.5, 0.5, 0.5, 0.29);
                line(g, 0.5, 0.5, 0.67, 0.59);
                break;
            }
            case "mail": {
                rrect(g, 0.13, 0.25, 0.74, 0.52, 0.08);
                line(g, 0.16, 0.29, 0.5, 0.55);
                line(g, 0.84, 0.29, 0.5, 0.55);
                break;
            }
            case "info": {
                circle(g, 0.5, 0.5, 0.38);
                line(g, 0.5, 0.45, 0.5, 0.7);
                dot(g, 0.5, 0.33, 0.05);
                break;
            }
            case "sparkle": {
                Path2D p = new Path2D.Double();
                p.moveTo(0.5, 0.1);
                p.quadTo(0.56, 0.44, 0.9, 0.5);
                p.quadTo(0.56, 0.56, 0.5, 0.9);
                p.quadTo(0.44, 0.56, 0.1, 0.5);
                p.quadTo(0.44, 0.44, 0.5, 0.1);
                p.closePath();
                g.draw(p);
                break;
            }
            case "map": {
                Path2D p = new Path2D.Double();
                p.moveTo(0.12, 0.26);
                p.lineTo(0.38, 0.17);
                p.lineTo(0.62, 0.28);
                p.lineTo(0.88, 0.19);
                p.lineTo(0.88, 0.74);
                p.lineTo(0.62, 0.83);
                p.lineTo(0.38, 0.72);
                p.lineTo(0.12, 0.81);
                p.closePath();
                g.draw(p);
                line(g, 0.38, 0.17, 0.38, 0.72);
                line(g, 0.62, 0.28, 0.62, 0.83);
                break;
            }
            case "pin": {
                Path2D p = new Path2D.Double();
                p.moveTo(0.5, 0.9);
                p.curveTo(0.18, 0.6, 0.2, 0.13, 0.5, 0.13);
                p.curveTo(0.8, 0.13, 0.82, 0.6, 0.5, 0.9);
                g.draw(p);
                dot(g, 0.5, 0.42, 0.12);
                break;
            }
            case "zoomIn": {
                circle(g, 0.42, 0.42, 0.27);
                line(g, 0.61, 0.61, 0.87, 0.87);
                line(g, 0.42, 0.29, 0.42, 0.55);
                line(g, 0.29, 0.42, 0.55, 0.42);
                break;
            }
            case "zoomOut": {
                circle(g, 0.42, 0.42, 0.27);
                line(g, 0.61, 0.61, 0.87, 0.87);
                line(g, 0.29, 0.42, 0.55, 0.42);
                break;
            }
            case "target": {
                circle(g, 0.5, 0.5, 0.34);
                circle(g, 0.5, 0.5, 0.13);
                line(g, 0.5, 0.06, 0.5, 0.2);
                line(g, 0.5, 0.8, 0.5, 0.94);
                line(g, 0.06, 0.5, 0.2, 0.5);
                line(g, 0.8, 0.5, 0.94, 0.5);
                break;
            }
            default:
                circle(g, 0.5, 0.5, 0.34);
        }
    }
}
