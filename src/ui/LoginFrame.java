package ui;

import dao.LogDAO;
import dao.UserDAO;
import model.User;
import util.DBUtil;
import util.Icons;
import util.SecurityUtil;
import util.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.sql.SQLException;

/** 登录窗口：左侧品牌插画区 + 右侧表单区 */
public class LoginFrame extends JFrame {

    private final UserDAO userDAO = new UserDAO();
    private JTextField userField;
    private JPasswordField passField;

    public LoginFrame() {
        setTitle("校园失物招领系统 · 登录");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(940, 580);
        setLocationRelativeTo(null);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Color.WHITE);
        setContentPane(root);
        root.add(buildBrand(), BorderLayout.WEST);
        root.add(buildForm(), BorderLayout.CENTER);
    }

    /* ---------------- 左侧品牌区 ---------------- */

    private JPanel buildBrand() {
        JPanel p = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, new Color(0x312E81),
                        getWidth(), getHeight(), new Color(0x4F46E5)));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(new Color(255, 255, 255, 24));
                g2.fillOval(-70, getHeight() - 210, 280, 280);
                g2.fillOval(getWidth() - 130, -90, 250, 250);
                g2.setColor(new Color(255, 255, 255, 14));
                g2.fillOval(getWidth() - 230, getHeight() - 130, 190, 190);
                g2.dispose();
            }
        };
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(400, 0));
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createEmptyBorder(52, 44, 40, 44));

        JPanel logo = new JPanel(new GridBagLayout()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(255, 255, 255, 46));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 16, 16));
                g2.dispose();
            }
        };
        logo.setOpaque(false);
        logo.setPreferredSize(new Dimension(56, 56));
        logo.setMaximumSize(new Dimension(56, 56));
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);
        logo.add(new JLabel(Icons.of("search", 28, Color.WHITE)));

        JLabel title = new JLabel("校园失物招领系统");
        title.setFont(Theme.font(26, true));
        title.setForeground(Color.WHITE);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel sub = new JLabel("拾金不昧 · 让每一件失物回家");
        sub.setFont(Theme.base());
        sub.setForeground(new Color(0xC7D2FE));
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);

        p.add(logo);
        p.add(Box.createVerticalStrut(22));
        p.add(title);
        p.add(Box.createVerticalStrut(10));
        p.add(sub);
        p.add(Box.createVerticalStrut(34));
        p.add(feature("checkCircle", "失物登记 · 拾物招领，一处发布全校可见"));
        p.add(Box.createVerticalStrut(14));
        p.add(feature("shield", "认领核验闭环，凭证审核通过才算找回"));
        p.add(Box.createVerticalStrut(14));
        p.add(feature("sparkle", "智能匹配推荐，同类同地自动配对"));
        p.add(Box.createVerticalGlue());

        JLabel foot = new JLabel("Java Swing + MySQL · 期末课程设计");
        foot.setFont(Theme.small());
        foot.setForeground(new Color(0xA5B4FC));
        foot.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(foot);
        return p;
    }

    private JPanel feature(String icon, String text) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        JLabel ic = new JLabel(Icons.of(icon, 18, new Color(0xC7D2FE)));
        JLabel t = new JLabel(text);
        t.setFont(Theme.small());
        t.setForeground(new Color(0xE0E7FF));
        row.add(ic, BorderLayout.WEST);
        row.add(t, BorderLayout.CENTER);
        return row;
    }

    /* ---------------- 右侧表单区 ---------------- */

    private JPanel buildForm() {
        JPanel wrap = new JPanel(new GridBagLayout());
        wrap.setBackground(Color.WHITE);

        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setPreferredSize(new Dimension(360, 430));

        JLabel hello = new JLabel("欢迎回来");
        hello.setFont(Theme.h1());
        hello.setForeground(Theme.TEXT);
        hello.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel sub = new JLabel("登录后即可发布、认领与查看匹配推荐");
        sub.setFont(Theme.small());
        sub.setForeground(Theme.TEXT_SUB);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);

        userField = Theme.textField(20);
        passField = Theme.passwordField(20);
        userField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        passField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));

        JButton login = Theme.primary("登  录");
        login.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        login.setAlignmentX(Component.LEFT_ALIGNMENT);
        login.addActionListener(e -> doLogin());

        JButton register = Theme.ghost("注册新账号");
        register.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        register.setAlignmentX(Component.LEFT_ALIGNMENT);
        register.addActionListener(e -> new RegisterDialog(this).setVisible(true));

        col.add(hello);
        col.add(Box.createVerticalStrut(6));
        col.add(sub);
        col.add(Box.createVerticalStrut(26));
        col.add(block("用户名", userField));
        col.add(Box.createVerticalStrut(14));
        col.add(block("密码", passField));
        col.add(Box.createVerticalStrut(22));
        col.add(login);
        col.add(Box.createVerticalStrut(10));
        col.add(register);
        col.add(Box.createVerticalStrut(22));
        col.add(demoRow());

        getRootPane().setDefaultButton(login);   // 回车直接登录

        wrap.add(col);
        return wrap;
    }

    private JPanel block(String title, JComponent input) {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 66));
        JLabel l = new JLabel(title);
        l.setFont(Theme.smallBold());
        l.setForeground(Theme.TEXT_SUB);
        p.add(l, BorderLayout.NORTH);
        p.add(input, BorderLayout.CENTER);
        return p;
    }

    /** 演示账号一键填充（答辩用） */
    private JPanel demoRow() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        p.add(Theme.hint("演示账号："));
        for (String name : new String[]{"admin", "zhangsan", "lisi", "wangwu"}) {
            JButton b = Theme.ghost(name);
            b.setFont(Theme.smallBold());
            b.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 12));
            b.addActionListener(e -> {
                userField.setText(name);
                passField.setText("123456");
                passField.requestFocusInWindow();
            });
            p.add(b);
        }
        return p;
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
