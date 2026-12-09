package ui;

import dao.CategoryDAO;
import dao.ItemDAO;
import model.Category;
import model.Item;
import model.User;
import util.Async;
import util.DBUtil;
import util.Theme;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * 信息大厅：筛选条 + 结果列表，双击查看详情。
 *
 * 改进（对应 BUG-04 / BUG-05 / BUG-09）：
 * - "全部状态"默认排除已下架信息，只有用户明确选择"已下架"时才查询该状态，
 *   与详情页"下架后不再展示在信息大厅"的提示保持一致；
 * - 过滤条件在 SQL 中完成，并用真实总数提示是否被截断；
 * - 查询放到后台线程，使用请求序号防止旧结果覆盖新结果。
 */
public class HallPanel extends JPanel implements Refreshable {

    private static final int LIMIT = 200;

    private final User user;
    private final JFrame frame;
    private final ItemDAO itemDAO = new ItemDAO();
    private final CategoryDAO categoryDAO = new CategoryDAO();
    private final Async.Seq seq = new Async.Seq();

    private JComboBox<String> typeCombo;
    private JComboBox<Category> catCombo;
    private JComboBox<String> statusCombo;
    private JTextField keywordField;
    private JTextField locationField;
    private DefaultTableModel tableModel;
    private JTable table;
    private JLabel countLabel;
    private JButton searchBtn;
    private List<Item> items = new ArrayList<>();

    public HallPanel(User user, JFrame frame) {
        this.user = user;
        this.frame = frame;
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);
        add(buildFilter(), BorderLayout.NORTH);
        add(buildTable(), BorderLayout.CENTER);
    }

    private JPanel buildFilter() {
        Theme.CardPanel card = Theme.card(null);
        card.setLayout(new BorderLayout(16, 0));

        JPanel fields = new JPanel(new GridLayout(1, 5, 12, 0));
        fields.setOpaque(false);

        typeCombo = Theme.comboBox(new String[]{"全部类型", "失物登记", "拾物招领"});
        statusCombo = Theme.comboBox(new String[]{
                "全部状态（不含已下架）", "待认领", "认领中", "已找回", "已下架"});
        statusCombo.setToolTipText("默认不显示已下架信息；如需查看请选择\"已下架\"");
        catCombo = new JComboBox<>();
        catCombo.addItem(new Category(0, "全部类别"));
        Theme.styleCombo(catCombo);
        Async.run(() -> categoryDAO.list(),
                cats -> {
                    for (Category c : cats) catCombo.addItem(c);
                },
                ex -> JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                        JOptionPane.ERROR_MESSAGE));

        keywordField = Theme.textField(11);
        locationField = Theme.textField(9);
        keywordField.addActionListener(e -> doSearch());
        locationField.addActionListener(e -> doSearch());

        fields.add(Theme.field("类型", typeCombo));
        fields.add(Theme.field("类别", catCombo));
        fields.add(Theme.field("状态", statusCombo));
        fields.add(Theme.field("关键词", keywordField));
        fields.add(Theme.field("地点", locationField));
        card.add(fields, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btns.setOpaque(false);
        searchBtn = Theme.primary("搜索");
        ((Theme.RButton) searchBtn).icon("search");
        searchBtn.addActionListener(e -> doSearch());
        JButton reset = Theme.ghost("重置");
        reset.addActionListener(e -> {
            typeCombo.setSelectedIndex(0);
            catCombo.setSelectedIndex(0);
            statusCombo.setSelectedIndex(0);
            keywordField.setText("");
            locationField.setText("");
            doSearch();
        });
        JButton publish = Theme.success("发布信息");
        ((Theme.RButton) publish).icon("plus");
        publish.addActionListener(e ->
                new PublishDialog(frame, user, null, this::refresh).setVisible(true));
        btns.add(reset);
        btns.add(searchBtn);
        btns.add(publish);

        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        south.add(btns, BorderLayout.EAST);
        south.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 0, 0, 0));
        card.add(south, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildTable() {
        tableModel = new DefaultTableModel(new Object[]{
                "ID", "类型", "标题", "类别", "地点", "发生时间", "状态", "发布人", "发布时间"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(tableModel);
        Theme.styleTable(table);
        Theme.columnWidths(table, 50, 90, 220, 100, 110, 140, 90, 80, 140);
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int vr = table.getSelectedRow();
                    if (vr < 0) return;
                    Item it = items.get(table.convertRowIndexToModel(vr));
                    new ItemDetailDialog(frame, user, it.getId(), HallPanel.this::refresh)
                            .setVisible(true);
                }
            }
        });

        countLabel = Theme.hint("正在加载…");
        Theme.CardPanel card = Theme.card("信息大厅", "双击行查看详情");
        card.add(Theme.scroll(table), BorderLayout.CENTER);
        card.add(countLabel, BorderLayout.SOUTH);
        return card;
    }

    private void doSearch() {
        String type = null;
        if (typeCombo.getSelectedIndex() == 1) type = "LOST";
        else if (typeCombo.getSelectedIndex() == 2) type = "FOUND";
        Category cat = (Category) catCombo.getSelectedItem();
        Integer catId = (cat == null || cat.getId() <= 0) ? null : cat.getId();
        String status = null;
        switch (statusCombo.getSelectedIndex()) {
            case 1: status = "OPEN"; break;
            case 2: status = "CLAIMING"; break;
            case 3: status = "RESOLVED"; break;
            case 4: status = "CLOSED"; break;
            default: break;
        }
        final String fType = type, fStatus = status, fKeyword = keywordField.getText(),
                fLocation = locationField.getText();
        final Integer fCatId = catId;
        // 未明确指定状态时排除已下架（该条件在 SQL 中生效，发生在 LIMIT 之前）
        final boolean excludeClosed = status == null;

        long ticket = seq.next();
        searchBtn.setEnabled(false);
        countLabel.setText("正在查询…");
        Async.run(() -> {
                    List<Item> list = itemDAO.search(fType, fCatId, fStatus, fKeyword,
                            fLocation, null, LIMIT, excludeClosed);
                    int total = list.size() >= LIMIT
                            ? itemDAO.countSearch(fType, fCatId, fStatus, fKeyword, fLocation,
                                    null, excludeClosed)
                            : list.size();
                    return new Object[]{list, total};
                },
                res -> {
                    if (!seq.current(ticket)) return;
                    searchBtn.setEnabled(true);
                    @SuppressWarnings("unchecked")
                    List<Item> list = (List<Item>) res[0];
                    int total = (Integer) res[1];
                    items = list;
                    tableModel.setRowCount(0);
                    for (Item it : items) {
                        tableModel.addRow(new Object[]{
                                it.getId(), it.getType(), it.getTitle(), it.getCategoryName(),
                                nz(it.getLocation()),
                                it.getEventTime() == null ? "" : it.getEventTime().format(Item.FMT),
                                it.getStatus(), it.getPublisherName(),
                                it.getCreatedAt() == null ? "" : it.getCreatedAt().format(Item.FMT)});
                    }
                    countLabel.setText("共 " + total + " 条记录"
                            + (total > LIMIT ? "（仅显示最新 " + LIMIT + " 条，请用筛选条件缩小范围）"
                                             : (items.isEmpty() ? "" : "，双击查看详情")));
                },
                ex -> {
                    if (!seq.current(ticket)) return;
                    searchBtn.setEnabled(true);
                    countLabel.setText("查询失败");
                    JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                            JOptionPane.ERROR_MESSAGE);
                });
    }

    @Override public void refresh() {
        doSearch();
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
