package ui;

import dao.ClaimDAO;
import dao.LogDAO;
import model.Claim;
import model.Item;
import model.User;
import util.DBUtil;
import util.Theme;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;

/** 申请认领对话框（模态）：填写联系方式 + 物品特征凭证 */
public class ClaimApplyDialog extends JDialog {

    private final User claimant;
    private final Item item;
    private final Runnable onDone;
    private final ClaimDAO claimDAO = new ClaimDAO();

    private JTextField contactField;
    private JTextArea proofArea;

    public ClaimApplyDialog(Window owner, User claimant, Item item, Runnable onDone) {
        super(owner, "申请认领 - " + item.getTitle(), ModalityType.APPLICATION_MODAL);
        this.claimant = claimant;
        this.item = item;
        this.onDone = onDone;
        setSize(520, 460);
        setLocationRelativeTo(owner);
        setResizable(false);
        buildUi();
    }

    private void buildUi() {
        JPanel card = Theme.card(null);
        card.setLayout(new GridBagLayout());
        setContentPane(card);

        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(8, 8, 8, 8);
        g.fill = GridBagConstraints.HORIZONTAL;
        int y = 0;

        g.gridx = 0; g.gridy = y;
        card.add(label("联系方式 *"), g);
        g.gridx = 1;
        contactField = new JTextField(18);
        contactField.setFont(Theme.base());
        contactField.setToolTipText("手机号 / 微信 / QQ，方便发布者联系你");
        card.add(contactField, g);

        g.gridx = 0; g.gridy = ++y;
        g.anchor = GridBagConstraints.NORTH;
        card.add(label("特征凭证 *"), g);
        g.gridx = 1;
        g.anchor = GridBagConstraints.CENTER;
        proofArea = new JTextArea(6, 20);
        proofArea.setLineWrap(true);
        proofArea.setWrapStyleWord(true);
        proofArea.setFont(Theme.base());
        proofArea.setToolTipText("描述只有失主才知道的细节：颜色、磨损、贴纸、证件信息等");
        JScrollPane proofScroll = new JScrollPane(proofArea);
        proofScroll.setPreferredSize(new Dimension(0, 120));
        card.add(proofScroll, g);

        g.gridx = 1; g.gridy = ++y;
        JLabel tip = new JLabel("发布者将根据凭证核验后决定是否通过");
        tip.setFont(Theme.small());
        tip.setForeground(Theme.TEXT_SUB);
        card.add(tip, g);

        g.gridx = 0; g.gridy = ++y;
        g.gridwidth = 2;
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        btns.setOpaque(false);
        JButton submit = Theme.primary("提交申请");
        submit.addActionListener(e -> doSubmit());
        JButton cancel = Theme.ghost("取 消");
        cancel.addActionListener(e -> dispose());
        btns.add(submit);
        btns.add(cancel);
        card.add(btns, g);
    }

    private void doSubmit() {
        String contact = contactField.getText().trim();
        String proof = proofArea.getText().trim();
        if (contact.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请填写联系方式");
            return;
        }
        if (proof.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请描述物品特征凭证，方便发布者核验");
            return;
        }
        try {
            if (claimDAO.existsPending(item.getId(), claimant.getId())) {
                JOptionPane.showMessageDialog(this, "你已提交过申请，请等待发布者处理");
                return;
            }
            Claim cl = new Claim();
            cl.setItemId(item.getId());
            cl.setClaimantId(claimant.getId());
            cl.setContact(contact);
            cl.setProof(proof);
            claimDAO.insert(cl);                       // 事务：插入 + 物品转 CLAIMING
            LogDAO.insert(claimant.getId(), "申请认领【" + item.getTitle() + "】");
            JOptionPane.showMessageDialog(this, "申请已提交，请等待发布者核验");
            onDone.run();
            dispose();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
        }
    }

    private JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.bold());
        l.setForeground(Theme.TEXT);
        return l;
    }
}
