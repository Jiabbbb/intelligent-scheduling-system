package com.dam.service.impl;

import com.dam.model.entity.system.UserEntity;
import com.dam.service.UserService;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.redisson.api.RBloomFilter;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Arrays;
import java.util.Collection;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RunWith(Parameterized.class)
public class LoginServiceMockParameterizedTest {

    private static final String USERNAME = "member2";

    private final String caseName;
    private final boolean bloomHit;
    private final boolean databaseHasUser;
    private final boolean expectedExists;
    private final boolean shouldQueryDatabase;

    private UserService userService;
    private RBloomFilter<String> bloomFilter;
    private LoginServiceImpl loginService;

    public LoginServiceMockParameterizedTest(String caseName,
                                             boolean bloomHit,
                                             boolean databaseHasUser,
                                             boolean expectedExists,
                                             boolean shouldQueryDatabase) {
        this.caseName = caseName;
        this.bloomHit = bloomHit;
        this.databaseHasUser = databaseHasUser;
        this.expectedExists = expectedExists;
        this.shouldQueryDatabase = shouldQueryDatabase;
    }

    @Parameterized.Parameters(name = "{index}: {0}")
    public static Collection<Object[]> data() {
        return Arrays.asList(new Object[][]{
                {"bloom miss should return false without database query", false, false, false, false},
                {"bloom hit and database hit should return true", true, true, true, true},
                {"bloom hit but database miss should return false", true, false, false, true}
        });
    }

    @Before
    public void setUp() {
        userService = mock(UserService.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        bloomFilter = mock(RBloomFilter.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        loginService = new LoginServiceImpl(userService, redisTemplate, bloomFilter);
    }

    @Test
    public void isUserNameExitShouldMatchBloomAndDatabaseCombination() {
        when(bloomFilter.contains(USERNAME)).thenReturn(bloomHit);
        if (databaseHasUser) {
            UserEntity user = new UserEntity();
            user.setUsername(USERNAME);
            when(userService.getUserInfoByUsername(USERNAME)).thenReturn(user);
        } else if (shouldQueryDatabase) {
            when(userService.getUserInfoByUsername(USERNAME)).thenReturn(null);
        }

        assertEquals(expectedExists, loginService.isUserNameExit(USERNAME));

        if (shouldQueryDatabase) {
            verify(userService).getUserInfoByUsername(USERNAME);
        } else {
            verify(userService, never()).getUserInfoByUsername(USERNAME);
        }
    }

    @Override
    public String toString() {
        return caseName;
    }
}
