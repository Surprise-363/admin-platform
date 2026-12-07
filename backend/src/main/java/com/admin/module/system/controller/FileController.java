package com.admin.module.system.controller;

import com.admin.common.OperLog;
import com.admin.common.R;
import com.admin.module.system.entity.SysFile;
import com.admin.module.system.service.FileService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

@RestController
@RequestMapping("/api/system/files")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    @GetMapping
    @PreAuthorize("hasAuthority('system:file:list')")
    public R<Page<SysFile>> page(@RequestParam(required = false) String keyword,
                                 @RequestParam(defaultValue = "1") long page,
                                 @RequestParam(defaultValue = "10") long size) {
        return R.ok(fileService.page(keyword, page, size));
    }

    @PostMapping("/upload")
    @PreAuthorize("hasAuthority('system:file:upload')")
    @OperLog(module = "文件管理", type = "上传")
    public R<SysFile> upload(@RequestParam("file") MultipartFile file,
                             @RequestParam(defaultValue = "files") String category) {
        return R.ok(fileService.store(file, category));
    }

    @GetMapping("/{id}/download")
    @PreAuthorize("hasAuthority('system:file:list')")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        SysFile file = fileService.get(id);
        Path path = fileService.pathOf(file);
        String encoded = URLEncoder.encode(file.getOriginalName(), StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .header(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION)
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new FileSystemResource(path));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:file:delete')")
    @OperLog(module = "文件管理", type = "删除")
    public R<Void> delete(@PathVariable Long id) {
        fileService.delete(id);
        return R.ok();
    }
}