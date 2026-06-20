package com.dam.controller;

import com.dam.feign.EnterpriseFeignService;
import com.dam.model.entity.enterprise.EnterpriseEntity;
import com.dam.model.entity.enterprise.StoreEntity;
import com.dam.model.entity.system.LoginLogEntity;
import com.dam.model.entity.system.OperationLogEntity;
import com.dam.model.enums.ResultCodeEnum;
import com.dam.model.result.R;
import com.dam.model.vo.system.LoginLogVo;
import com.dam.model.vo.system.OperationLogVo;
import com.dam.service.LoginLogService;
import com.dam.service.OperationLogService;
import com.dam.utils.PageUtils;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 登录日志和操作日志 Controller 的单元测试。
 *
 * <p>调用逻辑：测试方法 -> 直接调用 LoginLogController/OperationLogController
 * -> mock LogService 返回分页日志
 * -> mock EnterpriseFeignService 返回企业/门店名称
 * -> Controller 把日志实体转换成 VO
 * -> 断言返回码、分页数据和名称补全结果。</p>
 *
 * <p>这里不启动 Spring，也不查真实数据库。Service 和 Feign 都是 Mock，
 * 所以测试重点是 Controller 是否正确取 token、调用服务、补全企业门店名称并封装 R 返回值。</p>
 */
@RunWith(MockitoJUnitRunner.class)
public class LogControllerTest {

    // 登录日志查询/删除服务，使用 Mock 隔离数据库访问。
    @Mock
    private LoginLogService loginLogService;
    // 操作日志查询/删除服务，使用 Mock 隔离数据库访问。
    @Mock
    private OperationLogService operationLogService;
    // 企业/门店名称来自企业服务 Feign 调用，这里用 Mock 代替远程 HTTP。
    @Mock
    private EnterpriseFeignService enterpriseFeignService;

    private LoginLogController loginLogController;
    private OperationLogController operationLogController;

    @Before
    public void setUp() {
        // Controller 原代码通过字段注入依赖，测试里用 ReflectionTestUtils 手动塞入 Mock 对象。
        loginLogController = new LoginLogController();
        ReflectionTestUtils.setField(loginLogController, "loginLogService", loginLogService);
        ReflectionTestUtils.setField(loginLogController, "enterpriseFeignService", enterpriseFeignService);

        operationLogController = new OperationLogController();
        ReflectionTestUtils.setField(operationLogController, "operationLogService", operationLogService);
        ReflectionTestUtils.setField(operationLogController, "enterpriseFeignService", enterpriseFeignService);
    }

    @Test
    public void loginLogListShouldEnrichEnterpriseAndStoreNames() {
        // 构造一条只有 enterpriseId/storeId 的登录日志，模拟数据库查询结果。
        LoginLogEntity entity = new LoginLogEntity();
        entity.setEnterpriseId(100L);
        entity.setStoreId(200L);
        entity.setUsername("member6");
        when(loginLogService.queryPage(any(), eq("token-1")))
                .thenReturn(new PageUtils(Collections.singletonList(entity), 1, 10, 1));
        // Feign Mock 返回企业 id -> 企业名称映射，Controller 会用它补全 VO。
        when(enterpriseFeignService.getEnterpriseMapByIdList(Collections.singletonList(100L)))
                .thenReturn(R.ok().addData("idAndEnterpriseEntityMap", Collections.singletonMap(100L, buildEnterprise())));
        // Feign Mock 返回门店 id -> 门店名称映射。
        when(enterpriseFeignService.getStoreMapByIdList(Collections.singletonList(200L)))
                .thenReturn(R.ok().addData("idAndStoreEntityMap", Collections.singletonMap(200L, buildStore())));

        // MockHttpServletRequest 用来模拟请求头里的 token。
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("token", "token-1");

        R result = loginLogController.list(new HashMap<String, Object>(), request);

        // 断言 Controller 返回成功，并且已经把实体转换成包含企业/门店名称的 LoginLogVo。
        assertEquals(ResultCodeEnum.SUCCESS.getCode(), result.getCode());
        PageUtils page = (PageUtils) result.get("page");
        List<?> list = page.getList();
        assertEquals(1, list.size());
        LoginLogVo logVo = (LoginLogVo) list.get(0);
        assertEquals("星火科技", logVo.getEnterpriseName());
        assertEquals("未来门店", logVo.getStoreName());
    }

    @Test
    public void operationLogListShouldEnrichEnterpriseAndStoreNames() {
        // 操作日志测试与登录日志类似，只是被测 Controller 和 VO 类型不同。
        OperationLogEntity entity = new OperationLogEntity();
        entity.setEnterpriseId(100L);
        entity.setStoreId(200L);
        entity.setTitle("成员6门店修改");
        when(operationLogService.queryPage(any(), eq("token-2")))
                .thenReturn(new PageUtils(Collections.singletonList(entity), 1, 10, 1));
        when(enterpriseFeignService.getEnterpriseMapByIdList(Collections.singletonList(100L)))
                .thenReturn(R.ok().addData("idAndEnterpriseEntityMap", Collections.singletonMap(100L, buildEnterprise())));
        when(enterpriseFeignService.getStoreMapByIdList(Collections.singletonList(200L)))
                .thenReturn(R.ok().addData("idAndStoreEntityMap", Collections.singletonMap(200L, buildStore())));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("token", "token-2");

        R result = operationLogController.list(new HashMap<String, Object>(), request);

        assertEquals(ResultCodeEnum.SUCCESS.getCode(), result.getCode());
        PageUtils page = (PageUtils) result.get("page");
        OperationLogVo logVo = (OperationLogVo) page.getList().get(0);
        assertEquals("星火科技", logVo.getEnterpriseName());
        assertEquals("未来门店", logVo.getStoreName());
    }

    @Test
    public void loginLogDeleteBatchShouldDelegateToService() {
        R result = loginLogController.deleteBatch(new Long[]{1L, 2L});

        assertEquals(ResultCodeEnum.SUCCESS.getCode(), result.getCode());
        // verify 用来确认 Controller 把数组参数转换成 List 后交给 Service 删除。
        verify(loginLogService).removeByIds(Arrays.asList(1L, 2L));
    }

    @Test
    public void operationLogDeleteBatchShouldDelegateToService() {
        R result = operationLogController.delete(new Long[]{3L, 4L});

        assertEquals(ResultCodeEnum.SUCCESS.getCode(), result.getCode());
        // 只验证委托调用，不关心数据库删除结果，因为数据库层已被 Mock 隔离。
        verify(operationLogService).removeByIds(Arrays.asList(3L, 4L));
    }

    @Test
    public void loginLogInfoShouldReturnOriginalEntity() {
        // 准备 Mock：按 id 查询日志时返回指定实体。
        LoginLogEntity loginLogEntity = new LoginLogEntity();
        loginLogEntity.setUsername("member6");
        when(loginLogService.getById(8L)).thenReturn(loginLogEntity);

        R result = loginLogController.info(8L);

        assertEquals(ResultCodeEnum.SUCCESS.getCode(), result.getCode());
        assertEquals("member6", ((LoginLogEntity) result.get("loginLog")).getUsername());
    }

    private EnterpriseEntity buildEnterprise() {
        EnterpriseEntity enterpriseEntity = new EnterpriseEntity();
        enterpriseEntity.setName("星火科技");
        return enterpriseEntity;
    }

    private StoreEntity buildStore() {
        StoreEntity storeEntity = new StoreEntity();
        storeEntity.setName("未来门店");
        return storeEntity;
    }
}
