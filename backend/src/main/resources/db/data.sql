INSERT IGNORE INTO sys_dept (id, parent_id, name, leader, phone, order_num, status, create_time) VALUES
(1, 0, '总公司', '管理员', '010-00000000', 0, 1, NOW()),
(2, 1, '技术中心', '张三', '010-00000001', 1, 1, NOW()),
(3, 1, '财务部', '李四', '010-00000002', 2, 1, NOW()),
(4, 1, '人力资源部', '王五', '010-00000003', 3, 1, NOW()),
(5, 1, '华东分公司', '赵六', '021-00000000', 4, 1, NOW()),
(6, 5, '运营部', '孙七', '021-00000001', 1, 1, NOW());

INSERT IGNORE INTO sys_role (id, name, code, sort, data_scope, status, remark, create_time) VALUES
(1, '超级管理员', 'admin', 0, 1, 1, '拥有全部权限', NOW()),
(2, '部门经理', 'manager', 1, 3, 1, '本部门及下级数据', NOW()),
(3, '人事专员', 'hr', 2, 2, 1, '本部门数据', NOW()),
(4, '普通员工', 'staff', 3, 4, 1, '仅本人数据', NOW());

INSERT IGNORE INTO sys_menu (id, parent_id, name, type, path, component, perms, icon, sort, visible, status, create_time) VALUES
(1000, 0, '仪表盘', 'C', '/dashboard', 'dashboard/index', 'dashboard', 'Odometer', 0, 1, 1, NOW()),

