package util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 密码工具（对应 BUG-10）。
 *
 * 现行方案：PBKDF2-HMAC-SHA256 + 每用户独立随机盐 + 恒定时间比较。
 * 存储格式：{@code pbkdf2$<迭代次数>$<base64 盐>$<base64 摘要>}
 *
 * 兼容方案：历史数据是无盐 SHA-256 的 64 位十六进制串，{@link #matches} 仍可校验，
 * 登录成功后由 {@code UserDAO.authenticate} 自动升级为 PBKDF2。
 */
public final class SecurityUtil {

    private static final String PREFIX = "pbkdf2";
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 120_000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String PWD_CHARS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    private SecurityUtil() { }

    /** 生成新的加盐哈希（每次调用盐都不同） */
    public static String hash(String rawText) {
        if (rawText == null) throw new IllegalArgumentException("密码不能为 null");
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] digest = pbkdf2(rawText.toCharArray(), salt, ITERATIONS);
        Base64.Encoder enc = Base64.getEncoder();
        return PREFIX + "$" + ITERATIONS + "$" + enc.encodeToString(salt) + "$"
                + enc.encodeToString(digest);
    }

    /**
     * 校验明文密码与存储值是否匹配。
     * 同时支持新的 PBKDF2 格式与历史无盐 SHA-256 十六进制格式。
     */
    public static boolean matches(String rawText, String stored) {
        if (rawText == null || stored == null || stored.isEmpty()) return false;
        if (isLegacy(stored)) {
            return constantTimeEquals(sha256Hex(rawText).getBytes(StandardCharsets.UTF_8),
                    stored.toLowerCase().getBytes(StandardCharsets.UTF_8));
        }
        String[] parts = stored.split("\\$");
        if (parts.length != 4 || !PREFIX.equals(parts[0])) return false;
        try {
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            byte[] actual = pbkdf2(rawText.toCharArray(), salt, iterations);
            return constantTimeEquals(actual, expected);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** 是否为历史无盐 SHA-256 摘要（64 位十六进制） */
    public static boolean isLegacy(String stored) {
        if (stored == null || stored.length() != 64) return false;
        for (int i = 0; i < 64; i++) {
            char c = stored.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!hex) return false;
        }
        return true;
    }

    /** 无盐 SHA-256 十六进制摘要，仅用于校验历史数据 */
    public static String sha256Hex(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    /** 生成随机一次性密码（管理员重置密码用），默认 10 位 */
    public static String randomPassword(int length) {
        int len = Math.max(8, length);
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            sb.append(PWD_CHARS.charAt(RANDOM.nextInt(PWD_CHARS.length())));
        }
        return sb.toString();
    }

    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, KEY_BITS);
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("PBKDF2 加密失败", e);
        }
    }

    /** 恒定时间比较，避免通过响应时间侧信道猜测摘要 */
    private static boolean constantTimeEquals(byte[] a, byte[] b) {
        if (a == null || b == null) return false;
        return MessageDigest.isEqual(a, b);
    }
}
