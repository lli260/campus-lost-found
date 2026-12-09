package ui;

import dao.ClaimDAO;
import model.Claim;
import model.Item;
import model.User;
import util.Async;
import util.DBUtil;
import util.Theme;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * 我的认领：查看物品 / 撤销申请。
 *
 * 撤销由 {@code ClaimDAO.withdraw} 在事务内完成：记录保留并置为 CANCELLED，
 * 物品在没有其余待处理申请时回到"待认领"。
 */
public class MyClaimsPanel extends JPanel implements Refreshable {

    private final User user;
    private final JFrame frame;
    private final ClaimDAO claimDAO = new ClaimDAO();
    private final Async.Seq seq = new Async.Seq();

    private DefaultTableModel model;
    private JTable table;
    private JLabel countLabel;
    private JButton withdrawBtn;
    private List<Claim> claims = new ArrayList<>();

    public MyClaimsPanel(User user, JFrame frame) {
        this.user = user;
        this.frame = frame;
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        Theme.CardPanel card = Theme.card("我提交的认领申请", "只有待处理的申请可以撤销");
        add(card, BorderLayout.CENTER);

        model = new DefaultTableModel(new Object[]{
                "ID", "物品", "我的凭证", "状态", "申请时间", "处理时间"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        Theme.columnWidths(table, 50, 200, 280, 90, 140, 140);
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) {
                    Claim cl = selected();
                    if (cl != null) {
                        new ItemDetailDialog(frame, user, cl.getItemId(),
                                MyClaimsPanel.this::refresh).setVisible(true);
                    }
                }
            }
        });
        card.add(Theme.scroll(table), BorderLayout.CENTER);

        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        bar.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 0, 0, 0));

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        btns.setOpaque(false);
        JButton view = Theme.primary("查看物品");
        ((Theme.RButton) view).icon("eye");
        view.addActionListener(e -> {
            Claim cl = selected();
            if (cl == null) { warn("请先选择一条记录"); return; }
            new ItemDetailDialog(frame, user, cl.getItemId(), this::refresh).setVisible(true);
        });
        withdrawBtn = Theme.danger("撤销申请");
        ((Theme.RButton) withdrawBtn).icon("close");
        withdrawBtn.addActionListener(e -> withdrawSelected());
        JButton refreshBtn = Theme.ghost("刷新");
        ((Theme.RButton) refreshBtn).icon("refresh");
        refreshBtn.addActionListener(e -> refresh());
        btns.add(view);
        btns.add(withdrawBtn);
        btns.add(refreshBtn);
        bar.add(btns, BorderLayout.WEST);

        countLabel = Theme.hint("正在加载…");
        bar.add(countLabel, BorderLayout.EAST);
        card.add(bar, BorderLayout.SOUTH);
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

        withdrawBtn.setEnabled(false);
        Async.run(() -> claimDAO.withdraw(cl.getId(), user.getId()),
                r -> {
                    withdrawBtn.setEnabled(true);
                    if (!r.isOk()) {
                        warn("撤销失败：" + r.message());
                        refresh();
                        return;
                    }
                    Toast.show(this, "申请已撤销");
                    refresh();
                },
                ex -> {
                    withdrawBtn.setEnabled(true);
                    JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                            JOptionPane.ERROR_MESSAGE);
                });
    }

    @Override public void refresh() {
        long ticket = seq.next();
        Async.run(() -> claimDAO.findByClaimant(user.getId()),
                list -> {
                    if (!seq.current(ticket)) return;
                    claims = list;
                    model.setRowCount(0);
                    int pending = 0;
                    for (Claim cl : claims) {
                        if ("PENDING".equals(cl.getStatus())) pending++;
                        model.addRow(new Object[]{
                                cl.getId(), cl.getItemTitle(), cl.getProof(), cl.getStatus(),
                                cl.getCreatedAt() == null ? "" : cl.getCreatedAt().format(Item.FMT),
                                cl.getHandledAt() == null ? "" : cl.getHandledAt().format(Item.FMT)});
                    }
                    countLabel.setText("共 " + claims.size() + " 条申请，待处理 " + pending + " 条");
                },
                ex -> {
                    if (!seq.current(ticket)) return;
                    JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                            JOptionPane.ERROR_MESSAGE);
                });
    }

    private void warn(String m) { JOptionPane.showMessageDialog(this, m); }
}
