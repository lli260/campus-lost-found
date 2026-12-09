package ui;

import dao.Result;
import dao.UserDAO;
import model.Item;
import model.User;
import util.Async;
import util.DBUtil;
import util.Theme;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

/** 用户管理（管理员）：搜索 / 停用启用 / 重置密码 / 角色调整 */
public class UserManagePanel extends JPanel implements Refreshable {

    private final User user;                       // 当前登录的管理员
    private final UserDAO userDAO = new UserDAO();
    private final Async.Seq seq = new Async.Seq();

    private JTextField searchField;
    private DefaultTableModel model;
    private JTable table;
    private JLabel countLabel;
    private List<User> users = new ArrayList<>();

    public UserManagePanel(User user) {
        this.user = user;
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        // 顶部搜索
        Theme.CardPanel top = Theme.card(null);
        top.setLayout(new BorderLayout(16, 0));
        searchField = Theme.textField(24);
        searchField.addActionListener(e -> load());
        JPanel fieldWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        fieldWrap.setOpaque(false);
        fieldWrap.add(Theme.field("用户名 / 姓名 / 手机号", searchField));
        top.add(fieldWrap, BorderLayout.CENTER);

        JPanel topBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        topBtns.setOpaque(false);
        JButton search = Theme.primary("搜索");
        ((Theme.RButton) search).icon("search");
        search.addActionListener(e -> load());
        JButton reset = Theme.ghost("重置");
        reset.addActionListener(e -> { searchField.setText(""); load(); });
        topBtns.add(reset);
        topBtns.add(search);
        JPanel topSouth = new JPanel(new BorderLayout());
        topSouth.setOpaque(false);
        topSouth.setBorder(javax.swing.BorderFactory.createEmptyBorder(14, 0, 0, 0));
        topSouth.add(topBtns, BorderLayout.EAST);
        top.add(topSouth, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        // 表格
        Theme.CardPanel card = Theme.card("系统用户", "不能对自己进行停用 / 启用和角色调整");
        add(card, BorderLayout.CENTER);

        model = new DefaultTableModel(new Object[]{
                "ID", "用户名", "姓名", "手机", "邮箱", "角色", "状态", "注册时间"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        Theme.columnWidths(table, 50, 120, 100, 120, 160, 90, 90, 140);
        card.add(Theme.scroll(table), BorderLayout.CENTER);

        // 操作按钮
        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        bar.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 0, 0, 0));

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        btns.setOpaque(false);
        JButton disable = Theme.ghost("停用");
        disable.addActionListener(e -> setStatus("DISABLED"));
        JButton enable = Theme.success("启用");
        enable.addActionListener(e -> setStatus("ACTIVE"));
        JButton resetPwd = Theme.ghost("重置密码");
        ((Theme.RButton) resetPwd).icon("key");
        resetPwd.addActionListener(e -> resetPassword());
        JButton toAdmin = Theme.primary("设为管理员");
        toAdmin.addActionListener(e -> setRole("ADMIN"));
        JButton toStudent = Theme.ghost("设为学生");
        toStudent.addActionListener(e -> setRole("STUDENT"));
        JButton refreshBtn = Theme.ghost("刷新");
        ((Theme.RButton) refreshBtn).icon("refresh");
        refreshBtn.addActionListener(e -> load());
        btns.add(disable);
        btns.add(enable);
        btns.add(resetPwd);
        btns.add(toAdmin);
        btns.add(toStudent);
        btns.add(refreshBtn);
        bar.add(btns, BorderLayout.WEST);

        countLabel = Theme.hint("正在加载…");
        bar.add(countLabel, BorderLayout.EAST);
        card.add(bar, BorderLayout.SOUTH);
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
        Async.run(() -> userDAO.updateStatus(u.getId(), to, user.getId()),
                r -> {
                    if (!r.isOk()) { warn(word + "失败：" + r.message()); load(); return; }
                    Toast.show(this, "已" + word + "用户 " + u.getUsername());
                    load();
                },
                this::dbErr);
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
        Async.run(() -> userDAO.updateRole(u.getId(), to, user.getId()),
                r -> {
                    if (!r.isOk()) { warn(word + "失败：" + r.message()); load(); return; }
                    Toast.show(this, "已" + word);
                    load();
                },
                this::dbErr);
    }

    /**
     * 重置密码：生成随机一次性密码（不再是固定的 123456），
     * 并要求该用户下次登录时自行修改。
     */
    private void resetPassword() {
        User u = selected();
        if (u == null) { warn("请先选择一个用户"); return; }
        if (JOptionPane.showConfirmDialog(this,
                "确定为用户 " + u.getUsername() + " 生成随机一次性密码吗？\n"
              + "该用户下次登录时必须修改密码。", "确认",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        Async.run(() -> userDAO.resetPassword(u.getId(), user.getId()),
                temp -> {
                    if (temp == null) {
                        warn("重置失败：没有权限或用户不存在");
                        return;
                    }
                    JOptionPane.showMessageDialog(this,
                            "用户 " + u.getUsername() + " 的一次性密码为：\n\n    " + temp
                          + "\n\n请转告该用户，并提醒其登录后立即修改密码。",
                            "密码已重置", JOptionPane.INFORMATION_MESSAGE);
                    Toast.show(this, "密码已重置");
                },
                this::dbErr);
    }

    private void load() {
        long ticket = seq.next();
        String keyword = searchField.getText();
        Async.run(() -> userDAO.list(keyword),
                list -> {
                    if (!seq.current(ticket)) return;
                    users = list;
                    model.setRowCount(0);
                    for (User u : users) {
                        model.addRow(new Object[]{
                                u.getId(), u.getUsername(), nz(u.getRealName()), nz(u.getPhone()),
                                nz(u.getEmail()), u.getRole(), u.getStatus(),
                                u.getCreatedAt() == null ? "" : u.getCreatedAt().format(Item.FMT)});
                    }
                    countLabel.setText("共 " + users.size() + " 位用户");
                },
                ex -> {
                    if (!seq.current(ticket)) return;
                    dbErr(ex);
                });
    }

    @Override public void refresh() { load(); }

    private void warn(String m) { JOptionPane.showMessageDialog(this, m); }

    private void dbErr(Throwable ex) {
        JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                JOptionPane.ERROR_MESSAGE);
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
