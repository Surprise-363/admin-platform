package com.admin.module.data;

import com.admin.common.OperLog;
import com.admin.common.PageResult;
import com.admin.common.R;
import com.admin.module.system.entity.SysAsyncTask;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

@RestController
@RequestMapping("/api/data")
@RequiredArgsConstructor
public class DataController {

    private final AsyncTaskService asyncTaskService;

    @GetMapping("/tasks")
    @PreAuthorize("hasAuthority('data:task:list')")
    public R<PageResult<SysAsyncTask>> tasks(@RequestParam(required = false) String type,
                                             @RequestParam(required = false) String status,
                                             @RequestParam(required = false) String keyword,
                                             @RequestParam(defaultValue = "1") long page,
                                             @RequestParam(defaultValue = "10") long size) {
        return R.ok(asyncTaskService.page(type, status, keyword, page, size));
    }

    @PostMapping("/import/users")
    @PreAuthorize("hasAuthority('data:task:list')")
    @OperLog(module = "数据批处理", type = "导入用户")
    public R<Long> importUsers(@RequestParam("file") MultipartFile file) {
        return R.ok(asyncTaskService.submitImport(file, "USER"));
    }

    @PostMapping("/export/users")
    @PreAuthorize("hasAuthority('data:task:list')")
    @OperLog(module = "数据批处理", type = "导出用户")
    public R<Long> exportUsers() {
        return R.ok(asyncTaskService.submitExportUsers());
    }

    @GetMapping("/templates/users")
    @PreAuthorize("hasAuthority('data:task:list')")
    public void userTemplate(HttpServletResponse response) throws IOException {
        asyncTaskService.writeUserTemplate(response);
    }

    @GetMapping("/tasks/{id}/download")
    @PreAuthorize("hasAuthority('data:task:list')")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        SysAsyncTask task = asyncTaskService.get(id);
        Path path = asyncTaskService.resultPathOf(task);
        String name = "IMPORT".equals(task.getType())
                ? "导入结果_" + task.getFileName()
                : task.getFileName();
        String encoded = URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .header(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION)
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new FileSystemResource(path));
    }

    @DeleteMapping("/tasks")
    @PreAuthorize("hasAuthority('data:task:delete')")
    @OperLog(module = "数据批处理", type = "删除任务")
    public R<Void> delete(@RequestParam List<Long> ids) {
        asyncTaskService.delete(ids);
        return R.ok();
    }
}