package com.dam.utils;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.util.Arrays;
import java.util.Collection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

/**
 * 测试说明：用参数化用例集中验证密码校验的等价类和边界值。
 */
@RunWith(Parameterized.class)
public class CheckUtilParameterizedTest {

    private final String caseId;
    private final String designMethod;
    private final String password;
    private final boolean expected;
    private final boolean expectNullPointerException;

    public CheckUtilParameterizedTest(String caseId,
                                      String designMethod,
                                      String password,
                                      boolean expected,
                                      boolean expectNullPointerException) {
        this.caseId = caseId;
        this.designMethod = designMethod;
        this.password = password;
        this.expected = expected;
        this.expectNullPointerException = expectNullPointerException;
    }

    @Parameterized.Parameters(name = "{index}: {0} {1}")
    public static Collection<Object[]> data() {
        // 等价类 + 边界值：把密码输入拆成有效类、无效类、最小/最大边界和特殊字符类。
        return Arrays.asList(new Object[][]{
                {"PWD-EQ-VALID-01", "valid equivalence class", "abc123", true, false},
                {"PWD-EQ-VALID-02", "valid equivalence class with special character", "abc@12", true, false},
                {"PWD-BV-MIN-01", "minimum valid boundary", "123456", true, false},
                {"PWD-BV-MAX-01", "maximum valid boundary", "123456789012345678901234567890", true, false},
                {"PWD-BV-BELOW-01", "below minimum invalid boundary", "12345", false, false},
                {"PWD-BV-ABOVE-01", "above maximum invalid boundary", "1234567890123456789012345678901", false, false},
                {"PWD-EQ-INVALID-01", "empty string invalid equivalence class", "", false, false},
                {"PWD-EQ-INVALID-02", "null invalid equivalence class", null, false, true},
                {"PWD-EQ-VALID-03", "letter-only valid equivalence class", "abcdef", true, false},
                {"PWD-EQ-VALID-04", "digit-only valid equivalence class", "1234567", true, false},
                {"PWD-EQ-VALID-05", "symbol-only valid equivalence class", "@#$%^&", true, false},
                {"PWD-EQ-VALID-06", "blank-character valid by current regex", "      ", true, false}
        });
    }

    @Test
    public void passwordCheckShouldMatchExpectedResult() {
        // 参数化断言：同一个测试方法覆盖多组黑盒输入，实际结果必须和当前正则实现一致。
        try {
            assertEquals(expected, CheckUtil.passwordCheck(password));
            if (expectNullPointerException) {
                fail("Expected NullPointerException");
            }
        } catch (NullPointerException e) {
            if (!expectNullPointerException) {
                throw e;
            }
        }
    }

    @Override
    public String toString() {
        return caseId + " " + designMethod;
    }
}
