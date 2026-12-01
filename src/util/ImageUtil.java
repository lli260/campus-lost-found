package util;

import javax.imageio.ImageIO;
import javax.swing.JFileChooser;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Component;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/** 图片工具：选择图片并复制到 images 目录、按比例缩放加载 */
public class ImageUtil {

    /** 弹出文件选择器，把选中的图片复制到 ./images/ 下，返回相对路径；取消返回 null */
    public static String pickAndCopy(Component parent) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("选择物品图片");
        chooser.setFileFilter(new FileNameExtensionFilter(
                "图片文件 (jpg/png/gif/bmp)", "jpg", "jpeg", "png", "gif", "bmp"));
        if (chooser.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) return null;
        File src = chooser.getSelectedFile();
        try {
            File dir = new File("images");
            if (!dir.exists()) dir.mkdirs();
            String name = src.getName();
            String ext = name.contains(".")
                    ? name.substring(name.lastIndexOf('.') + 1).toLowerCase() : "png";
            String newName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
            Files.copy(src.toPath(), new File(dir, newName).toPath(),
                    StandardCopyOption.REPLACE_EXISTING);
            return "images/" + newName;
        } catch (Exception e) {
            javax.swing.JOptionPane.showMessageDialog(parent, "图片保存失败: " + e.getMessage());
            return null;
        }
    }

    /** 按最大宽高等比缩放加载图片，失败返回 null */
    public static ImageIcon load(String path, int maxW, int maxH) {
        if (path == null || path.trim().isEmpty()) return null;
        try {
            BufferedImage img = ImageIO.read(new File(path));
            if (img == null) return null;
            double s = Math.min(1.0, Math.min(maxW / (double) img.getWidth(),
                                             maxH / (double) img.getHeight()));
            Image scaled = img.getScaledInstance(
                    (int) (img.getWidth() * s), (int) (img.getHeight() * s), Image.SCALE_SMOOTH);
            return new ImageIcon(scaled);
        } catch (Exception e) {
            return null;
        }
    }
}
