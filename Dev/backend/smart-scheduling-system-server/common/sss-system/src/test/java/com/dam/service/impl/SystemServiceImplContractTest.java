package com.dam.service.impl;

import com.dam.service.impl.security.RecordLoginLogServiceImpl;
import com.dam.service.impl.security.UserDetailsServiceImpl;
import org.junit.Test;
import org.springframework.stereotype.Service;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SystemServiceImplContractTest {

    private static final List<Class<?>> SERVICE_IMPLS = Arrays.asList(
            LoginLogServiceImpl.class,
            LoginServiceImpl.class,
            MenuServiceImpl.class,
            OperationLogServiceImpl.class,
            RoleMenuServiceImpl.class,
            RoleServiceImpl.class,
            RecordLoginLogServiceImpl.class,
            UserDetailsServiceImpl.class,
            SystemStatisticsServiceImpl.class,
            UserRoleServiceImpl.class,
            UserServiceImpl.class
    );

    @Test
    public void allSystemServiceImplMethodsAreIncludedInMember2TestScope() {
        assertEquals(11, SERVICE_IMPLS.size());
        assertEquals(42, countPublicBusinessMethods(SERVICE_IMPLS));

        for (Class<?> serviceImpl : SERVICE_IMPLS) {
            assertTrue(serviceImpl.getName(), serviceImpl.isAnnotationPresent(Service.class));
            List<Method> methods = publicDeclaredMethods(serviceImpl);
            assertFalse(serviceImpl.getName(), methods.isEmpty());
            for (Method method : methods) {
                assertFalse(method.toGenericString(), method.isSynthetic());
                assertFalse(method.toGenericString(), method.isBridge());
            }
        }
    }

    private static int countPublicBusinessMethods(List<Class<?>> serviceImpls) {
        return serviceImpls.stream().mapToInt(serviceImpl -> publicDeclaredMethods(serviceImpl).size()).sum();
    }

    private static List<Method> publicDeclaredMethods(Class<?> type) {
        return Arrays.stream(type.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .filter(method -> !method.isSynthetic())
                .filter(method -> !method.isBridge())
                .collect(Collectors.toList());
    }
}
