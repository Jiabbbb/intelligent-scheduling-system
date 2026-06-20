package com.dam.utils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertNotNull;

/**
 * 测试说明：测试 JWT 生成和解析，重点看 token 中用户、企业、门店信息是否能正确取回。
 */
public class JwtUtilTest {

    @Test
    public void createTokenThenReadClaims() {
        String token = JwtUtil.createToken(10L, "member2", 7L, 4L, 20);

        assertNotNull(token);
        assertEquals("10", JwtUtil.getUserId(token));
        assertEquals("member2", JwtUtil.getUsername(token));
        assertEquals("7", JwtUtil.getEnterpriseId(token));
        assertEquals("4", JwtUtil.getStoreId(token));
        assertEquals("20", JwtUtil.getUserType(token));
    }

    @Test
    public void emptyTokenReturnsNullInsteadOfThrowing() {
        assertNull(JwtUtil.getUserId(""));
        assertNull(JwtUtil.getUserId(null));
    }
}
