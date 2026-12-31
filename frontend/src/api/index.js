import request from './request'
import axios from 'axios'

// ---------- 认证 ----------
export const login = data => request.post('/auth/login', data)
export const register = data => request.post('/auth/register', data)

// ---------- 用户 ----------
export const getMe = () => request.get('/users/me')
export const updateMe = data => request.put('/users/me', data)
export const getUserDetail = id => request.get(`/users/${id}`)
export const getMyProfile = () => request.get('/users/me/profile')
export const updateMyProfile = data => request.put('/users/me/profile', data)
export const getProfile = id => request.get(`/users/${id}/profile`)
export const addMyTag = data => request.post('/users/me/tags', data)
export const removeMyTag = tagId => request.delete(`/users/me/tags/${tagId}`)
export const getMyTags = () => request.get('/users/me/tags')
export const getUserTags = id => request.get(`/users/${id}/tags`)
export const getSkillLibrary = () => request.get('/skills')
export const createSkillTag = data => request.post('/skills', data)
export const updateSkillTag = (id, data) => request.put(`/skills/${id}`, data)
export const deleteSkillTag = id => request.delete(`/skills/${id}`)

// ---------- 竞赛 ----------
export const getCompetitions = () => request.get('/competitions')
export const createCompetition = data => request.post('/competitions', data)
export const updateCompetition = (id, data) => request.put(`/competitions/${id}`, data)
export const updateCompetitionStatus = (id, status) => request.put(`/competitions/${id}/status`, { status })
export const deleteCompetition = id => request.delete(`/competitions/${id}`)

// ---------- 教师 ----------
export const getTeachers = () => request.get('/users/teachers')

// ---------- 团队 ----------
export const createTeam = data => request.post('/teams', data)
export const getTeams = params => request.get('/teams', { params })
export const getTeamDetail = id => request.get(`/teams/${id}`)
export const updateTeam = (id, data) => request.put(`/teams/${id}`, data)
export const dissolveTeam = id => request.delete(`/teams/${id}`)
export const getTeamMembers = id => request.get(`/teams/${id}/members`)
export const removeTeamMember = (id, memberId) => request.delete(`/teams/${id}/members/${memberId}`)
export const updateMemberRole = (teamId, memberId, role) =>
  request.put(`/teams/${teamId}/members/${memberId}/role`, { role })
export const leaveTeam = teamId => request.post(`/teams/${teamId}/leave`)
export const requestLeaderTransfer = (teamId, targetUserId) =>
  request.post(`/teams/${teamId}/leader-transfer`, { targetUserId })
export const getLeaderTransfer = teamId => request.get(`/teams/${teamId}/leader-transfer`)
export const respondLeaderTransfer = (teamId, transferId, accept) =>
  request.put(`/teams/${teamId}/leader-transfer/${transferId}`, { accept })
export const cancelLeaderTransfer = (teamId, transferId) =>
  request.delete(`/teams/${teamId}/leader-transfer/${transferId}`)
export const getMyCreatedTeams = () => request.get('/teams/my-created')
export const getMyJoinedTeams = () => request.get('/teams/my-joined')
export const getMyGuidedTeams = () => request.get('/teams/my-guided')
export const bindTeamTeacher = (teamId, teacherId) => request.put(`/teams/${teamId}/teacher`, { teacherId })
export const inviteTeamTeacher = (teamId, teacherId) => request.post(`/teams/${teamId}/teacher-invitations`, { teacherId })
export const unbindTeamTeacher = teamId => request.delete(`/teams/${teamId}/teacher`)

// ---------- 招募 ----------
export const createRecruitment = data => request.post('/recruitments', data)
export const getRecruitments = params => request.get('/recruitments', { params })
export const getRecruitmentDetail = id => request.get(`/recruitments/${id}`)
export const updateRecruitment = (id, data) => request.put(`/recruitments/${id}`, data)
export const closeRecruitment = id => request.delete(`/recruitments/${id}`)
export const getTeamRecruitments = teamId => request.get(`/teams/${teamId}/recruitments`)
export const getRecommendations = () => request.get('/recruitments/recommendations')
export const getCandidates = (teamId, recruitmentId) =>
  request.get('/recruitments/candidates', { params: { teamId, recruitmentId } })
export const getRecruitmentQuestions = id => request.get(`/recruitments/${id}/questions`)
export const createRecruitmentQuestion = (id, data) => request.post(`/recruitments/${id}/questions`, data)
export const updateRecruitmentQuestion = (id, questionId, data) =>
  request.put(`/recruitments/${id}/questions/${questionId}`, data)
