package com.dam.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.dam.model.entity.enterprise.PositionEntity;
import com.dam.model.entity.enterprise.UserPositionEntity;
import com.dam.service.PositionService;
import com.dam.service.UserPositionService;
import com.dam.utils.PageUtils;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 测试说明：Controller 层 MockMvc 测试，验证请求参数、响应 JSON 和 Service 调用是否正确。
 */
public class UserPositionControllerMockMvcTest {

    private UserPositionService userPositionService;
    private PositionService positionService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        userPositionService = mock(UserPositionService.class);
        positionService = mock(PositionService.class);
        UserPositionController controller = new UserPositionController();
        ReflectionTestUtils.setField(controller, "userPositionService", userPositionService);
        ReflectionTestUtils.setField(controller, "positionService", positionService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void listReturnsPagedUserPositionData() throws Exception {
        // 正常等价类：用户岗位关系列表应返回分页结构。
        UserPositionEntity entity = new UserPositionEntity();
        entity.setUserId(7L);
        entity.setPositionId(3L);
        when(userPositionService.queryPage(anyMap()))
                .thenReturn(new PageUtils(Collections.singletonList(entity), 1, 10, 1));

        mockMvc.perform(get("/enterprise/userposition/list")
                        .param("page", "1")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.page.totalCount").value(1))
                .andExpect(jsonPath("$.page.list[0].userId").value("7"));
    }

    @Test
    public void getUserIdAndPositionIdMapByUserIdListBuildsMap() throws Exception {
        // 场景法：根据用户 id 集合查询岗位关系，并封装为 userId -> positionId 字典。
        UserPositionEntity first = new UserPositionEntity();
        first.setUserId(1L);
        first.setPositionId(10L);
        UserPositionEntity second = new UserPositionEntity();
        second.setUserId(2L);
        second.setPositionId(20L);
        when(userPositionService.list(any(QueryWrapper.class))).thenReturn(Arrays.asList(first, second));

        mockMvc.perform(post("/enterprise/userposition/getUserIdAndPositionIdMapByUserIdList")
                        .contentType("application/json")
                        .content("[1,2]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.userIdAndPositionIdMap.1").value(10))
                .andExpect(jsonPath("$.userIdAndPositionIdMap.2").value(20));
    }

    @Test
    public void listUserIdListExpandsLeafPositionsBeforeQueryingUsers() throws Exception {
        // 白盒分支：岗位有子岗位时递归到叶子岗位，再查询这些叶子岗位下的用户。
        PositionEntity child = new PositionEntity();
        child.setId(2L);
        when(positionService.list(any(QueryWrapper.class)))
                .thenReturn(Collections.singletonList(child))
                .thenReturn(Collections.emptyList());
        UserPositionEntity relation = new UserPositionEntity();
        relation.setUserId(9L);
        relation.setPositionId(2L);
        when(userPositionService.list(any(QueryWrapper.class))).thenReturn(Collections.singletonList(relation));

        mockMvc.perform(get("/enterprise/userposition/listUserIdList")
                        .param("PositionIdList", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value(9));
    }

    @Test
    public void saveRemovesOldPositionBeforeSavingNewOne() throws Exception {
        // Mock 交互验证：一个用户只能保留当前岗位，保存前应先删除旧岗位关系。
        mockMvc.perform(post("/enterprise/userposition/save")
                        .contentType("application/json")
                        .content("{\"userId\":7,\"positionId\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(userPositionService).remove(any(QueryWrapper.class));
        ArgumentCaptor<UserPositionEntity> captor = ArgumentCaptor.forClass(UserPositionEntity.class);
        verify(userPositionService).save(captor.capture());
        assertEquals(Long.valueOf(7L), captor.getValue().getUserId());
        assertEquals(Long.valueOf(3L), captor.getValue().getPositionId());
    }

    @Test
    public void deleteUserPositionByEmptyUserListDoesNotCallRemove() throws Exception {
        // 边界值：空用户列表删除应直接返回成功，不能生成空 in 条件。
        mockMvc.perform(post("/enterprise/userposition/deleteUserPositionByUserIdList")
                        .contentType("application/json")
                        .content("[]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(userPositionService, never()).remove(any(QueryWrapper.class));
    }

    @Test
    public void saveAppointMemberDataParsesPositionAndUserArray() throws Exception {
        // 场景法：指定岗位成员保存时，positionId 来自字符串，userIdArr 来自前端数组。
        mockMvc.perform(post("/enterprise/userposition/saveAppointMemberData")
                        .contentType("application/json")
                        .content("{\"positionId\":\"3\",\"userIdArr\":[7,8]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(userPositionService).saveAppointMemberData(eq(3L), eq(Arrays.asList(7L, 8L)));
    }
}
