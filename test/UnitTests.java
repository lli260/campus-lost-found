import util.CampusMap;
import util.DBUtil;
import util.ImageUtil;
import util.SecurityUtil;

import java.io.File;

/**
 * 纯逻辑单元测试：不依赖 MySQL，也不需要图形界面。
 *
 * 运行：java -cp "bin/classes;test-classes" UnitTests
 */
public class UnitTests {

    private static int pass = 0, fail = 0;

    public static void main(String[] args) {
        escapeLike();
        campusMapMatch();
        security();
        imagePath();

        System.out.println("=== UNIT RESULT: pass=" + pass + " fail=" + fail + " ===");
        System.exit(fail == 0 ? 0 : 1);
    }

    /* ---------- BUG-11：LIKE 通配符转义 ---------- */
    private static void escapeLike() {
        check("escapeLike 转义 %", "!%".equals(DBUtil.escapeLike("%")));
        check("escapeLike 转义 _", "!_".equals(DBUtil.escapeLike("_")));
        check("escapeLike 先转义转义符本身", "!!".equals(DBUtil.escapeLike("!")));
        check("escapeLike 组合输入", "a!%b!_c!!d".equals(DBUtil.escapeLike("a%b_c!d")));
        check("escapeLike 普通文本不变", "图书馆".equals(DBUtil.escapeLike("图书馆")));
        check("列转义片段生成", DBUtil.escapeLikeColumn("i.location").contains("REPLACE"));
    }

    /* ---------- 地图地点匹配 ---------- */
    private static void campusMapMatch() {
        check("匹配标准地点", CampusMap.match("图书馆三楼") != null
                && "图书馆".equals(CampusMap.match("图书馆三楼").getName()));
        check("匹配别名", CampusMap.match("东操场看台") != null);
        check("空地点返回 null", CampusMap.match("") == null);
        check("null 返回 null", CampusMap.match(null) == null);
        check("未知地点返回 null", CampusMap.match("火星基地") == null);
        check("命中关键字最长者",
                CampusMap.match("北区篮球场") != null
                        && "篮球场（北区）".equals(CampusMap.match("北区篮球场").getName()));
    }

    /* ---------- BUG-10：密码哈希 ---------- */
    private static void security() {
        String h1 = SecurityUtil.hash("123456");
        String h2 = SecurityUtil.hash("123456");
        check("PBKDF2 格式前缀", h1.startsWith("pbkdf2$"));
        check("相同密码哈希不同（独立随机盐）", !h1.equals(h2));
        check("正确密码校验通过", SecurityUtil.matches("123456", h1));
        check("错误密码被拒绝", !SecurityUtil.matches("wrong", h1));
        check("空密码被拒绝", !SecurityUtil.matches("", h1));
        check("null 存储值被拒绝", !SecurityUtil.matches("123456", null));
        check("历史无盐 SHA-256 仍可校验", SecurityUtil.matches("123456",
                "8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92"));
        check("历史格式识别", SecurityUtil.isLegacy(
                "8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92"));
        check("新格式不被识别为历史格式", !SecurityUtil.isLegacy(h1));
        check("随机密码长度正确", SecurityUtil.randomPassword(10).length() == 10);
        check("两次随机密码不同",
                !SecurityUtil.randomPassword(10).equals(SecurityUtil.randomPassword(10)));
    }

    /* ---------- BUG-08：图片路径解析 ---------- */
    private static void imagePath() {
        check("空路径返回 null", ImageUtil.resolve(null) == null);
        check("空白路径返回 null", ImageUtil.resolve("   ") == null);
        File legacy = ImageUtil.resolve("images/abc.png");
        File plain = ImageUtil.resolve("abc.png");
        check("兼容 images/ 前缀", legacy != null && legacy.equals(plain));
        check("解析到图片根目录内", plain != null
                && plain.getParentFile().equals(ImageUtil.root()));
        check("无图片状态为 NONE", ImageUtil.state(null) == ImageUtil.State.NONE);
        check("不存在的文件为 BROKEN",
                ImageUtil.state("__not_exist__.png") == ImageUtil.State.BROKEN);
    }

    private static void check(String name, boolean ok) {
        if (ok) { pass++; System.out.println("  PASS  " + name); }
        else { fail++; System.out.println("  FAIL  " + name); }
    }
}