export const deleteRecruitmentQuestion = (id, questionId) =>
  request.delete(`/recruitments/${id}/questions/${questionId}`)

// ---------- 匹配原因说明(报告接口 40) ----------
export const getMatchExplanation = id => request.get(`/recruitments/${id}/explanation`)

// ---------- 技能熟练度(参与匹配算法技能维度加权) ----------
export const updateTagProficiency = (tagId, proficiency) =>
  request.put(`/users/me/tags/${tagId}/proficiency`, { proficiency })

// ---------- 候选人沟通(学生 ↔ 团队负责人) ----------
export const getRecruitmentChats = () => request.get('/recruitment-chats')
export const openRecruitmentChat = recruitmentId =>
  request.post('/recruitment-chats/open', null, { params: { recruitmentId } })
export const openRecruitmentChatWithCandidate = (recruitmentId, studentId) =>
  request.post('/recruitment-chats/open-with-candidate', null, { params: { recruitmentId, studentId } })
export const getRecruitmentChatMessages = chatId => request.get(`/recruitment-chats/${chatId}/messages`)
export const sendRecruitmentChatMessage = (chatId, content) =>
  request.post(`/recruitment-chats/${chatId}/messages`, { content })

// ---------- 私聊(任意两名用户:教师/管理员 ↔ 负责人/成员,群聊点名私聊) ----------
export const getDirectChats = () => request.get('/direct-chats')
export const getDirectContacts = params => request.get('/direct-chats/contacts', { params })
export const openDirectChat = (peerId, scope) => request.post('/direct-chats/open', { peerId, scope })
export const getDirectChatMessages = chatId => request.get(`/direct-chats/${chatId}/messages`)
export const sendDirectChatMessage = (chatId, content) =>
  request.post(`/direct-chats/${chatId}/messages`, { content })
export const getDirectChatInteractions = chatId => request.get(`/direct-chats/${chatId}/interactions`)

// ---------- 聊天互动(视频面试 / 语音通话 / 屏幕共享 / 预约面试) ----------
export const startDirectInteraction = (chatId, data) =>
  request.post(`/direct-chats/${chatId}/interactions`, data)
export const startRecruitmentInteraction = (chatId, data) =>
  request.post(`/recruitment-chats/${chatId}/interactions`, data)
export const respondDirectInteraction = (interactionId, accept) =>
  request.put(`/direct-chats/interactions/${interactionId}/response`, { accept })
export const respondRecruitmentInteraction = (interactionId, accept) =>
  request.put(`/recruitment-chats/interactions/${interactionId}/response`, { accept })
export const cancelDirectInteraction = interactionId =>
  request.delete(`/direct-chats/interactions/${interactionId}`)
export const cancelRecruitmentInteraction = interactionId =>
  request.delete(`/recruitment-chats/interactions/${interactionId}`)
export const getRecruitmentChatInteractions = chatId => request.get(`/recruitment-chats/${chatId}/interactions`)
export const getPendingInteractions = () => request.get('/chat-interactions/pending')
// 当前用户在该会话能否发起音视频互动(仅负责人与指导教师)
export const getInteractionCapability = (kind, chatId) =>
  request.get('/chat-interactions/capability', { params: { kind, chatId } })

// ---------- 会话智能摘要(大模型优先,本地兜底) ----------
export const getChatInsight = (kind, chatId) =>
  request.get('/chat-insight', { params: { kind, chatId } })

// ---------- 指导教师发现(负责人挑选并邀请指导老师) ----------
export const getTeacherCandidates = (teamId, params) =>
  request.get(`/teams/${teamId}/teacher-candidates`, { params })

// ---------- 申请 ----------
export const submitApplication = data => request.post('/applications', data)
export const getMyApplications = params => request.get('/applications/my', { params })
export const getMyPendingApplicationCount = () => request.get('/applications/my/pending-count')
export const cancelApplication = id => request.delete(`/applications/${id}`)
export const getTeamApplications = (teamId, params) => request.get(`/teams/${teamId}/applications`, { params })
export const reviewApplication = (id, data) => request.put(`/applications/${id}/review`, data)

// ---------- 邀请 ----------
export const sendInvitation = data => request.post('/invitations', data)
export const getMyInvitations = params => request.get('/invitations/my', { params })
export const respondInvitation = (id, data) => request.put(`/invitations/${id}/response`, data)

