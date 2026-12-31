<template>
  <div>
    <template v-if="project">
    <el-card class="page-card">
      <div class="head-row">
        <div>
          <div class="head-title">
            <b style="font-size:18px">{{ project.name }}</b>
            <el-tag :type="projType(project.status)" size="small">{{ projLabel(project.status) }}</el-tag>
            <el-tag size="small" effect="plain" :type="project.type === 'COMPETITION' ? 'warning' : 'primary'">
              {{ project.type === 'COMPETITION' ? '竞赛项目' : '自定义项目' }}
            </el-tag>
          </div>
          <div class="head-sub">
            <span v-if="project.teamName">团队:{{ project.teamName }}</span>
            <span>周期:{{ project.startDate || '?' }} ~ {{ project.endDate || '?' }}</span>
            <span>里程碑:{{ milestones.length }}</span>
            <span>任务:{{ tasks.length }}</span>
          </div>
          <div class="head-desc">{{ project.description || '暂无项目描述' }}</div>
        </div>
        <div class="head-actions">
          <el-button v-if="isOwner" type="danger" plain @click="onDelete">删除项目</el-button>
          <el-button v-if="!isOwner" text class="report-link" @click="openReport">举报</el-button>
        </div>
      </div>
    </el-card>

    <el-alert v-if="project.riskLevel && project.riskLevel !== 'LOW'" class="risk-alert"
      :type="project.riskLevel === 'HIGH' ? 'error' : 'warning'" :closable="false" show-icon
      :title="project.riskLevel === 'HIGH' ? '高风险项目预警' : '中风险提醒'">
      <ul class="risk-reasons">
        <li v-for="r in project.riskReasons || []" :key="r">{{ r }}</li>
      </ul>
    </el-alert>

    <el-row :gutter="16">
      <el-col :span="10">
        <el-card class="page-card">
          <template #header>
            <div class="card-head">
              <span>里程碑</span>
              <el-button v-if="canManage" size="small" type="primary" @click="msVisible = true">新建里程碑</el-button>
            </div>
          </template>
          <el-empty v-if="!milestones.length" description="暂无里程碑" :image-size="80" />
          <div v-else class="timeline">
            <div v-for="(m, i) in milestones" :key="m.id" class="ms-item">
              <div class="ms-rail">
                <span class="ms-dot" :class="{ done: m.status === 'COMPLETED', doing: m.status === 'IN_PROGRESS' }"></span>
                <span v-if="i < milestones.length - 1" class="ms-line"></span>
              </div>
              <div class="ms-body">
                <div class="ms-head">
                  <b>{{ m.name }}</b>
                  <el-tag size="small" effect="light"
                    :type="m.status === 'COMPLETED' ? 'success' : (m.status === 'IN_PROGRESS' ? 'primary' : 'info')">
                    {{ msLabel(m.status) }}
                  </el-tag>
                </div>
                <div class="ms-desc">
                  <div>截止:{{ (m.deadline || '').replace('T', ' ') }}</div>
                  <div v-if="m.description">{{ m.description }}</div>
                  <div v-if="canManage" class="ms-actions">
                    <el-button v-if="m.status === 'PENDING'" link type="primary" size="small"
                      @click="startMilestone(m)">开始</el-button>
                    <el-button v-if="m.status !== 'COMPLETED'" link type="success" size="small"
                      @click="completeMilestone(m)">完成</el-button>
                    <el-button link type="danger" size="small" @click="removeMilestone(m)">删除</el-button>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </el-card>
      </el-col>

      <el-col :span="14">
        <el-card class="page-card">
          <template #header>
            <div class="card-head board-head">
              <div class="board-title">
                <span>任务看板</span>
                <span class="board-stats">
                  完成率 <b>{{ taskStat.rate }}%</b>
                  <span class="dim">· 已完成 {{ taskStat.done }}/{{ taskStat.total }} · 逾期 {{ taskStat.overdue }}</span>
                </span>
              </div>
              <div class="board-ops">
                <el-checkbox v-model="onlyOverdue" size="small">只看逾期</el-checkbox>
                <el-select v-model="taskFilter" placeholder="筛选负责人" clearable size="small" style="width:150px">
                  <el-option v-for="m in members" :key="m.userId" :label="m.realName" :value="m.userId" />
                </el-select>
                <el-button v-if="canManage" size="small" type="primary" @click="openCreateTask">新建任务</el-button>
              </div>
            </div>
          </template>
          <div class="board-progress">
            <el-progress :percentage="taskStat.rate" :stroke-width="7"
              :color="taskStat.rate === 100 ? '#4f795d' : '#7d9b8a'" :show-text="false" />
            <div class="board-progress-side">
              <span>待办 {{ taskStat.todo }}</span>
              <span>进行中 {{ taskStat.doing }}</span>
              <span :class="{ risk: taskStat.overdue > 0 }">逾期 {{ taskStat.overdue }}</span>
            </div>
          </div>
          <el-empty v-if="!filteredTasks.length" description="暂无任务" :image-size="80" />
          <div v-else class="board">
            <div v-for="col in boardColumns" :key="col.status" class="board-col">
              <div class="board-col-title">
                {{ col.label }}
                <el-badge :value="col.items.length" type="info" />
              </div>
              <div v-for="t in col.items" :key="t.id" class="task-card" :class="{ overdue: t.overdue }">
                <div class="task-title">{{ t.title }}</div>
                <div class="task-meta">
                  <el-tag size="small" :type="prioType(t.priority)">{{ prioLabel(t.priority) }}</el-tag>
                  <el-tag v-if="t.overdue" size="small" type="danger" effect="dark">已逾期</el-tag>
                  <el-tag v-if="t.dependBlocked" size="small" type="info" effect="plain">待前置</el-tag>
                  <span v-if="t.milestoneName" class="task-ms">{{ t.milestoneName }}</span>
                </div>
                <div class="task-foot">
                  <span>{{ t.assigneeName || '未分配' }}</span>
                  <span v-if="t.deadline">{{ (t.deadline || '').slice(0, 16).replace('T', ' ') }}</span>
                </div>
                <div v-if="t.dependOnTitle" class="task-dep">前置:{{ t.dependOnTitle }}</div>
                <div v-if="t.outcome" class="task-outcome">
                  <span class="task-outcome-label">成果说明</span>{{ t.outcome }}
                </div>
                <div class="task-actions">
                  <el-button v-if="canManage" link size="small" type="primary" @click="openAssign(t)">分配</el-button>
                  <el-button v-if="canManage" link size="small" @click="openEditTask(t)">编辑</el-button>
                  <el-button v-if="!t.assigneeId && t.status !== 'DONE'" link size="small" type="primary"
                    @click="onClaimTask(t)">认领</el-button>
                  <el-button v-if="t.status !== 'DONE'" link size="small" type="success"
                    :disabled="t.dependBlocked" @click="onCompleteTask(t)">完成</el-button>
                </div>
              </div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="page-card weekly-panel">
      <template #header>
        <div class="card-head weekly-head">
          <div class="card-title">
            项目周报
            <span class="dim weekly-sub">{{ weekLabel }} · 成员提交 → 队长汇总 → 教师批阅</span>
          </div>
          <div class="weekly-ops">
            <el-select v-model="weekStart" size="small" style="width:214px" @change="loadWeekly">
              <el-option v-for="w in weekOptions" :key="w.value" :label="w.label" :value="w.value" />
            </el-select>
            <el-button v-if="canSubmitWeekly" size="small" type="primary" @click="openWeekly()">提交我的周报</el-button>
            <el-button v-if="canSummary" size="small" type="success" plain @click="openSummary">汇总本周</el-button>
          </div>
        </div>
      </template>

      <div class="weekly-status">
        <span class="status-title">成员提交情况</span>
        <div class="status-chips">
          <span v-for="m in members" :key="m.userId" class="status-chip"
            :class="memberReport(m.userId) ? 'ok' : (isCurrentWeek ? 'wait' : 'late')">
            <i></i>{{ m.realName }}
            <em>{{ memberReport(m.userId) ? '已提交' : (isCurrentWeek ? '待提交' : '逾期未交') }}</em>
          </span>
          <span v-if="!members.length" class="dim">该项目暂无关联团队成员</span>
        </div>
        <el-tag v-if="!isCurrentWeek && lateCount > 0" type="danger" effect="light">
          {{ lateCount }} 名成员逾期未交
        </el-tag>
      </div>

      <div v-loading="loadingWeekly" class="weekly-body">
        <div class="weekly-col">
          <div class="col-title">成员周报 <span class="dim">{{ memberReports.length }} 份</span></div>
          <EmptyState v-if="!loadingWeekly && !memberReports.length" title="本周暂无成员周报"
            description="成员提交后,队长可一键汇总并提交给指导教师批阅。" icon="Notebook" />
          <div v-for="r in memberReports" :key="r.id" class="report-card">
            <div class="report-head">
              <b>{{ r.userName }}</b>
              <span class="dim report-time">{{ (r.updateTime || r.createTime || '').slice(0, 16).replace('T', ' ') }}</span>
              <el-button v-if="r.userId === authUser?.id" link type="primary" size="small"
                @click="openWeekly(r)">修改</el-button>
            </div>
            <div class="report-sec"><span class="sec-label">本周工作</span>{{ r.content }}</div>
            <div v-if="r.planNext" class="report-sec"><span class="sec-label">下周计划</span>{{ r.planNext }}</div>
            <div v-if="r.issues" class="report-sec risk"><span class="sec-label">问题与风险</span>{{ r.issues }}</div>
          </div>
        </div>

        <div class="weekly-col">
          <div class="col-title">队长汇总与教师批阅</div>
          <div v-if="summaryReport" class="summary-card">
            <div class="summary-head">
              <b>{{ summaryReport.userName }} 的汇总</b>
              <el-tag size="small" effect="light"
                :type="summaryReport.status === 'REVIEWED' ? 'success' : 'warning'">
                {{ summaryReport.status === 'REVIEWED' ? '已批阅' : '待批阅' }}
              </el-tag>
            </div>
            <div class="summary-content">{{ summaryReport.content }}</div>
            <div v-if="summaryReport.status === 'REVIEWED'" class="review-box">
              <div class="review-head">
                <span>教师批阅 · {{ summaryReport.reviewerName }}</span>
                <el-rate :model-value="summaryReport.reviewScore" disabled size="small" />
              </div>
              <p>{{ summaryReport.reviewComment }}</p>
              <span class="dim">{{ (summaryReport.reviewTime || '').slice(0, 16).replace('T', ' ') }}</span>
            </div>
            <div v-if="isTeacher" class="summary-actions">
              <el-button size="small" type="primary" plain @click="openReview">
                {{ summaryReport.status === 'REVIEWED' ? '重新批阅' : '批阅' }}
              </el-button>
            </div>
          </div>
          <EmptyState v-else title="尚未汇总"
            description="队长可基于成员周报一键生成本周汇总,提交后指导教师即可批阅。" icon="Notebook" />
        </div>
      </div>
    </el-card>

    <el-row :gutter="16">
      <el-col :span="14">
        <el-card class="page-card">
          <template #header>
            <div class="card-head">
              <div class="card-title">项目成果</div>
              <el-button size="small" type="primary" @click="openAch">上传成果</el-button>
            </div>
          </template>
          <div class="ach-list" v-loading="loadingAch">
            <div v-for="a in achievements" :key="a.id" class="ach-row">
              <span class="ach-ico"><el-icon :size="16"><Files /></el-icon></span>
              <div class="ach-main">
                <div class="ach-name">
                  {{ a.name }}
                  <el-tag size="small" effect="light" :type="reviewType(a.status)">{{ reviewLabel(a.status) }}</el-tag>
                </div>
                <div class="ach-meta">
                  <span class="chip">{{ achCat(a.category) }}</span>
                  <span v-if="a.milestoneName" class="chip">{{ a.milestoneName }}</span>
                  <span v-if="a.awardName" class="chip award">
                    {{ a.awardLevel ? a.awardLevel + ' · ' : '' }}{{ a.awardName }}
                  </span>
                  <span class="dim">{{ a.uploaderName }} · {{ (a.createTime || '').slice(0, 10) }}</span>
                </div>
                <div v-if="a.contributors && a.contributors.length" class="ach-contrib">
                  贡献人:
                  <span v-for="c in a.contributors" :key="c.userId" class="contrib-chip">
                    {{ c.userName }}<template v-if="c.contribution">({{ c.contribution }})</template>
                  </span>
                </div>
                <div v-if="a.status === 'REJECTED' && a.reviewNote" class="ach-note">驳回原因:{{ a.reviewNote }}</div>
              </div>
              <template v-if="(isTeacher || isOwner) && a.status === 'PENDING'">
                <el-button size="small" link type="success" :loading="reviewingId === a.id"
                  @click="onReviewAch(a, true)">通过</el-button>
                <el-button size="small" link type="danger" :loading="reviewingId === a.id"
                  @click="onReviewAch(a, false)">驳回</el-button>
              </template>
              <el-button v-if="a.filePath" size="small" plain type="primary" @click="downloadAch(a)">下载</el-button>
            </div>
            <EmptyState v-if="!loadingAch && !achievements.length" title="暂无成果"
              description="把需求文档、源代码或数据归档到这里,团队成员和指导教师都能直接下载。" icon="Files" />
          </div>
        </el-card>
      </el-col>

      <el-col :span="10">
        <el-card class="page-card">
          <template #header>
            <div class="card-head">
              <div class="card-title">指导教师反馈</div>
              <el-button v-if="isTeacher" size="small" type="primary" @click="fbVisible = true">给出反馈</el-button>
            </div>
          </template>
          <div class="fb-list" v-loading="loadingFb">
            <div v-for="f in feedbacks" :key="f.id" class="fb-row">
              <div class="fb-head">
                <b>{{ f.teacherName }}</b>
                <el-rate :model-value="f.score" disabled size="small" />
              </div>
              <p class="fb-text">{{ f.content }}</p>
              <div class="fb-tip" v-if="f.suggestion">建议:{{ f.suggestion }}</div>
              <div class="fb-time dim">{{ (f.createTime || '').replace('T', ' ').slice(0, 16) }}</div>
            </div>
            <EmptyState v-if="!loadingFb && !feedbacks.length" title="暂无反馈"
              description="指导教师可以在此对项目进展给出评分与改进建议。" icon="ChatLineSquare" />
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card v-if="project.teamId && isMember" class="page-card chat-panel">
      <template #header>
        <div class="card-head chat-head">
          <div class="card-title">
            项目群聊
            <span class="dim chat-sub">{{ project.teamName }} · 团队成员 {{ members.length }} 人</span>
          </div>
          <div class="chat-head-right">
            <div class="member-chips">
              <button v-for="m in members" :key="m.userId" type="button" class="member-chip"
                :class="{ leader: m.role === 'LEADER', self: m.userId === authUser?.id }"
                :title="m.userId === authUser?.id ? '这是你' : `与 ${m.realName} 私聊`"
                :disabled="m.userId === authUser?.id"
                @click="chatMember(m)">{{ m.realName }}</button>
            </div>
            <el-button size="small" plain @click="loadChat()">刷新</el-button>
          </div>
        </div>
      </template>
      <div ref="chatListRef" v-loading="loadingChat" class="chat-list">
        <EmptyState v-if="!loadingChat && !chatMessages.length" title="还没有群聊消息"
          description="同步项目进度、讨论分工或记录待解决的问题,团队成员都能看到。" icon="ChatLineSquare" />
        <div v-for="m in chatMessages" :key="m.id" class="chat-msg" :class="{ mine: m.userId === authUser?.id }">
          <el-avatar :size="30" class="chat-avatar">{{ (m.userName || '?').slice(0, 1) }}</el-avatar>
          <div class="chat-main">
            <div class="chat-meta">
              <b class="chat-sender" :title="m.userId === authUser?.id ? '' : `与 ${m.userName} 私聊`"
                @click="chatSender(m)">{{ m.userName }}</b>
              <span class="chat-time">{{ (m.createTime || '').replace('T', ' ').slice(0, 16) }}</span>
            </div>
            <div class="chat-bubble">{{ m.content }}</div>
          </div>
        </div>
      </div>
      <div class="chat-composer">
        <el-input v-model="chatContent" type="textarea" :rows="2" maxlength="1000" show-word-limit
          placeholder="同步项目进度、说明遇到的问题或讨论下一步安排…(Ctrl + Enter 发送)"
          @keydown.ctrl.enter.prevent="sendChat" />
        <div class="chat-foot">
          <span class="dim">团队成员均可发言,消息每 5 秒自动刷新</span>
          <el-button type="primary" :loading="sendingChat" :disabled="!chatContent.trim()" @click="sendChat">
            发送
          </el-button>
        </div>
      </div>
    </el-card>

    <!-- 上传成果 -->
    <el-dialog v-model="achVisible" title="上传项目成果" width="520px">
      <el-form ref="achFormRef" :model="achForm" :rules="achRules" label-width="88px">
        <el-form-item label="成果名称" prop="name">
          <el-input v-model="achForm.name" maxlength="200" show-word-limit placeholder="如:需求规格说明书 v1.0" />
        </el-form-item>
        <el-form-item label="分类" prop="category">
          <el-radio-group v-model="achForm.category">
            <el-radio-button v-for="c in achCategories" :key="c.value" :value="c.value">{{ c.label }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <template v-if="achForm.category === 'AWARD'">
          <el-form-item label="获奖级别">
            <el-select v-model="achForm.awardLevel" clearable placeholder="选择获奖级别" style="width:100%">
              <el-option v-for="l in awardLevels" :key="l" :label="l" :value="l" />
            </el-select>
          </el-form-item>
          <el-form-item label="奖项名称">
            <el-input v-model="achForm.awardName" maxlength="200" placeholder="如:省级一等奖" />
          </el-form-item>
          <el-form-item label="证书编号">
            <el-input v-model="achForm.certificateNo" maxlength="100" />
          </el-form-item>
          <el-form-item label="获奖日期">
            <el-date-picker v-model="achForm.awardDate" type="date" value-format="YYYY-MM-DD" style="width:100%" />
          </el-form-item>
        </template>
        <el-form-item label="关联里程碑">
          <el-select v-model="achForm.milestoneId" clearable placeholder="可选,归档到某个里程碑" style="width:100%">
            <el-option v-for="m in milestones" :key="m.id" :label="m.name" :value="m.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="贡献人">
          <el-select v-model="achForm.contributorIds" multiple filterable placeholder="选择参与该成果的成员" style="width:100%">
            <el-option v-for="m in members" :key="m.userId" :label="m.realName" :value="m.userId" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="achForm.contributorIds.length" label="贡献说明">
          <el-input v-model="achForm.contribution" maxlength="200" placeholder="如:方案设计、前端开发、数据分析" />
        </el-form-item>
        <el-form-item label="成果说明" prop="description">
          <el-input v-model="achForm.description" type="textarea" :rows="3" maxlength="2000" show-word-limit />
        </el-form-item>
        <el-form-item label="附件">
          <el-upload drag :auto-upload="false" :limit="1" :on-change="onAchFile" :on-remove="() => { achFile = null }">
            <el-icon :size="24"><UploadFilled /></el-icon>
            <div class="el-upload__text">将文件拖到此处,或<em>点击选择</em></div>
          </el-upload>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="achVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingAch" @click="saveAch">提交</el-button>
      </template>
    </el-dialog>

    <!-- 教师反馈 -->
    <el-dialog v-model="fbVisible" title="给出指导反馈" width="540px">
      <el-form ref="fbFormRef" :model="fbForm" :rules="fbRules" label-width="88px">
        <el-form-item label="评分" prop="score">
          <el-rate v-model="fbForm.score" />
        </el-form-item>
        <el-form-item label="评价内容" prop="content">
          <el-input v-model="fbForm.content" type="textarea" :rows="4" maxlength="2000" show-word-limit
            placeholder="对项目进展、方向与完成度的整体评价" />
        </el-form-item>
        <el-form-item label="改进建议" prop="suggestion">
          <el-input v-model="fbForm.suggestion" type="textarea" :rows="3" maxlength="2000" show-word-limit
            placeholder="下一阶段的具体改进方向" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="fbVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingFb" @click="saveFeedback">提交反馈</el-button>
      </template>
    </el-dialog>

    <!-- 新建里程碑 -->
    <el-dialog v-model="msVisible" title="新建里程碑" width="500px">
      <el-form ref="msFormRef" :model="msForm" :rules="msRules" label-width="90px">
        <el-form-item label="名称" prop="name"><el-input v-model="msForm.name" maxlength="100" /></el-form-item>
        <el-form-item label="截止时间" prop="deadline">
          <el-date-picker v-model="msForm.deadline" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width:100%" />
        </el-form-item>
        <el-form-item label="顺序号"><el-input-number v-model="msForm.orderNum" :min="0" /></el-form-item>
        <el-form-item label="描述"><el-input v-model="msForm.description" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="msVisible = false">取消</el-button>
        <el-button type="primary" @click="onCreateMs">创建</el-button>
      </template>
    </el-dialog>

    <!-- 新建/编辑任务 -->
    <el-dialog v-model="taskVisible" :title="taskEditId ? '编辑任务' : '新建任务'" width="520px">
      <el-form ref="taskFormRef" :model="taskForm" :rules="taskRules" label-width="90px">
        <el-form-item label="标题" prop="title"><el-input v-model="taskForm.title" maxlength="200" /></el-form-item>
        <el-form-item label="里程碑">
          <el-select v-model="taskForm.milestoneId" clearable style="width:100%">
            <el-option v-for="m in milestones" :key="m.id" :label="m.name" :value="m.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="前置任务">
          <el-select v-model="taskForm.dependOnId" clearable filterable placeholder="无(可选,前置完成后才可完成本任务)"
            style="width:100%">
            <el-option v-for="t in dependencyOptions" :key="t.id" :label="t.title" :value="t.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="!taskEditId" label="负责人">
          <el-select v-model="taskForm.assigneeId" clearable filterable style="width:100%">
            <el-option v-for="m in members" :key="m.userId" :label="m.realName" :value="m.userId" />
          </el-select>
        </el-form-item>
        <el-form-item label="优先级">
          <el-select v-model="taskForm.priority" style="width:100%">
            <el-option label="高" :value="1" /><el-option label="中" :value="2" /><el-option label="低" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item label="截止时间">
          <el-date-picker v-model="taskForm.deadline" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width:100%" />
        </el-form-item>
        <el-form-item label="描述"><el-input v-model="taskForm.description" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="taskVisible = false">取消</el-button>
        <el-button type="primary" @click="onSaveTask">保存</el-button>
      </template>
    </el-dialog>

    <!-- 提交周报 -->
    <el-dialog v-model="weeklyVisible" :title="`提交 ${weekLabel} 周报`" width="560px">
      <el-form ref="weeklyFormRef" :model="weeklyForm" :rules="weeklyRules" label-width="92px">
        <el-form-item label="本周工作" prop="content">
          <el-input v-model="weeklyForm.content" type="textarea" :rows="4" maxlength="4000" show-word-limit
            placeholder="完成了哪些任务、关键产出与进展" />
        </el-form-item>
        <el-form-item label="下周计划">
          <el-input v-model="weeklyForm.planNext" type="textarea" :rows="2" maxlength="4000" show-word-limit
            placeholder="下一周的重点安排(可选)" />
        </el-form-item>
        <el-form-item label="问题与风险">
          <el-input v-model="weeklyForm.issues" type="textarea" :rows="2" maxlength="4000" show-word-limit
            placeholder="需要协调或存在风险的事项(可选)" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="weeklyVisible = false">取消</el-button>
        <el-button type="primary" :loading="weeklySaving" @click="saveWeekly">提交周报</el-button>
      </template>
    </el-dialog>

    <!-- 队长汇总 -->
    <el-dialog v-model="summaryVisible" title="汇总本周周报" width="600px">
      <p class="dialog-tip">汇总内容将提交给指导教师批阅;留空时系统会按成员周报自动生成。</p>
      <el-input v-model="summaryContent" type="textarea" :rows="10" maxlength="4000" show-word-limit />
      <template #footer>
        <el-button @click="summaryVisible = false">取消</el-button>
        <el-button type="primary" :loading="summarySaving" @click="saveSummary">提交汇总</el-button>
      </template>
    </el-dialog>

    <!-- 教师批阅 -->
    <el-dialog v-model="reviewVisible" title="批阅项目周报" width="520px">
      <el-form ref="reviewFormRef" :model="reviewForm" :rules="reviewRules" label-width="88px">
        <el-form-item label="评分">
          <el-rate v-model="reviewForm.score" />
        </el-form-item>
        <el-form-item label="批阅意见" prop="comment">
          <el-input v-model="reviewForm.comment" type="textarea" :rows="4" maxlength="2000" show-word-limit
            placeholder="本周进展评价与下周改进建议" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reviewVisible = false">取消</el-button>
        <el-button type="primary" :loading="reviewSaving" @click="saveReview">提交批阅</el-button>
      </template>
    </el-dialog>
    </template>
    <ReportDialog v-model="reportVisible" :target="reportTarget" />
  </div>
</template>

<script setup>
import { computed, reactive, ref, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Files, UploadFilled } from '@element-plus/icons-vue'
import EmptyState from '../components/EmptyState.vue'
import ReportDialog from '../components/ReportDialog.vue'
import { useChatStore } from '../store/chat'
import {
  getProjectDetail, deleteProject, createMilestone, updateMilestone, deleteMilestone,
  createTask, updateTask, assignTask, completeTask, claimTask, getTeamMembers,
  getAchievements, createAchievement, uploadAchievementFile, downloadAchievement, reviewAchievement,
  getProjectFeedbacks, createFeedback, getProjectChat, sendProjectChat,
  getWeeklyReports, submitWeeklyReport, submitWeeklySummary, reviewWeeklyReport,
  openDirectChat,
} from '../api'

const route = useRoute()
const projectId = route.params.id
const project = ref(null)
const milestones = ref([])
const tasks = ref([])
const members = ref([])
const taskFilter = ref(null)
const authUser = JSON.parse(localStorage.getItem('user') || 'null')

const chat = useChatStore()

const reportVisible = ref(false)
const reportTarget = ref({ type: 'PROJECT', id: null, name: '' })
const openReport = () => {
  reportTarget.value = { type: 'PROJECT', id: projectId, name: project.value?.name || '该项目' }
  reportVisible.value = true
}

/** 群聊里点击成员 → 与对方私聊(不打断群聊,另开一对一窗口) */
const chatMember = async m => {
  if (!m.userId || m.userId === authUser?.id) return
  try {
    const { data } = await openDirectChat(m.userId, 'TEAM')
    await chat.loadChats()
    await chat.showDirectChat(data)
  } catch { /* 拦截器已提示 */ }
}

const chatSender = async m => {
  if (!m.userId || m.userId === authUser?.id) return
  await chatMember(m)
}

const isOwner = computed(() => project.value && authUser && project.value.creatorId === authUser.id)
const canManage = computed(() => {
  if (!project.value || !authUser) return false
  return project.value.creatorId === authUser.id
})
const isTeacher = computed(() => ['TEACHER', 'ADMIN'].includes(authUser?.role))
const isMember = computed(() => !!authUser && members.value.some(m => m.userId === authUser.id))

/* ---------- 成果 ---------- */
const achievements = ref([])
const loadingAch = ref(false)
const achVisible = ref(false)
const savingAch = ref(false)
const achFile = ref(null)
const achFormRef = ref()
const achCategories = [
  { value: 'DOCUMENT', label: '文档' },
  { value: 'CODE', label: '源码' },
  { value: 'DATA', label: '数据集' },
  { value: 'AWARD', label: '获奖证明' },
  { value: 'OTHER', label: '其他' },
]
const achForm = reactive({
  name: '', category: 'DOCUMENT', description: '',
  awardLevel: '', awardName: '', certificateNo: '', awardDate: null,
  milestoneId: null, contributorIds: [], contribution: '',
})
const awardLevels = ['国家级', '省级', '市级', '校级', '其他']
const achRules = {
  name: [{ required: true, message: '请输入成果名称', trigger: 'blur' }],
  category: [{ required: true, message: '请选择分类', trigger: 'change' }],
}
const achCat = c => achCategories.find(x => x.value === c)?.label || c
const reviewLabel = s => ({ PENDING: '待审核', APPROVED: '已通过', REJECTED: '已驳回' }[s] || '待审核')
const reviewType = s => ({ PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger' }[s] || 'info')
const reviewingId = ref(null)

const onReviewAch = (a, approved) => {
  const doReview = async note => {
    reviewingId.value = a.id
    try {
      await reviewAchievement(a.id, { approved, note })
      ElMessage.success(approved ? '已通过审核' : '已驳回')
      loadAchievements()
    } catch { /* 拦截器已提示 */ } finally {
      reviewingId.value = null
    }
  }
  if (approved) {
    ElMessageBox.confirm(`通过成果「${a.name}」的审核?`, '审核通过', { type: 'success' })
      .then(() => doReview(null)).catch(() => {})
  } else {
    ElMessageBox.prompt('请填写驳回原因', '驳回成果', {
      inputType: 'textarea',
      inputPlaceholder: '说明需要补充或修改的内容',
      inputValidator: v => (v && v.trim() ? true : '驳回原因不能为空'),
    }).then(({ value }) => doReview(value.trim())).catch(() => {})
  }
}

/* ---------- 教师反馈 ---------- */
const feedbacks = ref([])
const loadingFb = ref(false)
const fbVisible = ref(false)
const savingFb = ref(false)
const fbFormRef = ref()
const fbForm = reactive({ score: 4, content: '', suggestion: '' })
const fbRules = {
  score: [{ required: true, message: '请打分', trigger: 'change' }],
  content: [{ required: true, message: '请填写评价内容', trigger: 'blur' }],
}

const msVisible = ref(false)
const msFormRef = ref()
const msForm = reactive({ name: '', deadline: null, orderNum: 0, description: '' })
const msRules = {
  name: [{ required: true, message: '请输入里程碑名称', trigger: 'blur' }],
  deadline: [{ required: true, message: '请选择截止时间', trigger: 'change' }],
}
const taskVisible = ref(false)
const taskFormRef = ref()
const taskEditId = ref(null)
const taskForm = reactive({ title: '', milestoneId: null, assigneeId: null, dependOnId: null, priority: 2, deadline: null, description: '' })
const taskRules = { title: [{ required: true, message: '请输入任务标题', trigger: 'blur' }] }
const onlyOverdue = ref(false)

const projLabel = s => ({ PLANNING: '规划中', IN_PROGRESS: '进行中', COMPLETED: '已完成' }[s] || s)
const projType = s => ({ PLANNING: 'info', IN_PROGRESS: 'primary', COMPLETED: 'success' }[s] || 'info')
const msLabel = s => ({ PENDING: '待开始', IN_PROGRESS: '进行中', COMPLETED: '已完成' }[s] || s)
const prioLabel = p => ({ 1: '高', 2: '中', 3: '低' }[p] || '中')
const prioType = p => ({ 1: 'danger', 2: 'warning', 3: 'info' }[p] || 'info')

const filteredTasks = computed(() => {
  let list = tasks.value
  if (taskFilter.value) list = list.filter(t => t.assigneeId === taskFilter.value)
  if (onlyOverdue.value) list = list.filter(t => t.overdue)
  return list
})

const taskStat = computed(() => {
  const total = tasks.value.length
  const done = tasks.value.filter(t => t.status === 'DONE').length
  const doing = tasks.value.filter(t => t.status === 'IN_PROGRESS').length
  const todo = tasks.value.filter(t => t.status === 'TODO').length
  const overdue = tasks.value.filter(t => t.overdue).length
  return { total, done, doing, todo, overdue, rate: total ? Math.round(done * 100 / total) : 0 }
})

/** 前置任务候选:同项目其它任务 */
const dependencyOptions = computed(() => tasks.value.filter(t => t.id !== taskEditId.value))

const boardColumns = computed(() => [
  { label: '待办', status: 'TODO', items: filteredTasks.value.filter(t => t.status === 'TODO') },
  { label: '进行中', status: 'IN_PROGRESS', items: filteredTasks.value.filter(t => t.status === 'IN_PROGRESS') },
  { label: '已完成', status: 'DONE', items: filteredTasks.value.filter(t => t.status === 'DONE') },
])

/* ---------- 项目团队群聊 ---------- */
const chatMessages = ref([])
const chatContent = ref('')
const loadingChat = ref(false)
const sendingChat = ref(false)
const chatListRef = ref(null)
let chatTimer = null

const scrollChat = async () => {
  await nextTick()
  if (chatListRef.value) chatListRef.value.scrollTop = chatListRef.value.scrollHeight
}

const loadChat = async (silent = false) => {
  if (!project.value?.teamId || !isMember.value) return
  if (!silent) loadingChat.value = true
  try {
    const { data } = await getProjectChat(projectId)
    const next = data || []
    const grew = next.length !== chatMessages.value.length
    chatMessages.value = next
    if (grew) scrollChat()
  } catch { /* 拦截器已提示 */ } finally {
    loadingChat.value = false
  }
}

const sendChat = async () => {
  const text = chatContent.value.trim()
  if (!text || sendingChat.value) return
  sendingChat.value = true
  try {
    await sendProjectChat(projectId, text)
    chatContent.value = ''
    await loadChat(true)
    scrollChat()
  } catch { /* 拦截器已提示 */ } finally {
    sendingChat.value = false
  }
}

const load = async () => {
  const { data } = await getProjectDetail(projectId)
  project.value = data.project
  milestones.value = data.milestones
  tasks.value = data.tasks
  if (project.value.teamId) {
    try {
      const { data: m } = await getTeamMembers(project.value.teamId)
      members.value = m
    } catch { /* 忽略 */ }
  }
  loadAchievements()
  loadFeedbacks()
  loadChat(true)
  loadWeekly()
}

/* ---------- 成果与反馈的数据操作 ---------- */
const loadAchievements = async () => {
  loadingAch.value = true
  try {
    const { data } = await getAchievements({ projectId, pageNum: 1, pageSize: 50 })
    achievements.value = data.list || []
  } catch { /* 拦截器已提示 */ } finally {
    loadingAch.value = false
  }
}

const loadFeedbacks = async () => {
  loadingFb.value = true
  try {
    const { data } = await getProjectFeedbacks(projectId)
    feedbacks.value = data || []
  } catch { /* 拦截器已提示 */ } finally {
    loadingFb.value = false
  }
}

const openAch = () => {
  Object.assign(achForm, {
    name: '', category: 'DOCUMENT', description: '',
    awardLevel: '', awardName: '', certificateNo: '', awardDate: null,
    milestoneId: null, contributorIds: [], contribution: '',
  })
  achFile.value = null
  achVisible.value = true
}

const onAchFile = f => { achFile.value = f.raw }

const saveAch = () => {
  achFormRef.value.validate(async valid => {
    if (!valid) return
    savingAch.value = true
    try {
      const award = achForm.category === 'AWARD'
        ? {
            awardLevel: achForm.awardLevel || null,
            awardName: achForm.awardName || null,
            certificateNo: achForm.certificateNo || null,
            awardDate: achForm.awardDate || null,
          }
        : {}
      const { data } = await createAchievement({
        name: achForm.name,
        category: achForm.category,
        description: achForm.description,
        projectId: Number(projectId),
        milestoneId: achForm.milestoneId,
        ...award,
        contributors: achForm.contributorIds.map(id => ({
          userId: id,
          contribution: achForm.contribution || null,
        })),
      })
      if (achFile.value) await uploadAchievementFile(data.id, achFile.value)
      ElMessage.success('成果已提交')
      achVisible.value = false
      loadAchievements()
    } catch { /* 拦截器已提示 */ } finally {
      savingAch.value = false
    }
  })
}

const downloadAch = async a => {
  try {
    const blob = await downloadAchievement(a.id)
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = a.fileName || 'attachment'
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(url)
  } catch { ElMessage.error('下载失败') }
}

const saveFeedback = () => {
  fbFormRef.value.validate(async valid => {
    if (!valid) return
    savingFb.value = true
    try {
      await createFeedback(projectId, { ...fbForm })
      ElMessage.success('反馈已提交,团队已收到通知')
      fbVisible.value = false
      Object.assign(fbForm, { score: 4, content: '', suggestion: '' })
      loadFeedbacks()
    } catch { /* 拦截器已提示 */ } finally {
      savingFb.value = false
    }
  })
}

const onCreateMs = () => {
  msFormRef.value.validate(async valid => {
    if (!valid) return
    await createMilestone(projectId, { ...msForm })
    ElMessage.success('里程碑已创建')
    msVisible.value = false
    Object.assign(msForm, { name: '', deadline: null, orderNum: 0, description: '' })
    load()
  })
}

const startMilestone = async m => {
  await updateMilestone(m.id, { status: 'IN_PROGRESS' })
  ElMessage.success('已开始')
  load()
}

const completeMilestone = async m => {
  await updateMilestone(m.id, { status: 'COMPLETED' })
  ElMessage.success('已完成')
  load()
}

const removeMilestone = m => {
  ElMessageBox.confirm(`删除里程碑「${m.name}」?关联任务将解除关联`, '删除里程碑', { type: 'warning' })
    .then(async () => {
      await deleteMilestone(m.id)
      ElMessage.success('已删除')
      load()
    }).catch(() => {})
}

const onSaveTask = () => {
  taskFormRef.value.validate(async valid => {
    if (!valid) return
    if (taskEditId.value) {
      await updateTask(taskEditId.value, {
        title: taskForm.title, milestoneId: taskForm.milestoneId, dependOnId: taskForm.dependOnId,
        priority: taskForm.priority, deadline: taskForm.deadline, description: taskForm.description,
      })
    } else {
      await createTask(projectId, { ...taskForm })
    }
    ElMessage.success('已保存')
    taskVisible.value = false
    taskEditId.value = null
    Object.assign(taskForm, { title: '', milestoneId: null, assigneeId: null, dependOnId: null, priority: 2, deadline: null, description: '' })
    load()
  })
}

const openCreateTask = () => {
  taskEditId.value = null
  Object.assign(taskForm, { title: '', milestoneId: null, assigneeId: null, dependOnId: null, priority: 2, deadline: null, description: '' })
  taskVisible.value = true
}

const openEditTask = t => {
  taskEditId.value = t.id
  Object.assign(taskForm, {
    title: t.title, milestoneId: t.milestoneId, dependOnId: t.dependOnId, priority: t.priority,
    deadline: t.deadline, description: t.description,
  })
  taskVisible.value = true
}

const openAssign = t => {
  ElMessageBox.prompt(`将任务「${t.title}」分配给(输入成员数字ID)`, '分配任务')
    .then(async ({ value }) => {
      const id = Number(value)
      if (Number.isNaN(id)) return ElMessage.warning('请输入数字ID')
      await assignTask(t.id, id)
      ElMessage.success('已分配')
      load()
    }).catch(() => {})
}

const onClaimTask = t => {
  ElMessageBox.confirm(`认领任务「${t.title}」?认领后你将成为该任务的负责人`, '认领任务', { type: 'info' })
    .then(async () => {
      await claimTask(t.id)
      ElMessage.success('认领成功')
      load()
    }).catch(() => {})
}

const onCompleteTask = t => {
  ElMessageBox.prompt(`完成任务「${t.title}」,可填写成果说明`, '完成任务', {
    inputType: 'textarea',
    inputPlaceholder: '简要说明任务产出,如:已完成需求文档并归档(可留空)',
    inputValidator: v => !v || v.length <= 2000 || '成果说明不超过 2000 字',
    confirmButtonText: '确认完成',
    type: 'success',
  }).then(async ({ value }) => {
    await completeTask(t.id, value && value.trim() ? value.trim() : null)
    ElMessage.success('任务已完成')
    load()
  }).catch(() => {})
}

/* ---------- 项目周报 ---------- */
const pad2 = n => String(n).padStart(2, '0')
const fmtDate = d => `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`
const mondayOf = date => {
  const d = new Date(date)
  const offset = (d.getDay() + 6) % 7
  d.setDate(d.getDate() - offset)
  return d
}
const weekOptions = computed(() => Array.from({ length: 10 }, (_, i) => {
  const monday = mondayOf(new Date())
  monday.setDate(monday.getDate() - i * 7)
  const sunday = new Date(monday)
  sunday.setDate(monday.getDate() + 6)
  const tag = i === 0 ? '本周' : (i === 1 ? '上周' : `${i} 周前`)
  return { value: fmtDate(monday), label: `${fmtDate(monday)} ~ ${fmtDate(sunday)} · ${tag}` }
}))
const weekStart = ref(fmtDate(mondayOf(new Date())))
const isCurrentWeek = computed(() => weekStart.value === weekOptions.value[0]?.value)
const weekLabel = computed(() => weekOptions.value.find(w => w.value === weekStart.value)?.label || weekStart.value)

const weeklyReports = ref([])
const loadingWeekly = ref(false)
const memberReports = computed(() => weeklyReports.value.filter(r => r.reportType === 'MEMBER'))
const summaryReport = computed(() => weeklyReports.value.find(r => r.reportType === 'SUMMARY') || null)
const memberReport = userId => memberReports.value.find(r => r.userId === userId)
const lateCount = computed(() =>
  isCurrentWeek.value ? 0 : members.value.filter(m => !memberReport(m.userId)).length
)
const isLeader = computed(() => members.value.some(m => m.userId === authUser?.id && m.role === 'LEADER'))
const canSubmitWeekly = computed(() => isMember.value || isOwner.value)
const canSummary = computed(() => isOwner.value || isLeader.value)

const weeklyVisible = ref(false)
const weeklySaving = ref(false)
const weeklyFormRef = ref()
const weeklyForm = reactive({ weekStart: '', content: '', planNext: '', issues: '' })
const weeklyRules = { content: [{ required: true, message: '请填写本周工作内容', trigger: 'blur' }] }

const openWeekly = report => {
  weeklyForm.weekStart = weekStart.value
  if (report && report.reportType === 'MEMBER') {
    Object.assign(weeklyForm, {
      content: report.content || '', planNext: report.planNext || '', issues: report.issues || '',
    })
  } else {
    Object.assign(weeklyForm, { content: '', planNext: '', issues: '' })
  }
  weeklyVisible.value = true
}

const saveWeekly = () => {
  weeklyFormRef.value.validate(async valid => {
    if (!valid) return
    weeklySaving.value = true
    try {
      await submitWeeklyReport(projectId, { ...weeklyForm })
      ElMessage.success('周报已提交')
      weeklyVisible.value = false
      loadWeekly()
    } catch { /* 拦截器已提示 */ } finally {
      weeklySaving.value = false
    }
  })
}

const summaryVisible = ref(false)
const summarySaving = ref(false)
const summaryContent = ref('')

const buildMemberDigest = () => {
  if (!memberReports.value.length) return ''
  const lines = memberReports.value.map(r => `· ${r.userName}:${(r.content || '').replace(/\s+/g, ' ')}`)
  return '本周成员进展汇总:\n' + lines.join('\n')
}

const openSummary = () => {
  summaryContent.value = summaryReport.value ? summaryReport.value.content : buildMemberDigest()
  summaryVisible.value = true
}

const saveSummary = async () => {
  summarySaving.value = true
  try {
    await submitWeeklySummary(projectId, { weekStart: weekStart.value, content: summaryContent.value })
    ElMessage.success('汇总已提交')
    summaryVisible.value = false
    loadWeekly()
  } catch { /* 拦截器已提示 */ } finally {
    summarySaving.value = false
  }
}

const reviewVisible = ref(false)
const reviewSaving = ref(false)
const reviewFormRef = ref()
const reviewForm = reactive({ score: 4, comment: '' })
const reviewRules = { comment: [{ required: true, message: '请填写批阅意见', trigger: 'blur' }] }

const openReview = () => {
  Object.assign(reviewForm, {
    score: summaryReport.value?.reviewScore || 4,
    comment: summaryReport.value?.reviewComment || '',
  })
  reviewVisible.value = true
}

const saveReview = () => {
  reviewFormRef.value.validate(async valid => {
    if (!valid || !summaryReport.value) return
    reviewSaving.value = true
    try {
      await reviewWeeklyReport(projectId, summaryReport.value.id, { ...reviewForm })
      ElMessage.success('批阅完成')
      reviewVisible.value = false
      loadWeekly()
    } catch { /* 拦截器已提示 */ } finally {
      reviewSaving.value = false
    }
  })
}

const loadWeekly = async () => {
  loadingWeekly.value = true
  try {
    const { data } = await getWeeklyReports(projectId, weekStart.value)
    weeklyReports.value = data || []
  } catch { /* 拦截器已提示 */ } finally {
    loadingWeekly.value = false
  }
}

const onDelete = () => {
  ElMessageBox.confirm('删除项目将同时删除里程碑与任务,确定删除?', '删除项目', { type: 'warning' })
    .then(async () => {
      await deleteProject(projectId)
      ElMessage.success('项目已删除')
      window.location.hash = ''
      window.history.back()
    }).catch(() => {})
}

onMounted(async () => {
  try {
    await load()
  } catch { /* 拦截器已提示 */ }
  chatTimer = setInterval(() => loadChat(true), 5000)
})

onBeforeUnmount(() => {
  if (chatTimer) clearInterval(chatTimer)
})
</script>

<style scoped>
.head-row { display: flex; justify-content: space-between; gap: 16px; }
.head-title { display: flex; align-items: center; gap: 10px; }
.head-sub { color: var(--ink-2); font-size: 13px; margin: 8px 0 4px; display: flex; gap: 12px; flex-wrap: wrap; }
.head-desc { color: var(--ink-2); font-size: 13px; }
.risk-alert { margin-bottom: 16px; border-radius: var(--radius-sm); }
.risk-reasons { margin: 2px 0 0; padding-left: 18px; font-size: 12.5px; line-height: 1.8; }
.card-head { display: flex; justify-content: space-between; align-items: center; }
.board-head { align-items: flex-start; gap: 10px; flex-wrap: wrap; }
.board-title { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; font-weight: 600; }
.board-stats { font-size: 12px; font-weight: 400; color: var(--ink-2); }
.board-stats b { color: var(--brand-700); font-size: 14px; }
.board-ops { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.board-progress { display: flex; align-items: center; gap: 14px; margin-bottom: 12px; }
.board-progress :deep(.el-progress) { flex: 1; }
.board-progress-side { display: flex; gap: 12px; font-size: 12px; color: var(--ink-2); white-space: nowrap; }
.board-progress-side .risk { color: #b4453f; font-weight: 600; }

/* 里程碑时间线 */
.timeline { padding: 4px 2px; }
.ms-item { display: flex; gap: 12px; }
.ms-rail { display: flex; flex-direction: column; align-items: center; width: 14px; flex-shrink: 0; }
.ms-dot {
  width: 12px; height: 12px; border-radius: 50%; margin-top: 4px; flex-shrink: 0;
  background: #c6d4cf; border: 2px solid #c6d4cf;
}
.ms-dot.doing { background: #fff; border-color: var(--brand-500); box-shadow: 0 0 0 3px var(--brand-50); }
.ms-dot.done { background: var(--brand-600); border-color: var(--brand-600); }
.ms-line { flex: 1; width: 2px; background: #e3eae7; min-height: 18px; }
.ms-body { flex: 1; padding-bottom: 18px; min-width: 0; }
.ms-head { display: flex; align-items: center; gap: 8px; }
.ms-head b { font-size: 14px; color: var(--ink); }
.ms-desc { font-size: 12px; color: var(--ink-2); margin-top: 4px; display: flex; flex-direction: column; gap: 2px; }
.ms-actions { margin-top: 4px; display: flex; gap: 4px; }

.board { display: flex; gap: 12px; }
.board-col { flex: 1; background: #eef4f2; border-radius: var(--radius-sm); padding: 10px; min-height: 200px; }
.board-col-title { font-weight: 600; margin-bottom: 10px; font-size: 13px; color: var(--ink-2); display: flex; align-items: center; gap: 7px; }
.board-col-title::before { content: ''; width: 8px; height: 8px; border-radius: 50%; background: #a7b8b2; }
.board-col:nth-child(2) .board-col-title::before { background: var(--brand-500); }
.board-col:nth-child(3) .board-col-title::before { background: var(--success); }
.task-card { background: #fff; border: 1px solid #e7edeb; border-radius: 8px; padding: 10px; margin-bottom: 8px; }
.task-card:hover { border-color: var(--brand-100); box-shadow: var(--shadow-1); }
.task-card.overdue { border-color: #f0cfcc; background: linear-gradient(180deg, #fff8f7, #fff); box-shadow: inset 3px 0 0 #d4675f; }
.task-title { font-size: 13px; font-weight: 600; margin-bottom: 6px; }
.task-meta { display: flex; gap: 6px; align-items: center; margin-bottom: 6px; }
.task-ms { color: var(--ink-2); font-size: 12px; }
.task-foot { display: flex; justify-content: space-between; color: #9dafaa; font-size: 12px; }
.task-dep { margin-top: 6px; font-size: 12px; color: #8a5a09; }
.task-outcome {
  margin-top: 6px; padding: 6px 8px; border-radius: 6px; background: var(--brand-50);
  color: var(--ink-2); font-size: 12px; line-height: 1.6;
}
.task-outcome-label { color: var(--brand-700); font-weight: 600; margin-right: 6px; }
.task-actions { margin-top: 6px; display: flex; gap: 4px; }

/* 成果列表 */
.ach-list { min-height: 120px; }
.ach-row {
  display: flex; align-items: center; gap: 12px;
  padding: 11px 0; border-bottom: 1px solid var(--line-soft);
}
.ach-row:last-child { border-bottom: none; }
.ach-ico {
  width: 32px; height: 32px; border-radius: 9px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center;
  background: var(--brand-50); color: var(--brand-700);
}
.ach-main { flex: 1; min-width: 0; }
.ach-name { font-size: 13.5px; font-weight: 600; color: var(--ink); display: flex; align-items: center; gap: 8px; }
.ach-meta { display: flex; align-items: center; gap: 8px; margin-top: 4px; font-size: 11.5px; flex-wrap: wrap; }
.ach-meta .chip.award { background: var(--accent-soft); color: var(--accent-strong); }
.ach-contrib { margin-top: 5px; font-size: 11.5px; color: var(--ink-2); display: flex; gap: 6px; flex-wrap: wrap; }
.contrib-chip {
  padding: 1px 8px; border-radius: 999px; background: var(--brand-50); color: var(--brand-700);
}
.ach-note {
  margin-top: 6px; padding: 6px 9px; border-radius: 6px; font-size: 12px; line-height: 1.6;
  background: #fdf2f2; color: #b4453f;
}

/* 教师反馈 */
.fb-list { min-height: 120px; }
.fb-row { padding: 12px 0; border-bottom: 1px solid var(--line-soft); }
.fb-row:last-child { border-bottom: none; }
.fb-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.fb-head b { font-size: 13.5px; color: var(--ink); }
.fb-text { margin-top: 6px; font-size: 12.5px; color: var(--ink-2); line-height: 1.75; }
.fb-tip {
  margin-top: 8px; padding: 7px 10px; border-radius: var(--radius-sm);
  background: var(--accent-soft); color: #8a5a09; font-size: 12px; line-height: 1.7;
}
.fb-time { font-size: 11px; margin-top: 6px; }

/* 项目群聊 */
.chat-panel { margin-top: 16px; }
.chat-head { align-items: flex-start; gap: 12px; flex-wrap: wrap; }
.chat-sub { font-size: 12px; font-weight: 400; margin-left: 8px; }
.chat-head-right { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.member-chips { display: flex; gap: 6px; flex-wrap: wrap; max-width: 560px; }
.member-chip {
  padding: 2px 9px; border-radius: 999px; font-size: 12px; cursor: pointer;
  font-family: inherit; transition: all var(--motion-fast) var(--ease-out);
  background: var(--brand-50); border: 1px solid var(--brand-100); color: var(--brand-700);
}
.member-chip:hover:not(:disabled) { background: var(--brand-100); transform: translateY(-1px); }
.member-chip.self { cursor: default; opacity: 0.65; }
.member-chip.leader { background: var(--accent-soft); border-color: rgba(181, 154, 97, 0.32); color: var(--accent-strong); }
.chat-sender { cursor: pointer; }
.chat-sender:hover { color: var(--brand-700); text-decoration: underline; }
.chat-list {
  max-height: 330px; overflow-y: auto; padding: 4px 6px 4px 2px;
  display: flex; flex-direction: column; gap: 12px;
}
.chat-msg { display: flex; gap: 10px; }
.chat-msg.mine { flex-direction: row-reverse; }
.chat-avatar { flex-shrink: 0; background: var(--brand-100); color: var(--brand-800); font-size: 13px; }
.chat-msg.mine .chat-avatar { background: var(--brand-600); color: #fff; }
.chat-main { max-width: min(78%, 760px); min-width: 0; }
.chat-msg.mine .chat-main { text-align: right; }
.chat-meta { display: flex; align-items: baseline; gap: 8px; margin-bottom: 4px; font-size: 12px; color: var(--ink-2); }
.chat-msg.mine .chat-meta { justify-content: flex-end; }
.chat-time { font-size: 11px; color: var(--ink-3); }
.chat-bubble {
  display: inline-block; text-align: left; padding: 9px 12px; border-radius: 10px;
  background: #f3f7f5; border: 1px solid #e6eeea; color: var(--ink);
  font-size: 13px; line-height: 1.7; white-space: pre-wrap; overflow-wrap: anywhere;
}
.chat-msg.mine .chat-bubble { background: var(--brand-50); border-color: var(--brand-100); }
.chat-composer { margin-top: 12px; padding-top: 12px; border-top: 1px dashed var(--line); }
.chat-foot { display: flex; justify-content: space-between; align-items: center; margin-top: 8px; font-size: 12px; }

/* 项目周报 */
.weekly-panel { margin-bottom: 16px; }
.weekly-head { align-items: flex-start; gap: 12px; flex-wrap: wrap; }
.weekly-sub { font-size: 12px; font-weight: 400; margin-left: 8px; }
.weekly-ops { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.weekly-status {
  display: flex; align-items: center; gap: 14px; flex-wrap: wrap;
  padding: 11px 14px; border-radius: var(--radius-sm); margin-bottom: 14px;
  background: linear-gradient(100deg, var(--brand-50), #fff 70%);
  border: 1px solid var(--brand-100);
}
.status-title { font-size: 12px; font-weight: 600; color: var(--brand-800); flex-shrink: 0; }
.status-chips { display: flex; gap: 8px; flex-wrap: wrap; flex: 1; }
.status-chip {
  display: inline-flex; align-items: center; gap: 6px; padding: 3px 10px;
  border-radius: 999px; font-size: 12px; border: 1px solid var(--line); background: #fff; color: var(--ink-2);
}
.status-chip i { width: 6px; height: 6px; border-radius: 50%; background: #c7d2ce; }
.status-chip em { font-style: normal; font-size: 11px; color: var(--ink-3); }
.status-chip.ok { border-color: #cfe9d8; background: #f4fbf7; color: #21723d; }
.status-chip.ok i { background: var(--success); }
.status-chip.wait { border-color: #f0e0bd; background: #fffbf0; color: #8a5a09; }
.status-chip.wait i { background: var(--accent); }
.status-chip.late { border-color: #f1cfcd; background: #fdf4f3; color: #b4453f; }
.status-chip.late i { background: #c2554f; box-shadow: 0 0 0 3px rgba(194, 85, 79, 0.14); }
.weekly-body { display: grid; grid-template-columns: 1.15fr 0.85fr; gap: 16px; }
.weekly-col { min-width: 0; }
.col-title { font-size: 13px; font-weight: 600; color: var(--ink); margin-bottom: 10px; }
.report-card {
  border: 1px solid var(--line); border-radius: var(--radius-sm);
  padding: 12px 14px; margin-bottom: 10px; background: #fff;
  transition: border-color var(--motion-fast) ease, box-shadow var(--motion-fast) ease;
}
.report-card:hover { border-color: var(--brand-100); box-shadow: var(--shadow-1); }
.report-head { display: flex; align-items: baseline; gap: 10px; margin-bottom: 8px; }
.report-head b { font-size: 13.5px; color: var(--ink); }
.report-time { font-size: 11px; }
.report-head .el-button { margin-left: auto; }
.report-sec {
  font-size: 12.5px; color: var(--ink-2); line-height: 1.75; margin-top: 6px;
  white-space: pre-wrap; overflow-wrap: anywhere;
}
.report-sec .sec-label {
  display: inline-block; margin-right: 8px; padding: 0 7px; border-radius: 5px;
  background: var(--brand-50); color: var(--brand-700); font-size: 11px; font-weight: 600;
}
.report-sec.risk .sec-label { background: #fdf2f2; color: #b4453f; }
.summary-card {
  border: 1px solid var(--brand-100); border-radius: var(--radius-sm);
  padding: 14px; background: linear-gradient(160deg, #fff, var(--brand-50));
}
.summary-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.summary-head b { font-size: 13.5px; color: var(--ink); }
.summary-content {
  margin-top: 10px; font-size: 12.5px; line-height: 1.8; color: var(--ink-2);
  white-space: pre-wrap; overflow-wrap: anywhere;
}
.review-box {
  margin-top: 12px; padding: 10px 12px; border-radius: 8px;
  background: #fff; border: 1px dashed #cfe0d8;
}
.review-head {
  display: flex; align-items: center; justify-content: space-between; gap: 10px;
  font-size: 12px; color: var(--brand-800); font-weight: 600;
}
.review-box p { margin-top: 6px; font-size: 12.5px; color: var(--ink-2); line-height: 1.75; }
.summary-actions { margin-top: 12px; display: flex; justify-content: flex-end; }
.dialog-tip { font-size: 12.5px; color: var(--ink-2); margin-bottom: 10px; }
</style>
