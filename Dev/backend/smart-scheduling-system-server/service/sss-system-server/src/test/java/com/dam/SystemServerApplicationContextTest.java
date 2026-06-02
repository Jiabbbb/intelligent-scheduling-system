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

@RunWith(SpringRunner.class)
@SpringBootTest(
        classes = {SystemServerApplication.class, IsolatedContainerTestConfig.class},
        webEnvironment = SpringBootTest.WebEnvironment.MOCK
)
@ActiveProfiles("test")
public class SystemServerApplicationContextTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private LoginController loginController;

    @Autowired
    private UserService userService;

    @Autowired
    private UserDao userDao;

    @Test
    public void contextLoadsWithCoreSystemBeans() {
        assertNotNull(applicationContext);
        assertNotNull(loginController);
        assertNotNull(userService);
        assertNotNull(userDao);
    }
}
