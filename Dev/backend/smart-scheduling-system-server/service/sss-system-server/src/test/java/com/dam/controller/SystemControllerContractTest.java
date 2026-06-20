package com.dam.controller;

import com.dam.controller.monitor.CacheController;
import com.dam.controller.monitor.ServerController;
import com.dam.core.handler.token.IdempotentTokenController;
import org.junit.Test;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 系统管理 Controller 的接口映射契约测试。
 *
 * <p>这个测试不发 HTTP 请求，也不启动 Spring 容器，而是用 Java 反射扫描 Controller 类。
 * 它检查两件事：第一，这些类必须是 Spring MVC Controller；第二，public 接口方法必须带
 * RequestMapping/GetMapping/PostMapping 等映射注解。</p>
 *
 * <p>它的价值是防止有人新增 public 接口方法却忘记写路由注解，导致方法在代码里存在、
 * 但前端或接口调用方无法访问。</p>
 */
public class SystemControllerContractTest {

    // 本系统管理服务需要纳入契约检查的 Controller 清单。
    private static final List<Class<?>> CONTROLLERS = Arrays.asList(
            LoginController.class,
            LoginLogController.class,
            MenuController.class,
            CacheController.class,
            ServerController.class,
            OperationLogController.class,
            RoleController.class,
            RoleMenuController.class,
            SystemStatisticsController.class,
            UserController.class,
            UserRoleController.class,
            IdempotentTokenController.class
    );

    @Test
    public void allSystemControllerMethodsAreMappedEndpoints() {
        // 固定数量断言相当于“变更提醒”：如果 Controller 数量或 public 接口数变化，需要同步审查测试。
        assertEquals(12, CONTROLLERS.size());
        assertEquals(78, countPublicEndpointMethods(CONTROLLERS));

        for (Class<?> controller : CONTROLLERS) {
            // 每个类必须是 @RestController 或 @Controller，否则 Spring MVC 不会把它当接口类处理。
            assertTrue(controller.getName(), isSpringMvcController(controller));
            List<Method> endpointMethods = publicDeclaredMethods(controller);
            assertFalse(controller.getName(), endpointMethods.isEmpty());
            for (Method method : endpointMethods) {
                // 每个 public 接口方法都必须声明路由映射。
                assertTrue(method.toGenericString(), hasRequestMapping(method));
            }
        }
    }

    // 汇总所有 Controller 中需要暴露为接口的 public 方法数量。
    private static int countPublicEndpointMethods(List<Class<?>> controllers) {
        return controllers.stream().mapToInt(controller -> publicDeclaredMethods(controller).size()).sum();
    }

    // 只统计当前类直接声明的 public 实例方法，过滤掉 static、synthetic、bridge 等编译器生成方法。
    private static List<Method> publicDeclaredMethods(Class<?> type) {
        return Arrays.stream(type.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .filter(method -> !Modifier.isStatic(method.getModifiers()))
                .filter(method -> !method.isSynthetic())
                .filter(method -> !method.isBridge())
                .collect(Collectors.toList());
    }

    // 判断类本身是否是 Spring MVC Controller。
    private static boolean isSpringMvcController(Class<?> type) {
        return type.isAnnotationPresent(RestController.class) || type.isAnnotationPresent(Controller.class);
    }

    // 判断方法是否声明了任一种 Spring MVC 路由注解。
    private static boolean hasRequestMapping(Method method) {
        return method.isAnnotationPresent(RequestMapping.class)
                || method.isAnnotationPresent(GetMapping.class)
                || method.isAnnotationPresent(PostMapping.class)
                || method.isAnnotationPresent(PutMapping.class)
                || method.isAnnotationPresent(DeleteMapping.class)
                || method.isAnnotationPresent(PatchMapping.class);
    }
}
