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

public class SystemControllerContractTest {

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
        assertEquals(12, CONTROLLERS.size());
        assertEquals(78, countPublicEndpointMethods(CONTROLLERS));

        for (Class<?> controller : CONTROLLERS) {
            assertTrue(controller.getName(), isSpringMvcController(controller));
            List<Method> endpointMethods = publicDeclaredMethods(controller);
            assertFalse(controller.getName(), endpointMethods.isEmpty());
            for (Method method : endpointMethods) {
                assertTrue(method.toGenericString(), hasRequestMapping(method));
            }
        }
    }

    private static int countPublicEndpointMethods(List<Class<?>> controllers) {
        return controllers.stream().mapToInt(controller -> publicDeclaredMethods(controller).size()).sum();
    }

    private static List<Method> publicDeclaredMethods(Class<?> type) {
        return Arrays.stream(type.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .filter(method -> !Modifier.isStatic(method.getModifiers()))
                .filter(method -> !method.isSynthetic())
                .filter(method -> !method.isBridge())
                .collect(Collectors.toList());
    }

    private static boolean isSpringMvcController(Class<?> type) {
        return type.isAnnotationPresent(RestController.class) || type.isAnnotationPresent(Controller.class);
    }

    private static boolean hasRequestMapping(Method method) {
        return method.isAnnotationPresent(RequestMapping.class)
                || method.isAnnotationPresent(GetMapping.class)
                || method.isAnnotationPresent(PostMapping.class)
                || method.isAnnotationPresent(PutMapping.class)
                || method.isAnnotationPresent(DeleteMapping.class)
                || method.isAnnotationPresent(PatchMapping.class);
    }
}
