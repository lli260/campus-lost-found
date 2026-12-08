package ui;

import dao.LogDAO;
import dao.UserDAO;
import model.User;
import util.DBUtil;
import util.Icons;
import util.Theme;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;

/** 注册新账号对话框（模态） */
public class RegisterDialog extends JDialog {

    private final UserDAO userDAO = new UserDAO();
    private JTextField userField;
    private JTextField nameField;
    private JTextField phoneField;
    private JTextField emailField;
    private JPasswordField passField;
    private JPasswordField passField2;

    public RegisterDialog(JFrame owner) {
        super(owner, "注册新账号", true);
        setSize(440, 640);
        setLocationRelativeTo(owner);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        setContentPane(root);

        Theme.CardPanel card = new Theme.CardPanel(new BorderLayout(0, 18));
        card.padding(20, 22);
        root.add(card, BorderLayout.CENTER);

        JPanel head = new JPanel(new BorderLayout(12, 0));
        head.setOpaque(false);
        head.add(Theme.iconBadge("user", Theme.ACCENT, 44), BorderLayout.WEST);
        JPanel ht = new JPanel();
        ht.setOpaque(false);
        ht.setLayout(new BoxLayout(ht, BoxLayout.Y_AXIS));
        JLabel t = new JLabel("创建新账号");
        t.setFont(Theme.h2());
        t.setForeground(Theme.TEXT);
        JLabel s = new JLabel("带 * 为必填：用户名≥3 字符，密码≥6 位");
        s.setFont(Theme.small());
        s.setForeground(Theme.TEXT_SUB);
        ht.add(t);
        ht.add(Box.createVerticalStrut(4));
        ht.add(s);
        head.add(ht, BorderLayout.CENTER);
        card.add(head, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 0, 6, 0);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1;
        int y = 0;

        userField = Theme.textField(16);
        passField = Theme.passwordField(16);
        passField2 = Theme.passwordField(16);
        nameField = Theme.textField(16);
        phoneField = Theme.textField(16);
        emailField = Theme.textField(16);

        g.gridx = 0; g.gridy = y++;
        form.add(Theme.field("用户名 *", userField), g);
        g.gridy = y++;
        form.add(Theme.field("密码 *", passField), g);
        g.gridy = y++;
        form.add(Theme.field("确认密码 *", passField2), g);
        g.gridy = y++;
        form.add(Theme.field("姓名", nameField), g);
        g.gridy = y++;
        form.add(Theme.field("手机号", phoneField), g);
        g.gridy = y++;
        form.add(Theme.field("邮箱", emailField), g);
        card.add(form, BorderLayout.CENTER);

        JPanel btns = new JPanel(new GridLayout(1, 2, 10, 0));
        btns.setOpaque(false);
        JButton ok = Theme.primary("注 册");
        ok.addActionListener(e -> doRegister());
        JButton cancel = Theme.ghost("取 消");
        cancel.addActionListener(e -> dispose());
        btns.add(cancel);
        btns.add(ok);
        card.add(btns, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(ok);
    }

    private void doRegister() {
        String username = userField.getText().trim();
        if (username.length() < 3) {
            JOptionPane.showMessageDialog(this, "用户名至少 3 个字符");
            return;
        }
        if (username.length() > 50) {
            JOptionPane.showMessageDialog(this, "用户名不能超过 50 个字符");
            return;
        }
        String p1 = new String(passField.getPassword());
        String p2 = new String(passField2.getPassword());
        if (p1.length() < 6) {
            JOptionPane.showMessageDialog(this, "密码至少 6 位");
            return;
        }
        if (!p1.equals(p2)) {
            JOptionPane.showMessageDialog(this, "两次输入的密码不一致");
            return;
        }
        String name = nameField.getText().trim();
        String phone = phoneField.getText().trim();
        String email = emailField.getText().trim();
        if (name.length() > 50) {
            JOptionPane.showMessageDialog(this, "姓名不能超过 50 个字符");
            return;
        }
        if (phone.length() > 20) {
            JOptionPane.showMessageDialog(this, "手机号不能超过 20 个字符");
            return;
        }
        if (email.length() > 100) {
            JOptionPane.showMessageDialog(this, "邮箱不能超过 100 个字符");
            return;
        }
        try {
            if (userDAO.exists(username)) {
                JOptionPane.showMessageDialog(this, "用户名已被注册");
                return;
            }
            User u = new User();
            u.setUsername(username);
            u.setPassword(p1);                       // UserDAO.insert 内部会自动 SHA-256 加密
            u.setRealName(name);
            u.setPhone(phone);
            u.setEmail(email);
            userDAO.insert(u);
            LogDAO.insert(null, "新用户注册：" + username);
            JOptionPane.showMessageDialog(this, "注册成功，请返回登录");
            dispose();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
        }
    }
}
