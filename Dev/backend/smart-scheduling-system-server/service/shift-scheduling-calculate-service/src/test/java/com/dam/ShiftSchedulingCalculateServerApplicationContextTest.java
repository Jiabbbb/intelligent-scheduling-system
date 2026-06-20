package com.dam;

import com.dam.controller.ShiftSchedulingAlgorithmController;
import com.dam.controller.SchedulingTaskController;
import com.dam.dao.SchedulingTaskDao;
import com.dam.service.ShiftSchedulingAlgorithmService;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.web.socket.server.standard.ServerEndpointExporter;

import static org.junit.Assert.assertNotNull;

/**
 * 测试说明：验证 Spring Boot 测试容器能否启动，重点看核心 Bean 是否能被正确装配。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(
        classes = {ShiftSchedulingCalculateServerApplication.class, IsolatedContainerTestConfig.class},
        webEnvironment = SpringBootTest.WebEnvironment.MOCK
)
@ActiveProfiles("test")
public class ShiftSchedulingCalculateServerApplicationContextTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private SchedulingTaskController schedulingTaskController;

    @Autowired
    private ShiftSchedulingAlgorithmController shiftSchedulingAlgorithmController;

    @Autowired
    private ShiftSchedulingAlgorithmService shiftSchedulingAlgorithmService;

    @Autowired
    private SchedulingTaskDao schedulingTaskDao;

    @MockBean
    private ServerEndpointExporter serverEndpointExporter;

    @Test
    public void contextLoadsWithCoreShiftSchedulingBeans() {
        assertNotNull(applicationContext);
        assertNotNull(schedulingTaskController);
        assertNotNull(shiftSchedulingAlgorithmController);
        assertNotNull(shiftSchedulingAlgorithmService);
        assertNotNull(schedulingTaskDao);
    }
}
