package ui;

import dao.ClaimDAO;
import dao.LogDAO;
import model.Claim;
import model.Item;
import model.User;
import util.DBUtil;
import util.Theme;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** 我的认领：查看物品 / 撤销申请 */
public class MyClaimsPanel extends JPanel implements Refreshable {

    private final User user;
    private final JFrame frame;
    private final ClaimDAO claimDAO = new ClaimDAO();

    private DefaultTableModel model;
    private JTable table;
    private List<Claim> claims = new ArrayList<>();

    public MyClaimsPanel(User user, JFrame frame) {
        this.user = user;
        this.frame = frame;
        setLayout(new BorderLayout(0, 10));
        setOpaque(false);

        model = new DefaultTableModel(new Object[]{
                "ID", "物品", "我的凭证", "状态", "申请时间", "处理时间"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        bar.setOpaque(false);
        JButton view = Theme.primary("查看物品");
        view.addActionListener(e -> {
            Claim cl = selected();
            if (cl == null) { warn("请先选择一条记录"); return; }
            new ItemDetailDialog(frame, user, cl.getItemId(), this::refresh).setVisible(true);
        });
        JButton withdraw = Theme.danger("撤销申请");
        withdraw.addActionListener(e -> withdrawSelected());
        JButton refreshBtn = Theme.ghost("刷新");
        refreshBtn.addActionListener(e -> refresh());
        bar.add(view);
        bar.add(withdraw);
        bar.add(refreshBtn);

        JLabel tip = new JLabel("提示：只有待处理的申请可以撤销");
        tip.setFont(Theme.small());
        tip.setForeground(Theme.TEXT_SUB);
        bar.add(Box.createHorizontalStrut(12));
        bar.add(tip);
        add(bar, BorderLayout.SOUTH);
    }

    private Claim selected() {
        int vr = table.getSelectedRow();
        if (vr < 0) return null;
        return claims.get(table.convertRowIndexToModel(vr));
    }

    private void withdrawSelected() {
        Claim cl = selected();
        if (cl == null) { warn("请先选择一条记录"); return; }
        if (!"PENDING".equals(cl.getStatus())) {
            warn("该申请已被处理（" + Theme.chipText(cl.getStatus()) + "），无法撤销");
            return;
        }
        if (JOptionPane.showConfirmDialog(this,
                "确定撤销对【" + cl.getItemTitle() + "】的认领申请吗？", "确认",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            if (claimDAO.withdraw(cl.getId(), user.getId())) {
                LogDAO.insert(user.getId(), "撤销认领申请【" + cl.getItemTitle() + "】");
                refresh();
            } else {
                warn("撤销失败：申请状态可能已变化，请刷新");
                refresh();
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
        }
    }

    @Override public void refresh() {
        try {
            claims = claimDAO.findByClaimant(user.getId());
            model.setRowCount(0);
            for (Claim cl : claims) {
                model.addRow(new Object[]{
                        cl.getId(), cl.getItemTitle(), cl.getProof(), cl.getStatus(),
                        cl.getCreatedAt() == null ? "" : cl.getCreatedAt().format(Item.FMT),
                        cl.getHandledAt() == null ? "" : cl.getHandledAt().format(Item.FMT)});
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void warn(String m) { JOptionPane.showMessageDialog(this, m); }
}
