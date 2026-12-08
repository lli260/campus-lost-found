package ui;

import util.CampusMap;
import util.CampusMap.Poi;
import util.Theme;

import javax.swing.*;
import java.awt.*;

/**
 * 地图选点 / 地图查看对话框（模态）。
 * 选点模式返回地点名称；查看模式仅展示物品所在位置。
 */
public class LocationPickerDialog extends JDialog {

    private final MapCanvas canvas = new MapCanvas();
    private final boolean readOnly;
    private String result;
    private JLabel currentLabel;
    private JButton okButton;

    private LocationPickerDialog(Window owner, String title, String location, boolean readOnly) {
        super(owner, title, ModalityType.APPLICATION_MODAL);
        this.readOnly = readOnly;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(1000, 720);
        setLocationRelativeTo(owner);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        setContentPane(root);

        Theme.CardPanel card = new Theme.CardPanel(new BorderLayout(0, 12));
        card.padding(18, 20);
        root.add(card, BorderLayout.CENTER);

        card.add(buildHeader(), BorderLayout.NORTH);
        canvas.setPickMode(!readOnly);
        card.add(canvas, BorderLayout.CENTER);
        card.add(buildFooter(), BorderLayout.SOUTH);

        Poi init = CampusMap.match(location);
        if (init != null) {
            canvas.setSelected(init.getName());
            canvas.setPoiListener(p -> updateCurrent(p));
            updateCurrent(init);
        } else {
            canvas.setPoiListener(p -> updateCurrent(p));
            updateCurrent(null);
        }
        if (readOnly && init != null) {
            SwingUtilities.invokeLater(() -> canvas.centerOn(init));
        }
    }

    /** 选点：返回选中的地点名称，取消返回 null */
    public static String pick(Window owner, String currentLocation) {
        LocationPickerDialog d = new LocationPickerDialog(owner, "地图选点", currentLocation, false);
        d.setVisible(true);
        return d.result;
    }

    /** 只读查看某个地点在地图上的位置 */
    public static void show(Window owner, String location) {
        new LocationPickerDialog(owner, "地图位置", location, true).setVisible(true);
    }

    private JPanel buildHeader() {
        JPanel head = new JPanel(new BorderLayout(12, 0));
        head.setOpaque(false);
        head.add(Theme.iconBadge("map", Theme.ACCENT, 44), BorderLayout.WEST);

        JPanel t = new JPanel();
        t.setOpaque(false);
        t.setLayout(new BoxLayout(t, BoxLayout.Y_AXIS));
        JLabel title = new JLabel(readOnly ? "物品所在位置" : "在地图上选择地点");
        title.setFont(Theme.h2());
        title.setForeground(Theme.TEXT);
        JLabel sub = new JLabel(readOnly
                ? "高亮图钉即该物品登记的地点；滚轮缩放、拖拽平移"
                : "点击地图上的地点，或点击任意位置自动吸附到最近的地点；滚轮缩放、拖拽平移");
        sub.setFont(Theme.small());
        sub.setForeground(Theme.TEXT_SUB);
        t.add(title);
        t.add(Box.createVerticalStrut(4));
        t.add(sub);
        head.add(t, BorderLayout.CENTER);
        return head;
    }

    private JPanel buildFooter() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setOpaque(false);

        currentLabel = new JLabel(" ");
        currentLabel.setFont(Theme.base());
        currentLabel.setForeground(Theme.TEXT_SUB);
        bar.add(currentLabel, BorderLayout.WEST);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btns.setOpaque(false);
        if (readOnly) {
            JButton close = Theme.ghost("关 闭");
            close.addActionListener(e -> dispose());
            btns.add(close);
        } else {
            JButton cancel = Theme.ghost("取 消");
            cancel.addActionListener(e -> dispose());
            okButton = Theme.primary("确定选择");
            okButton.addActionListener(e -> {
                result = canvas.getSelected();
                dispose();
            });
            btns.add(cancel);
            btns.add(okButton);
        }
        bar.add(btns, BorderLayout.EAST);
        return bar;
    }

    private void updateCurrent(Poi poi) {
        if (poi == null) {
            currentLabel.setText(readOnly ? "该物品未填写可识别的校园地点" : "尚未选择地点");
            if (okButton != null) okButton.setEnabled(false);
            return;
        }
        currentLabel.setText("当前选择：" + poi.getName()
                + "（" + CampusMap.categoryLabel(poi.getCategory()) + "）");
        if (okButton != null) okButton.setEnabled(true);
    }
}
