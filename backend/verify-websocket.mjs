/**
 * WebSocket 实时通知端到端验证
 * 用法:后端启动后执行 node backend/verify-websocket.mjs
 */
const BASE = 'http://localhost:8080/api/v1'
const WS = 'ws://localhost:8080/ws/notification'

const pass = []
const fail = []
const check = (name, cond, extra = '') => {
  ;(cond ? pass : fail).push(name)
  console.log(`  ${cond ? 'PASS' : 'FAIL'}  ${name}${cond ? '' : ' ' + extra}`)
}

const sleep = ms => new Promise(r => setTimeout(r, ms))

async function login(username, password) {
  const res = await fetch(`${BASE}/auth/login`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password }),
  })
  return (await res.json()).data
}

async function api(token, path, options = {}) {
  const res = await fetch(`${BASE}${path}`, {
    ...options,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
  })
  return res.json()
}

const run = async () => {
  console.log('\n=== WebSocket 实时通知验证 ===')
  const studentAuth = await login('student001', 'student123')
  const teacherAuth = await login('teacher01', 'teacher123')
  const student = studentAuth.token
  const teacher = teacherAuth.token
  const studentId = studentAuth.user?.id

  // 1. 建立 WebSocket 连接
  const ws = new WebSocket(`${WS}?token=${student}`)
  const received = []
  let opened = false
  ws.addEventListener('open', () => { opened = true })
  ws.addEventListener('message', e => {
    try { received.push(JSON.parse(e.data)) } catch { received.push({ raw: e.data }) }
  })
  ws.addEventListener('error', e => console.log('  [ws error]', e.message))

  await sleep(2500)
  check('WebSocket 握手成功', opened)

  // 2. 触发一个会产生通知的业务动作:教师对学生参与的项目提交反馈
  //    通知接收方为项目创建者 / 团队负责人,因此需挑选学生参与的项目
  const projects = await api(student, '/projects?pageSize=50')
  const list = projects?.data?.list || []
  const project = list.find(p => p.creatorId === studentId) || list[0]
  check('找到可反馈项目', !!project, `projects=${list.length}`)
  const fb = await api(teacher, `/projects/${project.id}/feedbacks`, {
    method: 'POST',
    body: JSON.stringify({ content: 'WebSocket 实时推送验证反馈', suggestion: '请继续完善原型', score: 4 }),
  })
  check('教师提交反馈成功', fb?.code === 200, JSON.stringify(fb))

  await sleep(2000)
  check('收到实时推送消息', received.length > 0, `received=${received.length}`)
  const evt = received.find(r => r.event === 'NOTIFICATION')
  check('推送事件类型为 NOTIFICATION', !!evt, JSON.stringify(received[0] || {}).slice(0, 160))
  check('推送内容含通知标题', !!(evt?.data?.title), JSON.stringify(evt?.data || {}).slice(0, 160))
  check('推送内容含通知正文', !!(evt?.data?.content), '')

  // 3. 未授权连接应被拒绝
  const bad = new WebSocket(WS)
  let badOpen = false
  let badClosed = false
  bad.addEventListener('open', () => { badOpen = true })
  bad.addEventListener('close', () => { badClosed = true })
  await sleep(2500)
  check('无 token 的连接被拒绝', !badOpen || badClosed, `open=${badOpen} closed=${badClosed}`)

  ws.close()
  bad.close()

  console.log(`\n================ 通过 ${pass.length} / 失败 ${fail.length} ================\n`)
  process.exit(fail.length === 0 ? 0 : 1)
}

run().catch(e => { console.error('异常:', e); process.exit(1) })
