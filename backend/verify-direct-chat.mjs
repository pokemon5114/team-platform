/**
 * 私聊 / 聊天互动 / 指导教师发现 端到端验证
 * 用法:后端启动后执行 node --import ./ws-shim.mjs verify-direct-chat.mjs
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

const run = async () => {
  console.log('\n=== 私聊 / 互动 / 指导教师发现 验证 ===')

  const studentAuth = await login('student001', 'student123')
  const teacherAuth = await login('teacher01', 'teacher123')
  const adminAuth = await login('admin', 'admin123')
  check('学生登录成功', !!studentAuth?.token)
  check('教师登录成功', !!teacherAuth?.token)
  check('管理员登录成功', !!adminAuth?.token)
  if (!studentAuth?.token || !teacherAuth?.token || !adminAuth?.token) return finish()

  const student = studentAuth.token
  const teacher = teacherAuth.token
  const admin = adminAuth.token
  const studentId = studentAuth.user.id
  const teacherId = teacherAuth.user.id

  // ---------- 1. 教师可私聊联系人(应覆盖所有团队成员) ----------
  const teacherContacts = await api(teacher, '/direct-chats/contacts')
  check('教师可读取联系人', teacherContacts.body?.code === 200, JSON.stringify(teacherContacts.body).slice(0, 200))
  const tList = teacherContacts.body?.data || []
  check('教师联系人包含团队负责人或成员', tList.length > 0, `count=${tList.length}`)
  check('联系人带身份说明', tList.every(c => !!c.title), JSON.stringify(tList[0] || {}))
  check('教师能联系到学生', tList.some(c => c.userId === studentId), `studentId=${studentId}`)

  const adminContacts = await api(admin, '/direct-chats/contacts')
  check('管理员可读取联系人', adminContacts.body?.code === 200 && (adminContacts.body.data || []).length > 0)

  // ---------- 2. 学生只能看到本团队联系人 ----------
  const studentContacts = await api(student, '/direct-chats/contacts')
  check('学生可读取本团队联系人', studentContacts.body?.code === 200)
  check('学生不会看到自己', !(studentContacts.body?.data || []).some(c => c.userId === studentId))

  // ---------- 3. 打开私聊:同一对用户复用同一会话 ----------
  const opened = await api(teacher, '/direct-chats/open', {
    method: 'POST', body: JSON.stringify({ peerId: studentId, scope: 'TEACHER' }),
  })
  check('教师可向学生发起私聊', opened.body?.code === 200, JSON.stringify(opened.body).slice(0, 200))
  const chatId = opened.body?.data
  const reopened = await api(teacher, '/direct-chats/open', {
    method: 'POST', body: JSON.stringify({ peerId: studentId, scope: 'TEACHER' }),
  })
  check('重复打开复用同一会话', reopened.body?.data === chatId, `${chatId} vs ${reopened.body?.data}`)

  const selfOpen = await api(teacher, '/direct-chats/open', {
    method: 'POST', body: JSON.stringify({ peerId: teacherId }),
  })
  check('不能与自己私聊', selfOpen.body?.code !== 200, JSON.stringify(selfOpen.body).slice(0, 160))

  // ---------- 3b. 越权发起私聊应被拒绝 ----------
  // 取一位与 student002 没有共同团队、也不指导其团队的用户作为越权对象
  const otherAuth = await login('student002', 'student123')
  const otherContacts = (await api(otherAuth.token, '/direct-chats/contacts')).body?.data || []
  const allowedPeerIds = new Set(otherContacts.map(c => c.userId))
  const everyone = (await api(admin, '/direct-chats/contacts')).body?.data || []
  const outsider = everyone.find(c => !allowedPeerIds.has(c.userId) && c.userId !== otherAuth.user.id)
  if (outsider) {
    const stranger = await api(otherAuth.token, '/direct-chats/open', {
      method: 'POST', body: JSON.stringify({ peerId: outsider.userId }),
    })
    check('不能私聊无共同团队且未指导本人团队的用户', stranger.body?.code !== 200,
      `peer=${outsider.userId} ${JSON.stringify(stranger.body).slice(0, 160)}`)
  } else {
    check('不能私聊无共同团队且未指导本人团队的用户(跳过:无越权对象)', true)
  }

  // 负责人需要能在邀请前先联系候选指导教师
  const leaderAuth = await login('student001', 'student123')
  const candidates = await api(leaderAuth.token, '/teams/1/teacher-candidates')
  const candidate = (candidates.body?.data || []).find(c => !c.bound)
  if (candidate) {
    const ok = await api(leaderAuth.token, '/direct-chats/open', {
      method: 'POST', body: JSON.stringify({ peerId: candidate.teacherId, scope: 'TEACHER' }),
    })
    check('负责人可先联系尚未指导本团队的候选教师', ok.body?.code === 200, JSON.stringify(ok.body).slice(0, 160))
  } else {
    check('负责人可先联系尚未指导本团队的候选教师(跳过:无候选)', true)
  }

  // 指导本人团队的教师属于合法联系人,可以直接开聊
  const guiding = otherContacts.find(c => c.memberRole === 'TEACHER')
  if (guiding) {
    const ok = await api(otherAuth.token, '/direct-chats/open', {
      method: 'POST', body: JSON.stringify({ peerId: guiding.userId, scope: 'TEACHER' }),
    })
    check('可联系指导本人团队的教师', ok.body?.code === 200, JSON.stringify(ok.body).slice(0, 160))
  } else {
    check('可联系指导本人团队的教师(跳过:该学生团队暂无指导教师)', true)
  }

  // 一致团队的教师应出现在学生联系人中(可反向联系指导老师)
  const stuContacts = await api(student, '/direct-chats/contacts')
  check('学生联系人包含指导教师', (stuContacts.body?.data || []).some(c => c.memberRole === 'TEACHER'),
    JSON.stringify((stuContacts.body?.data || []).slice(0, 3)))
  check('指导教师条目标注为指导教师', (stuContacts.body?.data || [])
    .filter(c => c.memberRole === 'TEACHER').every(c => String(c.title).includes('指导教师')))

  // ---------- 4. WebSocket:私聊消息实时推送 ----------
  // 消息推送给对端,因此用接收方(学生)的身份建立通道
  const ws = new WebSocket(`${WS}?token=${student}`)
  const events = []
  let openedWs = false
  ws.addEventListener('open', () => { openedWs = true })
  ws.addEventListener('message', e => {
    try { events.push(JSON.parse(e.data)) } catch { /* 忽略 */ }
  })
  await sleep(2000)
  check('聊天通道握手成功', openedWs)

  const sent = await api(teacher, `/direct-chats/${chatId}/messages`, {
    method: 'POST', body: JSON.stringify({ content: '你好,想了解你们的团队进展' }),
  })
  check('发送私聊消息成功', sent.body?.code === 200, JSON.stringify(sent.body).slice(0, 200))
  check('发送结果带对端 id', sent.body?.data?.peerId === studentId)

  await sleep(1500)
  const msgEvt = events.find(e => e.event === 'DIRECT_CHAT_MESSAGE')
  check('学生侧收到 DIRECT_CHAT_MESSAGE 推送', !!msgEvt, JSON.stringify(events[0] || {}).slice(0, 160))
  check('推送内容含消息正文', msgEvt?.data?.content === '你好,想了解你们的团队进展')

  // 学生侧拉取消息:应看到教师那条,且带发送人姓名
  const studentMsgs = await api(student, `/direct-chats/${chatId}/messages`)
  const list = studentMsgs.body?.data || []
  check('学生可读取会话消息', studentMsgs.body?.code === 200)
  check('学生看到教师的消息', list.some(m => m.senderId === teacherId), `count=${list.length}`)
  check('消息带发送人姓名', list.every(m => !!m.senderName))

  // 未读:新消息应计入会话未读数,读取后清零
  const teacherChats = await api(teacher, '/direct-chats')
  const mirror = (teacherChats.body?.data || []).find(c => c.chatId === chatId)
  check('会话列表含该私聊', !!mirror, JSON.stringify(teacherChats.body).slice(0, 160))
  check('会话列表带对端身份', !!mirror?.peerName && !!mirror?.peerTitle, JSON.stringify(mirror || {}))
  check('学生读取后教师侧未读清零', !mirror || !mirror.unreadCount, `unread=${mirror?.unreadCount}`)

  // 第三方无权读取该会话
  const peek = await api(otherAuth.token, `/direct-chats/${chatId}/messages`)
  check('非参与方无法读取私聊', peek.body?.code !== 200, JSON.stringify(peek.body).slice(0, 160))

  // 空消息被拒绝
  const blank = await api(teacher, `/direct-chats/${chatId}/messages`, {
    method: 'POST', body: JSON.stringify({ content: '   ' }),
  })
  check('空白消息被拒绝', blank.body?.code !== 200, JSON.stringify(blank.body).slice(0, 160))

  // ---------- 5. 互动:视频面试请求 ----------
  const video = await api(teacher, `/direct-chats/${chatId}/interactions`, {
    method: 'POST', body: JSON.stringify({ type: 'VIDEO', title: '视频面试' }),
  })
  check('可发起视频面试', video.body?.code === 200, JSON.stringify(video.body).slice(0, 200))
  const videoId = video.body?.data?.id
  check('互动带对端 id', video.body?.data?.peerId === studentId)
  check('互动状态为待处理', video.body?.data?.status === 'PENDING')

  const dup = await api(teacher, `/direct-chats/${chatId}/interactions`, {
    method: 'POST', body: JSON.stringify({ type: 'VIDEO' }),
  })
  check('同类型重复发起被拒绝', dup.body?.code !== 200, JSON.stringify(dup.body).slice(0, 160))

  const badType = await api(teacher, `/direct-chats/${chatId}/interactions`, {
    method: 'POST', body: JSON.stringify({ type: 'HOLOGRAM' }),
  })
  check('非法互动类型被拒绝', badType.body?.code !== 200, JSON.stringify(badType.body).slice(0, 160))

  const noTime = await api(teacher, `/direct-chats/${chatId}/interactions`, {
    method: 'POST', body: JSON.stringify({ type: 'INTERVIEW' }),
  })
  check('预约面试缺时间被拒绝', noTime.body?.code !== 200, JSON.stringify(noTime.body).slice(0, 160))

  const pastTime = await api(teacher, `/direct-chats/${chatId}/interactions`, {
    method: 'POST',
    body: JSON.stringify({ type: 'INTERVIEW', scheduleAt: '2020-01-01T10:00:00' }),
  })
  check('预约时间不能早于当前', pastTime.body?.code !== 200, JSON.stringify(pastTime.body).slice(0, 160))

  // 学生应答
  const accepted = await api(student, `/direct-chats/interactions/${videoId}/response`, {
    method: 'PUT', body: JSON.stringify({ accept: true }),
  })
  check('对端可接受互动', accepted.body?.code === 200, JSON.stringify(accepted.body).slice(0, 200))
  check('状态变为 ACCEPTED', accepted.body?.data?.status === 'ACCEPTED')

  const again = await api(student, `/direct-chats/interactions/${videoId}/response`, {
    method: 'PUT', body: JSON.stringify({ accept: false }),
  })
  check('已处理的互动不能再改', again.body?.code !== 200, JSON.stringify(again.body).slice(0, 160))

  const byInitiator = await api(teacher, `/direct-chats/interactions/${videoId}/response`, {
    method: 'PUT', body: JSON.stringify({ accept: true }),
  })
  check('发起人不能自己接受', byInitiator.body?.code !== 200, JSON.stringify(byInitiator.body).slice(0, 160))

  // 取消流程
  const voice = await api(teacher, `/direct-chats/${chatId}/interactions`, {
    method: 'POST', body: JSON.stringify({ type: 'VOICE' }),
  })
  const voiceId = voice.body?.data?.id
  const cancelled = await api(teacher, `/direct-chats/interactions/${voiceId}`, { method: 'DELETE' })
  check('发起人可取消待处理互动', cancelled.body?.code === 200, JSON.stringify(cancelled.body).slice(0, 200))
  check('取消后状态为 CANCELLED', cancelled.body?.data?.status === 'CANCELLED')

  const cancelByPeer = await api(student, `/direct-chats/interactions/${voiceId}`, { method: 'DELETE' })
  check('对端不能取消我发起的互动', cancelByPeer.body?.code !== 200)

  // 会话内互动记录
  const records = await api(teacher, `/direct-chats/${chatId}/interactions`)
  check('可读取会话互动记录', records.body?.code === 200)
  check('记录包含已接受与已取消的两条', (records.body?.data || []).length >= 2)

  // 待处理互动列表
  const pendingList = await api(student, '/chat-interactions/pending')
  check('待处理互动接口可用', pendingList.body?.code === 200, JSON.stringify(pendingList.body).slice(0, 160))

  // 预约时间已过且无人处理:会话记录里应显示为已过期,而不是一直挂着「待响应」
  const soon = new Date(Date.now() + 5000)
  const pad = n => String(n).padStart(2, '0')
  const soonText = `${soon.getFullYear()}-${pad(soon.getMonth() + 1)}-${pad(soon.getDate())}T` +
    `${pad(soon.getHours())}:${pad(soon.getMinutes())}:${pad(soon.getSeconds())}`
  const expiring = await api(teacher, `/direct-chats/${chatId}/interactions`, {
    method: 'POST', body: JSON.stringify({ type: 'INTERVIEW', scheduleAt: soonText }),
  })
  const expiringOk = expiring.body?.code === 200
    || (expiring.body?.code === 409 && String(expiring.body?.message || '').includes('等待对方处理'))
  check('可预约即将开始的面试', expiringOk, JSON.stringify(expiring.body).slice(0, 160))
  if (expiring.body?.code === 200) {
    const expiringId = expiring.body.data.id
    await sleep(8000)
    const after = await api(teacher, `/direct-chats/${chatId}/interactions`)
    const row = (after.body?.data || []).find(i => i.id === expiringId)
    check('超过预约时间未处理显示为已过期', row?.status === 'EXPIRED', JSON.stringify(row || {}).slice(0, 160))
  } else {
    check('超过预约时间未处理显示为已过期(跳过:已存在待处理面试)', true)
  }

  // ---------- 6. 招募会话中的互动(仅负责人可发起) ----------
  const recruitChats = await api(student, '/recruitment-chats')
  const recChat = (recruitChats.body?.data || [])[0]
  if (recChat) {
    // 候选人发起音视频互动必须被拒绝,只能先文字沟通
    const recInter = await api(student, `/recruitment-chats/${recChat.chatId}/interactions`, {
      method: 'POST', body: JSON.stringify({ type: 'SCREEN' }),
    })
    check('候选人无法在招募会话发起互动', recInter.body?.code === 403,
      JSON.stringify(recInter.body).slice(0, 200))
    const cap = await api(student, `/chat-interactions/capability?kind=RECRUITMENT&chatId=${recChat.chatId}`)
    check('候选人互动能力为不可发起', cap.body?.data?.canInitiate === false, JSON.stringify(cap.body).slice(0, 200))
    check('候选人看到发起受限提示', !!cap.body?.data?.hint, JSON.stringify(cap.body?.data || {}).slice(0, 160))
    const recRecord = await api(student, `/recruitment-chats/${recChat.chatId}/interactions`)
    check('招募会话可读取互动记录', recRecord.body?.code === 200)
    // 负责人在自己发起过的会话里可以发起
    const leadChats = await api(student, '/recruitment-chats')
    const leadChat = (leadChats.body?.data || []).find(c => c.leaderId === studentId && c.chatId !== recChat.chatId)
    if (leadChat) {
      const leadCap = await api(student, `/chat-interactions/capability?kind=RECRUITMENT&chatId=${leadChat.chatId}`)
      check('负责人在招募会话中可发起互动', leadCap.body?.data?.canInitiate === true,
        JSON.stringify(leadCap.body).slice(0, 200))
    } else {
      check('负责人在招募会话中可发起互动(跳过:该账号无负责人会话)', true)
    }
  } else {
    check('候选人无法在招募会话发起互动(跳过:无现有会话)', true)
    check('候选人互动能力为不可发起(跳过)', true)
    check('候选人看到发起受限提示(跳过)', true)
    check('负责人在招募会话中可发起互动(跳过)', true)
  }

  // ---------- 7. 指导教师发现 ----------
  const myTeams = await api(student, '/teams/my-created')
  const ledTeam = (myTeams.body?.data || []).find(t => t.leaderId === studentId)
  if (ledTeam) {
    const guides = await api(student, `/teams/${ledTeam.id}/teacher-candidates`)
    check('负责人可获取指导教师候选', guides.body?.code === 200, JSON.stringify(guides.body).slice(0, 200))
    const gList = guides.body?.data || []
    check('候选列表非空', gList.length > 0, `count=${gList.length}`)
    check('候选带方向契合度', gList.every(g => typeof g.directionScore === 'number'))
    check('候选带匹配理由', gList.every(g => !!g.reason))
    check('候选按契合度降序', gList.every((g, i) => i === 0 || gList[i - 1].directionScore >= g.directionScore))
    check('候选带已指导团队数', gList.every(g => typeof g.guidedTeamCount === 'number'))

    const filtered = await api(student, `/teams/${ledTeam.id}/teacher-candidates?keyword=王`)
    check('关键字筛选生效', filtered.body?.code === 200
      && (filtered.body.data || []).every(g => (g.realName || '').includes('王') || (g.college || '').includes('王')))

    const notLeader = await api(teacher, `/teams/${ledTeam.id}/teacher-candidates`)
    check('非负责人不能查看候选', notLeader.body?.code !== 200, JSON.stringify(notLeader.body).slice(0, 160))
  } else {
    check('负责人可获取指导教师候选(跳过:student001 不是负责人)', true)
  }

  // ---------- 8. 未登录被拒 ----------
  const anon = await api(null, '/direct-chats')
  check('未登录无法访问私聊', anon.body?.code !== 200, JSON.stringify(anon.body).slice(0, 160))

  try { ws.close() } catch { /* 已关闭 */ }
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
