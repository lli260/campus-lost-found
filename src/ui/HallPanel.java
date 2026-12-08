package ui;

import dao.CategoryDAO;
import dao.ItemDAO;
import model.Category;
import model.Item;
import model.User;
import util.DBUtil;
import util.Theme;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** 信息大厅：筛选条 + 结果列表，双击查看详情 */
public class HallPanel extends JPanel implements Refreshable {

    private final User user;
    private final JFrame frame;
    private final ItemDAO itemDAO = new ItemDAO();
    private final CategoryDAO categoryDAO = new CategoryDAO();

    private JComboBox<String> typeCombo;
    private JComboBox<Category> catCombo;
    private JComboBox<String> statusCombo;
    private JTextField keywordField;
    private JTextField locationField;
    private DefaultTableModel tableModel;
    private JTable table;
    private JLabel countLabel;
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
        statusCombo = Theme.comboBox(new String[]{"全部状态", "待认领", "认领中", "已找回", "已下架"});
        catCombo = new JComboBox<>();
        catCombo.addItem(new Category(0, "全部类别"));
        Theme.styleCombo(catCombo);
        try {
            for (Category c : categoryDAO.list()) catCombo.addItem(c);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                    JOptionPane.ERROR_MESSAGE);
        }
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
        JButton search = Theme.primary("搜索");
        ((Theme.RButton) search).icon("search");
        search.addActionListener(e -> doSearch());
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
        btns.add(search);
        btns.add(publish);

        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        south.add(btns, BorderLayout.EAST);
        south.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));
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

        countLabel = Theme.hint("共 0 条记录");
        Theme.CardPanel card = Theme.card("信息大厅", "双击行查看详情");
        card.add(Theme.scroll(table), BorderLayout.CENTER);
        card.add(countLabel, BorderLayout.SOUTH);
        return card;
    }

    private void doSearch() {
        try {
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
            items = itemDAO.search(type, catId, status,
                    keywordField.getText(), locationField.getText(), null, 200);
            tableModel.setRowCount(0);
            for (Item it : items) {
                tableModel.addRow(new Object[]{
                        it.getId(), it.getType(), it.getTitle(), it.getCategoryName(),
                        nz(it.getLocation()),
                        it.getEventTime() == null ? "" : it.getEventTime().format(Item.FMT),
                        it.getStatus(), it.getPublisherName(),
                        it.getCreatedAt() == null ? "" : it.getCreatedAt().format(Item.FMT)});
            }
            countLabel.setText("共 " + items.size() + " 条记录"
                    + (items.size() >= 200 ? "（已达查询上限，仅显示前 200 条）"
                                           : (items.isEmpty() ? "" : "，双击查看详情")));
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    @Override public void refresh() {
        doSearch();
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
