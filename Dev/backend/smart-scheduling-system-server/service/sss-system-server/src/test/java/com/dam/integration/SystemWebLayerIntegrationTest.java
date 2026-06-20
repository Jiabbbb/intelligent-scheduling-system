package com.dam.integration;

import com.dam.IsolatedContainerTestConfig;
import com.dam.SystemServerApplication;
import com.dam.feign.EnterpriseFeignService;
import com.dam.model.entity.enterprise.EnterpriseEntity;
import com.dam.model.entity.enterprise.StoreEntity;
import com.dam.model.result.R;
import com.dam.utils.JwtUtil;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

/**
 * 测试说明：集成测试，验证 Controller、Service、Mapper 或外部组件组合后是否仍能按预期工作。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(
        classes = {SystemServerApplication.class, IsolatedContainerTestConfig.class},
        webEnvironment = SpringBootTest.WebEnvironment.MOCK
)
@ActiveProfiles("test")
@Sql(scripts = {"/db/system-schema.sql", "/db/system-data.sql"})
public class SystemWebLayerIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @MockBean
    private EnterpriseFeignService enterpriseFeignService;

    private MockMvc mockMvc;

    @Before
    public void setUp() {
        mockMvc = webAppContextSetup(webApplicationContext).build();
        stubEnterpriseAndStoreNameLookup();
        SecurityContextHolder.clearContext();
    }

    @Test
    public void loginControllerUsesRealServiceAndMapperWhenCheckingUsername() throws Exception {
        mockMvc.perform(get("/system/login/usernameCheck/member2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.isExist").value(true));

        mockMvc.perform(get("/system/login/usernameCheck/not_exists_user"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.isExist").value(false));
    }

    @Test
    public void userControllerReturnsStoreUsersFromH2Database() throws Exception {
        mockMvc.perform(get("/system/user/listUserEntityByStoreId")
                        .param("storeId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.userList.length()").value(2))
                .andExpect(jsonPath("$.userList[0].username").value("member2"))
                .andExpect(jsonPath("$.userList[1].username").value("assigned"));
    }

    @Test
    public void userControllerBuildsUserMapFromRequestBodyAndRealMapper() throws Exception {
        mockMvc.perform(post("/system/user/getUserMapByIdList")
                        .contentType("application/json")
                        .content("[1001,1002,9999]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.idAndUserEntityMap['1001'].mail").value("member2@example.com"))
                .andExpect(jsonPath("$.idAndUserEntityMap['1002'].username").value("assigned"))
                .andExpect(jsonPath("$.idAndUserEntityMap['9999']").doesNotExist());
    }

    @Test
    public void roleControllerListsEnterpriseRolesWithRealServiceAndMapper() throws Exception {
        authenticateWith("bnt.role.list");
        String token = JwtUtil.createToken(1004L, "enterprise_manager", 1L, null, 1);

        mockMvc.perform(get("/system/role/list")
                        .header("token", token)
                        .param("page", "1")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.page.list.length()").value(2))
                .andExpect(jsonPath("$.page.list[0].name").value("Enterprise Role"))
                .andExpect(jsonPath("$.page.list[1].name").value("Store Role"));
    }

    @Test
    public void roleAndMenuAssignmentControllersReadRealRelationTables() throws Exception {
        String enterpriseManagerToken = JwtUtil.createToken(1004L, "enterprise_manager", 1L, null, 1);
        String systemAdminToken = JwtUtil.createToken(1L, "admin", 1L, null, 0);

        mockMvc.perform(get("/system/role/toAssign/1002")
                        .header("token", enterpriseManagerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.allRoles.length()").value(1))
                .andExpect(jsonPath("$.data.allRoles[0].name").value("Store Role"))
                .andExpect(jsonPath("$.data.userRoleIds[0]").value(3));

        mockMvc.perform(get("/system/menu/toAssign/1")
                        .header("token", systemAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data[0].name").value("System Root"))
                .andExpect(jsonPath("$.data[0].select").value(true));
    }

    @Test
    public void logControllersReturnAuditRowsWithEnterpriseAndStoreNames() throws Exception {
        authenticateWith("bnt.loginLog.list", "bnt.operLog.list");
        String token = JwtUtil.createToken(1004L, "enterprise_manager", 1L, null, 1);

        mockMvc.perform(get("/system/loginLog/list")
                        .header("token", token)
                        .param("page", "1")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.page.list[0].username").value("member2"))
                .andExpect(jsonPath("$.page.list[0].enterpriseName").value("Test Enterprise"))
                .andExpect(jsonPath("$.page.list[0].storeName").value("Test Store"));

        mockMvc.perform(get("/system/operationLog/list")
                        .header("token", token)
                        .param("page", "1")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.page.list[0].title").value("User Management"))
                .andExpect(jsonPath("$.page.list[0].enterpriseName").value("Test Enterprise"))
                .andExpect(jsonPath("$.page.list[0].storeName").value("Test Store"));
    }

    private void authenticateWith(String... authorities) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "integration-user",
                        "N/A",
                        AuthorityUtils.createAuthorityList(authorities))
        );
    }

    private void stubEnterpriseAndStoreNameLookup() {
        EnterpriseEntity enterprise = new EnterpriseEntity();
        enterprise.setId(1L);
        enterprise.setName("Test Enterprise");

        StoreEntity store = new StoreEntity();
        store.setId(10L);
        store.setName("Test Store");

        Map<Long, EnterpriseEntity> enterpriseMap = new HashMap<>();
        enterpriseMap.put(1L, enterprise);
        Map<Long, StoreEntity> storeMap = new HashMap<>();
        storeMap.put(10L, store);

        when(enterpriseFeignService.getEnterpriseMapByIdList(anyList()))
                .thenReturn(R.ok().addData("idAndEnterpriseEntityMap", enterpriseMap));
        when(enterpriseFeignService.getStoreMapByIdList(anyList()))
                .thenReturn(R.ok().addData("idAndStoreEntityMap", storeMap));
    }
}
