package ui;

import dao.LogDAO;
import dao.UserDAO;
import model.User;
import util.DBUtil;
import util.SecurityUtil;
import util.Theme;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;

/** 登录窗口 */
public class LoginFrame extends JFrame {

    private final UserDAO userDAO = new UserDAO();
    private JTextField userField;
    private JPasswordField passField;

    public LoginFrame() {
        setTitle("校园失物招领系统 · 登录");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(460, 520);
        setLocationRelativeTo(null);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        setContentPane(root);
        root.add(buildBrand(), BorderLayout.NORTH);
        root.add(buildForm(), BorderLayout.CENTER);

        JLabel tip = new JLabel("默认管理员账号：admin / 123456", SwingConstants.CENTER);
        tip.setFont(Theme.small());
        tip.setForeground(Theme.TEXT_SUB);
        tip.setBorder(BorderFactory.createEmptyBorder(0, 0, 16, 0));
        root.add(tip, BorderLayout.SOUTH);
    }

    private JPanel buildBrand() {
        JPanel p = new JPanel();
        p.setBackground(Theme.SIDEBAR);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createEmptyBorder(42, 20, 42, 20));

        JLabel t = new JLabel("校园失物招领系统", SwingConstants.CENTER);
        t.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 26));
        t.setForeground(Color.WHITE);
        t.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel s = new JLabel("拾金不昧 · 让每一件失物回家", SwingConstants.CENTER);
        s.setFont(Theme.small());
        s.setForeground(new Color(0xB9C6DE));
        s.setAlignmentX(Component.CENTER_ALIGNMENT);

        p.add(t);
        p.add(Box.createVerticalStrut(10));
        p.add(s);
        return p;
    }

    private JPanel buildForm() {
        JPanel wrap = new JPanel(new GridBagLayout());
        wrap.setBackground(Theme.BG);

        JPanel card = Theme.card(null);
        card.setLayout(new GridBagLayout());
        card.setPreferredSize(new Dimension(340, 230));

        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(8, 10, 8, 10);
        g.fill = GridBagConstraints.HORIZONTAL;

        g.gridx = 0; g.gridy = 0;
        card.add(fieldLabel("用户名"), g);
        g.gridx = 1;
        userField = new JTextField(14);
        userField.setFont(Theme.base());
        card.add(userField, g);

        g.gridx = 0; g.gridy = 1;
        card.add(fieldLabel("密码"), g);
        g.gridx = 1;
        passField = new JPasswordField(14);
        passField.setFont(Theme.base());
        card.add(passField, g);

        g.gridx = 0; g.gridy = 2;
        g.gridwidth = 2;
        JPanel btns = new JPanel(new GridLayout(1, 2, 10, 0));
        btns.setOpaque(false);
        JButton login = Theme.primary("登 录");
        login.addActionListener(e -> doLogin());
        JButton register = Theme.ghost("注册账号");
        register.addActionListener(e -> new RegisterDialog(this).setVisible(true));
        btns.add(login);
        btns.add(register);
        card.add(btns, g);

        getRootPane().setDefaultButton(login);   // 回车直接登录

        wrap.add(card);
        return wrap;
    }

    private JLabel fieldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.bold());
        l.setForeground(Theme.TEXT);
        return l;
    }

    private void doLogin() {
        String username = userField.getText().trim();
        String password = new String(passField.getPassword());
        if (username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请输入用户名和密码");
            return;
        }
        try {
            User u = userDAO.findByUsername(username);
            if (u == null) {
                JOptionPane.showMessageDialog(this, "用户不存在");
                return;
            }
            if ("DISABLED".equals(u.getStatus())) {
                JOptionPane.showMessageDialog(this, "账号已停用，请联系管理员");
                return;
            }
            if (!SecurityUtil.matches(password, u.getPassword())) {
                JOptionPane.showMessageDialog(this, "密码错误");
                return;
            }
            LogDAO.insert(u.getId(), "登录系统");
            new MainFrame(u).setVisible(true);
            dispose();
        } catch (Exception ex) {
            String msg = ex instanceof SQLException ? DBUtil.friendly(ex) : ex.getMessage();
            JOptionPane.showMessageDialog(this, msg, "错误", JOptionPane.ERROR_MESSAGE);
        }
    }
}
