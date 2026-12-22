package edu.cjsy.labres.util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("PasswordUtil 口令哈希单元测试")
class PasswordUtilTest {

    @Test
    @DisplayName("UT-PWD-01 哈希格式包含算法标识、迭代次数、盐与派生密钥")
    void hashFormatIsExpected() {
        String hash = PasswordUtil.hash("123456");
        String[] parts = hash.split("\\$");
        assertTrue(hash.startsWith("pbkdf2$120000$"));
        assertTrue(parts.length == 4);
        assertFalse(parts[2].isEmpty());
        assertFalse(parts[3].isEmpty());
        assertFalse(hash.contains("123456"));
    }

    @Test
    @DisplayName("UT-PWD-02 正确口令校验通过，错误口令校验失败")
    void verifyCorrectAndWrongPassword() {
        String hash = PasswordUtil.hash("Correct#2026");
        assertTrue(PasswordUtil.verify("Correct#2026", hash));
        assertFalse(PasswordUtil.verify("correct#2026", hash));
        assertFalse(PasswordUtil.verify("", hash));
    }

    @Test
    @DisplayName("UT-PWD-03 相同明文每次生成不同哈希（随机盐）")
    void samePasswordProducesDifferentHashes() {
        String first = PasswordUtil.hash("same-password");
        String second = PasswordUtil.hash("same-password");
        assertNotEquals(first, second);
        assertTrue(PasswordUtil.verify("same-password", first));
        assertTrue(PasswordUtil.verify("same-password", second));
    }

    @Test
    @DisplayName("UT-PWD-04 空值、非法格式与篡改哈希均返回 false")
    void malformedOrTamperedHashReturnsFalse() {
        String hash = PasswordUtil.hash("abc12345");
        assertFalse(PasswordUtil.verify(null, hash));
        assertFalse(PasswordUtil.verify("abc12345", null));
        assertFalse(PasswordUtil.verify("abc12345", ""));
        assertFalse(PasswordUtil.verify("abc12345", "plain-text"));
        assertFalse(PasswordUtil.verify("abc12345", "pbkdf2$0$AAAA$BBBB"));
        assertFalse(PasswordUtil.verify("abc12345", "pbkdf2$120000$not-base64$BBBB"));
        String[] parts = hash.split("\\$");
        char head = parts[3].charAt(0);
        char replaced = head == 'A' ? 'B' : 'A';
        String tampered = parts[0] + "$" + parts[1] + "$" + parts[2] + "$" + replaced + parts[3].substring(1);
        assertFalse(PasswordUtil.verify("abc12345", tampered));
    }
}