// ---------- 项目 ----------
export const createProject = data => request.post('/projects', data)
export const getProjects = params => request.get('/projects', { params })
export const getProjectDetail = id => request.get(`/projects/${id}`)
export const getProjectRisk = id => request.get(`/projects/${id}/risk`)
export const updateProject = (id, data) => request.put(`/projects/${id}`, data)
export const deleteProject = id => request.delete(`/projects/${id}`)
export const createMilestone = (projectId, data) => request.post(`/projects/${projectId}/milestones`, data)
export const getMilestones = projectId => request.get(`/projects/${projectId}/milestones`)
export const updateMilestone = (id, data) => request.put(`/milestones/${id}`, data)
export const deleteMilestone = id => request.delete(`/milestones/${id}`)
export const createTask = (projectId, data) => request.post(`/projects/${projectId}/tasks`, data)
export const getTasks = (projectId, params) => request.get(`/projects/${projectId}/tasks`, { params })
export const updateTask = (id, data) => request.put(`/tasks/${id}`, data)
export const assignTask = (id, assigneeId) => request.put(`/tasks/${id}/assign`, { assigneeId })
export const claimTask = id => request.put(`/tasks/${id}/claim`)
export const completeTask = (id, outcome) => request.put(`/tasks/${id}/complete`, { outcome })
export const getMyTasks = params => request.get('/tasks/mine', { params })

// ---------- 项目周报(成员提交 → 队长汇总 → 教师批阅) ----------
export const getWeeklyReports = (projectId, weekStart) =>
  request.get(`/projects/${projectId}/weekly-reports`, { params: { weekStart } })
export const submitWeeklyReport = (projectId, data) =>
  request.post(`/projects/${projectId}/weekly-reports`, data)
export const submitWeeklySummary = (projectId, data) =>
  request.post(`/projects/${projectId}/weekly-reports/summary`, data)
export const reviewWeeklyReport = (projectId, reportId, data) =>
  request.put(`/projects/${projectId}/weekly-reports/${reportId}/review`, data)

// ---------- 通知 ----------
export const getNotifications = params => request.get('/notifications', { params })
export const getUnreadCount = () => request.get('/notifications/unread-count')
export const markNotificationRead = id => request.put(`/notifications/${id}/read`)
export const markAllNotificationsRead = () => request.put('/notifications/read-all')

// ---------- 教师反馈 ----------
export const createFeedback = (projectId, data) => request.post(`/projects/${projectId}/feedbacks`, data)
export const getProjectFeedbacks = projectId => request.get(`/projects/${projectId}/feedbacks`)
export const getProjectChat = projectId => request.get(`/projects/${projectId}/chat`)
export const sendProjectChat = (projectId, content) => request.post(`/projects/${projectId}/chat`, { content })
export const getMyFeedbacks = () => request.get('/feedbacks/mine')
export const deleteFeedback = id => request.delete(`/feedbacks/${id}`)

