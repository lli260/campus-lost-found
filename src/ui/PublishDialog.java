package ui;

import dao.CategoryDAO;
import dao.ItemDAO;
import dao.Result;
import model.Category;
import model.Item;
import model.User;
import util.Async;
import util.DBUtil;
import util.Icons;
import util.ImageUtil;
import util.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.Set;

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

    /** 本次会话中新建的图片文件；取消发布时需要清理，避免 images/ 目录不断增长 */
    private final Set<String> createdImages = new LinkedHashSet<>();
    private boolean saved;

    public PublishDialog(Window owner, User user, Item editItem, Runnable onSuccess) {
        this(owner, user, editItem, onSuccess, null);
    }

    /** presetType：新建时预选类型（LOST / FOUND），可为 null */
    public PublishDialog(Window owner, User user, Item editItem, Runnable onSuccess,
                         String presetType) {
        super(owner, editItem == null ? "发布信息" : "编辑信息", ModalityType.APPLICATION_MODAL);
        this.user = user;
        this.editItem = editItem;
        this.onSuccess = onSuccess;

        setSize(620, 780);
        setLocationRelativeTo(owner);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        setContentPane(root);

        Theme.CardPanel card = new Theme.CardPanel(new BorderLayout(0, 16));
        card.padding(20, 24);
        root.add(card, BorderLayout.CENTER);

        card.add(buildHeader(), BorderLayout.NORTH);
        card.add(buildForm(presetType), BorderLayout.CENTER);
        card.add(buildFooter(), BorderLayout.SOUTH);

        if (editItem != null) fillEditData();
        getRootPane().setDefaultButton(okButton);
    }

    private JButton okButton;

    private JPanel buildHeader() {
        JPanel head = new JPanel(new BorderLayout(12, 0));
        head.setOpaque(false);
        head.add(Theme.iconBadge(editItem == null ? "plus" : "edit", Theme.ACCENT, 44),
                BorderLayout.WEST);
        JPanel t = new JPanel();
        t.setOpaque(false);
        t.setLayout(new BoxLayout(t, BoxLayout.Y_AXIS));
        JLabel title = new JLabel(editItem == null ? "发布新信息" : "编辑信息");
        title.setFont(Theme.h2());
        title.setForeground(Theme.TEXT);
        JLabel sub = new JLabel(editItem == null
                ? "填写越详细，被找回 / 被认领的概率越高" : "仅待认领状态的信息可以修改");
        sub.setFont(Theme.small());
        sub.setForeground(Theme.TEXT_SUB);
        t.add(title);
        t.add(Box.createVerticalStrut(4));
        t.add(sub);
        head.add(t, BorderLayout.CENTER);
        return head;
    }

    private JPanel buildForm(String presetType) {
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 0, 5, 0);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1;
        int y = 0;

        // 类型
        lostRadio = new JRadioButton("失物登记（我丢了东西）");
        foundRadio = new JRadioButton("拾物招领（我捡到了东西）");
        lostRadio.setOpaque(false);
        foundRadio.setOpaque(false);
        lostRadio.setFont(Theme.base());
        foundRadio.setFont(Theme.base());
        lostRadio.setForeground(Theme.TEXT);
        foundRadio.setForeground(Theme.TEXT);
        ButtonGroup typeGroup = new ButtonGroup();
        typeGroup.add(lostRadio);
        typeGroup.add(foundRadio);
        if (editItem != null) {                 // 编辑时不允许改类型（update 也不修改 type）
            (editItem.getType().equals("LOST") ? lostRadio : foundRadio).setSelected(true);
            lostRadio.setEnabled(false);
            foundRadio.setEnabled(false);
        } else if ("FOUND".equals(presetType)) {
            foundRadio.setSelected(true);
        } else {
            lostRadio.setSelected(true);
        }
        JPanel typePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 18, 0));
        typePanel.setOpaque(false);
        typePanel.add(lostRadio);
        typePanel.add(foundRadio);

        g.gridx = 0; g.gridy = y++;
        form.add(Theme.field("类型", typePanel), g);

        // 标题
        titleField = Theme.textField(20);
        g.gridy = y++;
        form.add(Theme.field("标题 *", titleField), g);

        // 类别 + 地点（两列）
        catCombo = new JComboBox<>();
        catCombo.addItem(new Category(0, "请选择类别"));
        Theme.styleCombo(catCombo);
        Async.run(() -> new CategoryDAO().list(),
                cats -> {
                    for (Category c : cats) catCombo.addItem(c);
                    if (editItem != null) selectEditCategory();
                },
                ex -> JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                        JOptionPane.ERROR_MESSAGE));
        locationField = Theme.textField(20);
        JButton pickMap = Theme.ghost("地图选点");
        ((Theme.RButton) pickMap).icon("map");
        pickMap.setToolTipText("在校园地图上点选地点");
        pickMap.addActionListener(e -> {
            String loc = LocationPickerDialog.pick(this, locationField.getText());
            if (loc != null) locationField.setText(loc);
        });
        JPanel locPanel = new JPanel(new BorderLayout(8, 0));
        locPanel.setOpaque(false);
        locPanel.add(locationField, BorderLayout.CENTER);
        locPanel.add(pickMap, BorderLayout.EAST);

        JPanel two = new JPanel(new GridLayout(1, 2, 14, 0));
        two.setOpaque(false);
        two.add(Theme.field("类别 *", catCombo));
        two.add(Theme.field("地点", locPanel));
        g.gridy = y++;
        form.add(two, g);

        // 时间
        timeSpinner = Theme.dateSpinner(new Date());
        if (editItem != null && editItem.getEventTime() != null) {
            timeSpinner.setValue(Date.from(
                    editItem.getEventTime().atZone(ZoneId.systemDefault()).toInstant()));
        }
        g.gridy = y++;
        form.add(Theme.field("发生时间", timeSpinner), g);

        // 描述
        descArea = Theme.textArea(4, 20);
        g.gridy = y++;
        form.add(Theme.field("描述", Theme.areaScroll(descArea, 84)), g);

        // 图片
        g.gridy = y;
        g.weighty = 1;
        g.anchor = GridBagConstraints.NORTH;
        form.add(Theme.field("图片", buildImageRow()), g);

        return form;
    }

    private JPanel buildImageRow() {
        JPanel row = new JPanel(new BorderLayout(14, 0));
        row.setOpaque(false);

        imageLabel = new JLabel("暂无图片", SwingConstants.CENTER) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(0xF8FAFC));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 12, 12));
                g2.setColor(Theme.BORDER);
                g2.draw(new RoundRectangle2D.Float(.5f, .5f, getWidth() - 1f, getHeight() - 1f,
                        12, 12));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        imageLabel.setOpaque(false);
        imageLabel.setFont(Theme.small());
        imageLabel.setForeground(Theme.TEXT_MUTE);
        imageLabel.setPreferredSize(new Dimension(190, 120));

        JPanel btns = new JPanel();
        btns.setOpaque(false);
        btns.setLayout(new BoxLayout(btns, BoxLayout.Y_AXIS));
        JButton pick = Theme.ghost("选择图片");
        ((Theme.RButton) pick).icon("image");
        pick.setAlignmentX(Component.LEFT_ALIGNMENT);
        pick.addActionListener(e -> pickImage());
        JButton clear = Theme.link("清除图片", Theme.TEXT_SUB);
        clear.setAlignmentX(Component.LEFT_ALIGNMENT);
        clear.addActionListener(e -> clearImage());
        btns.add(pick);
        btns.add(Box.createVerticalStrut(6));
        btns.add(clear);
        btns.add(Box.createVerticalStrut(8));
        btns.add(Theme.hint("支持 jpg / png / gif / bmp"));

        row.add(imageLabel, BorderLayout.WEST);
        row.add(btns, BorderLayout.CENTER);
        return row;
    }

    private JPanel buildFooter() {
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btns.setOpaque(false);
        okButton = Theme.primary(editItem == null ? "发 布" : "保 存");
        okButton.addActionListener(e -> doSave());
        JButton cancel = Theme.ghost("取 消");
        cancel.addActionListener(e -> dispose());
        btns.add(cancel);
        btns.add(okButton);
        return btns;
    }

    private void fillEditData() {
        titleField.setText(editItem.getTitle());
        locationField.setText(nz(editItem.getLocation()));
        descArea.setText(nz(editItem.getDescription()));
        imagePath = editItem.getImagePath();
        ImageIcon icon = ImageUtil.load(imagePath, 180, 112);
        if (icon != null) {
            imageLabel.setIcon(icon);
            imageLabel.setText("");
        } else if (imagePath != null && !imagePath.trim().isEmpty()) {
            imageLabel.setText("图片缺失或已损坏");
        }
        selectEditCategory();
    }

    private void selectEditCategory() {
        if (editItem == null) return;
        for (int i = 0; i < catCombo.getItemCount(); i++) {
            if (((Category) catCombo.getItemAt(i)).getId() == editItem.getCategoryId()) {
                catCombo.setSelectedIndex(i);
                break;
            }
        }
    }

    /** 预填地点（地图页"在此发布信息"使用） */
    public void presetLocation(String location) {
        if (location != null && !location.trim().isEmpty()) {
            locationField.setText(location.trim());
        }
    }

    /**
     * 选择图片：先校验再复制（格式 / 大小 / 分辨率），
     * 校验失败不会留下任何文件，也不会把坏图路径写进数据库。
     */
    private void pickImage() {
        String path = ImageUtil.pickAndCopy(this);
        if (path == null) return;                    // 取消或校验失败
        ImageIcon icon = ImageUtil.load(path, 180, 112);
        if (icon == null) {                          // 理论上不会发生，兜底清理
            ImageUtil.delete(path);
            JOptionPane.showMessageDialog(this, "图片无法读取，请换一张图片",
                    "图片不可用", JOptionPane.WARNING_MESSAGE);
            return;
        }
        // 替换图片时，先把本次会话中之前新建但未选用的文件清掉
        createdImages.add(path);
        deleteCreatedExcept(path);
        imagePath = path;
        imageLabel.setIcon(icon);
        imageLabel.setText("");
    }

    private void clearImage() {
        deleteCreatedExcept(null);
        imagePath = null;
        imageLabel.setIcon(null);
        imageLabel.setText("暂无图片");
    }

    /** 删除本次会话中新建、且不再需要的图片文件（keep 为需要保留的文件名，可为 null） */
    private void deleteCreatedExcept(String keep) {
        for (String p : new java.util.ArrayList<>(createdImages)) {
            if (p.equals(keep)) continue;
            ImageUtil.delete(p);
            createdImages.remove(p);
        }
    }

    /** 取消 / 关闭对话框时清理本次新建但未保存的文件 */
    private void cleanupUnsaved() {
        deleteCreatedExcept(null);
    }

    @Override public void dispose() {
        if (!saved) cleanupUnsaved();
        super.dispose();
    }

    private void doSave() {
        String title = titleField.getText().trim();
        if (title.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请输入标题");
            return;
        }
        if (title.length() > 100) {
            JOptionPane.showMessageDialog(this, "标题不能超过 100 个字");
            return;
        }
        Category cat = (Category) catCombo.getSelectedItem();
        if (cat == null || cat.getId() <= 0) {
            JOptionPane.showMessageDialog(this, "请选择类别");
            return;
        }
        if (locationField.getText().trim().length() > 100) {
            JOptionPane.showMessageDialog(this, "地点不能超过 100 个字");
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
        if (editItem == null) {
            it.setType(lostRadio.isSelected() ? "LOST" : "FOUND");
            it.setPublisherId(user.getId());
        }

        final String oldImage = editItem == null ? null : editItem.getImagePath();
        final String newImage = imagePath;
        okButton.setEnabled(false);
        Async.run(() -> {
                    Result r = editItem == null
                            ? itemDAO.insert(it, user.getId())
                            : itemDAO.update(it, user.getId());
                    // 替换图片：数据库更新成功后，再清理不再被引用的旧文件
                    if (r.isOk() && oldImage != null && !oldImage.equals(newImage)
                            && !oldImage.trim().isEmpty()
                            && !itemDAO.isImageReferenced(oldImage)) {
                        ImageUtil.delete(oldImage);
                    }
                    return r;
                },
                r -> {
                    okButton.setEnabled(true);
                    if (!r.isOk()) {
                        JOptionPane.showMessageDialog(this, "保存失败：" + r.message(),
                                "无法保存", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    saved = true;
                    deleteCreatedExcept(newImage);
                    Toast.show(this, editItem == null ? "发布成功" : "保存成功");
                    onSuccess.run();
                    dispose();
                },
                ex -> {
                    okButton.setEnabled(true);
                    JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                            JOptionPane.ERROR_MESSAGE);
                });
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
