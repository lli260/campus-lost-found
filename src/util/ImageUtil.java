package util;

import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.UUID;

/**
 * 图片工具（对应 BUG-07 / BUG-08）。
 *
 * 存储策略：
 * - 图片统一放在 {@link #root()} 目录下，数据库只保存文件名；
 * - 历史数据保存的是 {@code images/xxx.png} 形式的相对路径，{@link #resolve} 会自动兼容；
 * - 根目录可通过系统属性 {@code -Dcampus.images.dir=...} 指定，不依赖启动目录，
 *   避免从 IDE 以不同工作目录运行时图片"丢失"。
 *
 * 校验策略：复制前先解码验证格式与尺寸，验证失败不复制、不写库，
 * 因此不会再出现"有图片记录但详情显示暂无图片"。
 */
public final class ImageUtil {

    /** 单个图片文件大小上限：10 MB */
    public static final long MAX_BYTES = 10L * 1024 * 1024;
    /** 单边像素上限 */
    public static final int MAX_EDGE = 12000;
    /** 总像素上限，防止解码时耗尽内存 */
    public static final long MAX_PIXELS = 60_000_000L;

    private static final String[] EXTS = {"jpg", "jpeg", "png", "gif", "bmp"};

    private static File root;

    private ImageUtil() { }

    /** 图片状态：区分"本来就没有图片"和"有记录但文件损坏 / 丢失" */
    public enum State { NONE, OK, BROKEN }

    /* ======================= 路径 ======================= */

    /** 图片存储根目录（绝对路径），不存在时自动创建 */
    public static synchronized File root() {
        if (root == null) {
            String prop = System.getProperty("campus.images.dir");
            root = (prop != null && !prop.trim().isEmpty())
                    ? new File(prop.trim())
                    : new File(appHome(), "images");
            if (!root.exists() && !root.mkdirs()) {
                System.err.println("[警告] 无法创建图片目录: " + root.getAbsolutePath());
            }
        }
        return root;
    }

    /** 应用主目录：优先系统属性 campus.home，其次向上查找含 db.properties 的目录 */
    private static File appHome() {
        String prop = System.getProperty("campus.home");
        if (prop != null && !prop.trim().isEmpty()) return new File(prop.trim());
        File dir = new File(".").getAbsoluteFile();
        for (int i = 0; i < 4 && dir != null; i++) {
            if (new File(dir, "db.properties").isFile()) return dir;
            dir = dir.getParentFile();
        }
        return new File(".").getAbsoluteFile();
    }

    /** 把数据库中保存的值解析成实际文件；兼容绝对路径、images/ 前缀与纯文件名 */
    public static File resolve(String stored) {
        if (stored == null || stored.trim().isEmpty()) return null;
        String s = stored.trim().replace('\\', '/');
        File direct = new File(s);
        if (direct.isAbsolute()) return direct;
        if (s.startsWith("images/")) s = s.substring("images/".length());
        if (s.isEmpty()) return null;
        return new File(root(), s);
    }

    /* ======================= 选择与保存 ======================= */

    /**
     * 弹出文件选择器，校验通过后把图片复制到图片根目录。
     *
     * @return 数据库中应保存的文件名；取消或校验失败返回 null（此时不会留下任何文件）
     */
    public static String pickAndCopy(Component parent) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("选择物品图片");
        chooser.setFileFilter(new FileNameExtensionFilter(
                "图片文件 (jpg/png/gif/bmp)", EXTS));
        if (chooser.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) return null;

