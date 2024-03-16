package com.dam.utils;

import com.alibaba.fastjson.JSON;
import com.dam.configuration.IpFlowControlConfiguration;
import com.dam.constant.RedisConstant;
import com.dam.model.enums.ResultCodeEnum;
import com.dam.model.result.R;
import com.google.common.collect.Lists;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;

import javax.servlet.http.HttpServletResponse;
import java.io.PrintWriter;

/**
 * IP限流工具类
 *
 * @Author dam
 * @create 2024/3/15 20:41
 */
@Slf4j
public class FlowLimitUtil {
    private static final String IP_FLOW_CONTROL_LUA_SCRIPT_PATH = "lua/ip_flow_control.lua";
    private static DefaultRedisScript<Long> redisScript;

    /**
     * 单例模式，获取RedisScript实例
     *
     * @return
     */
    public static DefaultRedisScript<Long> getRedisScriptInstance() {
        if (redisScript == null) {
            synchronized (FlowLimitUtil.class) {
                redisScript = new DefaultRedisScript<>();
                // 首先获取Redis的lua脚本
                redisScript.setScriptSource(new ResourceScriptSource(new ClassPathResource(IP_FLOW_CONTROL_LUA_SCRIPT_PATH)));
                // 设置脚本返回值的类型
                redisScript.setResultType(Long.class);
            }
        }
        return redisScript;
    }

    @SneakyThrows
    public static boolean ipFlowLimit(String ipAddr, HttpServletResponse response, StringRedisTemplate stringRedisTemplate,
                                      IpFlowControlConfiguration ipFlowControlConfiguration, String topic) {
        // 传递组装参数，访问login和has-username这两个接口的时候，用户还没有登录，这个时候没有username，所以传递一个other
        Long result = null;
        try {
            // 执行lua脚本，调用方法传入两个参数，之所以要使用Lists.newArrayList()，是因为Lua脚本中需要一个List参数，而且第二个参数需要是String类型
            result = stringRedisTemplate.execute(getRedisScriptInstance(),
                    Lists.newArrayList(RedisConstant.IP_FLOW_CONTROL + RedisConstant.SEPARATE + topic + RedisConstant.SEPARATE + ipAddr),
                    ipFlowControlConfiguration.getTimeWindow());
        } catch (Throwable ex) {
            log.error("执行用户请求流量限制LUA脚本出错", ex);
            // 这里抛异常，全局拦截器是拿不到的，因此需要使用returnJson方法
            returnJson(response, JSON.toJSONString(R.error(ResultCodeEnum.FAIL.getCode(), "执行用户请求流量限制LUA脚本出错")));
        }
        if (result == null || result > ipFlowControlConfiguration.getMaxAccessCount()) {
            // --if-- 请求数量超出上限，报错
            returnJson(response, JSON.toJSONString(R.error(ResultCodeEnum.FAIL.getCode(), "请求太频繁，请稍后尝试")));
        }
        return true;
    }

    @SneakyThrows
    public static boolean ipFlowLimit(String ipAddr, HttpServletResponse response, StringRedisTemplate stringRedisTemplate,
                                      String timeWindow, Long maxAccessCount, String topic) {
        // 传递组装参数，访问login和has-username这两个接口的时候，用户还没有登录，这个时候没有username，所以传递一个other
        Long result = null;
        try {
            // 执行lua脚本，调用方法传入两个参数，之所以要使用Lists.newArrayList()，是因为Lua脚本中需要一个List参数，而且第二个参数需要是String类型
            result = stringRedisTemplate.execute(getRedisScriptInstance(),
                    Lists.newArrayList(RedisConstant.IP_FLOW_CONTROL + RedisConstant.SEPARATE + topic + RedisConstant.SEPARATE + ipAddr),
                    timeWindow);
        } catch (Throwable ex) {
            log.error("执行用户请求流量限制LUA脚本出错", ex);
            // 这里抛异常，全局拦截器是拿不到的，因此需要使用returnJson方法
            returnJson(response, JSON.toJSONString(R.error(ResultCodeEnum.FAIL.getCode(), "执行用户请求流量限制LUA脚本出错")));
        }
        if (result == null || result > maxAccessCount) {
            // --if-- 请求数量超出上限，报错
            returnJson(response, JSON.toJSONString(R.error(ResultCodeEnum.FAIL.getCode(), "请求太频繁，请稍后尝试")));
        }
        return true;
    }

    private static void returnJson(HttpServletResponse response, String json) throws Exception {
        response.setCharacterEncoding("UTF-8");
        response.setContentType("text/html; charset=utf-8");
        try (PrintWriter writer = response.getWriter()) {
            writer.print(json);
        }
    }

}
