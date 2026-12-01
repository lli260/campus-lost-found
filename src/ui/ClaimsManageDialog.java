package ui;

import dao.ClaimDAO;
import dao.LogDAO;
import model.Claim;
import model.Item;
import util.DBUtil;
import util.Theme;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** 发布者管理认领申请对话框（模态）：查看凭证 → 通过并完成 / 拒绝 */
public class ClaimsManageDialog extends JDialog {

    private final Item item;
    private final Runnable onChange;
    private final ClaimDAO claimDAO = new ClaimDAO();

    private DefaultTableModel model;
    private JTable table;
    private List<Claim> claims = new ArrayList<>();

    public ClaimsManageDialog(Window owner, Item item, Runnable onChange) {
        super(owner, "管理认领 - " + item.getTitle(), ModalityType.APPLICATION_MODAL);
        this.item = item;
        this.onChange = onChange;
        setSize(780, 500);
        setLocationRelativeTo(owner);

        model = new DefaultTableModel(new Object[]{
                "申请人", "联系方式", "特征凭证", "申请时间", "状态", "处理时间"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        south.setOpaque(false);
        JButton approve = Theme.success("通过并完成");
        approve.addActionListener(e -> handle(true));
        JButton reject = Theme.danger("拒 绝");
        reject.addActionListener(e -> handle(false));
        JButton refreshBtn = Theme.ghost("刷 新");
        refreshBtn.addActionListener(e -> reload());
        south.add(approve);
        south.add(reject);
        south.add(refreshBtn);
        add(south, BorderLayout.SOUTH);

        reload();
    }

    private void reload() {
        try {
            claims = claimDAO.findByItem(item.getId());
            model.setRowCount(0);
            for (Claim cl : claims) {
                model.addRow(new Object[]{
                        cl.getClaimantName(), nz(cl.getContact()), nz(cl.getProof()),
                        cl.getCreatedAt() == null ? "" : cl.getCreatedAt().format(Item.FMT),
                        cl.getStatus(),
                        cl.getHandledAt() == null ? "" : cl.getHandledAt().format(Item.FMT)});
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handle(boolean approve) {
        int vr = table.getSelectedRow();
        if (vr < 0) {
            JOptionPane.showMessageDialog(this, "请先选择一条认领申请");
            return;
        }
        Claim cl = claims.get(table.convertRowIndexToModel(vr));
        if (!"PENDING".equals(cl.getStatus())) {
            JOptionPane.showMessageDialog(this, "该申请已处理过");
            return;
        }
        String msg = approve
                ? "确认通过 " + cl.getClaimantName() + " 的申请并完成认领？\n其余待处理申请将自动拒绝。"
                : "确定拒绝 " + cl.getClaimantName() + " 的申请吗？";
        if (JOptionPane.showConfirmDialog(this, msg, "确认",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            if (claimDAO.handle(cl.getId(), approve)) {          // 事务处理
                LogDAO.insert(item.getPublisherId(),
                        (approve ? "通过认领申请【" : "拒绝认领申请【") + item.getTitle()
                                + "】 - 申请人：" + cl.getClaimantName());
                onChange.run();
                reload();
            } else {
                JOptionPane.showMessageDialog(this, "操作失败：申请状态可能已变化，请刷新");
                reload();
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
