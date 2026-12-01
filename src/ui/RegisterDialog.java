package ui;

import dao.LogDAO;
import dao.UserDAO;
import model.User;
import util.DBUtil;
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
    private JPasswordField passField;
    private JPasswordField passField2;

    public RegisterDialog(JFrame owner) {
        super(owner, "注册新账号", true);
        setSize(400, 440);
        setLocationRelativeTo(owner);
        setResizable(false);

        JPanel card = Theme.card("填写注册信息");
        card.setLayout(new GridBagLayout());
        setContentPane(card);

        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(7, 6, 7, 6);
        g.fill = GridBagConstraints.HORIZONTAL;
        int y = 0;

        g.gridx = 0; g.gridy = y;
        card.add(label("用户名 *"), g);
        g.gridx = 1;
        userField = new JTextField(14);
        card.add(userField, g);

        g.gridx = 0; g.gridy = ++y;
        card.add(label("密码 *"), g);
        g.gridx = 1;
        passField = new JPasswordField(14);
        card.add(passField, g);

        g.gridx = 0; g.gridy = ++y;
        card.add(label("确认密码 *"), g);
        g.gridx = 1;
        passField2 = new JPasswordField(14);
        card.add(passField2, g);

        g.gridx = 0; g.gridy = ++y;
        card.add(label("姓名"), g);
        g.gridx = 1;
        nameField = new JTextField(14);
        card.add(nameField, g);

        g.gridx = 0; g.gridy = ++y;
        card.add(label("手机号"), g);
        g.gridx = 1;
        phoneField = new JTextField(14);
        card.add(phoneField, g);

        g.gridx = 0; g.gridy = ++y;
        g.gridwidth = 2;
        JPanel btns = new JPanel(new GridLayout(1, 2, 10, 0));
        btns.setOpaque(false);
        JButton ok = Theme.primary("注 册");
        ok.addActionListener(e -> doRegister());
        JButton cancel = Theme.ghost("取 消");
        cancel.addActionListener(e -> dispose());
        btns.add(ok);
        btns.add(cancel);
        card.add(btns, g);

        JLabel tip = new JLabel("带 * 为必填：用户名≥3字符，密码≥6位");
        tip.setFont(Theme.small());
        tip.setForeground(Theme.TEXT_SUB);
        g.gridy = ++y;
        g.insets = new Insets(2, 6, 2, 6);
        card.add(tip, g);
    }

    private JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.bold());
        l.setForeground(Theme.TEXT);
        return l;
    }

    private void doRegister() {
        String username = userField.getText().trim();
        if (username.length() < 3) {
            JOptionPane.showMessageDialog(this, "用户名至少 3 个字符");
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
        try {
            if (userDAO.exists(username)) {
                JOptionPane.showMessageDialog(this, "用户名已被注册");
                return;
            }
            User u = new User();
            u.setUsername(username);
            u.setPassword(p1);                       // UserDAO.insert 内部会自动 SHA-256 加密
            u.setRealName(nameField.getText().trim());
            u.setPhone(phoneField.getText().trim());
            userDAO.insert(u);
            LogDAO.insert(null, "新用户注册：" + username);
            JOptionPane.showMessageDialog(this, "注册成功，请返回登录");
            dispose();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
        }
    }
}
