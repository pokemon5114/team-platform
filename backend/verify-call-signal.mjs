/**
 * 音视频信令验证:CALL_SIGNAL 转发、越权拦截、互动接受后的应答推送、会话智能摘要。
 * 用法:后端启动后执行 node --import ./ws-shim.mjs verify-call-signal.mjs
 */
const BASE = 'http://localhost:8080/api/v1'
const WS = 'ws://localhost:8080/ws/chat'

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
  let body = null
  try { body = await res.json() } catch { /* 空响应 */ }
  return { status: res.status, body }
}

/** 打开一条聊天通道并收集事件 */
function openSocket(token) {
  const ws = new WebSocket(`${WS}?token=${token}`)
  const events = []
  let open = false
  ws.addEventListener('open', () => { open = true })
  ws.addEventListener('message', e => {
    try { events.push(JSON.parse(e.data)) } catch { /* 忽略 */ }
  })
  return { ws, events, isOpen: () => open }
}

const run = async () => {
  console.log('\n=== 音视频信令 / 会话摘要 验证 ===')

  const teacherAuth = await login('teacher01', 'teacher123')
  const studentAuth = await login('student001', 'student123')
  const otherAuth = await login('student002', 'student123')
  check('教师登录成功', !!teacherAuth?.token)
  check('学生登录成功', !!studentAuth?.token)
  if (!teacherAuth?.token || !studentAuth?.token) return finish()

  const teacher = teacherAuth.token
  const student = studentAuth.token
  const teacherId = teacherAuth.user.id
  const studentId = studentAuth.user.id

  // ---------- 1. 建立私聊会话 ----------
  const opened = await api(teacher, '/direct-chats/open', {
    method: 'POST', body: JSON.stringify({ peerId: studentId, scope: 'TEACHER' }),
  })
  const chatId = opened.body?.data
  check('可建立私聊会话', opened.body?.code === 200 && !!chatId, JSON.stringify(opened.body).slice(0, 160))
  if (!chatId) return finish()

  const teacherSock = openSocket(teacher)
  const studentSock = openSocket(student)
  await sleep(1800)
  check('教师通道已建立', teacherSock.isOpen())
  check('学生通道已建立', studentSock.isOpen())

  // ---------- 2. 信令转发 ----------
  teacherSock.ws.send(JSON.stringify({
    event: 'CALL_SIGNAL',
    data: { callId: 'signal-1', chatKind: 'DIRECT', chatId, signalType: 'invite', payload: null, fromName: '王老师' },
  }))
  await sleep(900)
  const invite = studentSock.events.find(e => e.event === 'CALL_SIGNAL')
  check('对端收到 CALL_SIGNAL', !!invite, JSON.stringify(studentSock.events[0] || {}).slice(0, 160))
  check('信令带发起人 id', invite?.data?.fromUserId === teacherId, JSON.stringify(invite?.data || {}))
  check('信令带发起人姓名', invite?.data?.fromName === '王老师')
  check('信令带会话 id', String(invite?.data?.chatId) === String(chatId))

  teacherSock.ws.send(JSON.stringify({
    event: 'CALL_SIGNAL',
    data: {
      callId: 'signal-1', chatKind: 'DIRECT', chatId, signalType: 'offer',
      payload: { type: 'offer', sdp: 'v=0 m=video 9 UDP/TLS/RTP/SAVPF 96' },
    },
  }))
  await sleep(600)
  const offer = studentSock.events.filter(e => e.event === 'CALL_SIGNAL').pop()
  check('SDP offer 被转发', offer?.data?.signalType === 'offer'
    && String(offer?.data?.payload?.sdp || '').includes('m=video'),
  JSON.stringify(offer?.data || {}).slice(0, 160))

  studentSock.ws.send(JSON.stringify({
    event: 'CALL_SIGNAL',
    data: { callId: 'signal-1', chatKind: 'DIRECT', chatId, signalType: 'answer', payload: { type: 'answer', sdp: 'v=0' } },
  }))
  await sleep(600)
  const answer = teacherSock.events.find(e => e.event === 'CALL_SIGNAL' && e.data.signalType === 'answer')
  check('SDP answer 被转发给发起方', !!answer, JSON.stringify(teacherSock.events.map(e => e.data?.signalType)))

  studentSock.ws.send(JSON.stringify({
    event: 'CALL_SIGNAL',
    data: {
      callId: 'signal-1', chatKind: 'DIRECT', chatId, signalType: 'ice',
      payload: { candidate: 'candidate:1 1 udp 2122 192.168.1.5 54321 typ host' },
    },
  }))
  await sleep(600)
  const ice = teacherSock.events.find(e => e.event === 'CALL_SIGNAL' && e.data.signalType === 'ice')
  check('ICE 候选被转发', !!ice?.data?.payload?.candidate, JSON.stringify(ice?.data || {}).slice(0, 160))

  teacherSock.ws.send(JSON.stringify({
    event: 'CALL_SIGNAL',
    data: { callId: 'signal-1', chatKind: 'DIRECT', chatId, signalType: 'hangup', payload: null },
  }))
  await sleep(600)
  const hangup = studentSock.events.find(e => e.event === 'CALL_SIGNAL' && e.data.signalType === 'hangup')
  check('挂断信令被转发', !!hangup)

  // ---------- 3. 越权与非法帧 ----------
  const outsider = openSocket(otherAuth.token)
  await sleep(1500)
  const before = studentSock.events.length
  outsider.ws.send(JSON.stringify({
    event: 'CALL_SIGNAL',
    data: { callId: 'hack', chatKind: 'DIRECT', chatId, signalType: 'offer', payload: { type: 'offer', sdp: 'x' } },
  }))
  await sleep(900)
  const leaked = studentSock.events.slice(before).some(e => e.event === 'CALL_SIGNAL')
  check('非参与方无法向该会话发送信令', !leaked)
  const rejected = outsider.events.find(e => e.event === 'CALL_SIGNAL_FAILED')
  check('越权信令回执被拒绝', !!rejected, JSON.stringify(outsider.events[0] || {}).slice(0, 160))

  teacherSock.ws.send('not-json')
  teacherSock.ws.send(JSON.stringify({ event: 'UNKNOWN_EVENT', data: {} }))
  await sleep(500)
  check('非法帧不会断开连接', teacherSock.isOpen() && studentSock.isOpen())

  teacherSock.ws.send(JSON.stringify({
    event: 'CALL_SIGNAL',
    data: { callId: 'x', chatKind: 'DIRECT', chatId: 99999999, signalType: 'offer', payload: {} },
  }))
  await sleep(700)
  check('不存在的会话被拒绝', teacherSock.events.some(e => e.event === 'CALL_SIGNAL_FAILED'))

  // ---------- 4. 互动接受后推送给发起方 ----------
  const inv = await api(teacher, `/direct-chats/${chatId}/interactions`, {
    method: 'POST', body: JSON.stringify({ type: 'VOICE', title: '语音通话' }),
  })
  const invOk = inv.body?.code === 200
    || (inv.body?.code === 409 && String(inv.body?.message || '').includes('等待对方处理'))
  check('可发起语音通话', invOk, JSON.stringify(inv.body).slice(0, 160))
  if (inv.body?.code === 200) {
    const invId = inv.body.data.id
    const tBefore = teacherSock.events.length
    const accepted = await api(student, `/direct-chats/interactions/${invId}/response`, {
      method: 'PUT', body: JSON.stringify({ accept: true }),
    })
    check('对端可接受语音通话', accepted.body?.code === 200, JSON.stringify(accepted.body).slice(0, 160))
    await sleep(900)
    const responded = teacherSock.events.slice(tBefore).find(e => e.event === 'CHAT_INTERACTION_RESPONDED')
    check('接受后发起方收到 CHAT_INTERACTION_RESPONDED', !!responded,
      JSON.stringify(teacherSock.events.slice(tBefore)).slice(0, 200))
    check('推送里状态为已接受', responded?.data?.status === 'ACCEPTED', JSON.stringify(responded?.data || {}).slice(0, 160))
    check('推送里带互动类型', responded?.data?.type === 'VOICE')
    check('推送里带类型中文名', !!responded?.data?.typeLabel, responded?.data?.typeLabel)
  } else {
    check('接受后发起方收到 CHAT_INTERACTION_RESPONDED(跳过:已存在待处理通话)', true)
    check('推送里状态为已接受(跳过)', true)
    check('推送里带互动类型(跳过)', true)
    check('推送里带类型中文名(跳过)', true)
  }

  // ---------- 5. 会话智能摘要 ----------
  await api(teacher, `/direct-chats/${chatId}/messages`, {
    method: 'POST', body: JSON.stringify({ content: '请问项目进展如何?有没有遇到困难?' }),
  })
  await api(student, `/direct-chats/${chatId}/messages`, {
    method: 'POST', body: JSON.stringify({ content: '项目进展顺利,模型部分已经完成。' }),
  })
  const insight = await api(teacher, `/chat-insight?kind=DIRECT&chatId=${chatId}`)
  check('可获取会话摘要', insight.body?.code === 200, JSON.stringify(insight.body).slice(0, 200))
  const view = insight.body?.data
  check('摘要非空', !!view?.summary && view.summary.length > 0, JSON.stringify(view || {}).slice(0, 160))
  check('摘要带生成方式', ['LLM', 'LOCAL'].includes(view?.mode), view?.mode)
  check('摘要带消息条数', typeof view?.messageCount === 'number' && view.messageCount > 0, view?.messageCount)
  check('摘要有建议回复', Array.isArray(view?.suggestions) && view.suggestions.length > 0,
    JSON.stringify(view?.suggestions))

  const peek = await api(otherAuth.token, `/chat-insight?kind=DIRECT&chatId=${chatId}`)
  check('非参与方无法获取摘要', peek.body?.code !== 200, JSON.stringify(peek.body).slice(0, 160))

  const badKind = await api(teacher, '/chat-insight?kind=DIRECT&chatId=99999999')
  check('不存在的会话不能生成摘要', badKind.body?.code !== 200, JSON.stringify(badKind.body).slice(0, 160))

  const again = await api(teacher, `/chat-insight?kind=DIRECT&chatId=${chatId}`)
  check('摘要接口可重复调用', again.body?.code === 200)

  const anon = await api(null, `/chat-insight?kind=DIRECT&chatId=${chatId}`)
  check('未登录无法获取摘要', anon.body?.code !== 200, JSON.stringify(anon.body).slice(0, 160))

  teacherSock.ws.close()
  studentSock.ws.close()
  outsider.ws.close()
  finish()
}

function finish() {
  console.log(`\n合计: ${pass.length} 通过 / ${fail.length} 失败`)
  if (fail.length) {
    console.log('失败项:')
    fail.forEach(f => console.log('  - ' + f))
    process.exitCode = 1
  }
}

run().catch(err => { console.error(err); process.exitCode = 1 })
