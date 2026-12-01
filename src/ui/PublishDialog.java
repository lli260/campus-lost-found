package ui;

import dao.CategoryDAO;
import dao.ItemDAO;
import dao.LogDAO;
import model.Category;
import model.Item;
import model.User;
import util.DBUtil;
import util.ImageUtil;
import util.Theme;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

/** 发布 / 编辑信息对话框（模态） */
public class PublishDialog extends JDialog {

    private final User user;
    private final Item editItem;
    private final Runnable onSuccess;
    private final ItemDAO itemDAO = new ItemDAO();

    private JRadioButton lostRadio;
    private JRadioButton foundRadio;
    private JTextField titleField;
    private JComboBox<Category> catCombo;
    private JTextField locationField;
    private JSpinner timeSpinner;
    private JTextArea descArea;
    private String imagePath;
    private JLabel imageLabel;

    public PublishDialog(Window owner, User user, Item editItem, Runnable onSuccess) {
        super(owner, editItem == null ? "发布信息" : "编辑信息", ModalityType.APPLICATION_MODAL);
        this.user = user;
        this.editItem = editItem;
        this.onSuccess = onSuccess;

        setSize(560, 700);
        setLocationRelativeTo(owner);
        setResizable(false);

        JPanel card = Theme.card(null);
        card.setLayout(new GridBagLayout());
        setContentPane(card);

        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(7, 8, 7, 8);
        g.fill = GridBagConstraints.HORIZONTAL;
        int y = 0;

        // 类型
        g.gridx = 0; g.gridy = y;
        card.add(label("类型"), g);
        g.gridx = 1;
        lostRadio = new JRadioButton("失物登记（我丢了东西）");
        foundRadio = new JRadioButton("拾物招领（我捡到了东西）");
        lostRadio.setOpaque(false);
        foundRadio.setOpaque(false);
        ButtonGroup typeGroup = new ButtonGroup();
        typeGroup.add(lostRadio);
        typeGroup.add(foundRadio);
        if (editItem != null) {                 // 编辑时不允许改类型（update 也不修改 type）
            (editItem.getType().equals("LOST") ? lostRadio : foundRadio).setSelected(true);
            lostRadio.setEnabled(false);
            foundRadio.setEnabled(false);
        } else {
            lostRadio.setSelected(true);
        }
        JPanel typePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        typePanel.setOpaque(false);
        typePanel.add(lostRadio);
        typePanel.add(foundRadio);
        card.add(typePanel, g);

        // 标题
        g.gridx = 0; g.gridy = ++y;
        card.add(label("标题 *"), g);
        g.gridx = 1;
        titleField = new JTextField(20);
        titleField.setFont(Theme.base());
        card.add(titleField, g);

        // 类别
        g.gridx = 0; g.gridy = ++y;
        card.add(label("类别 *"), g);
        g.gridx = 1;
        catCombo = new JComboBox<>();
        catCombo.addItem(new Category(0, "请选择类别"));
        catCombo.setPreferredSize(new Dimension(200, 30));
        try {
            for (Category c : new CategoryDAO().list()) catCombo.addItem(c);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
        }
        card.add(catCombo, g);

        // 地点
        g.gridx = 0; g.gridy = ++y;
        card.add(label("地点"), g);
        g.gridx = 1;
        locationField = new JTextField(20);
        locationField.setFont(Theme.base());
        card.add(locationField, g);

        // 时间
        g.gridx = 0; g.gridy = ++y;
        card.add(label("发生时间"), g);
        g.gridx = 1;
        timeSpinner = new JSpinner(new SpinnerDateModel(new Date(), null, null, java.util.Calendar.MINUTE));
        timeSpinner.setEditor(new JSpinner.DateEditor(timeSpinner, "yyyy-MM-dd HH:mm"));
        if (editItem != null && editItem.getEventTime() != null) {
            timeSpinner.setValue(Date.from(
                    editItem.getEventTime().atZone(ZoneId.systemDefault()).toInstant()));
        }
        card.add(timeSpinner, g);

        // 描述
        g.gridx = 0; g.gridy = ++y;
        g.anchor = GridBagConstraints.NORTH;
        card.add(label("描述"), g);
        g.gridx = 1;
        g.anchor = GridBagConstraints.CENTER;
        descArea = new JTextArea(4, 20);
        descArea.setLineWrap(true);
        descArea.setWrapStyleWord(true);
        descArea.setFont(Theme.base());
        JScrollPane descScroll = new JScrollPane(descArea);
        descScroll.setPreferredSize(new Dimension(0, 90));
        card.add(descScroll, g);

        // 图片
        g.gridx = 0; g.gridy = ++y;
        g.anchor = GridBagConstraints.NORTH;
        card.add(label("图片"), g);
        g.gridx = 1;
        g.anchor = GridBagConstraints.CENTER;
        JPanel imgPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        imgPanel.setOpaque(false);
        imageLabel = new JLabel("暂无图片", SwingConstants.CENTER);
        imageLabel.setFont(Theme.small());
        imageLabel.setForeground(Theme.TEXT_SUB);
        imageLabel.setPreferredSize(new Dimension(184, 126));
        imageLabel.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        JButton pick = Theme.ghost("选择图片");
        pick.addActionListener(e -> pickImage());
        imgPanel.add(imageLabel);
        imgPanel.add(pick);
        card.add(imgPanel, g);

        // 按钮
        g.gridx = 0; g.gridy = ++y;
        g.gridwidth = 2;
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 6));
        btns.setOpaque(false);
        JButton ok = Theme.primary(editItem == null ? "发 布" : "保 存");
        ok.addActionListener(e -> doSave());
        JButton cancel = Theme.ghost("取 消");
        cancel.addActionListener(e -> dispose());
        btns.add(ok);
        btns.add(cancel);
        card.add(btns, g);

        getRootPane().setDefaultButton(ok);

        if (editItem != null) {
            titleField.setText(editItem.getTitle());
            locationField.setText(nz(editItem.getLocation()));
            descArea.setText(nz(editItem.getDescription()));
            imagePath = editItem.getImagePath();
            ImageIcon icon = ImageUtil.load(imagePath, 180, 120);
            if (icon != null) {
                imageLabel.setIcon(icon);
                imageLabel.setText("");
            }
            for (int i = 0; i < catCombo.getItemCount(); i++) {
                if (((Category) catCombo.getItemAt(i)).getId() == editItem.getCategoryId()) {
                    catCombo.setSelectedIndex(i);
                    break;
                }
            }
        }
    }

    private void pickImage() {
        String path = ImageUtil.pickAndCopy(this);
        if (path == null) return;
        ImageIcon icon = ImageUtil.load(path, 180, 120);
        imagePath = path;
        if (icon != null) {
            imageLabel.setIcon(icon);
            imageLabel.setText("");
        } else {
            imageLabel.setIcon(null);
            imageLabel.setText("图片加载失败");
        }
    }

    private void doSave() {
        String title = titleField.getText().trim();
        if (title.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请输入标题");
            return;
        }
        Category cat = (Category) catCombo.getSelectedItem();
        if (cat == null || cat.getId() <= 0) {
            JOptionPane.showMessageDialog(this, "请选择类别");
            return;
        }
        Item it = editItem == null ? new Item() : editItem;
        it.setTitle(title);
        it.setDescription(descArea.getText().trim());
        it.setCategoryId(cat.getId());
        it.setLocation(locationField.getText().trim());
        Date d = (Date) timeSpinner.getValue();
        it.setEventTime(LocalDateTime.ofInstant(d.toInstant(), ZoneId.systemDefault()));
        it.setImagePath(imagePath);

        try {
            if (editItem == null) {
                it.setType(lostRadio.isSelected() ? "LOST" : "FOUND");
                it.setPublisherId(user.getId());
                itemDAO.insert(it);
                LogDAO.insert(user.getId(),
                        "发布" + ("LOST".equals(it.getType()) ? "失物" : "拾物") + "信息【" + title + "】");
            } else {
                itemDAO.update(it);
                LogDAO.insert(user.getId(), "更新信息【" + title + "】");
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
            return;
        }
        onSuccess.run();
        dispose();
    }

    private JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.bold());
        l.setForeground(Theme.TEXT);
        return l;
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
