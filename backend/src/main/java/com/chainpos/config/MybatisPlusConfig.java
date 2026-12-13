package com.chainpos.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.chainpos.common.Ctx;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Set;

/**
 * 多租户 SQL 防线：所有业务表自动追加 tenant_id 条件，写入自动填充当前租户。
 * 未登录（登录接口）时跳过；平台级字典表显式排除。
 */
@Configuration
public class MybatisPlusConfig {

    private static final Set<String> IGNORE_TABLES = Set.of(
            "sys_tenant", "sys_tenant_plan", "sys_menu", "sys_dict_type", "sys_dict_item");

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(new TenantLineHandler() {
            @Override
            public Expression getTenantId() {
                Long tid = Ctx.tenantId();
                return new LongValue(tid == null ? 0L : tid);
            }

            @Override
            public boolean ignoreTable(String tableName) {
                if (Ctx.tenantId() == null) {
                    return true;
                }
                return IGNORE_TABLES.contains(tableName.toLowerCase());
            }
        }));
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        pagination.setMaxLimit(500L);
        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }
}
