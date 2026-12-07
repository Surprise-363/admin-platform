package com.admin.module.workflow.controller;

import com.admin.common.OperLog;
import com.admin.common.PageResult;
import com.admin.common.R;
import com.admin.module.workflow.entity.WfCc;
import com.admin.module.workflow.entity.WfDefinition;
import com.admin.module.workflow.entity.WfInstance;
import com.admin.module.workflow.entity.WfTask;
import com.admin.module.workflow.service.WfDefinitionService;
import com.admin.module.workflow.service.WfEngineService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/wf")
@RequiredArgsConstructor
public class WfController {

    private final WfDefinitionService definitionService;
    private final WfEngineService engineService;

    @Data
    public static class StartReq {
        private Long definitionId;
        private String title;
        private String formData;
    }

    @Data
    public static class CommentReq {
        private String comment;
    }

    @Data
    public static class TransferReq {
        private Long userId;
        private String comment;
    }

    @Data
    public static class AddSignReq {
        private List<Long> userIds;
        private String comment;
    }

    @GetMapping("/definitions")
    @PreAuthorize("hasAuthority('wf:definition:list')")
    public R<PageResult<WfDefinition>> definitions(@RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) Integer status,
                                                   @RequestParam(defaultValue = "1") long page,
                                                   @RequestParam(defaultValue = "10") long size) {
        return R.ok(definitionService.page(keyword, status, page, size));
    }

    @GetMapping("/definitions/{id}")
    @PreAuthorize("hasAuthority('wf:definition:list')")
    public R<WfDefinition> definition(@PathVariable Long id) {
        return R.ok(definitionService.detail(id));
    }

    @PostMapping("/definitions")
    @PreAuthorize("hasAuthority('wf:definition:add')")
    @OperLog(module = "流程定义", type = "新增")
    public R<Void> createDefinition(@RequestBody WfDefinition definition) {
        definition.setId(null);
        definitionService.save(definition);
        return R.ok();
    }

    @PutMapping("/definitions")
    @PreAuthorize("hasAuthority('wf:definition:edit')")
    @OperLog(module = "流程定义", type = "修改")
    public R<Void> updateDefinition(@RequestBody WfDefinition definition) {
        definitionService.save(definition);
        return R.ok();
    }

    @DeleteMapping("/definitions/{id}")
    @PreAuthorize("hasAuthority('wf:definition:delete')")
    @OperLog(module = "流程定义", type = "删除")
    public R<Void> deleteDefinition(@PathVariable Long id) {
        definitionService.delete(id);
        return R.ok();
    }

    @PostMapping("/definitions/{id}/publish")
    @PreAuthorize("hasAuthority('wf:definition:publish')")
    @OperLog(module = "流程定义", type = "发布")
    public R<Void> publish(@PathVariable Long id) {
        definitionService.publish(id);
        return R.ok();
    }

    @PostMapping("/definitions/{id}/unpublish")
    @PreAuthorize("hasAuthority('wf:definition:publish')")
    @OperLog(module = "流程定义", type = "下线")
    public R<Void> unpublish(@PathVariable Long id) {
        definitionService.unpublish(id);
        return R.ok();
    }

    @GetMapping("/definitions/startable")
    public R<List<WfDefinition>> startable() {
        return R.ok(definitionService.startable());
    }

    @GetMapping("/definitions/{id}/start-info")
    public R<Map<String, Object>> startInfo(@PathVariable Long id) {
        WfDefinition definition = definitionService.startInfo(id);
        return R.ok(Map.of(
                "id", definition.getId(),
                "name", definition.getName(),
                "formConfig", definition.getFormConfig() == null ? "[]" : definition.getFormConfig()
        ));
    }

    @PostMapping("/instances")
    @OperLog(module = "工作流", type = "发起流程")
    public R<Long> start(@RequestBody StartReq req) {
        return R.ok(engineService.start(req.getDefinitionId(), req.getTitle(), req.getFormData()));
    }

    @GetMapping("/instances/initiated")
    public R<PageResult<WfInstance>> initiated(@RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) String status,
                                               @RequestParam(defaultValue = "1") long page,
                                               @RequestParam(defaultValue = "10") long size) {
        return R.ok(engineService.instancePage("initiated", keyword, status, page, size));
    }

    @GetMapping("/instances/monitor")
    @PreAuthorize("hasAuthority('wf:monitor')")
    public R<PageResult<WfInstance>> monitor(@RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) String status,
                                             @RequestParam(defaultValue = "1") long page,
                                             @RequestParam(defaultValue = "10") long size) {
        return R.ok(engineService.instancePage("monitor", keyword, status, page, size));
    }

    @GetMapping("/instances/{id}")
    public R<Map<String, Object>> instanceDetail(@PathVariable Long id) {
        return R.ok(engineService.detail(id));
    }

    @PostMapping("/instances/{id}/cancel")
    @OperLog(module = "工作流", type = "撤回流程")
    public R<Void> cancel(@PathVariable Long id) {
        engineService.cancel(id);
        return R.ok();
    }

    @GetMapping("/tasks/todo")
    public R<PageResult<WfTask>> todo(@RequestParam(required = false) String keyword,
                                      @RequestParam(defaultValue = "1") long page,
                                      @RequestParam(defaultValue = "10") long size) {
        return R.ok(engineService.taskPage("todo", keyword, page, size));
    }

    @GetMapping("/tasks/done")
    public R<PageResult<WfTask>> done(@RequestParam(required = false) String keyword,
                                      @RequestParam(defaultValue = "1") long page,
                                      @RequestParam(defaultValue = "10") long size) {
        return R.ok(engineService.taskPage("done", keyword, page, size));
    }

    @PostMapping("/tasks/{id}/approve")
    @OperLog(module = "工作流", type = "审批同意")
    public R<Void> approve(@PathVariable Long id, @RequestBody(required = false) CommentReq req) {
        engineService.approve(id, req == null ? null : req.getComment());
        return R.ok();
    }

    @PostMapping("/tasks/{id}/reject")
    @OperLog(module = "工作流", type = "审批驳回")
    public R<Void> reject(@PathVariable Long id, @RequestBody(required = false) CommentReq req) {
        engineService.reject(id, req == null ? null : req.getComment());
        return R.ok();
    }

    @PostMapping("/tasks/{id}/transfer")
    @OperLog(module = "工作流", type = "转办")
    public R<Void> transfer(@PathVariable Long id, @RequestBody TransferReq req) {
        engineService.transfer(id, req.getUserId(), req.getComment());
        return R.ok();
    }

    @PostMapping("/tasks/{id}/add-sign")
    @OperLog(module = "工作流", type = "加签")
    public R<Void> addSign(@PathVariable Long id, @RequestBody AddSignReq req) {
        engineService.addSign(id, req.getUserIds(), req.getComment());
        return R.ok();
    }

    @GetMapping("/cc")
    public R<PageResult<WfCc>> cc(@RequestParam(required = false) String keyword,
                                  @RequestParam(required = false) Integer readFlag,
                                  @RequestParam(defaultValue = "1") long page,
                                  @RequestParam(defaultValue = "10") long size) {
        return R.ok(engineService.ccPage(keyword, readFlag, page, size));
    }

    @PostMapping("/cc/{id}/read")
    public R<Void> readCc(@PathVariable Long id) {
        engineService.markCcRead(id);
        return R.ok();
    }
}