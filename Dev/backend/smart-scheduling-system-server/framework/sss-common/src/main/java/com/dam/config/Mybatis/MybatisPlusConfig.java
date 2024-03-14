package com.dam.config.Mybatis;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Date;

/**
 * create_time和update_time配置
 */
@Configuration
public class MybatisPlusConfig implements MetaObjectHandler {

    /**
     * 分页限制
     */
//    @Bean
//    public MybatisPlusInterceptor mybatisPlusInterceptor() {
//        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
//        PaginationInnerInterceptor paginationInnerInterceptor = new PaginationInnerInterceptor(DbType.MYSQL);
//        //当请求的页面大于最大页之后，如果设置为true，则调回首页再请求；如果设置为false，则继续请求
//        paginationInnerInterceptor.setOverflow(true);
//        //设置单页的最大限制数量
//        paginationInnerInterceptor.setMaxLimit(1000L);
//        //如果配置多个插件,切记分页最后添加
//        interceptor.addInnerInterceptor(paginationInnerInterceptor);
//        return interceptor;
//    }


    @Override
    public void insertFill(MetaObject metaObject) {
        setFieldValByName("createTime", new Date(), metaObject);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        setFieldValByName("updateTime", new Date(), metaObject);
    }
}