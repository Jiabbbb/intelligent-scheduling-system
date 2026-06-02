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

@RunWith(MockitoJUnitRunner.class)
public class LogControllerTest {

    @Mock
    private LoginLogService loginLogService;
    @Mock
    private OperationLogService operationLogService;
    @Mock
    private EnterpriseFeignService enterpriseFeignService;

    private LoginLogController loginLogController;
    private OperationLogController operationLogController;

    @Before
    public void setUp() {
        loginLogController = new LoginLogController();
        ReflectionTestUtils.setField(loginLogController, "loginLogService", loginLogService);
        ReflectionTestUtils.setField(loginLogController, "enterpriseFeignService", enterpriseFeignService);

        operationLogController = new OperationLogController();
        ReflectionTestUtils.setField(operationLogController, "operationLogService", operationLogService);
        ReflectionTestUtils.setField(operationLogController, "enterpriseFeignService", enterpriseFeignService);
    }

    @Test
    public void loginLogListShouldEnrichEnterpriseAndStoreNames() {
        LoginLogEntity entity = new LoginLogEntity();
        entity.setEnterpriseId(100L);
        entity.setStoreId(200L);
        entity.setUsername("member6");
        when(loginLogService.queryPage(any(), eq("token-1")))
                .thenReturn(new PageUtils(Collections.singletonList(entity), 1, 10, 1));
        when(enterpriseFeignService.getEnterpriseMapByIdList(Collections.singletonList(100L)))
                .thenReturn(R.ok().addData("idAndEnterpriseEntityMap", Collections.singletonMap(100L, buildEnterprise())));
        when(enterpriseFeignService.getStoreMapByIdList(Collections.singletonList(200L)))
                .thenReturn(R.ok().addData("idAndStoreEntityMap", Collections.singletonMap(200L, buildStore())));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("token", "token-1");

        R result = loginLogController.list(new HashMap<String, Object>(), request);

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
        verify(loginLogService).removeByIds(Arrays.asList(1L, 2L));
    }

    @Test
    public void operationLogDeleteBatchShouldDelegateToService() {
        R result = operationLogController.delete(new Long[]{3L, 4L});

        assertEquals(ResultCodeEnum.SUCCESS.getCode(), result.getCode());
        verify(operationLogService).removeByIds(Arrays.asList(3L, 4L));
    }

    @Test
    public void loginLogInfoShouldReturnOriginalEntity() {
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
