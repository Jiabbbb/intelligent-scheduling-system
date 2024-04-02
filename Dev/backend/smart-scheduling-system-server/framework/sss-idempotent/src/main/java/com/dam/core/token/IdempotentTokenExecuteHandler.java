package com.dam.core.token;

import cn.hutool.core.util.StrUtil;
import com.dam.config.IdempotentProperties;
import com.dam.core.aop.AbstractIdempotentExecuteHandler;
import com.dam.core.aop.IdempotentParam;
import com.dam.exception.SSSException;
import com.dam.model.enums.ResultCodeEnum;
import com.google.common.base.Strings;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.util.Optional;
import java.util.UUID;

/**
 * 基于 Token 验证请求幂等性, 通常应用于 RestAPI 方法
 */
@RequiredArgsConstructor
public final class IdempotentTokenExecuteHandler extends AbstractIdempotentExecuteHandler implements IdempotentTokenService {

    private final StringRedisTemplate redisTemplate;
    private final IdempotentProperties idempotentProperties;

    /**
     * 发送正式请求的时候，请求头或者请求参数的token名称
     */
    private static final String TOKEN_KEY = "idempotentToken";

    /**
     * 给定两个参数的默认值，如果配置文件里面没有写明，则使用默认值
     */
    private static final String TOKEN_PREFIX_KEY = "sss:idempotent:token:";
    private static final long TOKEN_EXPIRED_TIME = 6000;

    @Override
    protected IdempotentParam buildParam(ProceedingJoinPoint joinPoint) {
        return new IdempotentParam();
    }

    @Override
    public String createToken() {
        String token = Optional.ofNullable(Strings.emptyToNull(idempotentProperties.getPrefix())).orElse(TOKEN_PREFIX_KEY) + UUID.randomUUID();
        redisTemplate.opsForValue().set(token, "", Optional.ofNullable(idempotentProperties.getTimeout()).orElse(TOKEN_EXPIRED_TIME));
        return token;
    }

    /**
     * 为了防止重复操作，客户端在第一次调用业务请求之前会发送一个获取 Token 的请求(请求IdempotentTokenController的接口)。
     * 服务端会生成一个全局唯一的 ID 作为 Token，并将其保存在 Redis 中，同时将该 ID 返回给客户端（即上面的createToken方法）。
     * 在客户端进行第二次业务请求时，必须携带这个 Token。
     * 服务端会验证这个 Token，如果验证成功，则执行业务逻辑并从 Redis 中删除该 Token。
     * 如果验证失败，说明 Redis 中已经没有对应的 Token，表示重复操作，服务端会直接返回指定的结果给客户端
     *
     * @param wrapper 幂等参数包装器
     */
    @Override
    public void handler(IdempotentParam wrapper) {
        HttpServletRequest request = ((ServletRequestAttributes) (RequestContextHolder.currentRequestAttributes())).getRequest();
        // 从请求头或者请求参数中获取token对应的值
        String token = request.getHeader(TOKEN_KEY);
        if (StrUtil.isBlank(token)) {
            token = request.getParameter(TOKEN_KEY);
            if (StrUtil.isBlank(token)) {
                throw new SSSException(ResultCodeEnum.IDEMPOTENT_TOKEN_NULL_ERROR);
            }
        }
        // 服务端会验证这个 Token，如果验证成功，则执行业务逻辑并从 Redis 中删除该 Token
        Boolean tokenDelFlag = redisTemplate.delete(token);
        if (!tokenDelFlag) {
            // 删除失败，说明token对应的请求已经被执行过了，不能再执行了
            String errMsg = StrUtil.isNotBlank(wrapper.getIdempotent().message())
                    ? wrapper.getIdempotent().message()
                    : ResultCodeEnum.IDEMPOTENT_TOKEN_DELETE_ERROR.getMessage();
            throw new SSSException(ResultCodeEnum.IDEMPOTENT_TOKEN_DELETE_ERROR.getCode(), errMsg);
        }
    }
}