(2000, 0, '系统管理', 'M', '/system', NULL, NULL, 'Setting', 1, 1, 1, NOW()),
(2010, 2000, '用户管理', 'C', '/system/user', 'system/user/index', 'system:user:list', 'User', 1, 1, 1, NOW()),
(2011, 2010, '新增用户', 'F', NULL, NULL, 'system:user:add', NULL, 1, 1, 1, NOW()),
(2012, 2010, '编辑用户', 'F', NULL, NULL, 'system:user:edit', NULL, 2, 1, 1, NOW()),
(2013, 2010, '删除用户', 'F', NULL, NULL, 'system:user:delete', NULL, 3, 1, 1, NOW()),
(2014, 2010, '重置密码', 'F', NULL, NULL, 'system:user:reset', NULL, 4, 1, 1, NOW()),
(2020, 2000, '角色管理', 'C', '/system/role', 'system/role/index', 'system:role:list', 'Avatar', 2, 1, 1, NOW()),
(2021, 2020, '新增角色', 'F', NULL, NULL, 'system:role:add', NULL, 1, 1, 1, NOW()),
(2022, 2020, '编辑角色', 'F', NULL, NULL, 'system:role:edit', NULL, 2, 1, 1, NOW()),
(2023, 2020, '删除角色', 'F', NULL, NULL, 'system:role:delete', NULL, 3, 1, 1, NOW()),
(2024, 2020, '分配权限', 'F', NULL, NULL, 'system:role:assign', NULL, 4, 1, 1, NOW()),
(2030, 2000, '菜单管理', 'C', '/system/menu', 'system/menu/index', 'system:menu:list', 'Menu', 3, 1, 1, NOW()),
(2031, 2030, '新增菜单', 'F', NULL, NULL, 'system:menu:add', NULL, 1, 1, 1, NOW()),
(2032, 2030, '编辑菜单', 'F', NULL, NULL, 'system:menu:edit', NULL, 2, 1, 1, NOW()),
(2033, 2030, '删除菜单', 'F', NULL, NULL, 'system:menu:delete', NULL, 3, 1, 1, NOW()),
(2040, 2000, '部门管理', 'C', '/system/dept', 'system/dept/index', 'system:dept:list', 'OfficeBuilding', 4, 1, 1, NOW()),
(2041, 2040, '新增部门', 'F', NULL, NULL, 'system:dept:add', NULL, 1, 1, 1, NOW()),
(2042, 2040, '编辑部门', 'F', NULL, NULL, 'system:dept:edit', NULL, 2, 1, 1, NOW()),
(2043, 2040, '删除部门', 'F', NULL, NULL, 'system:dept:delete', NULL, 3, 1, 1, NOW()),
(2050, 2000, '字典管理', 'C', '/system/dict', 'system/dict/index', 'system:dict:list', 'Collection', 5, 1, 1, NOW()),
(2051, 2050, '新增字典', 'F', NULL, NULL, 'system:dict:add', NULL, 1, 1, 1, NOW()),
(2052, 2050, '编辑字典', 'F', NULL, NULL, 'system:dict:edit', NULL, 2, 1, 1, NOW()),
(2053, 2050, '删除字典', 'F', NULL, NULL, 'system:dict:delete', NULL, 3, 1, 1, NOW()),
(2060, 2000, '参数设置', 'C', '/system/config', 'system/config/index', 'system:config:list', 'Tools', 6, 1, 1, NOW()),
(2061, 2060, '新增参数', 'F', NULL, NULL, 'system:config:add', NULL, 1, 1, 1, NOW()),
(2062, 2060, '编辑参数', 'F', NULL, NULL, 'system:config:edit', NULL, 2, 1, 1, NOW()),
(2063, 2060, '删除参数', 'F', NULL, NULL, 'system:config:delete', NULL, 3, 1, 1, NOW()),
(2070, 2000, '通知公告', 'C', '/system/notice', 'system/notice/index', 'system:notice:list', 'Bell', 7, 1, 1, NOW()),
(2071, 2070, '新增公告', 'F', NULL, NULL, 'system:notice:add', NULL, 1, 1, 1, NOW()),
(2072, 2070, '编辑公告', 'F', NULL, NULL, 'system:notice:edit', NULL, 2, 1, 1, NOW()),
(2073, 2070, '删除公告', 'F', NULL, NULL, 'system:notice:delete', NULL, 3, 1, 1, NOW()),
(2080, 2000, '文件管理', 'C', '/system/file', 'system/file/index', 'system:file:list', 'Folder', 8, 1, 1, NOW()),
(2081, 2080, '上传文件', 'F', NULL, NULL, 'system:file:upload', NULL, 1, 1, 1, NOW()),
(2082, 2080, '删除文件', 'F', NULL, NULL, 'system:file:delete', NULL, 2, 1, 1, NOW()),
(2090, 2000, '操作日志', 'C', '/system/operlog', 'system/operlog/index', 'system:operlog:list', 'Document', 9, 1, 1, NOW()),
(2091, 2090, '清理日志', 'F', NULL, NULL, 'system:operlog:delete', NULL, 1, 1, 1, NOW()),
(2095, 2000, '登录日志', 'C', '/system/loginlog', 'system/loginlog/index', 'system:loginlog:list', 'Tickets', 10, 1, 1, NOW()),
(2100, 2000, '在线用户', 'C', '/system/online', 'system/online/index', 'system:online:list', 'Monitor', 11, 1, 1, NOW()),
(2101, 2100, '强制下线', 'F', NULL, NULL, 'system:online:kick', NULL, 1, 1, 1, NOW()),

(3000, 0, '工作流', 'M', '/workflow', NULL, NULL, 'Share', 2, 1, 1, NOW()),
(3010, 3000, '流程定义', 'C', '/workflow/definition', 'workflow/definition/index', 'wf:definition:list', 'Promotion', 1, 1, 1, NOW()),
(3011, 3010, '新增流程', 'F', NULL, NULL, 'wf:definition:add', NULL, 1, 1, 1, NOW()),
(3012, 3010, '编辑流程', 'F', NULL, NULL, 'wf:definition:edit', NULL, 2, 1, 1, NOW()),
(3013, 3010, '删除流程', 'F', NULL, NULL, 'wf:definition:delete', NULL, 3, 1, 1, NOW()),
(3014, 3010, '发布流程', 'F', NULL, NULL, 'wf:definition:publish', NULL, 4, 1, 1, NOW()),
(3020, 3000, '我的待办', 'C', '/workflow/todo', 'workflow/todo/index', 'wf:todo', 'Clock', 2, 1, 1, NOW()),
(3030, 3000, '我的已办', 'C', '/workflow/done', 'workflow/done/index', 'wf:done', 'Finished', 3, 1, 1, NOW()),
(3040, 3000, '我的发起', 'C', '/workflow/initiated', 'workflow/initiated/index', 'wf:initiated', 'List', 4, 1, 1, NOW()),
(3050, 3000, '抄送我的', 'C', '/workflow/cc', 'workflow/cc/index', 'wf:cc', 'Message', 5, 1, 1, NOW()),
(3060, 3000, '流程监控', 'C', '/workflow/monitor', 'workflow/monitor/index', 'wf:monitor', 'DataAnalysis', 6, 1, 1, NOW()),

