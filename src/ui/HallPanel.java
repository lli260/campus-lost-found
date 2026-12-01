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

/** 信息大厅：筛选 + 结果列表，双击查看详情 */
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
    private List<Item> items = new ArrayList<>();

    public HallPanel(User user, JFrame frame) {
        this.user = user;
        this.frame = frame;
        setLayout(new BorderLayout(0, 10));
        setOpaque(false);
        add(buildFilter(), BorderLayout.NORTH);
        add(buildTable(), BorderLayout.CENTER);
    }

    private JPanel buildFilter() {
        JPanel card = Theme.card(null);
        card.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 10));

        typeCombo = new JComboBox<>(new String[]{"全部类型", "失物登记", "拾物招领"});
        statusCombo = new JComboBox<>(new String[]{"全部状态", "待认领", "认领中", "已找回", "已下架"});
        catCombo = new JComboBox<>();
        catCombo.addItem(new Category(0, "全部类别"));
        try {
            for (Category c : categoryDAO.list()) catCombo.addItem(c);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
        }
        keywordField = new JTextField(11);
        locationField = new JTextField(9);
        keywordField.addActionListener(e -> doSearch());
        locationField.addActionListener(e -> doSearch());

        Dimension cbSize = new Dimension(100, 32);
        typeCombo.setPreferredSize(cbSize);
        catCombo.setPreferredSize(new Dimension(110, 32));
        statusCombo.setPreferredSize(cbSize);
        keywordField.setFont(Theme.base());
        locationField.setFont(Theme.base());

        JButton search = Theme.primary("搜索");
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
        publish.addActionListener(e ->
                new PublishDialog(frame, user, null, this::refresh).setVisible(true));

        card.add(new JLabel("类型"));
        card.add(typeCombo);
        card.add(new JLabel("类别"));
        card.add(catCombo);
        card.add(new JLabel("状态"));
        card.add(statusCombo);
        card.add(new JLabel("关键词"));
        card.add(keywordField);
        card.add(new JLabel("地点"));
        card.add(locationField);
        card.add(search);
        card.add(reset);
        card.add(publish);
        return card;
    }

    private JPanel buildTable() {
        tableModel = new DefaultTableModel(new Object[]{
                "ID", "类型", "标题", "类别", "地点", "发生时间", "状态", "发布人", "发布时间"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(tableModel);
        Theme.styleTable(table);
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int vr = table.getSelectedRow();
                    if (vr < 0) return;
                    Item it = items.get(table.convertRowIndexToModel(vr));
                    new ItemDetailDialog(frame, user, it.getId(), HallPanel.this::refresh).setVisible(true);
                }
            }
        });
        JPanel card = Theme.card("信息大厅 · 双击行查看详情");
        card.add(new JScrollPane(table), BorderLayout.CENTER);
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
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
        }
    }

    @Override public void refresh() {
        doSearch();
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
