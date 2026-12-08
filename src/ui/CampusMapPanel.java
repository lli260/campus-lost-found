package ui;

import dao.ItemDAO;
import model.Item;
import model.User;
import util.CampusMap;
import util.CampusMap.Poi;
import util.DBUtil;
import util.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 校园地图页：左侧可缩放地图 + 图钉，右侧地点列表与该地点的失物 / 拾物信息。
 * 物品按"地点"文本自动归属到地图地点，匹配不到的信息归入"其他地点"。
 */
public class CampusMapPanel extends JPanel implements Refreshable {

    private static final String OTHER = "其他地点";

    private final User user;
    private final JFrame frame;
    private final ItemDAO itemDAO = new ItemDAO();

    private MapCanvas canvas;
    private JComboBox<String> typeCombo;
    private JComboBox<String> statusCombo;
    private JTextField keywordField;
    private JTextField placeFilter;

    private DefaultListModel<Place> placeModel;
    private JList<Place> placeList;
    private DefaultListModel<Item> itemModel;
    private JList<Item> itemList;
    private JPanel detailBody;
    private CardLayout detailLayout;

    private JLabel placeTitle;
    private Theme.Chip placeChip;
    private JLabel placeMeta;
    private JButton publishHere;
    private JButton centerBtn;
    private JLabel summaryLabel;
    private JLabel placeCountLabel;

    private List<Item> all = new ArrayList<>();
    private final Map<String, List<Item>> byPlace = new LinkedHashMap<>();
    private List<Item> others = new ArrayList<>();
    private List<Place> places = new ArrayList<>();
    private String selected;
    private boolean syncing;

