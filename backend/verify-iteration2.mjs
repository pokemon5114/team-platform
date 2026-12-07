/**
 * 第二次迭代新增功能 API 验证脚本
 * 用法:后端启动后执行 node backend/verify-iteration2.mjs
 */
const BASE = 'http://localhost:8080/api/v1'

let pass = 0
let fail = 0
const check = (name, cond, extra = '') => {
  if (cond) { pass++; console.log(`  PASS  ${name}`) }
  else { fail++; console.log(`  FAIL  ${name} ${extra}`) }
}

async function login(username, password) {
  const res = await fetch(`${BASE}/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password }),
  })
  const json = await res.json()
  return json.data?.token
}

async function api(token, path, options = {}) {
  const res = await fetch(`${BASE}${path}`, {
    ...options,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(options.headers || {}),
    },
  })
  const text = await res.text()
  try { return JSON.parse(text) } catch { return text }
}

const run = async () => {
  console.log('\n=== 1. 健康检查与登录 ===')
  const health = await api(null, '/health')
  check('健康检查返回 UP', health?.data?.status === 'UP')

  const student = await login('student001', 'student123')
  const student2 = await login('student002', 'student123')
  const teacher = await login('teacher01', 'teacher123')
  const admin = await login('admin', 'admin123')
  check('学生登录成功', !!student)
  check('教师登录成功', !!teacher)
  check('管理员登录成功', !!admin)

  console.log('\n=== 2. 竞赛管理 CRUD(管理员) ===')
  const compCreate = await api(admin, '/competitions', {
    method: 'POST',
    body: JSON.stringify({
      name: '验证用竞赛', description: '流水线验证创建的竞赛',
      signUpStart: '2026-01-01T00:00:00', signUpEnd: '2026-12-31T23:59:59', maxTeamSize: 5,
    }),
  })
  const compId = compCreate?.data?.id
  check('管理员新增竞赛', !!compId, JSON.stringify(compCreate))
  const compList = await api(student, '/competitions')
  check('竞赛列表可公开读取', (compList?.data?.length || 0) > 0)
  const compUpdate = await api(admin, `/competitions/${compId}`, {
    method: 'PUT',
    body: JSON.stringify({
      name: '验证用竞赛(已改)', description: '已更新',
      signUpStart: '2026-01-01T00:00:00', signUpEnd: '2026-12-31T23:59:59', maxTeamSize: 6,
    }),
  })
  check('管理员修改竞赛', compUpdate?.data?.name === '验证用竞赛(已改)', JSON.stringify(compUpdate?.message))
  const compDenied = await api(student, `/competitions/${compId}`, { method: 'DELETE' })
  check('学生删除竞赛被拒绝(403)', compDenied?.code === 403, JSON.stringify(compDenied))
  const compDel = await api(admin, `/competitions/${compId}`, { method: 'DELETE' })
  check('管理员删除竞赛', compDel?.code === 200, JSON.stringify(compDel))

  console.log('\n=== 3. 技能标签库 CRUD(管理员) ===')
  const tagCreate = await api(admin, '/skills', {
    method: 'POST', body: JSON.stringify({ tagName: '验证标签', category: '测试' }),
  })
  const tagId = tagCreate?.data?.id
  check('管理员新增标签', !!tagId, JSON.stringify(tagCreate))
  const tagUpdate = await api(admin, `/skills/${tagId}`, {
    method: 'PUT', body: JSON.stringify({ tagName: '验证标签2', category: '测试' }),
  })
  check('管理员修改标签', tagUpdate?.data?.tagName === '验证标签2', JSON.stringify(tagUpdate?.message))
  const tagDel = await api(admin, `/skills/${tagId}`, { method: 'DELETE' })
  check('管理员删除标签', tagDel?.code === 200, JSON.stringify(tagDel))
  const tagDenied = await api(student, '/skills', {
    method: 'POST', body: JSON.stringify({ tagName: '越权标签', category: 'x' }),
  })
  check('学生新增标签被拒绝(403)', tagDenied?.code === 403, JSON.stringify(tagDenied))

  console.log('\n=== 4. 教师反馈 ===')
  // 教师指导的项目
  const tProjects = await api(teacher, '/projects?pageSize=50')
  const teacherProject = (tProjects?.data?.list || []).find(p => p.creatorId)
  const projectId = teacherProject?.id || (tProjects?.data?.list || [])[0]?.id
  const fbCreate = await api(teacher, `/projects/${projectId}/feedbacks`, {
    method: 'POST',
    body: JSON.stringify({ content: '验证反馈内容', suggestion: '验证改进建议', score: 5 }),
  })
  check('教师提交反馈', fbCreate?.code === 200, JSON.stringify(fbCreate))
  const fbList = await api(teacher, '/feedbacks/mine')
  check('教师查看我的反馈', (fbList?.data?.length || 0) > 0, JSON.stringify(fbList?.message))
  const fbByProject = await api(teacher, `/projects/${projectId}/feedbacks`)
  check('按项目查询反馈', fbByProject?.code === 200, JSON.stringify(fbByProject?.message))
  const fbDenied = await api(student, `/projects/${projectId}/feedbacks`, {
    method: 'POST', body: JSON.stringify({ content: '学生越权反馈', score: 1 }),
  })
  check('学生提交反馈被拒绝(403)', fbDenied?.code === 403, JSON.stringify(fbDenied))

  console.log('\n=== 5. 成果管理与文件上传 ===')
  const achList = await api(student, '/achievements?pageSize=20')
  check('成果列表非空', (achList?.data?.list?.length || 0) > 0)
  const withFile = (achList?.data?.list || []).filter(a => a.filePath)
  check('演示成果带附件', withFile.length > 0, `count=${withFile.length}`)

  // 找一个当前学生有权限的项目(自己参与的项目)
  const myProjects = await api(student, '/projects?pageSize=50')
  const myProject = (myProjects?.data?.list || [])[0]
  const achCreate = await api(student, '/achievements', {
    method: 'POST',
    body: JSON.stringify({ name: '验证成果', category: 'DOCUMENT', description: '验证用' }),
  })
  const achId = achCreate?.data?.id
  check('创建成果', !!achId, JSON.stringify(achCreate))

  const form = new FormData()
  form.append('file', new Blob(['验证附件内容 line1\nline2'], { type: 'text/plain' }), 'verify.txt')
  const up = await fetch(`${BASE}/achievements/${achId}/file`, {
    method: 'POST', headers: { Authorization: `Bearer ${student}` }, body: form,
  })
  const upJson = await up.json()
  check('上传成果附件', !!upJson?.data?.filePath, JSON.stringify(upJson))

  const dl = await fetch(`${BASE}/achievements/${achId}/download`, {
    headers: { Authorization: `Bearer ${student}` },
  })
  const dlText = await dl.text()
  check('下载成果附件内容正确', dlText.includes('验证附件内容'), dlText.slice(0, 60))
  check('下载响应含 Content-Disposition', !!dl.headers.get('content-disposition'))

  const achDel = await api(student, `/achievements/${achId}`, { method: 'DELETE' })
  check('删除成果', achDel?.code === 200, JSON.stringify(achDel))

  console.log('\n=== 6. 内容举报与管理员审核 ===')
  const teams = await api(student, '/teams?pageSize=5')
  const team = teams?.data?.list?.[0]
  const report = await api(student, '/reports', {
    method: 'POST',
    body: JSON.stringify({
      targetType: 'TEAM', targetId: String(team.id), targetName: team.name,
      reason: '验证举报', detail: '验证举报详情',
    }),
  })
  check('学生提交举报', report?.code === 200, JSON.stringify(report))
  const reportId = report?.data?.id
  const overview = await api(admin, '/admin/overview')
  check('管理员数据概览返回指标', !!overview?.data, JSON.stringify(overview?.data))
  check('概览含用户数', typeof overview?.data?.userCount === 'number', JSON.stringify(overview?.data))
  const reports = await api(admin, '/admin/reports?pageSize=20')
  check('管理员查看举报列表', (reports?.data?.list?.length || 0) > 0)
  const handle = await api(admin, `/admin/reports/${reportId}`, {
    method: 'PUT', body: JSON.stringify({ status: 'RESOLVED', handleNote: '验证已处理' }),
  })
  check('管理员处理举报', handle?.code === 200, JSON.stringify(handle))
  const myReports = await api(student, '/reports/mine')
  check('学生查看自己的举报', myReports?.code === 200, JSON.stringify(myReports?.message))
  const reportDenied = await api(student, '/admin/overview')
  check('学生访问管理后台被拒绝(403)', reportDenied?.code === 403)

  console.log('\n=== 7. 通知(未读筛选与实时通道) ===')
  const notif = await api(student, '/notifications?pageSize=10')
  check('通知列表可读', notif?.code === 200)
  const unread = await api(student, '/notifications?unreadOnly=true&pageSize=50')
  const all = await api(student, '/notifications?pageSize=50')
  check('未读筛选返回不多于全部', (unread?.data?.total || 0) <= (all?.data?.total || 0))
  const uc = await api(student, '/notifications/unread-count')
  check('未读计数接口', typeof uc?.data === 'number', JSON.stringify(uc))
  const markAll = await api(student, '/notifications/read-all', { method: 'PUT' })
  check('批量标记已读', markAll?.code === 200)
  const ucAfter = await api(student, '/notifications/unread-count')
  check('标记后未读数归零', ucAfter?.data === 0)

  console.log('\n=== 8. WebSocket 端点可达性 ===')
  // 握手走的是 WebSocket 协议,这里用普通 GET 验证路径存在(非 404 即可)
  const wsRes = await fetch('http://localhost:8080/ws/notification')
  check('WebSocket 路径已注册(非 404)', wsRes.status !== 404, `status=${wsRes.status}`)

  console.log('\n=== 9. 角色越权校验 ===')
  const teacherAdmin = await api(teacher, '/admin/overview')
  check('教师访问管理后台被拒绝(403)', teacherAdmin?.code === 403, JSON.stringify(teacherAdmin))
  const studentCompetition = await api(student, '/competitions', {
    method: 'POST', body: JSON.stringify({ name: 'x' }),
  })
  check('学生新增竞赛被拒绝(403)', studentCompetition?.code === 403, JSON.stringify(studentCompetition))
  const student2Ach = await api(student2, '/achievements/mine')
  check('学生可查询自己的成果', student2Ach?.code === 200)

  console.log(`\n================ 结果:通过 ${pass} / 失败 ${fail} ================\n`)
  process.exit(fail === 0 ? 0 : 1)
}

run().catch(e => { console.error('验证脚本异常:', e); process.exit(1) })
