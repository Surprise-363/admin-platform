package com.admin.module.job.handler;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SqlJobHandler implements JobHandler {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public String key() {
        return "sql";
    }

    @Override
    public String description() {
        return "执行 SQL：参数 sql（仅限管理员配置，请谨慎使用）";
    }

    @Override
    public void execute(JobContext context) {
        String sql = context.param("sql", "");
        if (sql.isBlank()) {
            throw new IllegalArgumentException("缺少参数 sql");
        }
        int affected = jdbcTemplate.update(sql);
        context.log("SQL 执行完成，影响行数：" + affected);
    }
}