    public CampusMapPanel(User user, JFrame frame) {
        this.user = user;
        this.frame = frame;
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);
        add(buildFilter(), BorderLayout.NORTH);
        add(buildMapCard(), BorderLayout.CENTER);
        add(buildSide(), BorderLayout.EAST);
    }

    /* ======================= 顶部筛选 ======================= */

    private JPanel buildFilter() {
        Theme.CardPanel card = Theme.card(null);
        card.setLayout(new BorderLayout(16, 0));

        JPanel fields = new JPanel(new GridLayout(1, 3, 12, 0));
        fields.setOpaque(false);
        typeCombo = Theme.comboBox(new String[]{"全部类型", "失物登记", "拾物招领"});
        statusCombo = Theme.comboBox(new String[]{
                "全部状态（不含已下架）", "待认领", "认领中", "已找回", "已下架"});
        keywordField = Theme.textField(14);
        keywordField.addActionListener(e -> load());
        typeCombo.addActionListener(e -> load());
        statusCombo.addActionListener(e -> load());

        fields.add(Theme.field("类型", typeCombo));
        fields.add(Theme.field("状态", statusCombo));
        fields.add(Theme.field("关键词（标题 / 描述）", keywordField));
        card.add(fields, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btns.setOpaque(false);
        JButton search = Theme.primary("查询");
        ((Theme.RButton) search).icon("search");
        search.addActionListener(e -> load());
        JButton reset = Theme.ghost("重置");
        reset.addActionListener(e -> {
            syncing = true;
            typeCombo.setSelectedIndex(0);
            statusCombo.setSelectedIndex(0);
            keywordField.setText("");
            placeFilter.setText("");
            syncing = false;
            load();
        });
        btns.add(reset);
        btns.add(search);
        card.add(btns, BorderLayout.EAST);
        return card;
    }

    /* ======================= 地图卡片 ======================= */

    private JPanel buildMapCard() {
        Theme.CardPanel card = new Theme.CardPanel(new BorderLayout(0, 10));
        card.padding(14, 16);

        JPanel head = new JPanel(new BorderLayout(10, 0));
        head.setOpaque(false);
        head.add(Theme.cardHeader("校园地图 · 河南工业大学", null), BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        JButton zoomIn = iconButton("zoomIn", "放大");
        zoomIn.addActionListener(e -> canvas.zoomIn());
        JButton zoomOut = iconButton("zoomOut", "缩小");
        zoomOut.addActionListener(e -> canvas.zoomOut());
        JButton fit = Theme.ghost("适应窗口");
        fit.addActionListener(e -> canvas.fit());
        right.add(zoomIn);
        right.add(zoomOut);
        right.add(fit);
        head.add(right, BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);

        canvas = new MapCanvas();
        canvas.setPoiListener(p -> select(p.getName()));
        card.add(canvas, BorderLayout.CENTER);

        JPanel legend = new JPanel(new BorderLayout(10, 0));
        legend.setOpaque(false);
        JPanel dots = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        dots.setOpaque(false);
        dots.add(legendItem(Theme.DANGER, "失物登记"));
        dots.add(legendItem(Theme.SUCCESS, "拾物招领"));
        dots.add(legendItem(Theme.ACCENT, "两者都有"));
        dots.add(legendItem(Theme.GRAY, "暂无信息"));
        legend.add(dots, BorderLayout.WEST);
        legend.add(Theme.hint("滚轮缩放 · 拖拽平移 · 点击图钉查看该处信息"),
                BorderLayout.EAST);

        JPanel south = new JPanel();
        south.setOpaque(false);
        south.setLayout(new BoxLayout(south, BoxLayout.Y_AXIS));
        legend.setAlignmentX(Component.LEFT_ALIGNMENT);
        south.add(legend);
        south.add(Box.createVerticalStrut(4));
        summaryLabel = Theme.hint(" ");
        summaryLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        south.add(summaryLabel);
        card.add(south, BorderLayout.SOUTH);
        return card;
    }

    private JPanel legendItem(Color color, String text) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        p.setOpaque(false);
        JPanel dot = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(color);
                g2.fillOval(1, 1, getWidth() - 2, getHeight() - 2);
                g2.dispose();
            }
        };
        dot.setOpaque(false);
        dot.setPreferredSize(new Dimension(12, 12));
        JLabel l = new JLabel(text);
        l.setFont(Theme.small());
        l.setForeground(Theme.TEXT_SUB);
        p.add(dot);
        p.add(l);
        return p;
    }

    private JButton iconButton(String iconKey, String tip) {
        JButton b = Theme.ghost("");
        ((Theme.RButton) b).icon(iconKey);
        b.setToolTipText(tip);
        b.setPreferredSize(new Dimension(38, 34));
        return b;
    }

    /* ======================= 右侧面板 ======================= */

    private JPanel buildSide() {
        JPanel side = new JPanel(new BorderLayout(0, 12));
        side.setOpaque(false);
        side.setPreferredSize(new Dimension(360, 0));
        side.add(buildPlaceCard(), BorderLayout.NORTH);
        side.add(buildDetailCard(), BorderLayout.CENTER);
        return side;
    }

    private JPanel buildPlaceCard() {
        Theme.CardPanel card = new Theme.CardPanel(new BorderLayout(0, 8));
        card.padding(14, 16);
        card.setPreferredSize(new Dimension(0, 292));

        JPanel head = new JPanel(new BorderLayout(10, 0));
        head.setOpaque(false);
        head.add(Theme.cardHeader("地点列表", null), BorderLayout.WEST);
        placeCountLabel = Theme.hint(" ");
        head.add(placeCountLabel, BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);

        placeFilter = Theme.textField(12);
        placeFilter.setToolTipText("输入地点名称筛选");
        placeFilter.addActionListener(e -> rebuildPlaceList());
        placeFilter.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { rebuildPlaceList(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { rebuildPlaceList(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { rebuildPlaceList(); }
        });

        placeModel = new DefaultListModel<>();
        placeList = new JList<>(placeModel);
        Theme.styleList(placeList);
        placeList.setFixedCellHeight(48);
        placeList.setCellRenderer(new Theme.TwoLineRenderer(v -> {
            Place p = (Place) v;
            String sub = p.total() == 0 ? "暂无信息"
                    : "失物 " + p.lost + " · 拾物 " + p.found + " · 共 " + p.total() + " 条";
            return new String[]{p.name, sub};
        }));
        placeList.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || syncing) return;
            Place p = placeList.getSelectedValue();
            if (p != null) select(p.name);
        });

        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.setOpaque(false);
        body.add(placeFilter, BorderLayout.NORTH);
        body.add(Theme.scroll(placeList), BorderLayout.CENTER);
        card.add(body, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildDetailCard() {
        Theme.CardPanel card = new Theme.CardPanel(new BorderLayout(0, 10));
        card.padding(14, 16);

        JPanel head = new JPanel(new BorderLayout(0, 6));
        head.setOpaque(false);
        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        titleRow.setOpaque(false);
        placeTitle = new JLabel("未选择地点");
        placeTitle.setFont(Theme.h3());
        placeTitle.setForeground(Theme.TEXT);
        placeChip = new Theme.Chip("其他", Theme.GRAY);
        titleRow.add(placeTitle);
        titleRow.add(placeChip);
        head.add(titleRow, BorderLayout.NORTH);
        placeMeta = Theme.hint(" ");
        head.add(placeMeta, BorderLayout.CENTER);
        card.add(head, BorderLayout.NORTH);

        itemModel = new DefaultListModel<>();
        itemList = new JList<>(itemModel);
        Theme.styleList(itemList);
        itemList.setFixedCellHeight(52);
        itemList.setCellRenderer(new Theme.TwoLineRenderer(v -> {
            Item it = (Item) v;
            return new String[]{
                    "【" + it.typeText() + "】" + it.getTitle(),
                    nz(it.getLocation()) + "   ·   "
                            + (it.getEventTime() == null ? "—" : it.getEventTime().format(Item.FMT))
                            + "   ·   " + Theme.chipText(it.getStatus())};
        }));
        itemList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    Item it = itemList.getSelectedValue();
                    if (it != null) {
                        new ItemDetailDialog(frame, user, it.getId(), CampusMapPanel.this::load)
                                .setVisible(true);
                    }
                }
            }
        });

        detailLayout = new CardLayout();
        detailBody = new JPanel(detailLayout);
        detailBody.setOpaque(false);
        JPanel hint = new JPanel(new BorderLayout());
        hint.setOpaque(false);
        hint.add(Theme.empty("点击图钉或列表中的地点，查看该处信息"),
                BorderLayout.CENTER);
        detailBody.add(hint, "hint");
        detailBody.add(Theme.scroll(itemList), "list");
        card.add(detailBody, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        centerBtn = Theme.ghost("在地图中居中");
        ((Theme.RButton) centerBtn).icon("target");
        centerBtn.addActionListener(e -> {
            Poi p = CampusMap.byName(selected);
            if (p != null) canvas.centerOn(p);
        });
        publishHere = Theme.primary("在此发布信息");
        ((Theme.RButton) publishHere).icon("plus");
        publishHere.addActionListener(e -> publishHere());
        btns.add(centerBtn);
        btns.add(publishHere);
        card.add(btns, BorderLayout.SOUTH);

        setDetail(null);
        return card;
    }

    /* ======================= 数据 ======================= */

    @Override public void refresh() { load(); }

    private void load() {
        if (syncing) return;
        try {
            String type = null;
            if (typeCombo.getSelectedIndex() == 1) type = "LOST";
            else if (typeCombo.getSelectedIndex() == 2) type = "FOUND";
            String status = null;
            switch (statusCombo.getSelectedIndex()) {
                case 1: status = "OPEN"; break;
                case 2: status = "CLAIMING"; break;
                case 3: status = "RESOLVED"; break;
                case 4: status = "CLOSED"; break;
                default: break;
            }
            List<Item> list = itemDAO.search(type, null, status,
                    keywordField.getText(), null, null, 500);
            if (status == null) {
                List<Item> filtered = new ArrayList<>();
                for (Item it : list) if (!"CLOSED".equals(it.getStatus())) filtered.add(it);
                list = filtered;
            }
            all = list;
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        regroup();
    }

    private void regroup() {
        byPlace.clear();
        others = new ArrayList<>();
        for (Item it : all) {
            Poi p = CampusMap.match(it.getLocation());
            if (p == null) {
                others.add(it);
            } else {
                byPlace.computeIfAbsent(p.getName(), k -> new ArrayList<>()).add(it);
            }
        }
        Map<String, int[]> stats = new HashMap<>();
        places = new ArrayList<>();
        for (Poi p : CampusMap.pois()) {
            int lost = 0, found = 0;
            for (Item it : byPlace.getOrDefault(p.getName(), new ArrayList<>())) {
                if ("LOST".equals(it.getType())) lost++; else found++;
            }
            stats.put(p.getName(), new int[]{lost, found});
            places.add(new Place(p.getName(), p.getCategory(), lost, found, false));
        }
        if (!others.isEmpty()) {
            int lost = 0, found = 0;
            for (Item it : others) {
                if ("LOST".equals(it.getType())) lost++; else found++;
            }
            places.add(new Place(OTHER, CampusMap.OTHER, lost, found, true));
        }
        places.sort(Comparator.comparingInt((Place p) -> -p.total()).thenComparing(p -> p.name));
        canvas.setStats(stats);

        int active = 0;
        for (Place p : places) if (p.total() > 0) active++;
        summaryLabel.setText("当前筛选共 " + all.size() + " 条信息，分布在 " + active
                + " 个地点" + (others.isEmpty() ? "" : "，另有 " + others.size()
                + " 条未匹配到地图地点"));

        rebuildPlaceList();
        if (selected != null && (OTHER.equals(selected) || CampusMap.byName(selected) != null)) {
            select(selected);
        } else {
            setDetail(null);
        }
    }

    private void rebuildPlaceList() {
        String key = placeFilter == null ? "" : placeFilter.getText().trim().toLowerCase();
        syncing = true;
        placeModel.clear();
        int shown = 0;
        for (Place p : places) {
            if (!key.isEmpty() && !p.name.toLowerCase().contains(key)) continue;
            placeModel.addElement(p);
            shown++;
        }
        syncing = false;
        placeCountLabel.setText("共 " + shown + " 个地点");
        if (selected != null) {
            for (int i = 0; i < placeModel.size(); i++) {
                if (placeModel.get(i).name.equals(selected)) {
                    syncing = true;
                    placeList.setSelectedIndex(i);
                    syncing = false;
                    break;
                }
            }
        }
    }

    private void select(String name) {
        selected = name;
        canvas.setSelected(OTHER.equals(name) ? null : name);
        for (int i = 0; i < placeModel.size(); i++) {
            if (placeModel.get(i).name.equals(name)) {
                if (placeList.getSelectedIndex() != i) {
                    syncing = true;
                    placeList.setSelectedIndex(i);
                    placeList.ensureIndexIsVisible(i);
                    syncing = false;
                }
                break;
            }
        }
        List<Item> items = OTHER.equals(name)
                ? others : byPlace.getOrDefault(name, new ArrayList<>());
        itemModel.clear();
        for (Item it : items) itemModel.addElement(it);
        setDetail(name);
    }

    private void setDetail(String name) {
        if (name == null) {
            placeTitle.setText("未选择地点");
            placeChip.setChip("提示", Theme.GRAY);
            placeMeta.setText(" ");
            detailLayout.show(detailBody, "hint");
            publishHere.setEnabled(false);
            centerBtn.setEnabled(false);
            return;
        }
        Place p = null;
        for (Place x : places) if (x.name.equals(name)) { p = x; break; }
        placeTitle.setText(name);
        if (p != null) {
            placeChip.setChip(CampusMap.categoryLabel(p.category),
                    CampusMap.categoryColor(p.category));
            placeMeta.setText(p.total() == 0 ? "该地点暂无信息，可在此发布"
                    : "失物 " + p.lost + " 条 · 拾物 " + p.found + " 条 · 共 "
                    + p.total() + " 条（双击查看详情）");
        }
        detailLayout.show(detailBody, p != null && p.total() > 0 ? "list" : "hint");
        boolean real = !OTHER.equals(name);
        publishHere.setEnabled(real);
        centerBtn.setEnabled(real);
    }

    private void publishHere() {
        if (selected == null || OTHER.equals(selected)) return;
        PublishDialog d = new PublishDialog(frame, user, null, this::load);
        d.presetLocation(selected);
        d.setVisible(true);
    }

    private static String nz(String s) { return s == null ? "" : s; }

    /** 右侧列表条目：一个地点及其信息数量 */
    private static class Place {
        final String name;
        final String category;
        final int lost;
        final int found;
        final boolean other;

        Place(String name, String category, int lost, int found, boolean other) {
            this.name = name;
            this.category = category;
            this.lost = lost;
            this.found = found;
            this.other = other;
        }

        int total() { return lost + found; }
    }
}
