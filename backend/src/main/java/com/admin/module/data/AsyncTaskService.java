package com.admin.module.data;

import com.admin.common.BizException;
import com.admin.common.PageResult;
import com.admin.module.system.entity.SysAsyncTask;
import com.admin.module.system.entity.SysDept;
import com.admin.module.system.entity.SysRole;
import com.admin.module.system.entity.SysUser;
import com.admin.module.system.mapper.SysAsyncTaskMapper;
import com.admin.module.system.mapper.SysDeptMapper;
import com.admin.module.system.mapper.SysRoleMapper;
import com.admin.module.system.service.FileService;
import com.admin.module.system.service.UserService;
import com.admin.security.LoginUser;
import com.admin.security.SecurityUtils;
import com.alibaba.excel.EasyExcel;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AsyncTaskService {

    private static final DateTimeFormatter NAME_TS = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final DateTimeFormatter DATE_TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SysAsyncTaskMapper taskMapper;
    private final SysDeptMapper deptMapper;
    private final SysRoleMapper roleMapper;
    private final UserService userService;
    private final FileService fileService;
    private final ThreadPoolTaskExecutor executor;

    public AsyncTaskService(SysAsyncTaskMapper taskMapper,
                            SysDeptMapper deptMapper,
                            SysRoleMapper roleMapper,
                            UserService userService,
                            FileService fileService,
                            @Qualifier("taskExecutor") ThreadPoolTaskExecutor executor) {
        this.taskMapper = taskMapper;
        this.deptMapper = deptMapper;
        this.roleMapper = roleMapper;
        this.userService = userService;
        this.fileService = fileService;
        this.executor = executor;
    }

    public PageResult<SysAsyncTask> page(String type, String status, String keyword, long page, long size) {
        LambdaQueryWrapper<SysAsyncTask> qw = Wrappers.<SysAsyncTask>lambdaQuery();
        if (StringUtils.hasText(type)) {
            qw.eq(SysAsyncTask::getType, type);
        }
        if (StringUtils.hasText(status)) {
            qw.eq(SysAsyncTask::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            qw.like(SysAsyncTask::getFileName, keyword);
        }
        qw.orderByDesc(SysAsyncTask::getId);
        Page<SysAsyncTask> result = taskMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(result.getRecords(), result.getTotal());
    }

    public Long submitImport(MultipartFile file, String bizType) {
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择要导入的文件");
        }
        String original = file.getOriginalFilename() == null ? "import.xlsx" : file.getOriginalFilename();
        String lower = original.toLowerCase();
        if (!lower.endsWith(".xlsx") && !lower.endsWith(".xls")) {
            throw new BizException("仅支持 Excel 文件（.xlsx / .xls）");
        }
        LoginUser current = SecurityUtils.current();
        Path target = newFilePath("imports", original);
        try {
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new BizException("保存导入文件失败：" + e.getMessage());
        }
        SysAsyncTask task = new SysAsyncTask();
        task.setType("IMPORT");
        task.setBizType(bizType);
        task.setFileName(original);
        task.setSourcePath(target.toString());
        task.setStatus("PENDING");
        task.setCreateBy(current.username());
        taskMapper.insert(task);
        Long taskId = task.getId();
        executor.execute(() -> runImport(taskId));
        return taskId;
    }

    public Long submitExportUsers() {
        LoginUser current = SecurityUtils.current();
        SysAsyncTask task = new SysAsyncTask();
        task.setType("EXPORT");
        task.setBizType("USER");
        task.setFileName("用户导出_" + LocalDateTime.now().format(NAME_TS) + ".xlsx");
        task.setStatus("PENDING");
        task.setCreateBy(current.username());
        taskMapper.insert(task);
        Long taskId = task.getId();
        Long operatorId = current.id();
        executor.execute(() -> runExportUsers(taskId, operatorId));
        return taskId;
    }

    private void runImport(Long taskId) {
        SysAsyncTask task = taskMapper.selectById(taskId);
        if (task == null) {
            return;
        }
        setStatus(task, "RUNNING", null);
        try {
            List<Map<Integer, String>> rows = EasyExcel.read(Path.of(task.getSourcePath()).toFile())
                    .sheet().headRowNumber(1).doReadSync();
            Map<String, Long> deptMap = deptMapper.selectList(null).stream()
                    .collect(Collectors.toMap(SysDept::getName, SysDept::getId, (a, b) -> a));
            SysRole staff = roleMapper.selectOne(Wrappers.<SysRole>lambdaQuery().eq(SysRole::getCode, "staff"));
            List<Long> defaultRoles = staff == null ? List.of() : List.of(staff.getId());

            int success = 0;
            int fail = 0;
            int total = 0;
            int rowNum = 1;
            Set<String> seen = new HashSet<>();
            List<List<Object>> errors = new ArrayList<>();

            for (Map<Integer, String> row : rows) {
                rowNum++;
                String username = cell(row, 0);
                String nickname = cell(row, 1);
                String deptName = cell(row, 2);
                String phone = cell(row, 3);
                String email = cell(row, 4);
                if (!StringUtils.hasText(username) && !StringUtils.hasText(nickname)
                        && !StringUtils.hasText(deptName) && !StringUtils.hasText(phone) && !StringUtils.hasText(email)) {
                    continue;
                }
                total++;
                try {
                    if (!StringUtils.hasText(username)) {
                        throw new BizException("用户名不能为空");
                    }
                    if (!seen.add(username)) {
                        throw new BizException("文件内用户名重复");
                    }
                    SysUser user = new SysUser();
                    user.setUsername(username);
                    user.setNickname(StringUtils.hasText(nickname) ? nickname : username);
                    user.setPhone(phone);
                    user.setEmail(email);
                    if (StringUtils.hasText(deptName)) {
                        Long deptId = deptMap.get(deptName);
                        if (deptId == null) {
                            throw new BizException("部门不存在：" + deptName);
                        }
                        user.setDeptId(deptId);
                    }
                    user.setRoleIds(defaultRoles);
                    user.setStatus(1);
                    userService.create(user);
                    success++;
                } catch (Exception e) {
                    fail++;
                    errors.add(List.of(rowNum, username, e.getMessage() == null ? "未知错误" : e.getMessage()));
                }
            }

            if (total == 0) {
                task.setStatus("FAIL");
                task.setMessage("文件中没有可导入的数据行");
            } else {
                task.setTotalRows(total);
                task.setSuccessRows(success);
                task.setFailRows(fail);
                task.setStatus(fail == 0 ? "SUCCESS" : (success == 0 ? "FAIL" : "PARTIAL"));
                task.setMessage("共 " + total + " 行，成功 " + success + " 行，失败 " + fail + " 行");
                if (!errors.isEmpty()) {
                    Path errorFile = writeErrorFile(taskId, errors);
                    task.setResultPath(errorFile.toString());
                }
            }
        } catch (Exception e) {
            log.error("Import task {} failed", taskId, e);
            task.setStatus("FAIL");
            task.setMessage("导入失败：" + e.getMessage());
        }
        task.setFinishTime(LocalDateTime.now());
        taskMapper.updateById(task);
    }

    private void runExportUsers(Long taskId, Long operatorId) {
        SysAsyncTask task = taskMapper.selectById(taskId);
        if (task == null) {
            return;
        }
        setStatus(task, "RUNNING", null);
        try {
            List<SysUser> users = userService.listForExport(operatorId);
            List<List<String>> head = List.of(
                    List.of("ID"), List.of("用户名"), List.of("昵称"), List.of("部门"),
                    List.of("手机号"), List.of("邮箱"), List.of("状态"), List.of("创建时间"));
            List<List<Object>> rows = new ArrayList<>();
            for (SysUser user : users) {
                rows.add(List.of(
                        user.getId(),
                        nvl(user.getUsername()),
                        nvl(user.getNickname()),
                        nvl(user.getDeptName()),
                        nvl(user.getPhone()),
                        nvl(user.getEmail()),
                        user.getStatus() != null && user.getStatus() == 1 ? "正常" : "停用",
                        user.getCreateTime() == null ? "" : user.getCreateTime().format(DATE_TS)));
            }
            Path file = newFilePath("exports", task.getFileName());
            EasyExcel.write(file.toFile()).head(head).sheet("用户数据").doWrite(rows);
            task.setResultPath(file.toString());
            task.setTotalRows(users.size());
            task.setSuccessRows(users.size());
            task.setStatus("SUCCESS");
            task.setMessage("导出成功，共 " + users.size() + " 条");
        } catch (Exception e) {
            log.error("Export task {} failed", taskId, e);
            task.setStatus("FAIL");
            task.setMessage("导出失败：" + e.getMessage());
        }
        task.setFinishTime(LocalDateTime.now());
        taskMapper.updateById(task);
    }

    public SysAsyncTask get(Long id) {
        SysAsyncTask task = taskMapper.selectById(id);
        if (task == null) {
            throw new BizException("任务不存在");
        }
        return task;
    }

    public Path resultPathOf(SysAsyncTask task) {
        if (!StringUtils.hasText(task.getResultPath())) {
            throw new BizException("该任务没有可下载的结果文件");
        }
        Path path = Path.of(task.getResultPath()).toAbsolutePath().normalize();
        if (!path.startsWith(fileService.root()) || !Files.exists(path)) {
            throw new BizException("结果文件不存在或已被清理");
        }
        return path;
    }

    public void delete(List<Long> ids) {
        for (Long id : ids) {
            SysAsyncTask task = taskMapper.selectById(id);
            if (task == null) {
                continue;
            }
            deleteQuietly(task.getSourcePath());
            deleteQuietly(task.getResultPath());
            taskMapper.deleteById(id);
        }
    }

    public void writeUserTemplate(HttpServletResponse response) throws IOException {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String name = URLEncoder.encode("用户导入模板.xlsx", StandardCharsets.UTF_8).replace("+", "%20");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + name);
        List<List<String>> head = List.of(
                List.of("用户名"), List.of("昵称"), List.of("部门名称"), List.of("手机号"), List.of("邮箱"));
        EasyExcel.write(response.getOutputStream()).head(head).sheet("用户导入模板").doWrite(List.of());
    }

    private Path writeErrorFile(Long taskId, List<List<Object>> errors) throws IOException {
        List<List<String>> head = List.of(List.of("行号"), List.of("用户名"), List.of("错误原因"));
        Path file = newFilePath("imports", "导入错误_" + taskId + ".xlsx");
        EasyExcel.write(file.toFile()).head(head).sheet("错误数据").doWrite(errors);
        return file;
    }

    private Path newFilePath(String category, String originalName) {
        String ext = "";
        int dot = originalName.lastIndexOf('.');
        if (dot >= 0) {
            ext = originalName.substring(dot);
        }
        String name = UUID.randomUUID().toString().replace("-", "") + ext;
        Path dir = fileService.root().resolve(category)
                .resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMM")));
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new BizException("创建存储目录失败：" + e.getMessage());
        }
        return dir.resolve(name);
    }

    private void setStatus(SysAsyncTask task, String status, String message) {
        task.setStatus(status);
        if (message != null) {
            task.setMessage(message);
        }
        taskMapper.updateById(task);
    }

    private String cell(Map<Integer, String> row, int index) {
        String value = row.get(index);
        if (value == null) {
            return null;
        }
        value = value.trim();
        if (value.matches("\\d+\\.0+")) {
            value = value.substring(0, value.indexOf('.'));
        }
        return value.isEmpty() ? null : value;
    }

    private String nvl(String value) {
        return value == null ? "" : value;
    }

    private void deleteQuietly(String path) {
        if (!StringUtils.hasText(path)) {
            return;
        }
        try {
            Path p = Path.of(path).toAbsolutePath().normalize();
            if (p.startsWith(fileService.root())) {
                Files.deleteIfExists(p);
            }
        } catch (Exception ignored) {
        }
    }
}