package com.dam.dao;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.dam.model.entity.system.LoginLogEntity;
import com.dam.model.entity.system.MenuEntity;
import com.dam.model.entity.system.OperationLogEntity;
import com.dam.model.entity.system.RoleEntity;
import com.dam.model.entity.system.RoleMenuEntity;
import com.dam.model.entity.system.UserEntity;
import com.dam.model.entity.system.UserRoleEntity;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.junit4.SpringRunner;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * 测试说明：Mapper/DAO 测试，验证 SQL、实体字段和测试数据是否匹配。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(classes = UserDaoMapperTest.DaoTestApplication.class)
@ActiveProfiles("test")
@Sql(scripts = {"/db/system-schema.sql", "/db/system-data.sql"})
public class UserDaoMapperTest {

    @Autowired
    private UserDao userDao;

    @Autowired
    private RoleDao roleDao;

    @Autowired
    private MenuDao menuDao;

    @Autowired
    private UserRoleDao userRoleDao;

    @Autowired
    private RoleMenuDao roleMenuDao;

    @Autowired
    private LoginLogDao loginLogDao;

    @Autowired
    private OperationLogDao operationLogDao;

    @Test
    public void selectByIdShouldReadSeededUserFromRealTable() {
        UserEntity user = userDao.selectById(1001L);

        assertNotNull(user);
        assertEquals("member2", user.getUsername());
        assertEquals("member2@example.com", user.getMail());
    }

    @Test
    public void insertAndSelectShouldUseMybatisPlusSql() {
        UserEntity user = new UserEntity();
        user.setId(1999L);
        user.setName("Created User");
        user.setUsername("created_member");
        user.setPassword("pwd");
        user.setMail("created@example.com");
        user.setEnterpriseId(1L);
        user.setStoreId(10L);
        user.setType(10);
        user.setStatus(0);

        assertEquals(1, userDao.insert(user));

        UserEntity selected = userDao.selectOne(new QueryWrapper<UserEntity>().eq("username", "created_member"));
        assertNotNull(selected);
        assertEquals(Long.valueOf(1999L), selected.getId());
    }

    @Test
    public void listAllMailByUserIdListShouldExecuteXmlSql() {
        List<String> mailList = userDao.listAllMailByUserIdList(Arrays.asList(1001L, 1002L));

        assertEquals(2, mailList.size());
        assertTrue(mailList.contains("member2@example.com"));
        assertTrue(mailList.contains("assigned@example.com"));
    }

    @Test
    public void getUserListWithoutPositionShouldFilterAssignedUsers() {
        List<UserEntity> users = userDao.getUserListWithoutPosition(10L);
        List<String> usernames = users.stream().map(UserEntity::getUsername).collect(Collectors.toList());

        assertEquals(1, users.size());
        assertTrue(usernames.contains("member2"));
    }

    @Test
    public void roleMenuAndUserRoleMappersShouldReadSeededPermissionRelations() {
        // 角色权限链路不使用 Mock，直接验证 role/menu/user_role/role_menu 四张表的真实映射。
        RoleEntity role = roleDao.selectById(1L);
        MenuEntity menu = menuDao.selectById(202L);
        List<UserRoleEntity> userRoles = userRoleDao.selectList(new QueryWrapper<UserRoleEntity>().eq("user_id", 1004L));
        List<RoleMenuEntity> roleMenus = roleMenuDao.selectList(new QueryWrapper<RoleMenuEntity>().eq("role_id", 1L));

        assertNotNull(role);
        assertEquals("System Role", role.getName());
        assertNotNull(menu);
        assertEquals("Role List Button", menu.getName());
        assertEquals("bnt.role.list", menu.getPerms());
        assertEquals(1, userRoles.size());
        assertEquals(Long.valueOf(1L), userRoles.get(0).getRoleId());
        assertEquals(3, roleMenus.size());
        assertTrue(roleMenus.stream().map(RoleMenuEntity::getMenuId).collect(Collectors.toSet()).contains(202L));
    }

    @Test
    public void loginAndOperationLogMappersShouldReadAuditRows() {
        // 日志审计链路直接验证真实日志表字段，保证后续日志查询集成有可用数据基础。
        LoginLogEntity loginLog = loginLogDao.selectById(500L);
        OperationLogEntity operationLog = operationLogDao.selectById(600L);

        assertNotNull(loginLog);
        assertEquals("member2", loginLog.getUsername());
        assertEquals("login success", loginLog.getMsg());
        assertEquals(Long.valueOf(10L), loginLog.getStoreId());

        assertNotNull(operationLog);
        assertEquals("User Management", operationLog.getTitle());
        assertEquals("admin", operationLog.getOperName());
        assertEquals("/system/user/save", operationLog.getOperUrl());
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration(excludeName = {
            "org.redisson.spring.starter.RedissonAutoConfiguration",
            "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration",
            "org.springframework.boot.autoconfigure.data.redis.RedisRepositoriesAutoConfiguration",
            "org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration"
    })
    @MapperScan("com.dam.dao")
    static class DaoTestApplication {
    }
}
