package com.dam.utils;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 测试说明：测试密码校验工具的长度边界和合法/非法输入。
 */
public class CheckUtilTest {

    @Test
    public void passwordCheckAcceptsBoundaryLengthPassword() {
        assertTrue(CheckUtil.passwordCheck("123456"));
        assertTrue(CheckUtil.passwordCheck("123456789012345678901234567890"));
    }

    @Test
    public void passwordCheckRejectsTooShortPassword() {
        assertFalse(CheckUtil.passwordCheck("12345"));
        assertFalse(CheckUtil.passwordCheck(""));
    }

    @Test
    public void passwordCheckRejectsTooLongPassword() {
        assertFalse(CheckUtil.passwordCheck("1234567890123456789012345678901"));
    }
}
