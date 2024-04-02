package com.dam.core.spel.restful;

import com.dam.annotation.Idempotent;
import com.dam.core.aop.AbstractIdempotentExecuteHandler;
import com.dam.core.aop.IdempotentAspect;
import com.dam.core.IdempotentContext;
import com.dam.core.aop.IdempotentParam;
import com.dam.core.spel.IdempotentSpELService;
import com.dam.exception.SSSException;
import com.dam.model.enums.ResultCodeEnum;
import com.dam.toolkit.SpELUtil;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;

/**
 * 基于 SpEL 方法验证请求幂等性，适用于 RestAPI(Restful) 场景
 * 基于分布式锁实现
 */
@RequiredArgsConstructor
public final class IdempotentSpELByRestAPIExecuteHandler extends AbstractIdempotentExecuteHandler implements IdempotentSpELService {

    private final RedissonClient redissonClient;

    private final static String LOCK = "sss:lock:spEL:restAPI";

    @SneakyThrows
    @Override
    protected IdempotentParam buildParam(ProceedingJoinPoint joinPoint) {
        Idempotent idempotent = IdempotentAspect.getIdempotent(joinPoint);
        String key = (String) SpELUtil.parseKey(idempotent.key(), ((MethodSignature) joinPoint.getSignature()).getMethod(), joinPoint.getArgs());
        return IdempotentParam.builder().lockKey(key).joinPoint(joinPoint).build();
    }

    /**
     * 幂等性逻辑处理，如果相同的方法和参数有线程在执行，获取分布式锁失败，抛出异常
     *
     * @param wrapper 幂等参数包装器
     */
    @Override
    public void handler(IdempotentParam wrapper) {
        System.out.println("wrapper.getLockKey():" + wrapper.getLockKey());
        String uniqueKey = wrapper.getIdempotent().uniqueKeyPrefix() + wrapper.getLockKey();
        RLock lock = redissonClient.getLock(uniqueKey);
        if (!lock.tryLock()) {
            System.out.println("wrapper.getIdempotent().message():" + wrapper.getIdempotent().message());
            throw new SSSException(ResultCodeEnum.FAIL.getCode(), wrapper.getIdempotent().message());
        }
        // 上下文用来传递分布式锁，便于请求处理完成之后进行解锁
        IdempotentContext.put(LOCK, lock);
    }

    /**
     * 后处理，对分布式锁进行解锁
     */
    @Override
    public void postProcessing() {
        RLock lock = null;
        try {
            lock = (RLock) IdempotentContext.getKey(LOCK);
        } finally {
            if (lock != null) {
                lock.unlock();
            }
        }
    }

    /**
     * 请求的方法执行过程中发生了异常，也对分布式锁进行解锁
     */
    @Override
    public void exceptionProcessing() {
        RLock lock = null;
        try {
            lock = (RLock) IdempotentContext.getKey(LOCK);
        } finally {
            if (lock != null) {
                lock.unlock();
            }
        }
    }
}
