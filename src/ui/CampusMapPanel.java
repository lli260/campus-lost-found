package ui;

import dao.ItemDAO;
import model.Item;
import model.User;
import util.Async;
import util.CampusMap;
import util.CampusMap.Poi;
import util.DBUtil;
import util.Theme;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.DefaultListModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 校园地图页：左侧可缩放地图 + 图钉，右侧地点列表与该地点的失物 / 拾物信息。
 * 物品按"地点"文本自动归属到地图地点，匹配不到的信息归入"其他地点"。
 *
 * 改进：
 * - BUG-05：默认"不含已下架"的条件已下推到 SQL（在 LIMIT 之前过滤），
 *   不再出现"最新 500 条里下架记录太多，导致更早的有效记录被静默漏掉"；
 *   同时用真实总数提示是否被截断；
 * - BUG-06：地点筛选框现在联动整张地图——地点列表、图钉统计、汇总文字与已选详情
 *   同步过滤，不会再出现"列表空了但地图和汇总还是全部"的割裂现象；
 * - BUG-09：查询在后台线程执行，并带请求序号保护。
 */
public class CampusMapPanel extends JPanel implements Refreshable {

    private static final String OTHER = "其他地点";
    private static final int LIMIT = 500;

    private final User user;
    private final JFrame frame;
    private final ItemDAO itemDAO = new ItemDAO();
    private final Async.Seq seq = new Async.Seq();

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
    private JButton searchBtn;

    private List<Item> all = new ArrayList<>();
    private int totalMatched;
    private final Map<String, List<Item>> byPlace = new LinkedHashMap<>();
    private List<Item> others = new ArrayList<>();
    private List<Place> places = new ArrayList<>();      // 全部地点（含暂无信息的）
    private List<Place> visible = new ArrayList<>();     // 经地点筛选后的地点
    private final Map<String, int[]> stats = new HashMap<>();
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
        searchBtn = Theme.primary("查询");
        ((Theme.RButton) searchBtn).icon("search");
        searchBtn.addActionListener(e -> load());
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
        btns.add(searchBtn);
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
        south.setLayout(new javax.swing.BoxLayout(south, javax.swing.BoxLayout.Y_AXIS));
        legend.setAlignmentX(Component.LEFT_ALIGNMENT);
        south.add(legend);
        south.add(javax.swing.Box.createVerticalStrut(4));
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
        placeFilter.setToolTipText("筛选地点：地图图钉、汇总与右侧详情会同步过滤");
        placeFilter.addActionListener(e -> applyPlaceFilter());
        placeFilter.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyPlaceFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyPlaceFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyPlaceFilter(); }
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
        body.add(Theme.field("筛选地点（联动地图）", placeFilter), BorderLayout.NORTH);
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
        placeChip = new Theme.Chip("提示", Theme.GRAY);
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
        final String fType = type, fStatus = status, fKeyword = keywordField.getText();
        // BUG-05：默认排除已下架的条件在 SQL 里生效，位于 LIMIT 之前
        final boolean excludeClosed = status == null;

        long ticket = seq.next();
        searchBtn.setEnabled(false);
        summaryLabel.setText("正在查询…");
        Async.run(() -> {
                    List<Item> list = itemDAO.search(fType, null, fStatus, fKeyword, null, null,
                            LIMIT, excludeClosed);
                    int total = list.size() >= LIMIT
                            ? itemDAO.countSearch(fType, null, fStatus, fKeyword, null, null,
                                    excludeClosed)
                            : list.size();
                    return new Object[]{list, total};
                },
                res -> {
                    if (!seq.current(ticket)) return;
                    searchBtn.setEnabled(true);
                    @SuppressWarnings("unchecked")
                    List<Item> list = (List<Item>) res[0];
                    totalMatched = (Integer) res[1];
                    all = list;
                    regroup();
                },
                ex -> {
                    if (!seq.current(ticket)) return;
                    searchBtn.setEnabled(true);
                    summaryLabel.setText("查询失败");
                    JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                            JOptionPane.ERROR_MESSAGE);
                });
    }

    /** 按地点重新分组并刷新地点列表 / 图钉 / 汇总 */
    private void regroup() {
        byPlace.clear();
        others = new ArrayList<>();
        stats.clear();
        for (Item it : all) {
            Poi p = CampusMap.match(it.getLocation());
            if (p == null) {
                others.add(it);
            } else {
                byPlace.computeIfAbsent(p.getName(), k -> new ArrayList<>()).add(it);
            }
        }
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
        applyPlaceFilter();
    }

    /**
     * 地点筛选：同时作用于地点列表、图钉统计、汇总文字与已选详情（BUG-06）。
     * 纯本地过滤，不需要重新查库。
     */
    private void applyPlaceFilter() {
        String key = placeFilter == null ? "" : placeFilter.getText().trim().toLowerCase();
        visible = new ArrayList<>();
        Set<String> visibleNames = new HashSet<>();
        for (Place p : places) {
            if (!key.isEmpty() && !p.name.toLowerCase().contains(key)) continue;
            visible.add(p);
            visibleNames.add(p.name);
        }

        // 图钉：只保留可见地点的统计，其余显示为"暂无信息"
        Map<String, int[]> shown = new HashMap<>();
        for (String name : visibleNames) {
            int[] st = stats.get(name);
            if (st != null) shown.put(name, st);
        }
        canvas.setStats(shown);

        // 汇总：只统计可见地点
        int itemCount = 0, active = 0, unmatched = 0;
        for (Place p : visible) {
            itemCount += p.total();
            if (p.total() > 0) active++;
            if (p.other) unmatched = p.total();
        }
        StringBuilder text = new StringBuilder();
        text.append(key.isEmpty() ? "当前筛选共 " : "地点筛选“" + key + "”命中 ");
        text.append(itemCount).append(" 条信息，分布在 ").append(active).append(" 个地点");
        if (unmatched > 0) text.append("，其中 ").append(unmatched).append(" 条未匹配到地图地点");
        if (totalMatched > LIMIT) {
            text.append("；匹配条件共 ").append(totalMatched)
                .append(" 条，地图仅展示最新 ").append(LIMIT).append(" 条");
        }
        summaryLabel.setText(text.toString());

        // 已选地点被筛掉时清空详情，避免"详情还停留在已筛掉的地点"
        if (selected != null && !visibleNames.contains(selected)) {
            selected = null;
            canvas.setSelected(null);
            itemModel.clear();
            setDetail(null);
        }
        rebuildPlaceList();
        if (selected != null) {
            select(selected);
        } else {
            setDetail(null);
        }
    }

    private void rebuildPlaceList() {
        syncing = true;
        placeModel.clear();
        for (Place p : visible) placeModel.addElement(p);
        syncing = false;
        placeCountLabel.setText("共 " + visible.size() + " 个地点");
        if (selected != null) {
            for (int i = 0; i < placeModel.size(); i++) {
                if (placeModel.get(i).name.equals(selected)) {
                    syncing = true;
                    placeList.setSelectedIndex(i);
                    syncing = false;
                    break;
                }
            }
        } else {
            syncing = true;
            placeList.clearSelection();
            syncing = false;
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
