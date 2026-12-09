import dao.ClaimDAO;
import dao.ItemDAO;
import dao.Result;
import dao.UserDAO;
import model.Claim;
import model.Item;
import model.User;
import util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 数据库回归测试：覆盖 bug.md 中与数据层相关的修复点。
 *
 * 安全约束：
 * - 只允许连接库名包含 "test" 的数据库，防止误连正式库造成数据污染；
 * - 所有测试数据在 finally 中清理；
 * - 运行前请先用 sql/schema.sql 建好测试库，例如：
 *     mysql -uroot -p -e "CREATE DATABASE campus_lost_found_test ..."
 *     mysql -uroot -p campus_lost_found_test < sql/schema.sql
 *
 * 运行：
 *   java -Dcampus.db.url="jdbc:mysql://localhost:3306/campus_lost_found_test?..." \
 *        -Dcampus.db.user=root -Dcampus.db.password=xxx \
 *        -cp "bin/classes;test-classes;lib/*" DbRegressionTest
 */
public class DbRegressionTest {

    private static int pass = 0, fail = 0;
    private static final List<Integer> CREATED_ITEMS = new ArrayList<>();

    private static final String TAG = "【回归测试】";

    public static void main(String[] args) throws Exception {
        if (!guardDatabase()) return;

        UserDAO userDAO = new UserDAO();
        ItemDAO itemDAO = new ItemDAO();
        ClaimDAO claimDAO = new ClaimDAO();

        User admin = userDAO.findByUsername("admin");
        User zhangsan = userDAO.findByUsername("zhangsan");   // 发布者
        User lisi = userDAO.findByUsername("lisi");
        User wangwu = userDAO.findByUsername("wangwu");
        if (admin == null || zhangsan == null || lisi == null || wangwu == null) {
            System.out.println("缺少演示账号，请先执行 sql/schema.sql 初始化测试库");
            return;
        }
        int categoryId = firstCategoryId();

        try {
            multiClaimAndApprove(itemDAO, claimDAO, zhangsan, lisi, wangwu, categoryId);
            concurrentApprove(itemDAO, claimDAO, zhangsan, lisi, wangwu, categoryId);
            withdrawAndCancel(itemDAO, claimDAO, zhangsan, lisi, categoryId);
            permissionBoundary(itemDAO, claimDAO, zhangsan, lisi, admin, categoryId);
            closedFiltering(itemDAO, zhangsan, categoryId);
            likeEscaping(itemDAO, zhangsan, categoryId);
        } finally {
            cleanup(itemDAO);
        }

        System.out.println("=== DB RESULT: pass=" + pass + " fail=" + fail + " ===");
        System.exit(fail == 0 ? 0 : 1);
    }

