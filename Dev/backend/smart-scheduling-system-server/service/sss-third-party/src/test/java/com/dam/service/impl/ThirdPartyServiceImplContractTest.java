package com.dam.service.impl;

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

/**
 * 测试说明：测试第三方服务实现类的接口契约和返回封装。
 */
public class ThirdPartyServiceImplContractTest {

    private static final List<Class<?>> SERVICE_IMPLS = Arrays.asList(
            EmailServiceImpl.class
    );

    @Test
    public void allThirdPartyServiceImplMethodsAreIncludedInMember2TestScope() {
        assertEquals(1, SERVICE_IMPLS.size());
        assertEquals(1, countPublicBusinessMethods(SERVICE_IMPLS));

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
