package ui;

import util.Async;
import util.DBUtil;
import util.ImageUtil;
import util.Theme;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;

/**
 * 图片查看器（对应 BUG-07）。
 *
 * 点击详情页图片即可打开，支持：适应窗口 / 原始尺寸 / 放大 / 缩小 / 滚轮缩放 / 拖拽平移 /
 * 双击在"适应窗口"与"原始尺寸"之间切换。图片在后台线程解码，避免大图卡死界面。
 */
public class ImageViewerDialog extends JDialog {

    private static final double MIN_SCALE = 0.05;
    private static final double MAX_SCALE = 12.0;
    private static final double STEP = 1.25;

    private final String stored;
    private final Async.Seq seq = new Async.Seq();

    private View view;
    private JLabel infoLabel;
    private BufferedImage image;

    public ImageViewerDialog(Window owner, String stored, String title) {
        super(owner, title == null ? "查看图片" : "查看图片 - " + title,
                ModalityType.APPLICATION_MODAL);
        this.stored = stored;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(1000, 720);
        setLocationRelativeTo(owner);

        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(Theme.BG);
        root.setBorder(javax.swing.BorderFactory.createEmptyBorder(14, 16, 14, 16));
        setContentPane(root);

        view = new View();
        root.add(view, BorderLayout.CENTER);
        root.add(buildBar(), BorderLayout.SOUTH);

        loadImage();
    }

    /** 打开查看器；图片不可用时返回 false（由调用方决定是否提示） */
    public static boolean open(Window owner, String stored, String title) {
        if (ImageUtil.state(stored) != ImageUtil.State.OK) return false;
        new ImageViewerDialog(owner, stored, title).setVisible(true);
        return true;
    }

    private JPanel buildBar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setOpaque(false);

        infoLabel = Theme.hint("正在加载图片…");
        bar.add(infoLabel, BorderLayout.WEST);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        btns.add(button("缩小", () -> view.zoomBy(1 / STEP)));
        btns.add(button("放大", () -> view.zoomBy(STEP)));
        btns.add(button("适应窗口", view::fit));
        btns.add(button("原始尺寸", view::actual));
        JButton close = Theme.ghost("关 闭");
        close.addActionListener(e -> dispose());
        btns.add(close);
        bar.add(btns, BorderLayout.EAST);
        return bar;
    }

    private JButton button(String text, Runnable action) {
        JButton b = Theme.ghost(text);
        b.addActionListener(e -> action.run());
        return b;
    }

    private void loadImage() {
        long ticket = seq.next();
        Async.run(() -> ImageUtil.read(stored),
                img -> {
                    if (!seq.current(ticket)) return;
                    image = img;
                    if (img == null) {
                        infoLabel.setText("图片文件缺失或已损坏，无法查看");
                        view.repaint();
                        return;
                    }
                    view.setImage(img);
                    infoLabel.setText("原始尺寸 " + img.getWidth() + " × " + img.getHeight()
                            + " 像素 · 滚轮缩放 · 拖拽平移 · 双击切换适应 / 原始");
                },
                ex -> infoLabel.setText("图片加载失败: " + DBUtil.friendly(ex)));
    }

    /* ======================= 画布 ======================= */

    private class View extends JComponent {
        private double scale = 1.0;
        private double offX, offY;
        private boolean fitted;
        private Point pressAt;
        private boolean dragging;

        View() {
            setOpaque(true);
            setBackground(new Color(0x0F172A));
            setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
            MouseAdapter ma = new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    pressAt = e.getPoint();
                    dragging = false;
                }

                @Override public void mouseDragged(MouseEvent e) {
                    if (pressAt == null || image == null) return;
                    if (!dragging && pressAt.distance(e.getPoint()) > 3) dragging = true;
                    if (dragging) {
                        offX += e.getX() - pressAt.x;
                        offY += e.getY() - pressAt.y;
                        pressAt = e.getPoint();
                        fitted = false;
                        repaint();
                    }
                }

                @Override public void mouseReleased(MouseEvent e) {
                    if (!dragging && e.getClickCount() == 2) {
                        if (fitted) actual(); else fit();
                    }
                    pressAt = null;
                    dragging = false;
                }

                @Override public void mouseWheelMoved(MouseWheelEvent e) {
                    zoomAt(e.getPoint(), e.getWheelRotation() < 0 ? 1.12 : 1 / 1.12);
                }
            };
            addMouseListener(ma);
            addMouseMotionListener(ma);
            addMouseWheelListener(ma);
        }

        void setImage(BufferedImage img) {
            fit();
        }

        /** 适应窗口 */
        void fit() {
            if (image == null) return;
            double s = Math.min(getWidth() / (double) image.getWidth(),
                    getHeight() / (double) image.getHeight());
            scale = s <= 0 ? 1 : s;
            centered();
            fitted = true;
            repaint();
        }

        /** 原始尺寸（1:1） */
        void actual() {
            if (image == null) return;
            scale = 1.0;
            centered();
            fitted = false;
            repaint();
        }

        void zoomBy(double factor) {
            zoomAt(new Point(getWidth() / 2, getHeight() / 2), factor);
        }

        private void zoomAt(Point at, double factor) {
            if (image == null) return;
            double old = scale;
            scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale * factor));
            double ratio = scale / old;
            offX = at.x - (at.x - offX) * ratio;
            offY = at.y - (at.y - offY) * ratio;
            fitted = false;
            repaint();
        }

        private void centered() {
            offX = (getWidth() - image.getWidth() * scale) / 2.0;
            offY = (getHeight() - image.getHeight() * scale) / 2.0;
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setColor(getBackground());
            g2.fillRect(0, 0, getWidth(), getHeight());
            if (image == null) {
                g2.setColor(new Color(0x94A3B8));
                g2.setFont(Theme.base());
                String msg = infoLabel == null ? "" : infoLabel.getText();
                int w = g2.getFontMetrics().stringWidth(msg);
                g2.drawString(msg, Math.max(12, (getWidth() - w) / 2f), getHeight() / 2f);
                g2.dispose();
                return;
            }
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    scale < 1 ? RenderingHints.VALUE_INTERPOLATION_BILINEAR
                              : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING,
                    RenderingHints.VALUE_RENDER_QUALITY);
            int w = (int) Math.round(image.getWidth() * scale);
            int h = (int) Math.round(image.getHeight() * scale);
            int x = (int) Math.round(offX);
            int y = (int) Math.round(offY);
            g2.drawImage(image, x, y, w, h, null);
            g2.dispose();
        }

        @Override public Dimension getPreferredSize() {
            return new Dimension(800, 560);
        }
    }

    /** 居中占位标签（图片损坏时详情页使用） */
    static JLabel placeholder(String text) {
        JLabel l = new JLabel(text, SwingConstants.CENTER);
        l.setFont(Theme.small());
        l.setForeground(Theme.TEXT_MUTE);
        return l;
    }
}
