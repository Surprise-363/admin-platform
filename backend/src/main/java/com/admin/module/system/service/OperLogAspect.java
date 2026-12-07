package com.admin.module.system.service;

import com.admin.common.JsonUtils;
import com.admin.common.OperLog;
import com.admin.module.system.entity.SysOperLog;
import com.admin.security.LoginUser;
import com.admin.security.SecurityUtils;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindingResult;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperLogAspect {

    private final LogService logService;

    @Around("@annotation(operLog)")
    public Object around(ProceedingJoinPoint pjp, OperLog operLog) throws Throwable {
        long start = System.currentTimeMillis();
        Object result = null;
        Throwable error = null;
        try {
            result = pjp.proceed();
            return result;
        } catch (Throwable t) {
            error = t;
            throw t;
        } finally {
            try {
                save(pjp, operLog, result, error, System.currentTimeMillis() - start);
            } catch (Exception e) {
                log.warn("Save operation log failed: {}", e.getMessage());
            }
        }
    }

    private void save(ProceedingJoinPoint pjp, OperLog operLog, Object result, Throwable error, long duration) {
        SysOperLog entity = new SysOperLog();
        entity.setModule(operLog.module());
        entity.setOperType(operLog.type());
        MethodSignature signature = (MethodSignature) pjp.getSignature();
        entity.setMethod(signature.getDeclaringType().getSimpleName() + "." + signature.getName());
        entity.setParams(serializeArgs(pjp.getArgs()));
        entity.setDuration(duration);
        entity.setStatus(error == null ? 1 : 0);
        if (error != null) {
            entity.setErrorMsg(truncate(error.getMessage(), 900));
        } else {
            entity.setResult(truncate(JsonUtils.toJson(result), 2000));
        }
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            HttpServletRequest request = attrs.getRequest();
            entity.setUri(request.getRequestURI());
            entity.setIp(com.admin.common.IpUtils.getIp(request));
        }
        try {
            LoginUser user = SecurityUtils.current();
            entity.setOperId(user.id());
            entity.setOperName(user.username());
        } catch (Exception ignored) {
            entity.setOperName("匿名");
        }
        logService.saveOper(entity);
    }

    private String serializeArgs(Object[] args) {
        List<String> parts = new ArrayList<>();
        for (Object arg : args) {
            if (arg == null || arg instanceof ServletRequest || arg instanceof ServletResponse
                    || arg instanceof MultipartFile || arg instanceof BindingResult) {
                continue;
            }
            try {
                parts.add(JsonUtils.toJson(arg));
            } catch (Exception e) {
                parts.add(String.valueOf(arg));
            }
        }
        return truncate(String.join(" | ", parts), 2000);
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max) + "...";
    }
}