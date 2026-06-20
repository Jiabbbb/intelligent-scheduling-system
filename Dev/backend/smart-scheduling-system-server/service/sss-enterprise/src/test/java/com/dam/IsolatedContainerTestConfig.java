package com.dam;

import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 测试说明：企业门店相关测试，覆盖企业、门店、岗位、节假日和消息等基础资料能力。
 */
@TestConfiguration
public class IsolatedContainerTestConfig {

    @Bean
    public StringRedisTemplate stringRedisTemplate() {
        return mock(StringRedisTemplate.class);
    }

    @Bean
    @Primary
    @SuppressWarnings("unchecked")
    public RedisTemplate<String, String> redisTemplate() {
        return mock(RedisTemplate.class);
    }

    @Bean
    @Primary
    public RabbitTemplate rabbitTemplate() {
        return mock(RabbitTemplate.class);
    }

    @Bean
    @Primary
    @SuppressWarnings({"rawtypes", "unchecked"})
    public RedissonClient redissonClient() {
        RedissonClient redissonClient = mock(RedissonClient.class);
        RBloomFilter bloomFilter = mock(RBloomFilter.class);
        when(bloomFilter.tryInit(anyLong(), anyDouble())).thenReturn(true);
        when(bloomFilter.contains(anyString())).thenReturn(true);
        when(redissonClient.getBloomFilter(anyString())).thenReturn(bloomFilter);
        return redissonClient;
    }
}
