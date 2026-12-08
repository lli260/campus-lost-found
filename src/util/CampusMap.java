package util;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 校园地图数据（河南工业大学）：底图 + 地点（POI）坐标 + 地点文本匹配。
 *
 * 坐标使用相对底图的归一化值（0~1），与底图分辨率无关；
 * 标定方式：先检测底图上所有米色标签框的中心像素，再按 2048×1097 换算。
 * 新增 / 调整地点只需改 {@link #POIS} 表。
 */
public class CampusMap {

    /** 底图原始尺寸（标定坐标时使用） */
    public static final int IMG_W = 2048;
    public static final int IMG_H = 1097;

    /* ======================= 地点类别 ======================= */
    public static final String DORM    = "DORM";
    public static final String TEACH   = "TEACH";
    public static final String LAB     = "LAB";
    public static final String DINING  = "DINING";
    public static final String SPORT   = "SPORT";
    public static final String LIB     = "LIB";
    public static final String MEDICAL = "MEDICAL";
    public static final String ADMIN   = "ADMIN";
    public static final String GATE    = "GATE";
    public static final String PLAZA   = "PLAZA";
    public static final String OTHER   = "OTHER";

    private static final Map<String, String> CAT_LABEL = new LinkedHashMap<>();
    private static final Map<String, Color> CAT_COLOR = new LinkedHashMap<>();

    static {
        CAT_LABEL.put(DORM, "学生公寓");   CAT_COLOR.put(DORM, new Color(0x8B5CF6));
        CAT_LABEL.put(TEACH, "教学楼");    CAT_COLOR.put(TEACH, new Color(0x4F46E5));
        CAT_LABEL.put(LAB, "实验 / 实训"); CAT_COLOR.put(LAB, new Color(0x0EA5E9));
        CAT_LABEL.put(DINING, "餐饮");     CAT_COLOR.put(DINING, new Color(0xF59E0B));
        CAT_LABEL.put(SPORT, "运动场地");  CAT_COLOR.put(SPORT, new Color(0x10B981));
        CAT_LABEL.put(LIB, "图书 / 文化"); CAT_COLOR.put(LIB, new Color(0xEC4899));
        CAT_LABEL.put(MEDICAL, "医疗");    CAT_COLOR.put(MEDICAL, new Color(0xEF4444));
        CAT_LABEL.put(ADMIN, "行政");      CAT_COLOR.put(ADMIN, new Color(0x64748B));
        CAT_LABEL.put(GATE, "校门");       CAT_COLOR.put(GATE, new Color(0x78716C));
        CAT_LABEL.put(PLAZA, "广场");      CAT_COLOR.put(PLAZA, new Color(0x14B8A6));
        CAT_LABEL.put(OTHER, "其他");      CAT_COLOR.put(OTHER, new Color(0x94A3B8));
    }

    public static String categoryLabel(String cat) {
        String s = CAT_LABEL.get(cat);
        return s == null ? "其他" : s;
    }

    public static Color categoryColor(String cat) {
        Color c = CAT_COLOR.get(cat);
        return c == null ? CAT_COLOR.get(OTHER) : c;
    }

    /* ======================= 地点 ======================= */

    /** 校园地点：名称、类别、归一化坐标、别名 */
    public static class Poi {
        private final String name;
        private final String category;
        private final double x;          // 0~1，相对底图宽度
        private final double y;          // 0~1，相对底图高度
        private final boolean tagged;    // 底图上是否已有文字标签
        private final List<String> keys; // 名称 + 别名（用于地点文本匹配）

        Poi(String name, String category, double x, double y, boolean tagged, String... aliases) {
            this.name = name;
            this.category = category;
            this.x = x;
            this.y = y;
            this.tagged = tagged;
            List<String> k = new ArrayList<>();
            k.add(name);
            k.addAll(Arrays.asList(aliases));
            // "自华楼（25号楼）" 自动补一个 "25号楼" 别名
            int i = name.indexOf('（');
            if (i > 0 && name.endsWith("）")) k.add(name.substring(i + 1, name.length() - 1));
            this.keys = Collections.unmodifiableList(k);
        }

        public String getName() { return name; }
        public String getCategory() { return category; }
        public double getX() { return x; }
        public double getY() { return y; }
        public boolean isTagged() { return tagged; }
        public List<String> getKeys() { return keys; }

        @Override public String toString() { return name; }
    }

    private static final List<Poi> POIS = buildPois();

    private static Poi p(String name, String cat, int px, int py, boolean tagged, String... aliases) {
        return new Poi(name, cat, px / (double) IMG_W, py / (double) IMG_H, tagged, aliases);
    }

    private static List<Poi> buildPois() {
        List<Poi> l = new ArrayList<>();
        // —— 校门 ——
        l.add(p("西门", GATE, 54, 544, true, "西大门"));
        l.add(p("东门", GATE, 2011, 657, true, "东大门"));
        l.add(p("南门", GATE, 1242, 998, true, "南大门"));
        // —— 学生公寓 ——
        l.add(p("勤园F区", DORM, 288, 204, true, "勤园F", "F区宿舍"));
        l.add(p("勤园E区", DORM, 267, 416, true, "勤园E", "E区宿舍"));
        l.add(p("德园A区", DORM, 1049, 148, true, "德园A", "A区宿舍"));
        l.add(p("德园B区", DORM, 1314, 148, true, "德园B", "B区宿舍"));
        l.add(p("德园C区", DORM, 1571, 148, true, "德园C", "C区宿舍"));
        l.add(p("德园D区", DORM, 1820, 186, true, "德园D", "D区宿舍"));
        // —— 运动场地 ——
        l.add(p("田径场", SPORT, 708, 165, false, "东操场", "西操场", "操场", "体育场", "足球场"));
        l.add(p("篮球场", SPORT, 715, 350, false, "篮球场"));
        l.add(p("篮球场（北区）", SPORT, 452, 95, false, "北区篮球场"));
        l.add(p("体育训练中心", SPORT, 472, 526, true, "体育训练", "体育馆"));
        // —— 餐饮 ——
        l.add(p("知雅餐厅", DINING, 712, 525, true, "知雅", "第一食堂"));
        l.add(p("知味餐厅", DINING, 1636, 358, true, "知味", "第二食堂"));
        // —— 图书 / 文化 ——
        l.add(p("图书馆", LIB, 1228, 471, true, "图书馆", "图书楼"));
        l.add(p("制图融媒体中心", LIB, 40, 105, false, "融媒体中心", "制图中心"));
        // —— 教学楼 ——
        l.add(p("自华楼（25号楼）", TEACH, 1232, 348, true, "自华楼"));
        l.add(p("韶华楼（24号楼）", TEACH, 1429, 343, true, "韶华楼"));
        l.add(p("博雅楼（18号楼）", TEACH, 1595, 541, true, "博雅楼"));
        l.add(p("惟新楼（9号楼）", TEACH, 836, 659, true, "惟新楼"));
        l.add(p("惟明楼（7号楼）", TEACH, 1093, 658, true, "惟明楼"));
        l.add(p("惟实楼（8号楼）", TEACH, 850, 785, true, "惟实楼"));
        l.add(p("惟学楼（6号楼）", TEACH, 1093, 784, true, "惟学楼"));
        l.add(p("博闻楼（5号楼）", TEACH, 1398, 658, true, "博闻楼"));
        l.add(p("博识楼（3号楼）", TEACH, 1597, 697, true, "博识楼", "3号教学楼"));
        l.add(p("博学楼（4号楼）", TEACH, 1398, 785, true, "博学楼"));
        l.add(p("惟勤楼（32号楼）", TEACH, 648, 780, true, "惟勤楼"));
        l.add(p("惟志楼（31号楼）", TEACH, 463, 780, true, "惟志楼"));
        l.add(p("惟德楼", TEACH, 462, 925, true, "惟德楼"));
        l.add(p("行知楼", TEACH, 1888, 826, true, "行知楼"));
        // —— 实验 / 实训 ——
        l.add(p("工程训练中心", LAB, 269, 562, true, "工程训练"));
        l.add(p("土木建筑实验中心", LAB, 300, 672, true, "土木建筑", "土建实验中心"));
        l.add(p("超硬材料工程中心", LAB, 159, 737, true, "超硬材料"));
        l.add(p("崇实楼", LAB, 299, 805, true, "崇实楼"));
        l.add(p("基础实训中心", LAB, 260, 934, true, "基础实训"));
        l.add(p("粮食科创实验中心（2号楼）", LAB, 740, 868, true, "粮食科创", "科创实验中心"));
        // —— 医疗 / 行政 / 广场 ——
        l.add(p("校医院", MEDICAL, 1863, 651, true, "校医院", "医院"));
        l.add(p("行政楼（1号楼）", ADMIN, 1652, 891, true, "行政楼", "办公楼"));
        l.add(p("钟楼广场", PLAZA, 1464, 297, true, "钟楼"));
        l.add(p("景明广场", PLAZA, 1237, 745, true, "景明"));
        l.add(p("洗浴中心", OTHER, 1873, 441, true, "浴室", "澡堂"));
        return Collections.unmodifiableList(l);
    }

    public static List<Poi> pois() { return POIS; }

    /* ======================= 文本匹配 ======================= */

    private static String norm(String s) {
        if (s == null) return "";
        return s.toLowerCase()
                .replace("（", "(").replace("）", ")")
                .replace(" ", "").replace("　", "")
                .replace("-", "").replace("_", "");
    }

    /**
     * 把一条物品的"地点"文本匹配到地图地点。
     * 规则：地点文本包含某个地点的名称或别名，取命中关键字最长者；匹配不到返回 null。
     */
    public static Poi match(String location) {
        String s = norm(location);
        if (s.isEmpty()) return null;
        Poi best = null;
        int bestLen = 0;
        for (Poi poi : POIS) {
            for (String key : poi.getKeys()) {
                String k = norm(key);
                if (k.isEmpty() || k.length() <= bestLen) continue;
                if (s.contains(k)) { best = poi; bestLen = k.length(); }
            }
        }
        return best;
    }

    /** 距离给定归一化坐标最近的地点（按底图像素距离计算） */
    public static Poi nearest(double nx, double ny) {
        Poi best = null;
        double bestD = Double.MAX_VALUE;
        for (Poi poi : POIS) {
            double dx = (poi.getX() - nx) * IMG_W;
            double dy = (poi.getY() - ny) * IMG_H;
            double d = dx * dx + dy * dy;
            if (d < bestD) { bestD = d; best = poi; }
        }
        return best;
    }

    public static Poi byName(String name) {
        if (name == null) return null;
        for (Poi poi : POIS) if (poi.getName().equals(name)) return poi;
        return null;
    }

    /* ======================= 底图加载 ======================= */

    private static BufferedImage cached;

    /** 读取底图 resources/campus-map.jpg；找不到返回 null（界面会给出提示） */
    public static synchronized BufferedImage image() {
        if (cached != null) return cached;
        for (File f : candidates()) {
            if (!f.isFile()) continue;
            try {
                BufferedImage img = ImageIO.read(f);
                if (img != null) { cached = img; return cached; }
            } catch (Exception ignored) { }
        }
        try (InputStream in = CampusMap.class.getResourceAsStream("/campus-map.jpg")) {
            if (in != null) cached = ImageIO.read(in);
        } catch (Exception ignored) { }
        return cached;
    }

    private static List<File> candidates() {
        List<File> list = new ArrayList<>();
        String prop = System.getProperty("campus.map.path");
        if (prop != null && !prop.trim().isEmpty()) list.add(new File(prop.trim()));
        File dir = new File(".").getAbsoluteFile();
        for (int i = 0; i < 4 && dir != null; i++) {
            list.add(new File(dir, "resources/campus-map.jpg"));
            list.add(new File(dir, "campus-map.jpg"));
            dir = dir.getParentFile();
        }
        return list;
    }
}
