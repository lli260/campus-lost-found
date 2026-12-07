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
    private JLabel countLabel;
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
        bar.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        btns.setOpaque(false);
        JButton view = Theme.primary("查看物品");
        ((Theme.RButton) view).icon("eye");
        view.addActionListener(e -> {
            Claim cl = selected();
            if (cl == null) { warn("请先选择一条记录"); return; }
            new ItemDetailDialog(frame, user, cl.getItemId(), this::refresh).setVisible(true);
        });
        JButton withdraw = Theme.danger("撤销申请");
        ((Theme.RButton) withdraw).icon("close");
        withdraw.addActionListener(e -> withdrawSelected());
        JButton refreshBtn = Theme.ghost("刷新");
        ((Theme.RButton) refreshBtn).icon("refresh");
        refreshBtn.addActionListener(e -> refresh());
        btns.add(view);
        btns.add(withdraw);
        btns.add(refreshBtn);
        bar.add(btns, BorderLayout.WEST);

        countLabel = Theme.hint("共 0 条申请");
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
        try {
            if (claimDAO.withdraw(cl.getId(), user.getId())) {
                LogDAO.insert(user.getId(), "撤销认领申请【" + cl.getItemTitle() + "】");
                Toast.show(this, "申请已撤销");
                refresh();
            } else {
                warn("撤销失败：申请状态可能已变化，请刷新");
                refresh();
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    @Override public void refresh() {
        try {
            claims = claimDAO.findByClaimant(user.getId());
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
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, DBUtil.friendly(ex), "数据库错误",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void warn(String m) { JOptionPane.showMessageDialog(this, m); }
}
