const BASE = process.env.BASE || 'http://127.0.0.1:8081/api'

let passed = 0
let failed = 0

function ok(name, condition, extra = '') {
  if (condition) {
    passed++
    console.log(`  PASS  ${name}${extra ? ' — ' + extra : ''}`)
  } else {
    failed++
    console.log(`  FAIL  ${name}${extra ? ' — ' + extra : ''}`)
  }
}

async function call(method, path, token, body) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const res = await fetch(`${BASE}${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body)
  })
  const text = await res.text()
  let json
  try {
    json = text ? JSON.parse(text) : {}
  } catch {
    json = { raw: text }
  }
  return { status: res.status, ...json }
}

async function login(username, password = 'admin123') {
  const r = await call('POST', '/auth/login', null, { username, password })
  ok(`login ${username}`, r.code === 200 && !!r.data?.accessToken, r.msg)
  return r.data
}

async function main() {
  console.log('\n== 认证与权限 ==')
  const admin = await login('admin')
  const me = await call('GET', '/auth/me', admin.accessToken)
  ok('me 返回权限列表', me.code === 200 && Array.isArray(me.data.perms) && me.data.perms.length > 20,
    `perms=${me.data?.perms?.length}`)
  const menus = await call('GET', '/auth/menus', admin.accessToken)
  ok('动态菜单树', menus.code === 200 && menus.data.length >= 5, `roots=${menus.data?.length}`)

  const users = await call('GET', '/system/users?page=1&size=10', admin.accessToken)
  ok('用户分页', users.code === 200 && users.data.total >= 4, `total=${users.data?.total}`)

  const wangwu = await login('wangwu')
  const denied = await call('GET', '/system/users?page=1&size=10', wangwu.accessToken)
  ok('普通员工访问用户管理被拒绝', denied.code === 403, `code=${denied.code}`)

  console.log('\n== 工作流：5 天请假（会经过人事复核 + 抄送）==')
  const defs = await call('GET', '/wf/definitions?page=1&size=10', admin.accessToken)
  ok('流程定义列表', defs.code === 200 && defs.data.total >= 1)
  const leave = defs.data.records.find(d => d.code === 'leave')
  ok('存在请假流程定义', !!leave)

  const start = await call('POST', '/wf/instances', wangwu.accessToken, {
    definitionId: leave.id,
    title: '请假测试-5天',
    formData: JSON.stringify({ days: 5, reason: '家中有事，需要处理' })
  })
  ok('发起请假流程', start.code === 200 && start.data > 0, `instanceId=${start.data}`)
  const instanceId = start.data

  const zhangsan = await login('zhangsan')
  const zTodo = await call('GET', '/wf/tasks/todo?page=1&size=20', zhangsan.accessToken)
  const zTask = zTodo.data.records.find(t => t.instanceId === instanceId)
  ok('部门经理收到待办', !!zTask)
  const zApprove = await call('POST', `/wf/tasks/${zTask.id}/approve`, zhangsan.accessToken, { comment: '同意' })
  ok('部门经理审批通过', zApprove.code === 200, zApprove.msg)

  const lisi = await login('lisi')
  const lTodo = await call('GET', '/wf/tasks/todo?page=1&size=20', lisi.accessToken)
  const lTask = lTodo.data.records.find(t => t.instanceId === instanceId)
  ok('条件 days>3 触发人事复核', !!lTask)

  const lApprove = await call('POST', `/wf/tasks/${lTask.id}/approve`, lisi.accessToken, { comment: '复核通过' })
  ok('人事复核通过', lApprove.code === 200, lApprove.msg)

  const detail = await call('GET', `/wf/instances/${instanceId}`, admin.accessToken)
  ok('流程最终状态 APPROVED', detail.data?.instance?.status === 'APPROVED', detail.data?.instance?.status)
  const ccAdmin = (detail.data?.ccs || []).some(c => c.userId === 1)
  ok('抄送管理员已生成', ccAdmin)
  ok('审批记录完整', (detail.data?.records || []).length >= 5, `records=${detail.data?.records?.length}`)

  const zDone = await call('GET', '/wf/tasks/done?page=1&size=20', zhangsan.accessToken)
  ok('部门经理已办列表', zDone.data.records.some(t => t.instanceId === instanceId))

  console.log('\n== 工作流：2 天请假（跳过人事复核）==')
  const start2 = await call('POST', '/wf/instances', wangwu.accessToken, {
    definitionId: leave.id,
    title: '请假测试-2天',
    formData: JSON.stringify({ days: 2, reason: '短事假' })
  })
  const instanceId2 = start2.data
  const zTodo2 = await call('GET', '/wf/tasks/todo?page=1&size=20', zhangsan.accessToken)
  const zTask2 = zTodo2.data.records.find(t => t.instanceId === instanceId2)
  await call('POST', `/wf/tasks/${zTask2.id}/approve`, zhangsan.accessToken, { comment: '同意' })
  const detail2 = await call('GET', `/wf/instances/${instanceId2}`, admin.accessToken)
  const skipped = (detail2.data?.records || []).some(r => r.action === 'SKIP')
  ok('2 天请假跳过人事复核', skipped && detail2.data.instance.status === 'APPROVED')

  console.log('\n== 驳回与撤回 ==')
  const start3 = await call('POST', '/wf/instances', wangwu.accessToken, {
    definitionId: leave.id, title: '请假测试-驳回', formData: JSON.stringify({ days: 1, reason: '驳回测试' })
  })
  const zTodo3 = await call('GET', '/wf/tasks/todo?page=1&size=20', zhangsan.accessToken)
  const zTask3 = zTodo3.data.records.find(t => t.instanceId === start3.data)
  const reject = await call('POST', `/wf/tasks/${zTask3.id}/reject`, zhangsan.accessToken, { comment: '材料不全' })
  ok('审批驳回', reject.code === 200)
  const detail3 = await call('GET', `/wf/instances/${start3.data}`, admin.accessToken)
  ok('驳回后状态 REJECTED', detail3.data?.instance?.status === 'REJECTED')

  const start4 = await call('POST', '/wf/instances', wangwu.accessToken, {
    definitionId: leave.id, title: '请假测试-撤回', formData: JSON.stringify({ days: 1, reason: '撤回测试' })
  })
  const cancel = await call('POST', `/wf/instances/${start4.data}/cancel`, wangwu.accessToken)
  ok('发起人撤回', cancel.code === 200)
  const detail4 = await call('GET', `/wf/instances/${start4.data}`, admin.accessToken)
  ok('撤回后状态 CANCELLED', detail4.data?.instance?.status === 'CANCELLED')

  console.log('\n== 转办与加签 ==')
  const start5 = await call('POST', '/wf/instances', wangwu.accessToken, {
    definitionId: leave.id, title: '请假测试-加签', formData: JSON.stringify({ days: 1, reason: '加签测试' })
  })
  const zTodo5 = await call('GET', '/wf/tasks/todo?page=1&size=20', zhangsan.accessToken)
  const zTask5 = zTodo5.data.records.find(t => t.instanceId === start5.data)
  const addSign = await call('POST', `/wf/tasks/${zTask5.id}/add-sign`, zhangsan.accessToken,
    { userIds: [3], comment: '请人事一起看' })
  ok('加签成功', addSign.code === 200, addSign.msg)
  const lTodo5 = await call('GET', '/wf/tasks/todo?page=1&size=20', lisi.accessToken)
  ok('被加签人收到待办', lTodo5.data.records.some(t => t.instanceId === start5.data))
  const transfer = await call('POST', `/wf/tasks/${zTask5.id}/transfer`, zhangsan.accessToken,
    { userId: 4, comment: '请王五处理' })
  ok('转办成功', transfer.code === 200, transfer.msg)

  console.log('\n== 任务调度 ==')
  const jobs = await call('GET', '/job/definitions?page=1&size=10', admin.accessToken)
  const demoJob = jobs.data.records.find(j => j.handler === 'demo')
  const trigger = await call('POST', `/job/definitions/${demoJob.id}/trigger`, admin.accessToken)
  ok('手动触发调度任务', trigger.code === 200)
  await new Promise(r => setTimeout(r, 3500))
  const jobLogs = await call('GET', `/job/logs?jobId=${demoJob.id}&page=1&size=10`, admin.accessToken)
  const latest = jobLogs.data.records[0]
  ok('调度执行成功（2 分片）', latest?.status === 'SUCCESS', `status=${latest?.status}, duration=${latest?.duration}ms`)
  ok('分片日志包含两条', (latest?.message || '').split('\n').filter(l => l.includes('分片')).length >= 4,
    (latest?.message || '').replace(/\n/g, ' | ').slice(0, 120))

  console.log('\n== 数据导出 ==')
  const exp = await call('POST', '/data/export/users', admin.accessToken)
  ok('提交导出任务', exp.code === 200 && exp.data > 0, `taskId=${exp.data}`)
  await new Promise(r => setTimeout(r, 2500))
  const tasks = await call('GET', '/data/tasks?page=1&size=10', admin.accessToken)
  const exportTask = tasks.data.records.find(t => t.id === exp.data)
  ok('导出任务成功', exportTask?.status === 'SUCCESS', `rows=${exportTask?.totalRows}`)
  ok('导出文件可下载', !!exportTask?.resultPath)

  console.log('\n== 监控 ==')
  const dash = await call('GET', '/monitor/dashboard', admin.accessToken)
  ok('仪表盘统计', dash.code === 200 && dash.data.userCount >= 4, `users=${dash.data?.userCount}`)
  const server = await call('GET', '/monitor/server', admin.accessToken)
  ok('服务监控', server.code === 200 && server.data.database === 'UP', `db=${server.data?.database}`)

  console.log(`\n===== 结果：通过 ${passed} 项，失败 ${failed} 项 =====`)
  if (failed > 0) process.exit(1)
}

main().catch(e => {
  console.error('SMOKE ERROR:', e)
  process.exit(1)
})