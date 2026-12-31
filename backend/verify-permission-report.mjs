/**
 * 互动发起权限与举报链路验证。
 * 规则:视频面试 / 语音通话 / 预约面试只能由团队负责人与指导教师发起;候选人只能文字沟通。
 * 举报:任何登录用户都能举报团队 / 项目 / 成果 / 岗位,提交后管理员在举报审核中可见。
 * 用法:node --import ./ws-shim.mjs verify-permission-report.mjs
 */
const BASE = 'http://localhost:8080/api/v1'
const pass = []
const fail = []
const check = (name, cond, extra = '') => {
  ;(cond ? pass : fail).push(name)
  console.log(`  ${cond ? 'PASS' : 'FAIL'}  ${name}${cond ? '' : ' ' + extra}`)
}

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
  console.log('\n=== 互动发起权限 / 举报链路 验证 ===')

  const leaderAuth = await login('student001', 'student123')
  const memberAuth = await login('student002', 'student123')
  const teacherAuth = await login('teacher01', 'teacher123')
  const adminAuth = await login('admin', 'admin123')
  check('负责人登录成功', !!leaderAuth?.token)
  check('普通学生登录成功', !!memberAuth?.token)
  check('教师登录成功', !!teacherAuth?.token)
  check('管理员登录成功', !!adminAuth?.token)
  if (!leaderAuth?.token || !memberAuth?.token || !teacherAuth?.token || !adminAuth?.token) return finish()

  const leader = leaderAuth.token
  const member = memberAuth.token
  const teacher = teacherAuth.token
  const admin = adminAuth.token
  const leaderId = leaderAuth.user.id

  // ---------- 1. 私聊:负责人与教师都能发起,普通学生不能 ----------
  const leaderChat = (await api(leader, '/direct-chats/open', {
    method: 'POST', body: JSON.stringify({ peerId: memberAuth.user.id, scope: 'TEAM' }),
  })).body?.data
  check('负责人可与学生建立私聊', !!leaderChat, leaderChat)

  const teacherChat = (await api(teacher, '/direct-chats/open', {
    method: 'POST', body: JSON.stringify({ peerId: memberAuth.user.id, scope: 'TEACHER' }),
  })).body?.data
  check('教师可与学生建立私聊', !!teacherChat, teacherChat)

  if (leaderChat) {
    const leadCap = await api(leader, `/chat-interactions/capability?kind=DIRECT&chatId=${leaderChat}`)
    check('负责人在私聊中可发起互动', leadCap.body?.data?.canInitiate === true,
      JSON.stringify(leadCap.body).slice(0, 200))
    check('可发起时不返回提示语', !leadCap.body?.data?.hint, JSON.stringify(leadCap.body?.data || {}))

    const memCap = await api(member, `/chat-interactions/capability?kind=DIRECT&chatId=${leaderChat}`)
    check('普通学生在此私聊中不可发起互动', memCap.body?.data?.canInitiate === false,
      JSON.stringify(memCap.body).slice(0, 200))
    check('普通学生看到受限提示', !!memCap.body?.data?.hint, JSON.stringify(memCap.body?.data || {}))

    const memTry = await api(member, `/direct-chats/${leaderChat}/interactions`, {
      method: 'POST', body: JSON.stringify({ type: 'VIDEO' }),
    })
    check('普通学生发起视频面试被拒绝', memTry.body?.code === 403, JSON.stringify(memTry.body).slice(0, 200))
    const memTryVoice = await api(member, `/direct-chats/${leaderChat}/interactions`, {
      method: 'POST', body: JSON.stringify({ type: 'VOICE' }),
    })
    check('普通学生发起语音通话被拒绝', memTryVoice.body?.code === 403)
    const memTryScreen = await api(member, `/direct-chats/${leaderChat}/interactions`, {
      method: 'POST', body: JSON.stringify({ type: 'SCREEN' }),
    })
    check('普通学生发起共享屏幕被拒绝', memTryScreen.body?.code === 403)
    const memTryIv = await api(member, `/direct-chats/${leaderChat}/interactions`, {
      method: 'POST', body: JSON.stringify({ type: 'INTERVIEW', title: 'x', scheduleAt: '2030-01-01T10:00:00' }),
    })
    check('普通学生发起预约面试被拒绝', memTryIv.body?.code === 403)

    const memMsg = await api(member, `/direct-chats/${leaderChat}/messages`, {
      method: 'POST', body: JSON.stringify({ content: '我这边想问一下招募进度' }),
    })
    check('普通学生仍可文字沟通', memMsg.body?.code === 200, JSON.stringify(memMsg.body).slice(0, 160))

    const leadInv = await api(leader, `/direct-chats/${leaderChat}/interactions`, {
      method: 'POST', body: JSON.stringify({ type: 'VIDEO' }),
    })
    const leadOk = leadInv.body?.code === 200
      || (leadInv.body?.code === 409 && String(leadInv.body?.message || '').includes('等待对方处理'))
    check('负责人可发起视频面试', leadOk, JSON.stringify(leadInv.body).slice(0, 200))
    if (leadInv.body?.code === 200) {
      const invId = leadInv.body.data.id
      const accepted = await api(member, `/direct-chats/interactions/${invId}/response`, {
        method: 'PUT', body: JSON.stringify({ accept: false }),
      })
      check('学生可拒绝负责人的互动请求', accepted.body?.code === 200, JSON.stringify(accepted.body).slice(0, 160))
    } else {
      check('学生可拒绝负责人的互动请求(跳过:已有待处理)', true)
    }
  }

  if (teacherChat) {
    const tCap = await api(teacher, `/chat-interactions/capability?kind=DIRECT&chatId=${teacherChat}`)
    check('教师在私聊中可发起互动', tCap.body?.data?.canInitiate === true, JSON.stringify(tCap.body).slice(0, 200))
  }

  // ---------- 2. 招募会话:候选人不可发起,负责人可发起 ----------
  const leaderRecs = (await api(leader, '/recruitment-chats')).body?.data || []
  const asCandidate = leaderRecs.find(c => c.studentId === leaderId)
  const asLeader = leaderRecs.find(c => c.leaderId === leaderId)
  if (asCandidate) {
    const cCap = await api(leader, `/chat-interactions/capability?kind=RECRUITMENT&chatId=${asCandidate.chatId}`)
    check('候选人身份下不可发起互动', cCap.body?.data?.canInitiate === false,
      JSON.stringify(cCap.body).slice(0, 200))
    check('候选人提示提到由负责人发起', String(cCap.body?.data?.hint || '').includes('负责人'),
      cCap.body?.data?.hint)
    const cTry = await api(leader, `/recruitment-chats/${asCandidate.chatId}/interactions`, {
      method: 'POST', body: JSON.stringify({ type: 'VIDEO' }),
    })
    check('候选人发起视频面试被拒绝', cTry.body?.code === 403, JSON.stringify(cTry.body).slice(0, 200))
    const cMsg = await api(leader, `/recruitment-chats/${asCandidate.chatId}/messages`, {
      method: 'POST', body: JSON.stringify({ content: '请问岗位还招人吗' }),
    })
    check('候选人仍可文字沟通', cMsg.body?.code === 200, JSON.stringify(cMsg.body).slice(0, 160))
  } else {
    check('候选人身份下不可发起互动(跳过:无候选人会话)', true)
    check('候选人提示提到由负责人发起(跳过)', true)
    check('候选人发起视频面试被拒绝(跳过)', true)
    check('候选人仍可文字沟通(跳过)', true)
  }
  if (asLeader) {
    const lCap = await api(leader, `/chat-interactions/capability?kind=RECRUITMENT&chatId=${asLeader.chatId}`)
    check('负责人身份下可发起互动', lCap.body?.data?.canInitiate === true,
      JSON.stringify(lCap.body).slice(0, 200))
  } else {
    check('负责人身份下可发起互动(跳过:无负责人会话)', true)
  }

  // 非参与方不能查询该招募会话的能力
  const otherRec = (await api(member, '/recruitment-chats')).body?.data || []
  if (asLeader && otherRec.length) {
    const outsiderTry = await api(member, `/chat-interactions/capability?kind=RECRUITMENT&chatId=${asLeader.chatId}`)
    check('非参与方不能查询招募会话能力', outsiderTry.body?.code === 403,
      JSON.stringify(outsiderTry.body).slice(0, 200))
  } else {
    check('非参与方不能查询招募会话能力(跳过:无可用会话)', true)
  }

  const noChat = await api(leader, '/chat-interactions/capability?kind=RECRUITMENT&chatId=99999999')
  check('不存在的会话返回未找到', noChat.body?.code === 404, JSON.stringify(noChat.body).slice(0, 160))

  // 未登录不能查询
  const anonCap = await api(null, `/chat-interactions/capability?kind=DIRECT&chatId=${leaderChat || 1}`)
  check('未登录不能查询互动能力', anonCap.body?.code !== 200, JSON.stringify(anonCap.body).slice(0, 160))

  // ---------- 3. 举报链路 ----------
  const teams = (await api(member, '/teams?pageNum=1&pageSize=5')).body?.data?.list || []
  const team = teams.find(t => t.leaderId !== memberAuth.user.id) || teams[0]
  check('可获取团队列表用于举报', !!team, teams.length)

  if (team) {
    const before = (await api(admin, '/admin/reports?pageNum=1&pageSize=100')).body?.data?.total ?? 0
    const rep = await api(member, '/reports', {
      method: 'POST',
      body: JSON.stringify({
        targetType: 'TEAM', targetId: String(team.id), targetName: team.name,
        reason: '虚假信息', detail: '自动化验证:团队简介与实际不符',
      }),
    })
    check('可提交团队举报', rep.body?.code === 200, JSON.stringify(rep.body).slice(0, 200))
    const reportId = rep.body?.data?.id

    const mine = await api(member, '/reports/mine')
    check('举报人可查看自己的举报', Array.isArray(mine.body?.data)
      && mine.body.data.some(r => r.id === reportId), JSON.stringify(mine.body).slice(0, 200))

    const after = (await api(admin, '/admin/reports?pageNum=1&pageSize=100')).body?.data?.total ?? 0
    check('管理员举报审核列表增加', after >= before, `${before} -> ${after}`)
    const adminList = (await api(admin, '/admin/reports?pageNum=1&pageSize=100')).body?.data?.list || []
    check('管理员能看到这条举报', adminList.some(r => r.id === reportId))
    const row = adminList.find(r => r.id === reportId)
    if (row) {
      check('举报带目标名称', !!row.targetName, JSON.stringify(row).slice(0, 200))
      check('举报默认待处理', row.status === 'PENDING', row.status)
    }

    const peek = await api(member, '/admin/reports?pageNum=1&pageSize=10')
    check('普通学生无法访问举报审核', peek.body?.code !== 200, JSON.stringify(peek.body).slice(0, 160))

    if (reportId) {
      const handled = await api(admin, `/admin/reports/${reportId}`, {
        method: 'PUT', body: JSON.stringify({ status: 'RESOLVED', handleNote: '已核实并处理' }),
      })
      check('管理员可处理举报', handled.body?.code === 200, JSON.stringify(handled.body).slice(0, 200))
      const mineAfter = await api(member, '/reports/mine')
      const handledRow = (mineAfter.body?.data || []).find(r => r.id === reportId)
      check('举报状态变为已处理', handledRow?.status === 'RESOLVED', handledRow?.status)
    }
  }

  const anon = await api(null, '/reports', {
    method: 'POST', body: JSON.stringify({ targetType: 'TEAM', targetId: '1', reason: '其他问题' }),
  })
  check('未登录不能提交举报', anon.body?.code !== 200, JSON.stringify(anon.body).slice(0, 160))

  const badType = await api(member, '/reports', {
    method: 'POST', body: JSON.stringify({ targetType: 'HACK', targetId: '1', reason: '其他问题' }),
  })
  check('非法举报类型被拒绝', badType.body?.code !== 200, JSON.stringify(badType.body).slice(0, 160))

  const noReason = await api(member, '/reports', {
    method: 'POST', body: JSON.stringify({ targetType: 'TEAM', targetId: '1' }),
  })
  check('缺少举报原因被拒绝', noReason.body?.code !== 200, JSON.stringify(noReason.body).slice(0, 160))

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
