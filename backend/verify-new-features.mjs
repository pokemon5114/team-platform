/**
 * 新增功能端到端验证:熟练度加权 / 可配置权重 / 匹配原因说明 / 候选人沟通
 * 用法:后端与前端启动后执行 node backend/verify-new-features.mjs
 */
const BASE = 'http://localhost:8080/api/v1'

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
  console.log('\n=== 新增功能验证 ===')

  const studentAuth = await login('student001', 'student123')
  const student = studentAuth.token
  const studentId = studentAuth.user?.id

  // ---------- 1. 技能熟练度 ----------
  console.log('\n=== 1. 技能熟练度(匹配算法加权输入) ===')
  const tagsRes = await api(student, '/users/me/tags')
  const tags = tagsRes?.data || []
  check('技能标签含熟练度字段', tags.length > 0 && tags.every(t => typeof t.proficiency === 'number'),
    JSON.stringify(tags[0] || {}))

  const javaTag = tags.find(t => t.tagName === 'Java')
  if (javaTag) {
    const before = await api(student, `/users/me/tags/${javaTag.id}/proficiency`, {
      method: 'PUT', body: JSON.stringify({ proficiency: 5 }),
    })
    check('更新熟练度成功', before?.code === 200, JSON.stringify(before))

    const after = await api(student, '/users/me/tags')
    const updated = (after?.data || []).find(t => t.id === javaTag.id)
    check('熟练度已持久化', updated?.proficiency === 5, JSON.stringify(updated || {}))

    // 还原为默认档位,避免影响演示数据
    await api(student, `/users/me/tags/${javaTag.id}/proficiency`, {
      method: 'PUT', body: JSON.stringify({ proficiency: 3 }),
    })
    const restored = await api(student, '/users/me/tags')
    check('熟练度可还原为默认值 3',
      (restored?.data || []).find(t => t.id === javaTag.id)?.proficiency === 3)
  } else {
    check('找到 Java 标签用于验证', false, '演示账号无 Java 标签')
  }

  // ---------- 2. 匹配原因说明(报告接口 40) ----------
  console.log('\n=== 2. 匹配原因说明 ===')
  const recRes = await api(student, '/recruitments?pageSize=50')
  const recs = recRes?.data?.list || []
  // 沟通只适用于「他人团队」的开放岗位,需要排除自己担任负责人的团队
  let target = null
  for (const r of recs.filter(x => x.status === 'OPEN')) {
    const t = await api(student, `/teams/${r.teamId}`)
    const leaderId = t?.data?.team?.leaderId ?? t?.data?.leaderId
    if (leaderId !== studentId) {
      target = r
      break
    }
  }
  check('存在可用于验证的开放岗位', !!target, `open=${recs.filter(r => r.status === 'OPEN').length}`)

  if (target) {
    const exp = await api(student, `/recruitments/${target.id}/explanation`)
    const d = exp?.data
    check('匹配说明接口返回成功', exp?.code === 200 && !!d, JSON.stringify(exp).slice(0, 160))
    check('含四维得分', d && ['skillScore', 'directionScore', 'timeScore', 'typeScore']
      .every(k => typeof d[k] === 'number'), JSON.stringify(d?.dimensionNotes?.length))
    check('含四维解读', d?.dimensionNotes?.length === 4, `n=${d?.dimensionNotes?.length}`)
    check('含命中与缺失标签', Array.isArray(d?.matchedTags) && Array.isArray(d?.missingTags))
    check('含提升建议', Array.isArray(d?.suggestions) && d.suggestions.length > 0)
    check('维度满分与报告权重一致',
      d?.dimensionNotes?.find(n => n.key === 'skill')?.maxScore === 50
      && d?.dimensionNotes?.find(n => n.key === 'direction')?.maxScore === 20
      && d?.dimensionNotes?.find(n => n.key === 'time')?.maxScore === 15
      && d?.dimensionNotes?.find(n => n.key === 'type')?.maxScore === 15,
      JSON.stringify(d?.dimensionNotes?.map(n => [n.key, n.maxScore])))
  }

  // ---------- 3. 推荐结果可解释 ----------
  console.log('\n=== 3. 推荐结果可解释字段 ===')
  const rec = await api(student, '/recruitments/recommendations')
  const list = rec?.data || []
  check('推荐接口返回成功', rec?.code === 200 && Array.isArray(list))
  check('推荐项含 matchLevel', list.length === 0 || list.every(r => !!r.matchLevel))
  check('推荐项含 reason', list.length === 0 || list.every(r => !!r.reason))
  check('推荐项含 missingTags', list.length === 0 || list.every(r => Array.isArray(r.missingTags)))
  check('推荐按匹配度降序', list.length < 2 || list[0].score >= list[1].score,
    list.slice(0, 3).map(r => r.score).join(','))

  // ---------- 4. 匹配权重可配置 ----------
  console.log('\n=== 4. 匹配权重可配置(管理后台规则配置) ===')
  const adminAuth = await login('admin', 'admin123')
  const configs = await api(adminAuth.token, '/admin/configs')
  const cfgList = configs?.data || []
  const weightKeys = ['match.weight.skill', 'match.weight.direction', 'match.weight.hours', 'match.weight.competition']
  for (const key of weightKeys) {
    const cfg = cfgList.find(c => c.key === key)
    check(`存在配置项 ${key}`, !!cfg, JSON.stringify(cfgList.map(c => c.key)))
  }
  const skillCfg = cfgList.find(c => c.key === 'match.weight.skill')
  if (skillCfg) {
    const orig = skillCfg.value
    const changed = await api(adminAuth.token, `/admin/configs/match.weight.skill`, {
      method: 'PUT', body: JSON.stringify({ value: '60' }),
    })
    check('可修改匹配权重', changed?.code === 200, JSON.stringify(changed))
    await api(adminAuth.token, `/admin/configs/match.weight.skill`, {
      method: 'PUT', body: JSON.stringify({ value: orig }),
    })
    const restored = await api(adminAuth.token, '/admin/configs')
    check('权重可还原',
      (restored?.data || []).find(c => c.key === 'match.weight.skill')?.value === orig)
  }

  // ---------- 5. 候选人沟通 ----------
  console.log('\n=== 5. 候选人沟通(学生 ↔ 负责人) ===')
  const openRes = await api(student, `/recruitment-chats/open?recruitmentId=${target?.id}`, { method: 'POST' })
  check('学生可发起沟通会话', openRes?.code === 200 && !!openRes?.data, JSON.stringify(openRes))

  const chatId = openRes?.data
  const chats = await api(student, '/recruitment-chats')
  check('会话列表可读', chats?.code === 200 && Array.isArray(chats.data))
  const mine = (chats?.data || []).find(c => c.chatId === chatId)
  check('会话含岗位与团队信息', !!mine?.positionName && !!mine?.teamName, JSON.stringify(mine || {}))
  check('会话含对端用户', !!mine?.peerId && !!mine?.peerName, JSON.stringify(mine || {}))

  const sendRes = await api(student, `/recruitment-chats/${chatId}/messages`, {
    method: 'POST', body: JSON.stringify({ content: '验证消息:你好,想了解一下这个岗位' }),
  })
  check('可发送消息', sendRes?.code === 200 && sendRes?.data?.content?.includes('验证消息'),
    JSON.stringify(sendRes).slice(0, 160))
  check('发送回执含对端 id(用于实时推送)', sendRes?.data?.peerId != null)

  const msgs = await api(student, `/recruitment-chats/${chatId}/messages`)
  check('可回看消息', msgs?.code === 200 && msgs.data.length >= 1)
  check('消息按时间正序', msgs?.data?.length < 2
    || new Date(msgs.data[0].createTime) <= new Date(msgs.data[msgs.data.length - 1].createTime))

  // 负责人侧:候选人列表建立会话
  const leaderAuth = await login('student005', 'student123')
  const teams = await api(leaderAuth.token, '/teams/my-created')
  const myTeam = (teams?.data || [])[0]
  check('负责人有自己创建的团队', !!myTeam, `n=${(teams?.data || []).length}`)
  if (myTeam) {
    // 负责人的团队需要一个真实岗位,才能围绕具体岗位建立会话
    const teamRecs = await api(leaderAuth.token, `/teams/${myTeam.id}/recruitments`)
    const teamRec = (teamRecs?.data || []).find(r => r.status === 'OPEN')
    check('负责人团队有开放岗位', !!teamRec, JSON.stringify(teamRecs?.data || []).slice(0, 160))
    if (teamRec) {
      const open2 = await api(leaderAuth.token,
        `/recruitment-chats/open-with-candidate?recruitmentId=${teamRec.id}&studentId=${studentId}`,
        { method: 'POST' })
      check('负责人可为候选人建立会话', open2?.code === 200, JSON.stringify(open2))
      const leaderChats = await api(leaderAuth.token, '/recruitment-chats')
      check('负责人能看到该会话', (leaderChats?.data || []).some(x => x.studentId === studentId),
        JSON.stringify(leaderChats?.data || []).slice(0, 200))
    }
  }

  // ---------- 6. 权限隔离 ----------
  console.log('\n=== 6. 沟通权限隔离 ===')
  const teacherAuth = await login('teacher01', 'teacher123')
  const teacherChats = await api(teacherAuth.token, '/recruitment-chats')
  check('教师可访问列表但不参与沟通', teacherChats?.code === 200)
  const teacherSend = await api(teacherAuth.token, `/recruitment-chats/${chatId}/messages`, {
    method: 'POST', body: JSON.stringify({ content: '越权尝试' }),
  })
  check('非参与方无法发送消息', teacherSend?.code === 403, JSON.stringify(teacherSend))

  console.log(`\n================ 通过 ${pass.length} / 失败 ${fail.length} ================\n`)
  process.exit(fail.length === 0 ? 0 : 1)
}

run().catch(e => { console.error('异常:', e); process.exit(1) })
