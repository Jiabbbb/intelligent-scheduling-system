package com.dam;

import com.dam.controller.LoginController;
import com.dam.dao.UserDao;
import com.dam.service.UserService;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringRunner;

import static org.junit.Assert.assertNotNull;

/**
 * 系统管理服务的 Spring 容器启动测试。
 *
 * <p>调用逻辑：JUnit -> SpringRunner -> 启动 SystemServerApplication 测试容器
 * -> 加载 IsolatedContainerTestConfig 替换 Redis/MQ 等外部依赖
 * -> 注入核心 Bean -> 断言这些 Bean 不为空。</p>
 *
 * <p>这个类不验证具体接口返回值，只验证应用上下文能否装配成功。
 * 如果这里失败，通常说明 Spring 配置、Bean 扫描、依赖注入或测试环境配置存在基础问题。</p>
 */
@RunWith(SpringRunner.class)
@SpringBootTest(
        classes = {SystemServerApplication.class, IsolatedContainerTestConfig.class},
        webEnvironment = SpringBootTest.WebEnvironment.MOCK
)
@ActiveProfiles("test")
public class SystemServerApplicationContextTest {

    // Spring 应用上下文。能注入它，说明测试容器已经启动。
    @Autowired
    private ApplicationContext applicationContext;

    // 登录 Controller 是系统服务最核心入口之一，用来验证 Web 层 Bean 已被扫描。
    @Autowired
    private LoginController loginController;

    // UserService 用来验证 Service 层 Bean 能被装配。
    @Autowired
    private UserService userService;

    // UserDao 用来验证 Mapper/DAO 层 Bean 能被装配。
    @Autowired
    private UserDao userDao;

    @Test
    public void contextLoadsWithCoreSystemBeans() {
        // 这里只做非空断言，不调用业务方法；它属于“容器能否启动”的冒烟测试。
        assertNotNull(applicationContext);
        assertNotNull(loginController);
        assertNotNull(userService);
        assertNotNull(userDao);
    }
}
