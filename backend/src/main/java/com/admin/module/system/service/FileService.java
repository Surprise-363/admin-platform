package com.admin.module.system.service;

import com.admin.common.BizException;
import com.admin.module.system.entity.SysFile;
import com.admin.module.system.mapper.SysFileMapper;
import com.admin.security.SecurityUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FileService {

    private final SysFileMapper fileMapper;

    @Value("${app.storage-root}")
    private String storageRoot;

    public Path root() {
        return Path.of(storageRoot).toAbsolutePath().normalize();
    }

    public SysFile store(MultipartFile file, String category) {
        if (file == null || file.isEmpty()) {
            throw new BizException("上传文件不能为空");
        }
        String original = StringUtils.cleanPath(file.getOriginalFilename() == null ? "file" : file.getOriginalFilename());
        String ext = "";
        int dot = original.lastIndexOf('.');
        if (dot >= 0) {
            ext = original.substring(dot);
        }
        String storedName = UUID.randomUUID().toString().replace("-", "") + ext;
        String relative = category + "/" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM")) + "/" + storedName;
        Path target = root().resolve(relative).normalize();
        if (!target.startsWith(root())) {
            throw new BizException("非法的文件路径");
        }
        try {
            Files.createDirectories(target.getParent());
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new BizException("文件保存失败：" + e.getMessage());
        }
        SysFile entity = new SysFile();
        entity.setOriginalName(original);
        entity.setStoredName(storedName);
        entity.setPath(target.toString());
        entity.setSize(file.getSize());
        entity.setContentType(file.getContentType());
        try {
            entity.setCreateBy(SecurityUtils.username());
        } catch (Exception ignored) {
            entity.setCreateBy("system");
        }
        fileMapper.insert(entity);
        return entity;
    }

    public Path pathOf(SysFile file) {
        Path path = Path.of(file.getPath()).toAbsolutePath().normalize();
        if (!path.startsWith(root())) {
            throw new BizException("非法的文件路径");
        }
        if (!Files.exists(path)) {
            throw new BizException("文件不存在或已被清理");
        }
        return path;
    }

    public SysFile get(Long id) {
        SysFile file = fileMapper.selectById(id);
        if (file == null) {
            throw new BizException("文件记录不存在");
        }
        return file;
    }

    public void delete(Long id) {
        SysFile file = get(id);
        try {
            Files.deleteIfExists(Path.of(file.getPath()));
        } catch (IOException ignored) {
        }
        fileMapper.deleteById(id);
    }

    public Page<SysFile> page(String keyword, long page, long size) {
        return fileMapper.selectPage(new Page<>(page, size), Wrappers.<SysFile>lambdaQuery()
                .like(StringUtils.hasText(keyword), SysFile::getOriginalName, keyword)
                .orderByDesc(SysFile::getId));
    }
}