(4000, 0, '任务调度', 'M', '/job', NULL, NULL, 'AlarmClock', 3, 1, 1, NOW()),
(4010, 4000, '任务管理', 'C', '/job/list', 'job/list/index', 'job:list', 'Cpu', 1, 1, 1, NOW()),
(4011, 4010, '新增任务', 'F', NULL, NULL, 'job:add', NULL, 1, 1, 1, NOW()),
(4012, 4010, '编辑任务', 'F', NULL, NULL, 'job:edit', NULL, 2, 1, 1, NOW()),
(4013, 4010, '删除任务', 'F', NULL, NULL, 'job:delete', NULL, 3, 1, 1, NOW()),
(4014, 4010, '执行任务', 'F', NULL, NULL, 'job:trigger', NULL, 4, 1, 1, NOW()),
(4020, 4000, '执行日志', 'C', '/job/log', 'job/log/index', 'job:log:list', 'Document', 2, 1, 1, NOW()),

(5000, 0, '数据批处理', 'M', '/data', NULL, NULL, 'UploadFilled', 4, 1, 1, NOW()),
(5010, 5000, '异步任务', 'C', '/data/task', 'data/task/index', 'data:task:list', 'Files', 1, 1, 1, NOW()),
(5011, 5010, '删除任务', 'F', NULL, NULL, 'data:task:delete', NULL, 1, 1, 1, NOW()),

(6000, 0, '系统监控', 'M', '/monitor', NULL, NULL, 'Monitor', 5, 1, 1, NOW()),
(6010, 6000, '服务监控', 'C', '/monitor/server', 'monitor/server/index', 'monitor:server', 'Odometer', 1, 1, 1, NOW());

INSERT IGNORE INTO sys_role_menu (role_id, menu_id) SELECT 1, id FROM sys_menu;

INSERT IGNORE INTO sys_role_menu (role_id, menu_id) VALUES
(2, 1000), (2, 3000), (2, 3020), (2, 3030), (2, 3040), (2, 3050),
(3, 1000), (3, 3000), (3, 3020), (3, 3030), (3, 3040), (3, 3050),
(4, 1000), (4, 3000), (4, 3020), (4, 3030), (4, 3040), (4, 3050);

INSERT IGNORE INTO sys_dict_type (id, name, type, status, remark, create_time) VALUES
(1, '用户性别', 'sys_user_sex', 1, '用户性别列表', NOW()),
(2, '通知类型', 'sys_notice_type', 1, '通知公告类型', NOW()),
(3, '系统开关', 'sys_yes_no', 1, '通用是/否', NOW());

INSERT IGNORE INTO sys_dict_data (id, dict_type, label, value, sort, tag, status, create_time) VALUES
(1, 'sys_user_sex', '男', '0', 1, 'primary', 1, NOW()),
(2, 'sys_user_sex', '女', '1', 2, 'success', 1, NOW()),
(3, 'sys_user_sex', '未知', '2', 3, 'info', 1, NOW()),
(4, 'sys_notice_type', '通知', '1', 1, 'primary', 1, NOW()),
(5, 'sys_notice_type', '公告', '2', 2, 'warning', 1, NOW()),
(6, 'sys_yes_no', '是', '1', 1, 'success', 1, NOW()),
(7, 'sys_yes_no', '否', '0', 2, 'info', 1, NOW());

INSERT IGNORE INTO sys_config (id, name, config_key, config_value, remark, create_time, update_time) VALUES
(1, '系统名称', 'sys.site.name', '通用后台管理系统', '显示在登录页和顶栏', NOW(), NOW()),
(2, '初始密码', 'sys.user.initPassword', 'admin123', '新建用户与导入用户默认密码', NOW(), NOW());

INSERT IGNORE INTO sys_notice (id, title, type, content, status, create_by, create_time) VALUES
(1, '欢迎使用通用后台管理系统', 1, '系统包含权限管理、工作流、任务调度与数据批处理等通用能力，可通过菜单自由扩展业务模块。', 1, 'admin', NOW());