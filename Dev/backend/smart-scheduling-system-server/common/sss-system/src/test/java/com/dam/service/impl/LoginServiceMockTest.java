package com.dam.service.impl;

import com.dam.constant.RedisConstant;
import com.dam.exception.SSSException;
import com.dam.model.entity.system.UserEntity;
import com.dam.service.UserService;
import com.dam.utils.vo.RegistVo;
import org.junit.Before;
import org.junit.Test;
import org.redisson.api.RBloomFilter;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class LoginServiceMockTest {

    private UserService userService;
    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOperations;
    private RBloomFilter<String> bloomFilter;
    private LoginServiceImpl loginService;

    @Before
    public void setUp() {
        userService = mock(UserService.class);
        redisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        bloomFilter = mock(RBloomFilter.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        loginService = new LoginServiceImpl(userService, redisTemplate, bloomFilter);
    }

    @Test
    public void userRegisterSavesUserWhenMailCodeIsCorrectAndAccountIsNew() {
        RegistVo registerVo = buildValidRegisterVo();
        when(valueOperations.get(RedisConstant.Mail_Code + registerVo.getMail())).thenReturn("2468");
        when(userService.getUserInfoByUsername(registerVo.getUsername())).thenReturn(null);
        when(userService.getUserInfoByMail(registerVo.getMail())).thenReturn(null);
        when(userService.save(any(UserEntity.class))).thenReturn(true);
        when(bloomFilter.add(registerVo.getUsername())).thenReturn(true);

        loginService.userRegister(registerVo);

        verify(userService).save(any(UserEntity.class));
        verify(bloomFilter).add(registerVo.getUsername());
    }

    @Test(expected = SSSException.class)
    public void userRegisterRejectsWrongMailCode() {
        RegistVo registerVo = buildValidRegisterVo();
        when(valueOperations.get(RedisConstant.Mail_Code + registerVo.getMail())).thenReturn("0000");

        loginService.userRegister(registerVo);
    }

    @Test
    public void isUserNameExitReturnsFalseWithoutDatabaseWhenBloomMisses() {
        when(bloomFilter.contains("new_user")).thenReturn(false);

        assertFalse(loginService.isUserNameExit("new_user"));
        verify(userService, never()).getUserInfoByUsername("new_user");
    }

    @Test
    public void isUserNameExitChecksDatabaseWhenBloomHits() {
        UserEntity user = new UserEntity();
        user.setUsername("old_user");
        when(bloomFilter.contains("old_user")).thenReturn(true);
        when(userService.getUserInfoByUsername("old_user")).thenReturn(user);

        assertTrue(loginService.isUserNameExit("old_user"));
        verify(userService).getUserInfoByUsername("old_user");
    }

    private RegistVo buildValidRegisterVo() {
        RegistVo registerVo = new RegistVo();
        registerVo.setUsername("member2");
        registerVo.setPassword("123456");
        registerVo.setMail("member2@example.com");
        registerVo.setCode("2468");
        return registerVo;
    }
}