    /** 只允许连测试库 */
    private static boolean guardDatabase() {
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT DATABASE()")) {
            rs.next();
            String db = rs.getString(1);
            if (db == null || !db.toLowerCase().contains("test")) {
                System.out.println("拒绝执行：当前连接的是 [" + db + "]，"
                        + "回归测试只允许连接库名包含 test 的数据库。");
                System.out.println("请使用 -Dcampus.db.url=...campus_lost_found_test... 指定测试库。");
                return false;
            }
            System.out.println("已连接测试库: " + db);
            return true;
        } catch (Exception e) {
            System.out.println("无法连接数据库: " + e.getMessage());
            return false;
        }
    }

    /* ---------- BUG-01：认领中仍可继续申请，发布者择优通过 ---------- */
    private static void multiClaimAndApprove(ItemDAO itemDAO, ClaimDAO claimDAO,
                                             User publisher, User a, User b, int categoryId)
            throws Exception {
        System.out.println("\n[BUG-01] 认领中仍可继续申请");
        int itemId = newItem(itemDAO, publisher, categoryId, "FOUND", TAG + "多人申请", "图书馆");

        check("A 申请成功", claimDAO.insert(claimOf(itemId, a), a.getId()).isOk());
        check("物品转为 CLAIMING", "CLAIMING".equals(itemDAO.findById(itemId).getStatus()));
        check("B 在认领中仍可申请",
                claimDAO.insert(claimOf(itemId, b), b.getId()).isOk());
        check("同一用户重复申请被拦截",
                claimDAO.insert(claimOf(itemId, a), a.getId()).code() == Result.Code.DUPLICATE);

        int claimA = claimIdOf(claimDAO, itemId, a);
        int claimB = claimIdOf(claimDAO, itemId, b);
        check("发布者通过 B 的申请",
                claimDAO.handle(claimB, true, publisher.getId()).isOk());
        check("物品转为 RESOLVED", "RESOLVED".equals(itemDAO.findById(itemId).getStatus()));
        check("B 申请为 APPROVED", "APPROVED".equals(claimStatus(claimB)));
        check("A 申请自动 REJECTED", "REJECTED".equals(claimStatus(claimA)));
        check("已处理申请再次审核被拦截",
                claimDAO.handle(claimA, true, publisher.getId()).code() == Result.Code.STATE_CHANGED);
    }

    /* ---------- BUG-02：并发审核只能有一条通过 ---------- */
    private static void concurrentApprove(ItemDAO itemDAO, ClaimDAO claimDAO,
                                          User publisher, User a, User b, int categoryId)
            throws Exception {
        System.out.println("\n[BUG-02] 并发审核一致性");
        int itemId = newItem(itemDAO, publisher, categoryId, "FOUND", TAG + "并发审核", "东操场");
        claimDAO.insert(claimOf(itemId, a), a.getId());
        claimDAO.insert(claimOf(itemId, b), b.getId());
        int claimA = claimIdOf(claimDAO, itemId, a);
        int claimB = claimIdOf(claimDAO, itemId, b);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger okCount = new AtomicInteger();
        List<Throwable> errors = new ArrayList<>();
        for (int id : new int[]{claimA, claimB}) {
            pool.submit(() -> {
                try {
                    start.await();
                    if (claimDAO.handle(id, true, publisher.getId()).isOk()) okCount.incrementAndGet();
                } catch (Throwable t) {
                    synchronized (errors) { errors.add(t); }
                }
            });
        }
        start.countDown();
        pool.shutdown();
        pool.awaitTermination(20, TimeUnit.SECONDS);

        check("并发审核无异常", errors.isEmpty());
        check("只有一次审核返回成功", okCount.get() == 1);
        check("只有一条 APPROVED", countApproved(itemId) == 1);
        check("物品状态为 RESOLVED", "RESOLVED".equals(itemDAO.findById(itemId).getStatus()));
    }

    /* ---------- BUG-02：撤销改为 CANCELLED 并回滚物品状态 ---------- */
    private static void withdrawAndCancel(ItemDAO itemDAO, ClaimDAO claimDAO,
                                          User publisher, User a, int categoryId) throws Exception {
        System.out.println("\n[BUG-02] 撤销保留记录");
        int itemId = newItem(itemDAO, publisher, categoryId, "FOUND", TAG + "撤销", "篮球场");
        claimDAO.insert(claimOf(itemId, a), a.getId());
        int claimId = claimIdOf(claimDAO, itemId, a);

        check("撤销成功", claimDAO.withdraw(claimId, a.getId()).isOk());
        check("记录保留为 CANCELLED", "CANCELLED".equals(claimStatus(claimId)));
        check("物品回到 OPEN", "OPEN".equals(itemDAO.findById(itemId).getStatus()));
        check("重复撤销被拦截",
                claimDAO.withdraw(claimId, a.getId()).code() == Result.Code.STATE_CHANGED);
        check("撤销后可以再次申请",
                claimDAO.insert(claimOf(itemId, a), a.getId()).isOk());
    }

    /* ---------- BUG-03：权限边界 ---------- */
    private static void permissionBoundary(ItemDAO itemDAO, ClaimDAO claimDAO,
                                           User publisher, User other, User admin, int categoryId)
            throws Exception {
        System.out.println("\n[BUG-03] 权限边界");
        int itemId = newItem(itemDAO, publisher, categoryId, "FOUND", TAG + "权限", "西门");

        Item edit = itemDAO.findById(itemId);
        edit.setTitle(TAG + "被他人篡改");
        check("非发布者不能编辑",
                itemDAO.update(edit, other.getId()).code() == Result.Code.FORBIDDEN);
        check("非发布者不能下架",
                itemDAO.closeItem(itemId, other.getId()).code() == Result.Code.FORBIDDEN);
        check("非发布者不能删除",
                itemDAO.delete(itemId, other.getId()).code() == Result.Code.FORBIDDEN);
        check("管理员可以下架他人物品",
                itemDAO.closeItem(itemId, admin.getId()).isOk());

        int lostId = newItem(itemDAO, publisher, categoryId, "LOST", TAG + "失物不可认领", "南门");
        check("失物登记不能被申请认领",
                claimDAO.insert(claimOf(lostId, other), other.getId()).code() == Result.Code.INVALID);

        int item2 = newItem(itemDAO, publisher, categoryId, "FOUND", TAG + "越权审核", "知味餐厅");
        claimDAO.insert(claimOf(item2, other), other.getId());
        int claimId = claimIdOf(claimDAO, item2, other);
        check("非发布者不能审核他人申请",
                claimDAO.handle(claimId, true, other.getId()).code() == Result.Code.FORBIDDEN);
        check("发布者可以审核",
                claimDAO.handle(claimId, true, publisher.getId()).isOk());

        check("不能认领自己发布的物品",
                claimDAO.insert(claimOf(item2, publisher), publisher.getId()).code()
                        == Result.Code.FORBIDDEN);
    }

    /* ---------- BUG-04 / BUG-05：已下架在 SQL 层过滤，且发生在 LIMIT 之前 ---------- */
    private static void closedFiltering(ItemDAO itemDAO, User publisher, int categoryId)
            throws Exception {
        System.out.println("\n[BUG-04/05] 已下架过滤与截断");
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            ids.add(newItem(itemDAO, publisher, categoryId, "FOUND",
                    TAG + "过滤" + i, "过滤地点"));
        }
        // 把最新的 3 条下架
        for (int i = 3; i < 6; i++) itemDAO.closeItem(ids.get(i), publisher.getId());

        // 用地点条件把断言范围限定在本次创建的 6 条记录上，避免受其他用例影响
        List<Item> limited = itemDAO.search(null, null, null, null, "过滤地点", null, 3, true);
        check("LIMIT 之前过滤：仍能取到 3 条有效记录", limited.size() == 3);
        check("结果中不含已下架",
                limited.stream().noneMatch(it -> "CLOSED".equals(it.getStatus())));

        int total = itemDAO.countSearch(null, null, null, null, "过滤地点", null, true);
        check("countSearch 与过滤后的真实总数一致", total == 3);

        List<Item> closed = itemDAO.search(null, null, "CLOSED", null, "过滤地点", null, 10, false);
        check("显式指定已下架时可查到", closed.size() == 3);
    }

    /* ---------- BUG-11：智能匹配地点 LIKE 转义 ---------- */
    private static void likeEscaping(ItemDAO itemDAO, User publisher, int categoryId)
            throws Exception {
        System.out.println("\n[BUG-11] LIKE 通配符转义");
        int normal = newItem(itemDAO, publisher, categoryId, "LOST", TAG + "普通地点", "图书馆");
        int wildcard = newItem(itemDAO, publisher, categoryId, "FOUND", TAG + "通配地点", "100%_折扣店");

        Item target = itemDAO.findById(normal);
        List<Item> matches = itemDAO.findMatches(target, 20);
        boolean hitWildcard = matches.stream().anyMatch(it -> it.getId() == wildcard);
        check("地点中的 % / _ 不会被当成通配符", !hitWildcard);

        Item reverse = itemDAO.findById(wildcard);
        List<Item> reverseMatches = itemDAO.findMatches(reverse, 20);
        check("反向匹配同样不会误命中",
                reverseMatches.stream().noneMatch(it -> it.getId() == normal));
    }

    /* ======================= 辅助 ======================= */

    private static int newItem(ItemDAO itemDAO, User publisher, int categoryId,
                               String type, String title, String location) throws Exception {
        Item it = new Item();
        it.setType(type);
        it.setTitle(title);
        it.setDescription("回归测试数据，测试结束自动清理");
        it.setCategoryId(categoryId);
        it.setLocation(location);
        it.setEventTime(LocalDateTime.now());
        it.setPublisherId(publisher.getId());
        Result r = itemDAO.insert(it, publisher.getId());
        if (!r.isOk()) throw new IllegalStateException("创建测试物品失败: " + r.message());
        int id = lastItemId(title);
        CREATED_ITEMS.add(id);
        return id;
    }

    private static Claim claimOf(int itemId, User claimant) {
        Claim cl = new Claim();
        cl.setItemId(itemId);
        cl.setClaimantId(claimant.getId());
        cl.setContact("13800000000");
        cl.setProof("测试凭证");
        return cl;
    }

    private static int claimIdOf(ClaimDAO claimDAO, int itemId, User claimant) throws Exception {
        for (Claim cl : claimDAO.findByItem(itemId)) {
            if (cl.getClaimantId() == claimant.getId()) return cl.getId();
        }
        throw new IllegalStateException("未找到申请");
    }

    private static String claimStatus(int claimId) throws Exception {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT status FROM claim WHERE id=?")) {
            ps.setInt(1, claimId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : "MISSING";
            }
        }
    }

    private static int countApproved(int itemId) throws Exception {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COUNT(*) FROM claim WHERE item_id=? AND status='APPROVED'")) {
            ps.setInt(1, itemId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static int lastItemId(String title) throws Exception {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT MAX(id) FROM item WHERE title=?")) {
            ps.setString(1, title);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static int firstCategoryId() throws Exception {
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT MIN(id) FROM category")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static void cleanup(ItemDAO itemDAO) {
        System.out.println("\n清理测试数据…");
        for (int id : CREATED_ITEMS) {
            try {
                itemDAO.delete(id, 1);      // 1 = admin，测试库内具备删除权限
            } catch (Exception e) {
                System.out.println("  清理 item #" + id + " 失败: " + e.getMessage());
            }
        }
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement()) {
            st.executeUpdate("DELETE FROM log WHERE action LIKE '%" + TAG + "%'");
        } catch (Exception ignored) { }
    }

    private static void check(String name, boolean ok) {
        if (ok) { pass++; System.out.println("  PASS  " + name); }
        else { fail++; System.out.println("  FAIL  " + name); }
    }
}
