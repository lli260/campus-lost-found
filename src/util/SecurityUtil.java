package util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** 密码加密工具：SHA-256 摘要（课程设计演示用，生产环境应加盐+慢哈希） */
public class SecurityUtil {

    public static String sha256(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("加密失败", e);
        }
    }

    public static boolean matches(String rawText, String storedHash) {
        return sha256(rawText).equalsIgnoreCase(storedHash);
    }
}
