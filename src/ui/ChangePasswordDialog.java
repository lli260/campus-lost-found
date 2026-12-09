package ui;

import dao.UserDAO;
import model.User;
import util.Async;
import util.DBUtil;
import util.Theme;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.sql.SQLException;

/**
 * 修改密码对话框。
 *
 * forced = true 时用于"管理员重置后的首次登录必须改密"：不能取消、不能关闭，
 * 只有改密成功才允许进入系统。
 */
public class ChangePasswordDialog extends JDialog {

    private final User user;
    private final boolean forced;
    private final UserDAO userDAO = new UserDAO();

    private JPasswordField oldField;
    private JPasswordField newField;
    private JPasswordField confirmField;
    private JButton okButton;
    private boolean changed;

    public ChangePasswordDialog(Window owner, User user, boolean forced) {
        super(owner, forced ? "请修改初始密码" : "修改密码",
                ModalityType.APPLICATION_MODAL);
        this.user = user;
        this.forced = forced;
        setDefaultCloseOperation(forced ? DO_NOTHING_ON_CLOSE : DISPOSE_ON_CLOSE);
        setSize(440, forced ? 430 : 480);
        setLocationRelativeTo(owner);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 16, 16, 16));
        setContentPane(root);

        Theme.CardPanel card = new Theme.CardPanel(new BorderLayout(0, 16));
        card.padding(20, 22);
        root.add(card, BorderLayout.CENTER);

        JPanel head = new JPanel(new BorderLayout(12, 0));
        head.setOpaque(false);
        head.add(Theme.iconBadge("key", Theme.ACCENT, 44), BorderLayout.WEST);
        JPanel ht = new JPanel();
        ht.setOpaque(false);
        ht.setLayout(new javax.swing.BoxLayout(ht, javax.swing.BoxLayout.Y_AXIS));
        JLabel t = new JLabel(forced ? "请先修改密码" : "修改密码");
        t.setFont(Theme.h2());
        t.setForeground(Theme.TEXT);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel s = new JLabel(forced
                ? "你的密码由管理员重置，首次登录必须设置新密码"
                : "新密码至少 6 位，建议包含字母与数字");
        s.setFont(Theme.small());
        s.setForeground(Theme.TEXT_SUB);
        s.setAlignmentX(Component.LEFT_ALIGNMENT);
        ht.add(t);
        ht.add(javax.swing.Box.createVerticalStrut(4));
        ht.add(s);
        head.add(ht, BorderLayout.CENTER);
        card.add(head, BorderLayout.NORTH);

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new javax.swing.BoxLayout(form, javax.swing.BoxLayout.Y_AXIS));
        if (!forced) {
            oldField = Theme.passwordField(16);
            addField(form, "当前密码 *", oldField);
        }
        newField = Theme.passwordField(16);
        addField(form, "新密码 *", newField);
        confirmField = Theme.passwordField(16);
        addField(form, "确认新密码 *", confirmField);
        card.add(form, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btns.setOpaque(false);
        if (!forced) {
            JButton cancel = Theme.ghost("取 消");
            cancel.addActionListener(e -> dispose());
            btns.add(cancel);
        }
        okButton = Theme.primary("保 存");
        okButton.addActionListener(e -> doSave());
        btns.add(okButton);
        card.add(btns, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(okButton);
    }

    private void addField(JPanel form, String title, JPasswordField field) {
        JPanel p = Theme.field(title, field);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
        form.add(p);
        form.add(javax.swing.Box.createVerticalStrut(10));
    }

    /** 是否已成功修改密码 */
    public boolean isChanged() { return changed; }

    private void doSave() {
        String oldPwd = oldField == null ? null : new String(oldField.getPassword());
        String p1 = new String(newField.getPassword());
        String p2 = new String(confirmField.getPassword());

        if (p1.length() < 6) {
            JOptionPane.showMessageDialog(this, "新密码至少 6 位");
            return;
        }
        if (!p1.equals(p2)) {
            JOptionPane.showMessageDialog(this, "两次输入的新密码不一致");
            return;
        }
        if (oldField != null && oldPwd.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请输入当前密码");
            return;
        }

        okButton.setEnabled(false);
        Async.run(() -> {
                    if (oldField != null && new UserDAO().authenticate(user.getUsername(), oldPwd) == null) {
                        throw new IllegalArgumentException("当前密码不正确");
                    }
                    if (!userDAO.changePassword(user.getId(), p1)) {
                        throw new IllegalStateException("密码更新失败，请重试");
                    }
                    return Boolean.TRUE;
                },
                ok -> {
                    changed = true;
                    JOptionPane.showMessageDialog(this, "密码修改成功");
                    dispose();
                },
                ex -> {
                    okButton.setEnabled(true);
                    String msg = ex instanceof SQLException ? DBUtil.friendly(ex)
                            : (ex.getMessage() == null ? ex.toString() : ex.getMessage());
                    JOptionPane.showMessageDialog(this, msg, "修改失败",
                            JOptionPane.ERROR_MESSAGE);
                });
    }
}
