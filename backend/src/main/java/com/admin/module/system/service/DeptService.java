package com.admin.module.system.service;

import com.admin.module.system.entity.SysDept;
import com.admin.module.system.mapper.SysDeptMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DeptService {

    private final SysDeptMapper deptMapper;

    public List<SysDept> listAll() {
        return deptMapper.selectList(Wrappers.<SysDept>lambdaQuery()
                .orderByAsc(SysDept::getOrderNum).orderByAsc(SysDept::getId));
    }

    public List<SysDept> tree() {
        return buildTree(listAll());
    }

    public List<SysDept> buildTree(List<SysDept> flat) {
        Map<Long, SysDept> idMap = flat.stream()
                .collect(Collectors.toMap(SysDept::getId, d -> d, (a, b) -> a, LinkedHashMap::new));
        List<SysDept> roots = new ArrayList<>();
        for (SysDept dept : flat) {
            if (dept.getParentId() == null || dept.getParentId() == 0 || !idMap.containsKey(dept.getParentId())) {
                roots.add(dept);
            } else {
                SysDept parent = idMap.get(dept.getParentId());
                if (parent.getChildren() == null) {
                    parent.setChildren(new ArrayList<>());
                }
                parent.getChildren().add(dept);
            }
        }
        Comparator<SysDept> cmp = Comparator
                .comparing((SysDept d) -> d.getOrderNum() == null ? 0 : d.getOrderNum())
                .thenComparing(SysDept::getId);
        sortRecursive(roots, cmp);
        return roots;
    }

    private void sortRecursive(List<SysDept> nodes, Comparator<SysDept> cmp) {
        nodes.sort(cmp);
        for (SysDept node : nodes) {
            if (node.getChildren() != null && !node.getChildren().isEmpty()) {
                sortRecursive(node.getChildren(), cmp);
            }
        }
    }

    public Set<Long> subtreeIds(Long deptId) {
        Set<Long> result = new HashSet<>();
        result.add(deptId);
        List<SysDept> all = listAll();
        Map<Long, List<Long>> childrenMap = new LinkedHashMap<>();
        for (SysDept dept : all) {
            childrenMap.computeIfAbsent(dept.getParentId(), k -> new ArrayList<>()).add(dept.getId());
        }
        collect(deptId, childrenMap, result);
        return result;
    }

    private void collect(Long id, Map<Long, List<Long>> childrenMap, Set<Long> result) {
        for (Long child : childrenMap.getOrDefault(id, List.of())) {
            result.add(child);
            collect(child, childrenMap, result);
        }
    }

    public String nameOf(Long deptId) {
        if (deptId == null) {
            return null;
        }
        SysDept dept = deptMapper.selectById(deptId);
        return dept == null ? null : dept.getName();
    }
}