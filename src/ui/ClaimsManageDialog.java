package ui;

import dao.ClaimDAO;
import model.Claim;
import model.Item;
import model.User;
import util.Async;
import util.DBUtil;
import util.Theme;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

/**
 * 发布者管理认领申请对话框（模态）：查看凭证 → 通过并完成 / 拒绝。
 *
 * 审核由 {@code ClaimDAO.handle} 在事务内完成：先锁物品行再锁申请行，
 * 状态守卫 + 受影响行数校验 + 权限校验，并发下不会出现"两条已通过"。
 */
public class ClaimsManageDialog extends JDialog {

    private final Item item;
    private final User actor;                      // 实际操作者（发布者或管理员）
    private final Runnable onChange;
    private final ClaimDAO claimDAO = new ClaimDAO();
    private final Async.Seq seq = new Async.Seq();

    private DefaultTableModel model;
    private JTable table;
    private JLabel countLabel;
    private JButton approveBtn;
    private JButton rejectBtn;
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
        root.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 16, 16, 16));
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
        south.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 0, 0, 0));
        countLabel = Theme.hint("正在加载…");
        south.add(countLabel, BorderLayout.WEST);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btns.setOpaque(false);
        JButton refreshBtn = Theme.ghost("刷 新");
        ((Theme.RButton) refreshBtn).icon("refresh");
        refreshBtn.addActionListener(e -> reload());
        rejectBtn = Theme.danger("拒 绝");
        ((Theme.RButton) rejectBtn).icon("close");
        rejectBtn.addActionListener(e -> handle(false));
        approveBtn = Theme.success("通过并完成");
        ((Theme.RButton) approveBtn).icon("check");
        approveBtn.addActionListener(e -> handle(true));
        btns.add(refreshBtn);
        btns.add(rejectBtn);
        btns.add(approveBtn);
        south.add(btns, BorderLayout.EAST);
        card.add(south, BorderLayout.SOUTH);

        reload();
    }

    private void reload() {
        long ticket = seq.next();
        Async.run(() -> claimDAO.findByItem(item.getId()),
                list -> {
                    if (!seq.current(ticket)) return;
                    claims = list;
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
                },
                ex -> {
                    if (!seq.current(ticket)) return;
                    JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                            JOptionPane.ERROR_MESSAGE);
                });
    }

    private void handle(boolean approve) {
        int vr = table.getSelectedRow();
        if (vr < 0) {
            JOptionPane.showMessageDialog(this, "请先选择一条认领申请");
            return;
        }
        Claim cl = claims.get(table.convertRowIndexToModel(vr));
        if (!"PENDING".equals(cl.getStatus())) {
            JOptionPane.showMessageDialog(this, "该申请已处理过（"
                    + Theme.chipText(cl.getStatus()) + "）");
            return;
        }
        String msg = approve
                ? "确认通过 " + cl.getClaimantName() + " 的申请并完成认领？\n其余待处理申请将自动拒绝。"
                : "确定拒绝 " + cl.getClaimantName() + " 的申请吗？";
        if (JOptionPane.showConfirmDialog(this, msg, "确认",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;

        approveBtn.setEnabled(false);
        rejectBtn.setEnabled(false);
        Async.run(() -> claimDAO.handle(cl.getId(), approve, actor.getId()),
                r -> {
                    approveBtn.setEnabled(true);
                    rejectBtn.setEnabled(true);
                    if (!r.isOk()) {
                        JOptionPane.showMessageDialog(this, "操作失败：" + r.message(),
                                "无法处理", JOptionPane.WARNING_MESSAGE);
                        reload();
                        return;
                    }
                    Toast.show(this, approve ? "已通过，物品标记为已找回" : "已拒绝该申请");
                    onChange.run();
                    reload();
                },
                ex -> {
                    approveBtn.setEnabled(true);
                    rejectBtn.setEnabled(true);
                    JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                            JOptionPane.ERROR_MESSAGE);
                });
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
