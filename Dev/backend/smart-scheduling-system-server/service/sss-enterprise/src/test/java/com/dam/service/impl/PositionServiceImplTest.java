package com.dam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.dam.dao.PositionDao;
import com.dam.model.entity.enterprise.PositionEntity;
import com.dam.model.vo.enterprise.PositionVo;
import org.junit.Before;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 测试说明：Service 层单元测试，重点验证业务分支、数据组装和依赖调用。
 */
public class PositionServiceImplTest {

    private PositionServiceImpl service;
    private PositionDao positionDao;

    @Before
    public void setUp() {
        service = new PositionServiceImpl();
        positionDao = mock(PositionDao.class);
        ReflectionTestUtils.setField(service, "positionDao", positionDao);
        ReflectionTestUtils.setField(service, "baseMapper", positionDao);
    }

    @Test
    public void buildTreeBuildsParentChildPositionSelectTree() {
        when(positionDao.selectList(any(QueryWrapper.class))).thenReturn(Arrays.asList(
                position(1L, "前厅", 0L),
                position(2L, "收银员", 1L),
                position(3L, "迎宾", 1L)
        ));

        List<PositionVo> tree = service.buildTree(100L);

        assertEquals(1, tree.size());
        assertEquals(Long.valueOf(1L), tree.get(0).getId());
        assertEquals("前厅", tree.get(0).getLabel());
        assertEquals(2, tree.get(0).getChildren().size());
        assertEquals("收银员", tree.get(0).getChildren().get(0).getLabel());
    }

    @Test
    public void findNodesReturnsNullWhenNoPositionMatched() {
        when(positionDao.selectList(any(QueryWrapper.class))).thenReturn(null);

        assertNull(service.findNodes(100L, "不存在", null));
    }

    private PositionEntity position(Long id, String name, Long parentId) {
        PositionEntity entity = new PositionEntity();
        entity.setId(id);
        entity.setName(name);
        entity.setParentId(parentId);
        entity.setStoreId(100L);
        return entity;
    }
}
