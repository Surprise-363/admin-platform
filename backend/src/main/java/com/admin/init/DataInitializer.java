package com.admin.init;

import com.admin.module.job.entity.JobDefinition;
import com.admin.module.job.mapper.JobDefinitionMapper;
import com.admin.module.system.entity.SysUser;
import com.admin.module.system.entity.SysUserRole;
import com.admin.module.system.mapper.SysUserMapper;
import com.admin.module.system.mapper.SysUserRoleMapper;
import com.admin.module.workflow.entity.WfDefinition;
import com.admin.module.workflow.mapper.WfDefinitionMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final WfDefinitionMapper definitionMapper;
    private final JobDefinitionMapper jobDefinitionMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        createUser("admin", "管理员", 2L, 1L);
        createUser("zhangsan", "张三", 3L, 2L);
        createUser("lisi", "李四", 4L, 3L);
        createUser("wangwu", "王五", 5L, 4L);

        if (definitionMapper.selectCount(Wrappers.<WfDefinition>lambdaQuery()) == 0) {
            createLeaveWorkflow();
        }
        if (jobDefinitionMapper.selectCount(Wrappers.<JobDefinition>lambdaQuery()) == 0) {
            createDemoJobs();
        }
        log.info("Admin platform data initialized (initial password: admin123)");
    }

    private void createUser(String username, String nickname, Long deptId, Long roleId) {
        if (userMapper.selectCount(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username)) > 0) {
            return;
        }
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setNickname(nickname);
        user.setPassword(passwordEncoder.encode("admin123"));
        user.setDeptId(deptId);
        user.setSex(2);
        user.setStatus(1);
        user.setRemark("系统初始化账号");
        userMapper.insert(user);
        SysUserRole relation = new SysUserRole();
        relation.setUserId(user.getId());
        relation.setRoleId(roleId);
        userRoleMapper.insert(relation);
    }

    private void createLeaveWorkflow() {
        WfDefinition definition = new WfDefinition();
        definition.setName("请假申请");
        definition.setCode("leave");
        definition.setCategory("行政");
        definition.setStatus(1);
        definition.setRemark("示例流程：请假天数大于 3 天时需人事复核，审批完成后抄送管理员");
        definition.setCreateBy("system");
        definition.setFormConfig("""
                [
                  {"key":"days","label":"请假天数","type":"number","required":true},
                  {"key":"reason","label":"请假事由","type":"textarea","required":true}
                ]
                """);
        definition.setNodeConfig("""
                {"nodes":[
                  {"id":"start","type":"start","name":"开始"},
                  {"id":"n1","type":"approval","name":"部门经理审批","assigneeType":"role","assigneeIds":[2],"mode":"OR","condition":""},
                  {"id":"n2","type":"approval","name":"人事复核","assigneeType":"role","assigneeIds":[3],"mode":"OR","condition":"days > 3"},
                  {"id":"n3","type":"cc","name":"抄送管理员","assigneeType":"user","assigneeIds":[1]},
                  {"id":"end","type":"end","name":"结束"}
                ]}
                """);
        definitionMapper.insert(definition);
    }

    private void createDemoJobs() {
        JobDefinition demo = new JobDefinition();
        demo.setName("示例任务-分片日志");
        demo.setHandler("demo");
        demo.setParams("{\"failRate\":0}");
        demo.setCron("0 * * * * ?");
        demo.setShardTotal(2);
        demo.setRetryTimes(1);
        demo.setStatus(0);
        demo.setRemark("每分钟运行一次，2 个分片并行输出日志，可把 failRate 调大测试重试");
        jobDefinitionMapper.insert(demo);

        JobDefinition health = new JobDefinition();
        health.setName("示例任务-健康检查");
        health.setHandler("http");
        health.setParams("{\"url\":\"http://127.0.0.1:8081/actuator/health\",\"method\":\"GET\"}");
        health.setCron("0 */5 * * * ?");
        health.setShardTotal(1);
        health.setRetryTimes(0);
        health.setStatus(0);
        health.setRemark("每 5 分钟请求一次本服务健康检查接口");
        jobDefinitionMapper.insert(health);
    }
}