// ---------- 成果 ----------
export const getAchievements = params => request.get('/achievements', { params })
export const getMyAchievements = params => request.get('/achievements/mine', { params })
export const createAchievement = data => request.post('/achievements', data)
export const deleteAchievement = id => request.delete(`/achievements/${id}`)
export const uploadAchievementFile = (id, file) => {
  const form = new FormData()
  form.append('file', file)
  return request.post(`/achievements/${id}/file`, form, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}
export const reviewAchievement = (id, data) => request.put(`/achievements/${id}/review`, data)
export const getGuidedAchievements = params => request.get('/achievements', { params })

/** 下载成果附件:需带 token 且走 blob 通道,因此不经统一响应拦截器 */
export const downloadAchievement = async id => {
  const token = localStorage.getItem('token')
  const res = await axios.get(`/api/v1/achievements/${id}/download`, {
    responseType: 'blob',
    headers: token ? { Authorization: 'Bearer ' + token } : {},
  })
  return res.data
}

// ---------- 申请资格预检 / 佐证材料 ----------
export const getApplicationEligibility = recruitmentId => request.get(`/recruitments/${recruitmentId}/eligibility`)
export const uploadApplicationEvidence = file => {
  const form = new FormData()
  form.append('file', file)
  return request.post('/applications/evidence', form, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}

/** 下载申请佐证附件:需带 token 且走 blob 通道,因此不经统一响应拦截器 */
export const downloadApplicationEvidence = async id => {
  const token = localStorage.getItem('token')
  const res = await axios.get(`/api/v1/applications/${id}/evidence`, {
    responseType: 'blob',
    headers: token ? { Authorization: 'Bearer ' + token } : {},
  })
  return res.data
}

// ---------- 招募诊断 / 稳定匹配 / 批量邀请 ----------
export const getRecruitmentDiagnostics = teamId => request.get(`/teams/${teamId}/recruitment-diagnostics`)
export const getStableMatch = teamId => request.get(`/teams/${teamId}/stable-match`)
export const batchSendInvitations = data => request.post('/invitations/batch', data)

// ---------- 能力测评 ----------
export const getAssessmentPaper = recruitmentId => request.get('/assessments/paper', { params: { recruitmentId } })
export const submitAssessment = (id, data) => request.post(`/assessments/${id}/submit`, data)
export const getMyAssessments = () => request.get('/assessments/my')
export const getAssessmentDetail = id => request.get(`/assessments/${id}`)

// ---------- 双向志愿 ----------
export const getMyMatchPreferences = () => request.get('/match/preferences')
export const saveMatchPreferences = recruitmentIds => request.post('/match/preferences', { recruitmentIds })

// ---------- 内容举报 / 后台审核 ----------
export const createReport = data => request.post('/reports', data)
export const getMyReports = () => request.get('/reports/mine')
export const getAdminReports = params => request.get('/admin/reports', { params })
export const handleReport = (id, data) => request.put(`/admin/reports/${id}`, data)
export const getAdminOverview = () => request.get('/admin/overview')
export const getOperationLogs = params => request.get('/admin/operation-logs', { params })
export const getAdminUsers = params => request.get('/admin/users', { params })
export const updateAdminUserRole = (id, role) => request.put(`/admin/users/${id}/role`, { role })
export const resetAdminUserPassword = (id, password) => request.put(`/admin/users/${id}/password`, { password })

// ---------- 业务规则配置 / 教师工作量 ----------
export const getSystemConfigs = () => request.get('/admin/configs')
export const updateSystemConfig = (key, value) => request.put(`/admin/configs/${key}`, { value })
export const getTeacherWorkload = () => request.get('/teachers/workload')

// ---------- 平台统计报表 ----------
export const getStatistics = params => request.get('/admin/statistics', { params })
export const createStatisticsSnapshot = params => request.post('/admin/statistics/snapshot', null, { params })
export const getStatisticsSnapshots = params => request.get('/admin/statistics/snapshots', { params })
export const deleteStatisticsSnapshot = id => request.delete(`/admin/statistics/snapshots/${id}`)

// ---------- 管理后台数据看板 ----------
export const getAdminDashboard = () => request.get('/admin/dashboard')

// ---------- 知识库 ----------
export const getKnowledgeDocuments = params => request.get('/knowledge/documents', { params })
export const getKnowledgeDocument = id => request.get(`/knowledge/documents/${id}`)
export const createKnowledgeDocument = data => request.post('/knowledge/documents', data)
export const updateKnowledgeDocument = (id, data) => request.put(`/knowledge/documents/${id}`, data)
export const deleteKnowledgeDocument = id => request.delete(`/knowledge/documents/${id}`)
export const reindexKnowledgeDocument = id => request.post(`/knowledge/documents/${id}/reindex`)
export const reindexAllKnowledge = () => request.post('/knowledge/reindex-all')
export const uploadKnowledgeDocument = (file, params) => {
  const form = new FormData()
  form.append('file', file)
  return request.post('/knowledge/upload', form, {
    params,
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}
export const syncKnowledge = () => request.post('/knowledge/sync')
export const getKnowledgeStats = () => request.get('/knowledge/stats')

// ---------- AI 助手 ----------
export const aiChat = data => request.post('/ai/chat', data)
export const getAiMessages = params => request.get('/ai/messages', { params })
export const clearAiMessages = () => request.delete('/ai/messages')
export const getAiSessions = () => request.get('/ai/sessions')
export const deleteAiSession = id => request.delete(`/ai/sessions/${id}`)
export const getAiSource = chunkId => request.get(`/ai/sources/${chunkId}`)
export const feedbackAiMessage = (id, feedback) => request.put(`/ai/messages/${id}/feedback`, null, { params: { feedback } })
export const getAiConfig = () => request.get('/admin/ai-config')
export const updateAiConfig = data => request.put('/admin/ai-config', data)
export const getAiQuality = () => request.get('/admin/ai-quality')
export const getAiUsage = () => request.get('/admin/ai-usage')
export const deleteAiMessage = id => request.delete(`/ai/messages/${id}`)
