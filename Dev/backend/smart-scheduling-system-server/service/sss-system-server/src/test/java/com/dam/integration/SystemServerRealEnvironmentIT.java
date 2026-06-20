package com.dam.integration;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.dam.SystemServerApplication;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.web.client.RestTemplate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * 测试说明：真实环境集成测试，验证 HTTP、数据库和中间件等外部依赖能否协同工作。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(
        classes = SystemServerApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles("real-it")
@Sql(scripts = {"/db/system-schema.sql", "/db/system-data.sql"})
public class SystemServerRealEnvironmentIT {

    private static final String REAL_IT_QUEUE = "sss.real.it.system.queue";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private AmqpAdmin amqpAdmin;

    @Autowired
    private Environment environment;

    @Test
    public void userQueryUsesRealHttpSpringMySqlRedisAndNacos() {
        Integer userCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user WHERE store_id = 10 AND is_deleted = 0",
                Integer.class
        );
        assertEquals(Integer.valueOf(2), userCount);

        ResponseEntity<String> response = restTemplate.getForEntity(
                "/system/user/listUserEntityByStoreId?storeId=10",
                String.class
        );
        assertTrue(response.getStatusCode().is2xxSuccessful());

        JSONObject body = JSON.parseObject(response.getBody());
        assertEquals(Integer.valueOf(200), body.getInteger("code"));
        assertEquals(2, body.getJSONArray("userList").size());
        assertEquals("member2", body.getJSONArray("userList").getJSONObject(0).getString("username"));

        stringRedisTemplate.opsForValue().set("sss:real-it:system", "redis-ok");
        assertEquals("redis-ok", stringRedisTemplate.opsForValue().get("sss:real-it:system"));

        assertNacosMetricsEndpointAvailable();
    }

    @Test
    public void rabbitMqCanDeclareSendAndReceiveRealMessage() {
        amqpAdmin.declareQueue(new Queue(REAL_IT_QUEUE, false, false, true));

        rabbitTemplate.convertAndSend(REAL_IT_QUEUE, "rabbit-ok");
        Object message = rabbitTemplate.receiveAndConvert(REAL_IT_QUEUE, 5000);

        assertEquals("rabbit-ok", message);
    }

    @Test
    public void userQueryReturnsEmptyListWhenStoreHasNoUsers() {
        ResponseEntity<String> response = restTemplate.getForEntity(
                "/system/user/listUserEntityByStoreId?storeId=999",
                String.class
        );

        JSONObject body = JSON.parseObject(response.getBody());
        assertEquals(Integer.valueOf(200), body.getInteger("code"));
        assertEquals(0, body.getJSONArray("userList").size());
    }

    private void assertNacosMetricsEndpointAvailable() {
        String nacosAddress = environment.getProperty("spring.cloud.nacos.discovery.server-addr", "127.0.0.1:8848");
        ResponseEntity<String> response = new RestTemplate().getForEntity(
                "http://" + nacosAddress + "/nacos/v1/ns/operator/metrics",
                String.class
        );
        assertTrue(response.getStatusCode().is2xxSuccessful());
        assertTrue(response.getBody() != null && response.getBody().contains("serviceCount"));
    }
}
