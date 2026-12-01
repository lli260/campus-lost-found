package ui;

import dao.LogDAO;
import dao.UserDAO;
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

/** 用户管理（管理员）：搜索 / 停用启用 / 重置密码 / 角色调整 */
public class UserManagePanel extends JPanel implements Refreshable {

    private final User user;                       // 当前登录的管理员
    private final UserDAO userDAO = new UserDAO();

    private JTextField searchField;
    private DefaultTableModel model;
    private JTable table;
    private List<User> users = new ArrayList<>();

    public UserManagePanel(User user) {
        this.user = user;
        setLayout(new BorderLayout(0, 10));
        setOpaque(false);

        // 顶部搜索
        JPanel top = Theme.card(null);
        top.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 10));
        searchField = new JTextField(16);
        searchField.setFont(Theme.base());
        searchField.addActionListener(e -> load());
        JButton search = Theme.primary("搜索");
        search.addActionListener(e -> load());
        JButton reset = Theme.ghost("重置");
        reset.addActionListener(e -> { searchField.setText(""); load(); });
        top.add(new JLabel("用户名 / 姓名 / 手机号"));
        top.add(searchField);
        top.add(search);
        top.add(reset);
        add(top, BorderLayout.NORTH);

        // 表格
        model = new DefaultTableModel(new Object[]{
                "ID", "用户名", "姓名", "手机", "邮箱", "角色", "状态", "注册时间"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        add(new JScrollPane(table), BorderLayout.CENTER);

        // 操作按钮
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        bar.setOpaque(false);
        JButton disable = Theme.ghost("停用");
        disable.addActionListener(e -> setStatus("DISABLED"));
        JButton enable = Theme.success("启用");
        enable.addActionListener(e -> setStatus("ACTIVE"));
        JButton resetPwd = Theme.ghost("重置密码");
        resetPwd.addActionListener(e -> resetPassword());
        JButton toAdmin = Theme.primary("设为管理员");
        toAdmin.addActionListener(e -> setRole("ADMIN"));
        JButton toStudent = Theme.primary("设为学生");
        toStudent.addActionListener(e -> setRole("STUDENT"));
        JButton refreshBtn = Theme.ghost("刷新");
        refreshBtn.addActionListener(e -> load());
        bar.add(disable);
        bar.add(enable);
        bar.add(resetPwd);
        bar.add(toAdmin);
        bar.add(toStudent);
        bar.add(refreshBtn);

        JLabel tip = new JLabel("不能对自己进行停用/启用和角色调整");
        tip.setFont(Theme.small());
        tip.setForeground(Theme.TEXT_SUB);
        bar.add(Box.createHorizontalStrut(8));
        bar.add(tip);
        add(bar, BorderLayout.SOUTH);
    }

    private User selected() {
        int vr = table.getSelectedRow();
        if (vr < 0) return null;
        return users.get(table.convertRowIndexToModel(vr));
    }

    private void setStatus(String to) {
        User u = selected();
        if (u == null) { warn("请先选择一个用户"); return; }
        if (u.getId() == user.getId()) { warn("不能对自己进行该操作"); return; }
        String need = "DISABLED".equals(to) ? "ACTIVE" : "DISABLED";
        if (!need.equals(u.getStatus())) {
            warn("该用户当前为" + Theme.chipText(u.getStatus()) + "状态，无需此操作");
            return;
        }
        String word = "DISABLED".equals(to) ? "停用" : "启用";
        if (JOptionPane.showConfirmDialog(this,
                "确定" + word + "用户 " + u.getUsername() + " 吗？", "确认",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            userDAO.updateStatus(u.getId(), to);
            LogDAO.insert(user.getId(), word + "用户 " + u.getUsername());
            load();
        } catch (SQLException ex) { dbErr(ex); }
    }

    private void setRole(String to) {
        User u = selected();
        if (u == null) { warn("请先选择一个用户"); return; }
        if (u.getId() == user.getId()) { warn("不能修改自己的角色"); return; }
        String need = "ADMIN".equals(to) ? "STUDENT" : "ADMIN";
        if (!need.equals(u.getRole())) {
            warn("该用户已是" + Theme.chipText(u.getRole()) + "，无需此操作");
            return;
        }
        String word = "ADMIN".equals(to) ? "设为管理员" : "设为学生";
        if (JOptionPane.showConfirmDialog(this,
                "确定将用户 " + u.getUsername() + " " + word + "吗？", "确认",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            userDAO.updateRole(u.getId(), to);
            LogDAO.insert(user.getId(), "将用户 " + u.getUsername() + " " + word);
            load();
        } catch (SQLException ex) { dbErr(ex); }
    }

    private void resetPassword() {
        User u = selected();
        if (u == null) { warn("请先选择一个用户"); return; }
        if (JOptionPane.showConfirmDialog(this,
                "确定将用户 " + u.getUsername() + " 的密码重置为 123456 吗？", "确认",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            userDAO.resetPassword(u.getId());
            LogDAO.insert(user.getId(), "重置用户 " + u.getUsername() + " 的密码");
            JOptionPane.showMessageDialog(this, "密码已重置为 123456");
        } catch (SQLException ex) { dbErr(ex); }
    }

    private void load() {
        try {
            users = userDAO.list(searchField.getText());
            model.setRowCount(0);
            for (User u : users) {
                model.addRow(new Object[]{
                        u.getId(), u.getUsername(), nz(u.getRealName()), nz(u.getPhone()),
                        nz(u.getEmail()), u.getRole(), u.getStatus(),
                        u.getCreatedAt() == null ? "" : u.getCreatedAt().format(Item.FMT)});
            }
        } catch (SQLException ex) { dbErr(ex); }
    }

    @Override public void refresh() { load(); }

    private void warn(String m) { JOptionPane.showMessageDialog(this, m); }

    private void dbErr(SQLException ex) {
        JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
