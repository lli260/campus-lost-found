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

/** 发布者管理认领申请对话框（模态）：查看凭证 → 通过并完成 / 拒绝 */
public class ClaimsManageDialog extends JDialog {

    private final Item item;
    private final User actor;                      // 实际操作者（发布者或管理员），日志记在操作者名下
    private final Runnable onChange;
    private final ClaimDAO claimDAO = new ClaimDAO();

    private DefaultTableModel model;
    private JTable table;
    private JLabel countLabel;
    private List<Claim> claims = new ArrayList<>();

    public ClaimsManageDialog(Window owner, Item item, User actor, Runnable onChange) {
        super(owner, "管理认领 - " + item.getTitle(), ModalityType.APPLICATION_MODAL);
        this.item = item;
        this.actor = actor;
        this.onChange = onChange;
        setSize(880, 560);
        setLocationRelativeTo(owner);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        setContentPane(root);

        Theme.CardPanel card = Theme.card("该物品收到的认领申请", "选中一条申请后进行操作");
        root.add(card, BorderLayout.CENTER);

        model = new DefaultTableModel(new Object[]{
                "申请人", "联系方式", "特征凭证", "申请时间", "状态", "处理时间"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        Theme.columnWidths(table, 100, 130, 300, 140, 90, 140);
        card.add(Theme.scroll(table), BorderLayout.CENTER);

        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        south.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));
        countLabel = Theme.hint("共 0 条申请");
        south.add(countLabel, BorderLayout.WEST);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btns.setOpaque(false);
        JButton approve = Theme.success("通过并完成");
        ((Theme.RButton) approve).icon("check");
        approve.addActionListener(e -> handle(true));
        JButton reject = Theme.danger("拒 绝");
        ((Theme.RButton) reject).icon("close");
        reject.addActionListener(e -> handle(false));
        JButton refreshBtn = Theme.ghost("刷 新");
        ((Theme.RButton) refreshBtn).icon("refresh");
        refreshBtn.addActionListener(e -> reload());
        btns.add(refreshBtn);
        btns.add(reject);
        btns.add(approve);
        south.add(btns, BorderLayout.EAST);
        card.add(south, BorderLayout.SOUTH);

        reload();
    }

    private void reload() {
        try {
            claims = claimDAO.findByItem(item.getId());
            model.setRowCount(0);
            int pending = 0;
            for (Claim cl : claims) {
                if ("PENDING".equals(cl.getStatus())) pending++;
                model.addRow(new Object[]{
                        cl.getClaimantName(), nz(cl.getContact()), nz(cl.getProof()),
                        cl.getCreatedAt() == null ? "" : cl.getCreatedAt().format(Item.FMT),
                        cl.getStatus(),
                        cl.getHandledAt() == null ? "" : cl.getHandledAt().format(Item.FMT)});
            }
            countLabel.setText("共 " + claims.size() + " 条申请，其中待处理 " + pending + " 条");
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                    JOptionPane.ERROR_MESSAGE);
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
                LogDAO.insert(actor.getId(),
                        (approve ? "通过认领申请【" : "拒绝认领申请【") + item.getTitle()
                                + "】 - 申请人：" + cl.getClaimantName());
                Toast.show(this, approve ? "已通过，物品标记为已找回" : "已拒绝该申请");
                onChange.run();
                reload();
            } else {
                JOptionPane.showMessageDialog(this, "操作失败：申请状态可能已变化，请刷新");
                reload();
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
