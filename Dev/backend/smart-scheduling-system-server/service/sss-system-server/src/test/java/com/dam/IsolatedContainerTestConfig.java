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
 * 测试专用配置：把 Redis、RabbitMQ、Redisson 这些外部中间件依赖替换成 Mock。
 *
 * <p>系统管理服务启动时会依赖缓存、消息队列和布隆过滤器。
 * 这些组件不是当前容器测试和 Web 集成测试的重点，所以这里提供假的 Bean，
 * 让 Spring 容器能正常启动，同时避免测试必须真的连接 Redis、RabbitMQ 或 Redisson。</p>
 */
@TestConfiguration
public class IsolatedContainerTestConfig {

    /**
     * 替代真实 StringRedisTemplate。
     * 登录、权限缓存等代码可以正常注入它，但不会访问真实 Redis。
     */
    @Bean
    public StringRedisTemplate stringRedisTemplate() {
        return mock(StringRedisTemplate.class);
    }

    /**
     * 替代通用 RedisTemplate。
     * @Primary 表示如果容器里有多个 RedisTemplate，优先使用这个测试 Mock。
     */
    @Bean
    @Primary
    @SuppressWarnings("unchecked")
    public RedisTemplate<String, String> redisTemplate() {
        return mock(RedisTemplate.class);
    }

    /**
     * 替代 RabbitTemplate，避免测试发送真实 MQ 消息。
     */
    @Bean
    @Primary
    public RabbitTemplate rabbitTemplate() {
        return mock(RabbitTemplate.class);
    }

    /**
     * 替代 RedissonClient，并模拟布隆过滤器的常用行为。
     *
     * <p>用户注册相关代码会调用 Redisson 的 BloomFilter。
     * 这里让 tryInit 返回 true、contains 返回 true，保证测试容器启动和相关调用不会因为
     * Redisson 未连接真实服务而失败。</p>
     */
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
