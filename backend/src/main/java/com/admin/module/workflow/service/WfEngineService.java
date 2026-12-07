package com.admin.module.workflow.service;

import com.admin.common.BizException;
import com.admin.common.JsonUtils;
import com.admin.common.PageResult;
import com.admin.module.system.entity.SysUser;
import com.admin.module.system.entity.SysUserRole;
import com.admin.module.system.mapper.SysUserMapper;
import com.admin.module.system.mapper.SysUserRoleMapper;
import com.admin.module.system.service.MenuService;
import com.admin.module.workflow.dto.WfFormField;
import com.admin.module.workflow.dto.WfNode;
import com.admin.module.workflow.entity.WfCc;
import com.admin.module.workflow.entity.WfDefinition;
import com.admin.module.workflow.entity.WfInstance;
import com.admin.module.workflow.entity.WfRecord;
import com.admin.module.workflow.entity.WfTask;
import com.admin.module.workflow.mapper.WfCcMapper;
import com.admin.module.workflow.mapper.WfInstanceMapper;
import com.admin.module.workflow.mapper.WfRecordMapper;
import com.admin.module.workflow.mapper.WfTaskMapper;
import com.admin.security.LoginUser;
import com.admin.security.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WfEngineService {

    public static final String RUNNING = "RUNNING";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";
    public static final String CANCELLED = "CANCELLED";
    public static final String PENDING = "PENDING";
    public static final String DONE = "DONE";

    private final WfDefinitionService definitionService;
    private final WfInstanceMapper instanceMapper;
    private final WfTaskMapper taskMapper;
    private final WfRecordMapper recordMapper;
    private final WfCcMapper ccMapper;
    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final MenuService menuService;

    @Transactional
    public Long start(Long definitionId, String title, String formDataJson) {
        WfDefinition definition = definitionService.startInfo(definitionId);
        List<WfNode> nodes = WfDefinitionService.parseNodes(definition.getNodeConfig());
        Map<String, Object> formData = JsonUtils.toMap(formDataJson);
        validateRequired(definition.getFormConfig(), formData);
        LoginUser current = SecurityUtils.current();

        WfInstance instance = new WfInstance();
        instance.setDefinitionId(definition.getId());
        instance.setDefinitionName(definition.getName());
        String finalTitle = StringUtils.hasText(title) ? title.trim() : definition.getName();
        instance.setTitle(finalTitle.length() > 200 ? finalTitle.substring(0, 200) : finalTitle);
        instance.setFormData(JsonUtils.toJson(formData));
        instance.setNodeConfig(definition.getNodeConfig());
        instance.setInitiatorId(current.id());
        instance.setInitiatorName(displayName(current));
        instance.setStatus(RUNNING);
        instanceMapper.insert(instance);

        addRecord(instance.getId(), nodes.get(0).getId(), nodes.get(0).getName(),
                current.id(), displayName(current), "START", "发起流程");
        advance(instance, nodes, 1);
        return instance.getId();
    }

    @Transactional
    public void approve(Long taskId, String comment) {
        LoginUser current = SecurityUtils.current();
        WfTask task = pendingTask(taskId, current);
        WfInstance instance = runningInstance(task.getInstanceId());
        List<WfNode> nodes = WfDefinitionService.parseNodes(instance.getNodeConfig());
        WfNode node = findNode(nodes, task.getNodeId());

        completeTask(task);
        addRecord(instance.getId(), node.getId(), node.getName(), current.id(), displayName(current), "APPROVE",
                StringUtils.hasText(comment) ? comment : "同意");

        if ("ALL".equals(node.getMode())) {
            Long pending = taskMapper.selectCount(Wrappers.<WfTask>lambdaQuery()
                    .eq(WfTask::getInstanceId, instance.getId())
                    .eq(WfTask::getNodeId, node.getId())
                    .eq(WfTask::getStatus, PENDING));
            if (pending != null && pending > 0) {
                return;
            }
        } else {
            cancelPending(instance.getId(), node.getId(), task.getId());
        }
        advance(instance, nodes, indexOf(nodes, node.getId()) + 1);
    }

    @Transactional
    public void reject(Long taskId, String comment) {
        LoginUser current = SecurityUtils.current();
        WfTask task = pendingTask(taskId, current);
        WfInstance instance = runningInstance(task.getInstanceId());
        List<WfNode> nodes = WfDefinitionService.parseNodes(instance.getNodeConfig());
        WfNode node = findNode(nodes, task.getNodeId());

        completeTask(task);
        addRecord(instance.getId(), node.getId(), node.getName(), current.id(), displayName(current), "REJECT",
                StringUtils.hasText(comment) ? comment : "驳回");
        cancelPending(instance.getId(), null, null);
        instance.setStatus(REJECTED);
        instance.setCurrentNode(null);
        instance.setEndTime(LocalDateTime.now());
        instanceMapper.updateById(instance);
    }

    @Transactional
    public void transfer(Long taskId, Long targetUserId, String comment) {
        LoginUser current = SecurityUtils.current();
        WfTask task = pendingTask(taskId, current);
        if (Objects.equals(task.getAssigneeId(), targetUserId)) {
            throw new BizException("不能转办给自己");
        }
        SysUser target = userMapper.selectById(targetUserId);
        if (target == null || target.getStatus() == null || target.getStatus() != 1) {
            throw new BizException("目标用户不存在或已停用");
        }
        task.setAssigneeId(target.getId());
        task.setAssigneeName(target.getNickname());
        taskMapper.updateById(task);
        WfInstance instance = instanceOf(task.getInstanceId());
        addRecord(instance.getId(), task.getNodeId(), task.getNodeName(), current.id(), displayName(current),
                "TRANSFER", "转办给 " + target.getNickname() + (StringUtils.hasText(comment) ? "：" + comment : ""));
    }

    @Transactional
    public void addSign(Long taskId, List<Long> userIds, String comment) {
        LoginUser current = SecurityUtils.current();
        WfTask task = pendingTask(taskId, current);
        if (userIds == null || userIds.isEmpty()) {
            throw new BizException("请选择加签人");
        }
        WfInstance instance = runningInstance(task.getInstanceId());
        List<String> names = new ArrayList<>();
        for (Long userId : userIds.stream().distinct().toList()) {
            if (Objects.equals(userId, task.getAssigneeId())) {
                continue;
            }
            SysUser user = userMapper.selectById(userId);
            if (user == null || user.getStatus() == null || user.getStatus() != 1) {
                continue;
            }
            Long exists = taskMapper.selectCount(Wrappers.<WfTask>lambdaQuery()
                    .eq(WfTask::getInstanceId, instance.getId())
                    .eq(WfTask::getNodeId, task.getNodeId())
                    .eq(WfTask::getAssigneeId, userId)
                    .eq(WfTask::getStatus, PENDING));
            if (exists != null && exists > 0) {
                continue;
            }
            createTask(instance.getId(), task.getNodeId(), task.getNodeName(), user);
            names.add(user.getNickname());
        }
        if (names.isEmpty()) {
            throw new BizException("没有可加签的新人员");
        }
        addRecord(instance.getId(), task.getNodeId(), task.getNodeName(), current.id(), displayName(current),
                "ADD_SIGN", "加签：" + String.join("、", names) + (StringUtils.hasText(comment) ? "；" + comment : ""));
    }

    @Transactional
    public void cancel(Long instanceId) {
        LoginUser current = SecurityUtils.current();
        WfInstance instance = instanceOf(instanceId);
        if (!Objects.equals(instance.getInitiatorId(), current.id()) && !isAdminOrMonitor(current)) {
            throw new BizException(403, "只有发起人或管理员可以撤回流程");
        }
        if (!RUNNING.equals(instance.getStatus())) {
            throw new BizException("流程已结束，不能撤回");
        }
        cancelPending(instance.getId(), null, null);
        instance.setStatus(CANCELLED);
        instance.setCurrentNode(null);
        instance.setEndTime(LocalDateTime.now());
        instanceMapper.updateById(instance);
        addRecord(instance.getId(), null, null, current.id(), displayName(current), "CANCEL", "发起人撤回流程");
    }

    public void markCcRead(Long ccId) {
        WfCc cc = ccMapper.selectById(ccId);
        if (cc == null || !Objects.equals(cc.getUserId(), SecurityUtils.userId())) {
            throw new BizException("抄送记录不存在");
        }
        cc.setReadFlag(1);
        ccMapper.updateById(cc);
    }

    public PageResult<WfTask> taskPage(String type, String keyword, long page, long size) {
        LoginUser current = SecurityUtils.current();
        LambdaQueryWrapper<WfTask> qw = Wrappers.<WfTask>lambdaQuery()
                .eq(WfTask::getAssigneeId, current.id())
                .eq(WfTask::getStatus, "done".equals(type) ? DONE : PENDING)
                .orderByDesc(WfTask::getId);
        if (StringUtils.hasText(keyword)) {
            List<Long> ids = instanceIdsByTitle(keyword);
            if (ids.isEmpty()) {
                return PageResult.of(List.of(), 0);
            }
            qw.in(WfTask::getInstanceId, ids);
        }
        Page<WfTask> result = taskMapper.selectPage(new Page<>(page, size), qw);
        fillInstanceInfo(result.getRecords());
        return PageResult.of(result.getRecords(), result.getTotal());
    }

    public PageResult<WfInstance> instancePage(String scope, String keyword, String status, long page, long size) {
        LoginUser current = SecurityUtils.current();
        LambdaQueryWrapper<WfInstance> qw = Wrappers.<WfInstance>lambdaQuery();
        if ("initiated".equals(scope)) {
            qw.eq(WfInstance::getInitiatorId, current.id());
        }
        if (StringUtils.hasText(keyword)) {
            qw.like(WfInstance::getTitle, keyword);
        }
        if (StringUtils.hasText(status)) {
            qw.eq(WfInstance::getStatus, status);
        }
        qw.orderByDesc(WfInstance::getId);
        Page<WfInstance> result = instanceMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(result.getRecords(), result.getTotal());
    }

    public PageResult<WfCc> ccPage(String keyword, Integer readFlag, long page, long size) {
        Long userId = SecurityUtils.userId();
        LambdaQueryWrapper<WfCc> qw = Wrappers.<WfCc>lambdaQuery()
                .eq(WfCc::getUserId, userId)
                .orderByDesc(WfCc::getId);
        if (readFlag != null) {
            qw.eq(WfCc::getReadFlag, readFlag);
        }
        if (StringUtils.hasText(keyword)) {
            List<Long> ids = instanceIdsByTitle(keyword);
            if (ids.isEmpty()) {
                return PageResult.of(List.of(), 0);
            }
            qw.in(WfCc::getInstanceId, ids);
        }
        Page<WfCc> result = ccMapper.selectPage(new Page<>(page, size), qw);
        List<WfCc> records = result.getRecords();
        if (!records.isEmpty()) {
            Map<Long, WfInstance> instances = instanceMapper.selectBatchIds(
                            records.stream().map(WfCc::getInstanceId).distinct().toList())
                    .stream().collect(Collectors.toMap(WfInstance::getId, i -> i));
            for (WfCc cc : records) {
                WfInstance instance = instances.get(cc.getInstanceId());
                if (instance != null) {
                    cc.setInstanceTitle(instance.getTitle());
                    cc.setInitiatorName(instance.getInitiatorName());
                    cc.setInstanceCreateTime(instance.getCreateTime());
                }
            }
        }
        return PageResult.of(records, result.getTotal());
    }

    public Map<String, Object> detail(Long instanceId) {
        WfInstance instance = instanceOf(instanceId);
        checkView(instance);
        List<WfRecord> records = recordMapper.selectList(Wrappers.<WfRecord>lambdaQuery()
                .eq(WfRecord::getInstanceId, instanceId).orderByAsc(WfRecord::getId));
        List<WfTask> tasks = taskMapper.selectList(Wrappers.<WfTask>lambdaQuery()
                .eq(WfTask::getInstanceId, instanceId).orderByAsc(WfTask::getId));
        List<WfCc> ccs = ccMapper.selectList(Wrappers.<WfCc>lambdaQuery()
                .eq(WfCc::getInstanceId, instanceId).orderByAsc(WfCc::getId));
        List<Map<String, Object>> formFields = new ArrayList<>();
        try {
            WfDefinition definition = definitionService.detail(instance.getDefinitionId());
            for (WfFormField field : WfDefinitionService.parseForm(definition.getFormConfig())) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("key", field.getKey());
                item.put("label", field.getLabel());
                item.put("type", field.getType());
                if (field.getOptions() != null) {
                    item.put("options", field.getOptions());
                }
                formFields.add(item);
            }
        } catch (Exception ignored) {
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("instance", instance);
        data.put("records", records);
        data.put("tasks", tasks);
        data.put("ccs", ccs);
        data.put("formFields", formFields);
        return data;
    }

    private void checkView(WfInstance instance) {
        LoginUser current = SecurityUtils.current();
        if (Objects.equals(instance.getInitiatorId(), current.id()) || isAdminOrMonitor(current)) {
            return;
        }
        Long taskCount = taskMapper.selectCount(Wrappers.<WfTask>lambdaQuery()
                .eq(WfTask::getInstanceId, instance.getId())
                .eq(WfTask::getAssigneeId, current.id()));
        if (taskCount != null && taskCount > 0) {
            return;
        }
        Long ccCount = ccMapper.selectCount(Wrappers.<WfCc>lambdaQuery()
                .eq(WfCc::getInstanceId, instance.getId())
                .eq(WfCc::getUserId, current.id()));
        if (ccCount == null || ccCount == 0) {
            throw new BizException(403, "无权查看该流程");
        }
    }

    private void advance(WfInstance instance, List<WfNode> nodes, int fromIndex) {
        for (int i = fromIndex; i < nodes.size(); i++) {
            WfNode node = nodes.get(i);
            if ("cc".equals(node.getType())) {
                createCcs(instance, node);
                continue;
            }
            if ("end".equals(node.getType())) {
                finish(instance);
                return;
            }
            if ("approval".equals(node.getType())) {
                if (StringUtils.hasText(node.getCondition())) {
                    boolean matched;
                    try {
                        matched = ConditionEvaluator.eval(node.getCondition(), JsonUtils.toMap(instance.getFormData()));
                    } catch (Exception e) {
                        throw new BizException("流程条件计算失败：" + e.getMessage());
                    }
                    if (!matched) {
                        addRecord(instance.getId(), node.getId(), node.getName(), null, "系统", "SKIP",
                                "条件不满足，自动跳过");
                        continue;
                    }
                }
                List<SysUser> assignees = resolveAssignees(node);
                if (assignees.isEmpty()) {
                    throw new BizException("节点「" + node.getName() + "」未找到可用审批人，请检查人员配置");
                }
                for (SysUser assignee : assignees) {
                    createTask(instance.getId(), node.getId(), node.getName(), assignee);
                }
                instance.setCurrentNode(node.getName());
                instanceMapper.updateById(instance);
                String names = assignees.stream().map(SysUser::getNickname).collect(Collectors.joining("、"));
                addRecord(instance.getId(), node.getId(), node.getName(), null, "系统", "ARRIVE",
                        "等待 " + names + " 审批");
                return;
            }
        }
        finish(instance);
    }

    private void finish(WfInstance instance) {
        instance.setStatus(APPROVED);
        instance.setCurrentNode(null);
        instance.setEndTime(LocalDateTime.now());
        instanceMapper.updateById(instance);
        addRecord(instance.getId(), null, null, null, "系统", "END", "流程审批完成");
    }

    private void createCcs(WfInstance instance, WfNode node) {
        List<SysUser> users = resolveAssignees(node);
        if (users.isEmpty()) {
            return;
        }
        for (SysUser user : users) {
            WfCc cc = new WfCc();
            cc.setInstanceId(instance.getId());
            cc.setUserId(user.getId());
            cc.setUserName(user.getNickname());
            cc.setReadFlag(0);
            ccMapper.insert(cc);
        }
        addRecord(instance.getId(), node.getId(), node.getName(), null, "系统", "CC",
                "抄送 " + users.stream().map(SysUser::getNickname).collect(Collectors.joining("、")));
    }

    private List<SysUser> resolveAssignees(WfNode node) {
        if (node.getAssigneeIds() == null || node.getAssigneeIds().isEmpty()) {
            return List.of();
        }
        List<Long> userIds;
        if ("role".equals(node.getAssigneeType())) {
            List<SysUserRole> relations = userRoleMapper.selectList(Wrappers.<SysUserRole>lambdaQuery()
                    .in(SysUserRole::getRoleId, node.getAssigneeIds()));
            userIds = relations.stream().map(SysUserRole::getUserId).distinct().toList();
        } else {
            userIds = node.getAssigneeIds().stream().distinct().toList();
        }
        if (userIds.isEmpty()) {
            return List.of();
        }
        return userMapper.selectBatchIds(userIds).stream()
                .filter(u -> u.getStatus() != null && u.getStatus() == 1)
                .sorted(Comparator.comparing(SysUser::getId))
                .toList();
    }

    private void createTask(Long instanceId, String nodeId, String nodeName, SysUser assignee) {
        WfTask task = new WfTask();
        task.setInstanceId(instanceId);
        task.setNodeId(nodeId);
        task.setNodeName(nodeName);
        task.setAssigneeId(assignee.getId());
        task.setAssigneeName(assignee.getNickname());
        task.setStatus(PENDING);
        taskMapper.insert(task);
    }

    private WfTask pendingTask(Long taskId, LoginUser current) {
        WfTask task = taskMapper.selectById(taskId);
        if (task == null || !PENDING.equals(task.getStatus())) {
            throw new BizException("任务不存在或已处理");
        }
        if (!Objects.equals(task.getAssigneeId(), current.id())) {
            throw new BizException(403, "该任务不属于当前用户");
        }
        return task;
    }

    private SysUser taskAssignee(Long taskId) {
        WfTask task = taskMapper.selectById(taskId);
        return task == null ? null : userMapper.selectById(task.getAssigneeId());
    }

    private void completeTask(WfTask task) {
        task.setStatus(DONE);
        task.setCompleteTime(LocalDateTime.now());
        taskMapper.updateById(task);
    }

    private void cancelPending(Long instanceId, String nodeId, Long excludeTaskId) {
        WfTask patch = new WfTask();
        patch.setStatus(CANCELLED);
        taskMapper.update(patch, Wrappers.<WfTask>lambdaUpdate()
                .eq(WfTask::getInstanceId, instanceId)
                .eq(WfTask::getStatus, PENDING)
                .eq(nodeId != null, WfTask::getNodeId, nodeId)
                .ne(excludeTaskId != null, WfTask::getId, excludeTaskId));
    }

    private WfInstance instanceOf(Long id) {
        WfInstance instance = instanceMapper.selectById(id);
        if (instance == null) {
            throw new BizException("流程不存在");
        }
        return instance;
    }

    private WfInstance runningInstance(Long id) {
        WfInstance instance = instanceOf(id);
        if (!RUNNING.equals(instance.getStatus())) {
            throw new BizException("流程已结束");
        }
        return instance;
    }

    private WfNode findNode(List<WfNode> nodes, String nodeId) {
        return nodes.stream().filter(n -> n.getId().equals(nodeId)).findFirst()
                .orElseThrow(() -> new BizException("流程节点不存在：" + nodeId));
    }

    private int indexOf(List<WfNode> nodes, String nodeId) {
        for (int i = 0; i < nodes.size(); i++) {
            if (nodes.get(i).getId().equals(nodeId)) {
                return i;
            }
        }
        throw new BizException("流程节点不存在：" + nodeId);
    }

    private void addRecord(Long instanceId, String nodeId, String nodeName, Long operatorId,
                           String operatorName, String action, String comment) {
        WfRecord record = new WfRecord();
        record.setInstanceId(instanceId);
        record.setNodeId(nodeId);
        record.setNodeName(nodeName);
        record.setOperatorId(operatorId);
        record.setOperatorName(operatorName);
        record.setAction(action);
        record.setComment(comment);
        recordMapper.insert(record);
    }

    private void fillInstanceInfo(List<WfTask> tasks) {
        if (tasks.isEmpty()) {
            return;
        }
        List<Long> ids = tasks.stream().map(WfTask::getInstanceId).distinct().toList();
        Map<Long, WfInstance> instances = instanceMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(WfInstance::getId, i -> i));
        for (WfTask task : tasks) {
            WfInstance instance = instances.get(task.getInstanceId());
            if (instance != null) {
                task.setInstanceTitle(instance.getTitle());
                task.setInitiatorName(instance.getInitiatorName());
                task.setInstanceCreateTime(instance.getCreateTime());
            }
        }
    }

    private List<Long> instanceIdsByTitle(String keyword) {
        return instanceMapper.selectList(Wrappers.<WfInstance>lambdaQuery()
                        .like(WfInstance::getTitle, keyword).select(WfInstance::getId))
                .stream().map(WfInstance::getId).toList();
    }

    private void validateRequired(String formConfig, Map<String, Object> data) {
        for (WfFormField field : WfDefinitionService.parseForm(formConfig)) {
            if (Boolean.TRUE.equals(field.getRequired())) {
                Object value = data.get(field.getKey());
                if (value == null || (value instanceof String s && s.isBlank())) {
                    throw new BizException("请填写：" + field.getLabel());
                }
            }
        }
    }

    private String displayName(LoginUser user) {
        return StringUtils.hasText(user.nickname()) ? user.nickname() : user.username();
    }

    private boolean isAdminOrMonitor(LoginUser current) {
        if (menuService.isSuperAdmin(current.id())) {
            return true;
        }
        String perms = current.permsRaw();
        return StringUtils.hasText(perms) && (" " + perms + " ").contains(" wf:monitor ");
    }

    public WfTask taskWithAssignee(Long taskId) {
        WfTask task = taskMapper.selectById(taskId);
        if (task != null) {
            SysUser user = taskAssignee(taskId);
            if (user != null) {
                task.setAssigneeName(user.getNickname());
            }
        }
        return task;
    }
}