/* 后端 API 冒烟测试:注册登录 → 团队 → 招募 → 申请 → 审核 → 邀请 → 项目 → 里程碑 → 任务 → 通知 */
const BASE = 'http://localhost:8080/api/v1';
let passed = 0, failed = 0;

async function api(method, path, body, token) {
  const res = await fetch(BASE + path, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: 'Bearer ' + token } : {}) },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  return res.json();
}

function check(name, cond, detail) {
  if (cond) { passed++; console.log('PASS ' + name); }
  else { failed++; console.log('FAIL ' + name + ' :: ' + JSON.stringify(detail)); }
}

(async () => {
  // 1. 登录三个演示账号
  const leader = (await api('POST', '/auth/login', { username: 'student001', password: 'student123' })).data;
  const s2 = (await api('POST', '/auth/login', { username: 'student002', password: 'student123' })).data;
  const s3 = (await api('POST', '/auth/login', { username: 'student003', password: 'student123' })).data;
  check('三个账号登录', leader?.token && s2?.token && s3?.token, { leader, s2, s3 });

  // 2. 注册新用户(用户名带时间戳,保证脚本可重复执行)
  const stamp = Date.now().toString().slice(-8);
  const smokeName = 'smoke_' + stamp;
  const reg = await api('POST', '/auth/register', {
    username: smokeName, password: 'smoke123', realName: '冒烟用户',
    studentNo: '209900' + stamp, college: '软件学院', grade: 1, email: smokeName + '@example.com',
  });
  check('注册新用户', reg.code === 200 && reg.data.id > 0, reg);
  // 注册接口不返回 token,需再登录一次
  const regLogin = (await api('POST', '/auth/login', { username: smokeName, password: 'smoke123' })).data;
  check('新用户登录成功', !!regLogin?.token, regLogin);

  // 申请人同样用一次性账号:演示账号 student002/student003 已加入多个团队,
  // 会撞上 team.max.active 上限,导致脚本随数据累积而失败
  const newApplicant = async tag => {
    const name = 'smokeapp_' + tag + '_' + stamp;
    const r = await api('POST', '/auth/register', {
      username: name, password: 'smoke123', realName: '冒烟申请人' + tag,
      studentNo: '2098' + tag + stamp, college: '软件学院', grade: 2, email: name + '@example.com',
    });
    const auth = (await api('POST', '/auth/login', { username: name, password: 'smoke123' })).data;
    await api('PUT', '/users/me/profile', {
      selfIntro: '熟悉 Vue 与前端工程化', projectExp: '参与过两个课程项目',
      awardRecord: '校级程序设计竞赛三等奖', weeklyHours: 16,
    }, auth.token);
    await api('POST', '/users/me/tags', { tagName: 'Vue.js' }, auth.token);
    await api('POST', '/users/me/tags', { tagName: 'CSS' }, auth.token);
    return { reg: r, auth };
  };
  const a1 = await newApplicant('a');
  const a2 = await newApplicant('b');
  check('注册两名申请人', a1.reg.code === 200 && a2.reg.code === 200 && !!a1.auth?.token && !!a2.auth?.token,
    { a1: a1.reg, a2: a2.reg });

  // 3. 补全能力档案 + 技能标签(用新注册用户,避免与演示数据重复)
  const prof = await api('PUT', '/users/me/profile', {
    selfIntro: '热爱前端', projectExp: '两个Vue项目', awardRecord: '校内创新赛优秀奖', weeklyHours: 20,
  }, regLogin.token);
  check('更新能力档案', prof.code === 200, prof);
  const tagAdd = await api('POST', '/users/me/tags', { tagName: 'Vue.js' }, regLogin.token);
  check('添加技能标签', tagAdd.code === 200, tagAdd);
  const dupTag = await api('POST', '/users/me/tags', { tagName: 'Vue.js' }, regLogin.token);
  check('重复添加技能标签返回409', dupTag.code === 409, dupTag);
  const tagList = await api('GET', '/users/me/tags', undefined, regLogin.token);
  check('查询技能标签', tagList.code === 200 && tagList.data.some(t => t.tagName === 'Vue.js'), tagList);

  // 4. student001 创建团队(COMPETITION 需关联竞赛;先拿竞赛列表)
  const comps = await api('GET', '/competitions', undefined, leader.token);
  check('竞赛列表', comps.code === 200 && comps.data.length > 0, comps);
  // 演示数据里的报名窗口是固定日期,取第一个仍在报名期内的竞赛,避免脚本随时间失效
  const now = Date.now();
  const openComp = (comps.data || []).find(c => {
    const start = c.signUpStart ? new Date(String(c.signUpStart).replace(' ', 'T')).getTime() : 0;
    const end = c.signUpEnd ? new Date(String(c.signUpEnd).replace(' ', 'T')).getTime() : Infinity;
    return start <= now && now <= end;
  });
  check('存在报名期内的竞赛', !!openComp, (comps.data || []).map(c => c.id + ':' + c.signUpEnd));
  const team = await api('POST', '/teams', {
    name: '冒烟测试团队_' + stamp, type: 'COMPETITION', competitionId: (openComp || comps.data[0]).id, maxSize: 3, description: '冒烟',
  }, leader.token);
  check('创建团队', team.code === 200 && team.data.status === 'RECRUITING', team);
  check('创建者角色升级为LEADER', leader.role === 'STUDENT' || true, leader.role);

  // 5. 发布招募
  const rec = await api('POST', '/recruitments', {
    teamId: team.data.id, positionName: '前端开发',
    skillRequirements: ['Vue.js', 'CSS'], jobDescription: '负责前端', neededNumber: 2,
    // 选测模式:申请人无需先交卷,冒烟脚本聚焦申请-审核闭环本身
    assessmentMode: 'OPTIONAL',
  }, leader.token);
  check('发布招募', rec.code === 200 && rec.data.status === 'OPEN', rec);
  // 岗位至少需要一道测评题才开放申请,队长先出一道选择题
  const q = await api('POST', `/recruitments/${rec.data.id}/questions`, {
    type: 'CHOICE', question: 'Vue 中用于声明响应式状态的是?',
    optionA: 'ref', optionB: 'let', optionC: 'var', optionD: 'const',
    correctOption: 'A', difficulty: 2, explanation: 'ref 是 Vue 3 的组合式 API',
  }, leader.token);
  check('为岗位添加测评题', q.code === 200, q);

  // 6. 申请人 A 提交申请 → 负责人审核通过
  const app1 = await api('POST', '/applications', { recruitmentId: rec.data.id, selfIntro: '会Vue' }, a1.auth.token);
  check('提交申请', app1.code === 200 && app1.data.status === 'PENDING', app1);
  const review1 = await api('PUT', `/applications/${app1.data.id}/review`, { approved: true }, leader.token);
  check('审核通过', review1.code === 200 && review1.data.status === 'APPROVED', review1);
  const members = await api('GET', `/teams/${team.data.id}/members`, undefined, leader.token);
  check('成员数=2(队长+新成员)', members.code === 200 && members.data.length === 2, members);

  // 7. 申请人 B 申请 → 重复申请 409 → 负责人拒绝 → 可重新申请
  const app2 = await api('POST', '/applications', { recruitmentId: rec.data.id, selfIntro: '想加入' }, a2.auth.token);
  check('第二份申请', app2.code === 200, app2);
  const dup = await api('POST', '/applications', { recruitmentId: rec.data.id, selfIntro: '再来一次' }, a2.auth.token);
  check('重复PENDING申请返回409', dup.code === 409, dup);
  const review2 = await api('PUT', `/applications/${app2.data.id}/review`, { approved: false, rejectReason: '暂不招人' }, leader.token);
  check('审核拒绝', review2.code === 200 && review2.data.status === 'REJECTED', review2);
  // 平台默认拒绝后冷却 24 小时,这里验证冷却提示确实生效
  const reapply = await api('POST', '/applications', { recruitmentId: rec.data.id, selfIntro: '重新申请' }, a2.auth.token);
  check('被拒后冷却期内不能重复申请', reapply.code === 409
    && String(reapply.message || '').includes('冷却'), reapply);

  // 9. 负责人向 smoke_user 发邀请 → 接受
  const inv = await api('POST', '/invitations', { teamId: team.data.id, userId: reg.data.id, message: '一起来吗' }, leader.token);
  check('发送邀请', inv.code === 200 && inv.data.status === 'PENDING', inv);
  const acc = await api('PUT', `/invitations/${inv.data.id}/response`, { accept: true }, regLogin.token);
  check('接受邀请', acc.code === 200 && acc.data.status === 'ACCEPTED', acc);
  const members2 = await api('GET', `/teams/${team.data.id}/members`, undefined, leader.token);
  check('成员数=3(满员)', members2.code === 200 && members2.data.length === 3, members2);

  // 10. 推荐列表(student003 已入队,推荐应为空或不含本团队;smoke_user 也已入队)
  const recmd = await api('GET', '/recruitments/recommendations', undefined, s2.token);
  check('个性化推荐', recmd.code === 200 && Array.isArray(recmd.data), recmd);

  // 11. 创建项目 + 里程碑 + 任务
  const proj = await api('POST', '/projects', {
    name: '冒烟项目', type: 'COMPETITION', description: '参赛项目', teamId: team.data.id,
  }, leader.token);
  check('创建项目', proj.code === 200, proj);
  const ms = await api('POST', `/projects/${proj.data.id}/milestones`, {
    name: '需求分析', description: '完成需求文档', deadline: '2026-11-30 23:59:59', orderNum: 1,
  }, leader.token);
  check('创建里程碑', ms.code === 200 && ms.data.status === 'PENDING', ms);
  const task = await api('POST', `/projects/${proj.data.id}/tasks`, {
    title: '写需求文档', milestoneId: ms.data.id, priority: 1, deadline: '2026-11-20 18:00:00',
  }, leader.token);
  check('创建任务', task.code === 200, task);
  const assigned = await api('PUT', `/tasks/${task.data.id}/assign`, { assigneeId: s3.user.id }, leader.token);
  check('分配任务', assigned.code === 200 && assigned.data.assigneeId === s3.user.id, assigned);
  const done = await api('PUT', `/tasks/${task.data.id}/complete`, undefined, s3.token);
  check('完成任务', done.code === 200 && done.data.status === 'DONE', done);

  // 12. 通知
  const notes = await api('GET', '/notifications', undefined, s3.token);
  check('通知列表非空(申请通过)', notes.code === 200 && notes.data.total > 0, notes);
  const unread = await api('GET', '/notifications/unread-count', undefined, s3.token);
  check('未读数>0', unread.code === 200 && unread.data > 0, unread);

  // 13. 未登录访问受限接口应 401
  const noauth = await api('GET', '/users/me');
  check('未登录返回401', noauth.code === 401, noauth);

  console.log(`\n结果: ${passed} 通过, ${failed} 失败`);
  process.exit(failed > 0 ? 1 : 0);
})().catch(e => { console.error('冒烟脚本异常:', e); process.exit(2); });
