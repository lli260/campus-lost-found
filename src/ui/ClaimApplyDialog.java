package ui;

import dao.ClaimDAO;
import model.Claim;
import model.Item;
import model.User;
import util.Async;
import util.DBUtil;
import util.Theme;

import javax.swing.*;
import java.awt.*;

/** 申请认领对话框（模态）：填写联系方式 + 物品特征凭证 */
public class ClaimApplyDialog extends JDialog {

    private final User claimant;
    private final Item item;
    private final Runnable onDone;
    private final ClaimDAO claimDAO = new ClaimDAO();

    private JTextField contactField;
    private JTextArea proofArea;
    private JButton submitButton;

    public ClaimApplyDialog(Window owner, User claimant, Item item, Runnable onDone) {
        super(owner, "申请认领 - " + item.getTitle(), ModalityType.APPLICATION_MODAL);
        this.claimant = claimant;
        this.item = item;
        this.onDone = onDone;
        setSize(540, 520);
        setLocationRelativeTo(owner);
        setResizable(false);
        buildUi();
    }

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        setContentPane(root);

        Theme.CardPanel card = new Theme.CardPanel(new BorderLayout(0, 18));
        card.padding(20, 24);
        root.add(card, BorderLayout.CENTER);

        // 头部：物品摘要
        JPanel head = new JPanel(new BorderLayout(12, 0));
        head.setOpaque(false);
        head.add(Theme.iconBadge("checkCircle", Theme.SUCCESS, 44), BorderLayout.WEST);
        JPanel t = new JPanel();
        t.setOpaque(false);
        t.setLayout(new BoxLayout(t, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("申请认领");
        title.setFont(Theme.h2());
        title.setForeground(Theme.TEXT);
        JLabel sub = new JLabel("【" + item.typeText() + "】" + item.getTitle());
        sub.setFont(Theme.small());
        sub.setForeground(Theme.TEXT_SUB);
        t.add(title);
        t.add(Box.createVerticalStrut(4));
        t.add(sub);
        head.add(t, BorderLayout.CENTER);
        card.add(head, BorderLayout.NORTH);

        // 表单
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 0, 6, 0);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1;
        g.gridx = 0; g.gridy = 0;

        contactField = Theme.textField(18);
        contactField.setToolTipText("手机号 / 微信 / QQ，方便发布者联系你");
        form.add(Theme.field("联系方式 *", contactField), g);

        g.gridy = 1;
        g.weighty = 1;
        g.anchor = GridBagConstraints.NORTH;
        proofArea = Theme.textArea(6, 20);
        proofArea.setToolTipText("描述只有失主才知道的细节：颜色、磨损、贴纸、证件信息等");
        form.add(Theme.field("特征凭证 *", Theme.areaScroll(proofArea, 150)), g);

        g.gridy = 2;
        g.weighty = 0;
        form.add(Theme.hint("提示：发布者将根据凭证核验后决定是否通过，凭证越具体越容易通过"), g);
        card.add(form, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btns.setOpaque(false);
        submitButton = Theme.success("提交申请");
        ((Theme.RButton) submitButton).icon("check");
        submitButton.addActionListener(e -> doSubmit());
        JButton cancel = Theme.ghost("取 消");
        cancel.addActionListener(e -> dispose());
        btns.add(cancel);
        btns.add(submitButton);
        card.add(btns, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(submitButton);
    }

    private void doSubmit() {
        String contact = contactField.getText().trim();
        String proof = proofArea.getText().trim();
        if (contact.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请填写联系方式");
            return;
        }
        if (contact.length() > 100) {
            JOptionPane.showMessageDialog(this, "联系方式不能超过 100 个字符");
            return;
        }
        if (proof.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请描述物品特征凭证，方便发布者核验");
            return;
        }

        submitButton.setEnabled(false);
        Async.run(() -> {
                    Claim cl = new Claim();
                    cl.setItemId(item.getId());
                    cl.setClaimantId(claimant.getId());
                    cl.setContact(contact);
                    cl.setProof(proof);
                    // 事务：权限 + 状态校验 + 插入 + 物品转 CLAIMING + 写日志
                    return claimDAO.insert(cl, claimant.getId());
                },
                r -> {
                    submitButton.setEnabled(true);
                    if (!r.isOk()) {
                        JOptionPane.showMessageDialog(this, "提交失败：" + r.message(),
                                "无法提交", JOptionPane.WARNING_MESSAGE);
                        onDone.run();                  // 刷新详情页，状态已变时按钮会自动隐藏
                        dispose();
                        return;
                    }
                    Toast.show(this, "申请已提交，请等待发布者核验");
                    onDone.run();
                    dispose();
                },
                ex -> {
                    submitButton.setEnabled(true);
                    JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                            JOptionPane.ERROR_MESSAGE);
                });
    }
}