        try {
            return store(chooser.getSelectedFile());
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(parent, ex.getMessage(), "图片不可用",
                    JOptionPane.WARNING_MESSAGE);
            return null;
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(parent, "图片保存失败: " + ex.getMessage(),
                    "错误", JOptionPane.ERROR_MESSAGE);
            return null;
        }
    }

    /**
     * 校验并复制一个图片文件。
     *
     * @return 数据库中应保存的文件名
     * @throws IllegalArgumentException 图片不合法（不是图片 / 过大 / 尺寸超限），此时不复制任何文件
     */
    public static String store(File src) throws Exception {
        if (src == null || !src.isFile()) {
            throw new IllegalArgumentException("图片文件不存在");
        }
        if (src.length() > MAX_BYTES) {
            throw new IllegalArgumentException(String.format(
                    "图片过大（%.1f MB），请控制在 %d MB 以内",
                    src.length() / 1024.0 / 1024.0, MAX_BYTES / 1024 / 1024));
        }
        // 先解码验证，确认是可识别的图片且尺寸合理，再决定是否复制
        BufferedImage probe = ImageIO.read(src);
        if (probe == null) {
            throw new IllegalArgumentException("该文件不是可识别的图片格式（支持 jpg / png / gif / bmp）");
        }
        checkDimension(probe.getWidth(), probe.getHeight());

        String ext = extOf(src.getName());
        if (ext == null) {
            throw new IllegalArgumentException("不支持的图片扩展名（支持 jpg / png / gif / bmp）");
        }
        File dir = root();
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("无法创建图片目录: " + dir.getAbsolutePath());
        }
        String newName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Files.copy(src.toPath(), new File(dir, newName).toPath(),
                StandardCopyOption.REPLACE_EXISTING);
        return newName;
    }

    private static void checkDimension(int w, int h) {
        if (w <= 0 || h <= 0) {
            throw new IllegalArgumentException("图片尺寸异常");
        }
        if (w > MAX_EDGE || h > MAX_EDGE || (long) w * h > MAX_PIXELS) {
            throw new IllegalArgumentException(String.format(
                    "图片分辨率过大（%d×%d），请压缩后再上传", w, h));
        }
    }

    private static String extOf(String name) {
        int i = name.lastIndexOf('.');
        if (i < 0 || i == name.length() - 1) return null;
        String ext = name.substring(i + 1).toLowerCase(Locale.ROOT);
        for (String e : EXTS) if (e.equals(ext)) return ext;
        return null;
    }

    /* ======================= 读取 ======================= */

    /** 读取原图（不缩放），失败返回 null */
    public static BufferedImage read(String stored) {
        File f = resolve(stored);
        if (f == null || !f.isFile()) return null;
        try {
            return ImageIO.read(f);
        } catch (Exception e) {
            return null;
        }
    }

    /** 判断图片状态：NONE = 无图片；OK = 可正常读取；BROKEN = 有记录但文件缺失 / 损坏 */
    public static State state(String stored) {
        if (stored == null || stored.trim().isEmpty()) return State.NONE;
        File f = resolve(stored);
        if (f == null || !f.isFile()) return State.BROKEN;
        try {
            return ImageIO.read(f) == null ? State.BROKEN : State.OK;
        } catch (Exception e) {
            return State.BROKEN;
        }
    }

    /** 按最大宽高等比缩放加载图片，失败返回 null */
    public static ImageIcon load(String stored, int maxW, int maxH) {
        BufferedImage img = read(stored);
        if (img == null) return null;
        double s = Math.min(1.0, Math.min(maxW / (double) img.getWidth(),
                                         maxH / (double) img.getHeight()));
        int w = Math.max(1, (int) Math.round(img.getWidth() * s));
        int h = Math.max(1, (int) Math.round(img.getHeight() * s));
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = out.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING,
                RenderingHints.VALUE_RENDER_QUALITY);
        g2.drawImage(img, 0, 0, w, h, null);
        g2.dispose();
        return new ImageIcon(out);
    }

    /** 按最大宽高等比缩放加载已解码的原图（供查看器使用，避免二次放大失真） */
    public static Icon scaled(BufferedImage img, int maxW, int maxH) {
        if (img == null) return null;
        double s = Math.min(1.0, Math.min(maxW / (double) img.getWidth(),
                                         maxH / (double) img.getHeight()));
        int w = Math.max(1, (int) Math.round(img.getWidth() * s));
        int h = Math.max(1, (int) Math.round(img.getHeight() * s));
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = out.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.drawImage(img, 0, 0, w, h, null);
        g2.dispose();
        return new ImageIcon(out);
    }

    /* ======================= 清理 ======================= */

    /**
     * 删除一个不再被引用的图片文件。
     * 仅允许删除位于图片根目录内的文件，避免误删其他路径。
     */
    public static boolean delete(String stored) {
        File f = resolve(stored);
        if (f == null || !f.isFile()) return false;
        try {
            if (!f.getCanonicalPath().startsWith(root().getCanonicalPath())) return false;
        } catch (Exception e) {
            return false;
        }
        try {
            return f.delete();
        } catch (Exception e) {
            return false;
        }
    }
}
