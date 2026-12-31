<template>
  <div>
    <template v-if="team">
    <el-card class="page-card team-hero" shadow="never">
      <div class="hero-top">
        <div class="hero-main">
          <div class="head-title">
            <b class="team-title">{{ team.name }}</b>
            <el-tag :type="statusType(team.status)" size="small" effect="light">{{ statusLabel(team.status) }}</el-tag>
            <el-tag size="small" effect="plain" :type="team.type === 'COMPETITION' ? 'warning' : 'primary'">
              {{ team.type === 'COMPETITION' ? '竞赛组队' : '自定义项目' }}
            </el-tag>
          </div>
          <div class="head-meta">
            <span class="meta-item"><el-icon><Avatar /></el-icon>负责人:{{ team.leaderName }}</span>
            <span v-if="team.competitionName" class="meta-item"><el-icon><Trophy /></el-icon>{{ team.competitionName }}</span>
            <span v-if="team.teacherName" class="meta-item"><el-icon><Reading /></el-icon>指导教师:{{ team.teacherName }}</span>
            <span v-else class="meta-item muted"><el-icon><Reading /></el-icon>未绑定指导教师</span>
            <span class="meta-item"><el-icon><User /></el-icon>{{ team.currentSize }}/{{ team.maxSize }} 人</span>
          </div>
          <div class="head-desc">{{ team.description || '暂无团队介绍' }}</div>
        </div>
        <div class="head-actions">
          <template v-if="isLeader">
            <el-button type="warning" @click="onInvite">邀请成员</el-button>
            <el-button type="primary" plain @click="openStableMatch">智能稳定匹配</el-button>
            <el-button plain @click="openEdit">编辑团队</el-button>
            <el-button plain @click="openTeacher">{{ team.teacherId ? '更换指导教师' : '邀请指导教师' }}</el-button>
            <el-button plain @click="openTeacherGuide">找指导老师</el-button>
            <el-button type="danger" plain @click="onDissolve">解散团队</el-button>
          </template>
          <el-button v-if="!isLeader" text class="report-link" @click="openReport">举报</el-button>
        </div>
      </div>

      <div class="hero-foot">
        <div class="size-bar">
          <div class="bar-track">
            <div class="bar-fill" :style="{ width: Math.min(100, (team.currentSize / team.maxSize) * 100) + '%' }" />
          </div>
          <span class="bar-text">已招 {{ team.currentSize }} / {{ team.maxSize }} 人</span>
        </div>
        <span v-if="team.currentSize < team.maxSize" class="hero-remain">
          还差 {{ team.maxSize - team.currentSize }} 人
        </span>
        <span v-else class="hero-remain done">已招满</span>
      </div>
    </el-card>

    <el-alert v-if="pendingTransfer" class="transfer-tip" :closable="false" show-icon
      :type="pendingTransfer.toUserId === authUser?.id ? 'warning' : 'info'">
      <template #title>
        <span v-if="pendingTransfer.toUserId === authUser?.id">
          「{{ pendingTransfer.fromUserName }}」请求将「{{ team.name }}」的队长转让给你
        </span>
        <span v-else>
          已向「{{ pendingTransfer.toUserName }}」发出队长转让请求,等待对方确认
        </span>
      </template>
      <div class="transfer-actions">
        <template v-if="pendingTransfer.toUserId === authUser?.id">
          <el-button size="small" type="primary" @click="respondTransfer(true)">接受</el-button>
          <el-button size="small" @click="respondTransfer(false)">拒绝</el-button>
        </template>
        <el-button v-else size="small" @click="cancelTransfer">取消转让</el-button>
      </div>
    </el-alert>

    <TeamCandidatePanel v-if="isLeader" v-model="candidateRecId" :candidates="candidates"
      :loading="candidateLoading" :open-recruitments="openRecruitments"
      @change="loadCandidates" @invite="inviteCandidate" @chat="chatCandidate" />

    <TeamMemberTable :members="members" :is-leader="isLeader" :can-leave="canLeave"
      @publish="recVisible = true" @remove="onRemoveMember"
      @set-role="onSetRole" @transfer="openTransfer" @leave="onLeaveTeam" />

    <el-card class="page-card">
      <template #header><div class="card-head"><span>招募岗位</span></div></template>
      <EmptyState v-if="!recruitments.length" title="暂无招募岗位" description="负责人发布岗位后,学生即可申请加入。" icon="Promotion" />
      <div v-else class="rec-grid">
        <div v-for="r in recruitments" :key="r.id" class="rec-block">
          <div class="rec-head">
            <b>{{ r.positionName }}</b>
            <div class="rec-head-tags">
              <el-tag v-if="r.assessmentMode" type="info" size="small" effect="plain">
                {{ assessmentModeLabel(r.assessmentMode) }}
              </el-tag>
              <el-tag v-if="r.questionCount === 0 && r.status === 'OPEN'" type="warning" size="small" effect="plain">待出题</el-tag>
              <el-tag :type="recType(r.status)" size="small">{{ recLabel(r.status) }}</el-tag>
            </div>
          </div>
          <div class="rec-desc">{{ r.jobDescription || '暂无描述' }}</div>
          <div class="rec-tags">
            <el-tag v-for="t in r.skillRequirements" :key="t" size="small" effect="plain">{{ t }}</el-tag>
          </div>
          <div class="rec-foot">
            <span>需求 {{ r.neededNumber }} 人 · 报名 {{ r.currentNumber }} 人</span>
            <div>
              <el-button v-if="isLeader" link type="primary" @click="openQuestionBank(r)">测评题库</el-button>
              <el-button v-if="isLeader" link type="danger" @click="onCloseRec(r)">关闭</el-button>
              <el-button v-if="!isLeader && r.assessmentMode && r.assessmentMode !== 'REQUIRED' && r.questionCount && r.status === 'OPEN'"
                link type="primary" @click="goAssessment(r)">去测评</el-button>
              <el-button v-if="!isLeader" link type="primary"
                :disabled="!isStudent || r.status !== 'OPEN' || r.questionCount === 0"
                :title="!isStudent ? '仅学生可申请加入团队'
                  : (r.status !== 'OPEN' ? '该岗位已关闭'
                  : (r.questionCount === 0 ? '队长还在准备测评题,暂时不能申请' : ''))"
                @click="onApply(r)">申请加入</el-button>
            </div>
          </div>
        </div>
      </div>
    </el-card>

    <el-card class="page-card" v-if="isManager">
      <template #header><div class="card-head"><span>收到的申请</span></div></template>
      <EmptyState v-if="!applications.length" title="暂无申请" description="有学生申请加入时,会在这里出现。" icon="Document" />
      <el-table v-else :data="applications" size="default">
        <el-table-column prop="realName" label="申请人" width="90" />
        <el-table-column prop="college" label="学院" min-width="110" />
        <el-table-column prop="positionName" label="申请岗位" min-width="110" />
        <el-table-column prop="selfIntro" label="申请说明" min-width="150" show-overflow-tooltip />
        <el-table-column label="匹配度" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="scoreType(row.score)">{{ Math.round(row.score || 0) }} 分</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="综合分" width="140">
          <template #default="{ row }">
            <b class="composite-score">{{ row.compositeScore != null ? Math.round(row.compositeScore) : '-' }}</b>
            <div class="composite-sub">
              匹配 {{ Math.round(row.score || 0) }} · {{ row.hasAssessment ? '测评 ' + Math.round(row.assessmentScore || 0) : '未测评' }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="佐证" width="150">
          <template #default="{ row }">
            <a v-if="row.portfolioUrl" class="evidence-link" :href="row.portfolioUrl" target="_blank"
              rel="noopener noreferrer">作品链接</a>
            <el-button v-if="row.attachmentName" link type="primary" size="small" class="evidence-file"
              @click="downloadEvidence(row)">{{ row.attachmentName }}</el-button>
            <span v-if="!row.portfolioUrl && !row.attachmentName" class="dim">-</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="appType(row.status)" size="small">{{ appLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column width="190">
          <template #default="{ row }">
            <template v-if="row.status === 'PENDING'">
              <el-button link type="success" @click="onReview(row, true)">通过</el-button>
              <el-button link type="danger" @click="onReview(row, false)">拒绝</el-button>
            </template>
            <span v-else-if="row.status === 'WAITLIST'" class="dim waitlist-hint">
              候补中,名额空出会自动递补
            </span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card class="page-card" v-if="isLeader">
      <template #header>
        <div class="card-head">
          <span>招募诊断</span>
          <span class="dim diag-head-tip">发布过久、申请人偏少或名额未满会给出建议</span>
        </div>
      </template>
      <EmptyState v-if="!diagnostics.length" title="暂无诊断数据"
        description="发布招募岗位后,系统会持续分析岗位的招募进度。" icon="DataAnalysis" />
      <div v-else class="diag-grid">
        <div v-for="d in diagnostics" :key="d.recruitmentId" class="diag" :class="{ stale: d.stale }">
          <div class="diag-head">
            <b>{{ d.positionName }}</b>
            <div class="diag-tags">
              <el-tag v-if="d.stale" size="small" type="warning" effect="light">需关注</el-tag>
              <el-tag size="small" :type="recType(d.status)">{{ recLabel(d.status) }}</el-tag>
            </div>
          </div>
          <div class="diag-meta">
            <span>发布 {{ d.publishDays }} 天</span>
            <span>申请 {{ d.applicantTotal }} 人</span>
            <span>已录用 {{ d.approvedNumber }}/{{ d.neededNumber }}</span>
            <span>待审核 {{ d.pendingNumber }}</span>
            <span>候补 {{ d.waitlistNumber }}</span>
          </div>
          <div v-if="d.suggestion" class="diag-suggestion">建议:{{ d.suggestion }}</div>
        </div>
      </div>
    </el-card>

    <!-- 发布招募 -->
    <el-dialog v-model="recVisible" title="发布招募岗位" width="540px">
      <el-form ref="recFormRef" :model="recForm" :rules="recRules" label-width="90px">
        <el-form-item label="岗位名称" prop="positionName">
          <el-input v-model="recForm.positionName" maxlength="50" />
        </el-form-item>
        <el-form-item label="技能要求" prop="skills">
          <el-select v-model="recForm.skills" multiple filterable allow-create placeholder="选择或输入技能" style="width:100%">
            <el-option v-for="s in skillLibrary" :key="s.id" :label="s.tagName" :value="s.tagName" />
          </el-select>
        </el-form-item>
        <el-form-item label="需求人数" prop="neededNumber">
          <el-input-number v-model="recForm.neededNumber" :min="1" :max="20" />
        </el-form-item>
        <el-form-item label="测评门槛">
          <el-select v-model="recForm.assessmentMode" style="width:100%">
            <el-option label="必测:申请前必须完成岗位测评" value="REQUIRED" />
            <el-option label="选测:测评非必填,仅作为加分参考" value="OPTIONAL" />
            <el-option label="先申请后测:先提交申请,审核通过前完成测评" value="AFTER_APPLY" />
          </el-select>
        </el-form-item>
        <el-form-item label="截止时间">
          <el-date-picker v-model="recForm.deadline" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width:100%" />
        </el-form-item>
        <el-form-item label="岗位描述">
          <el-input v-model="recForm.jobDescription" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <el-alert type="info" :closable="false" show-icon
        title="发布后需要立即为本岗位出测评题(至少 1 道),学生才能申请。建议出满 5 道。选测/先申请后测岗位可降低申请门槛。" />
      <template #footer>
        <el-button @click="recVisible = false">取消</el-button>
        <el-button type="primary" @click="onPublishRec">发布</el-button>
      </template>
    </el-dialog>

    <!-- 编辑团队 -->
    <el-dialog v-model="editVisible" title="编辑团队" width="500px">
      <el-form :model="editForm" label-width="90px">
        <el-form-item label="团队名称"><el-input v-model="editForm.name" /></el-form-item>
        <el-form-item label="最大人数"><el-input-number v-model="editForm.maxSize" :min="members.length || 1" :max="50" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="editForm.status" style="width:100%">
            <el-option label="招募中" value="RECRUITING" />
            <el-option label="已满员" value="FULL" />
            <el-option label="已关闭" value="CLOSED" />
          </el-select>
        </el-form-item>
        <el-form-item label="团队介绍"><el-input v-model="editForm.description" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" @click="onSaveEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 邀请成员 -->
    <el-dialog v-model="inviteVisible" title="邀请成员" width="520px">
      <el-form label-width="90px">
        <el-form-item label="选择用户">
          <el-select v-model="inviteForm.userId" filterable remote :remote-method="searchUsers" :loading="userSearching"
            placeholder="输入用户名/姓名搜索" style="width:100%">
            <el-option v-for="u in userOptions" :key="u.id" :label="`${u.realName}(${u.username})`" :value="u.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="邀请消息">
          <el-input v-model="inviteForm.message" type="textarea" :rows="2" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="inviteVisible = false">取消</el-button>
        <el-button type="primary" @click="onSendInvite">发送邀请</el-button>
      </template>
    </el-dialog>
    <!-- 邀请指导教师 -->
    <el-dialog v-model="teacherVisible" title="邀请指导教师" width="420px">
      <el-form label-width="90px">
        <el-form-item label="指导教师">
          <el-select v-model="teacherForm.teacherId" filterable placeholder="选择指导教师" style="width:100%">
            <el-option v-for="t in teachers" :key="t.id" :label="`${t.realName}(${t.college || '教师'})`" :value="t.id" />
          </el-select>
        </el-form-item>
        <div class="dim" style="font-size:12px;line-height:1.7">
          发送邀请后,教师确认接受才会成为本团队指导教师;指导后可在教师工作台查看本团队的进度与成果,并对成果进行审核。
        </div>
      </el-form>
      <template #footer>
        <el-button v-if="team.teacherId" type="danger" plain @click="onUnbindTeacher">解除绑定</el-button>
        <el-button @click="teacherVisible = false">取消</el-button>
        <el-button type="primary" :loading="teacherSaving" @click="onBindTeacher">发送邀请</el-button>
      </template>
    </el-dialog>

    <!-- 找指导老师:按方向契合度推荐,可直接邀请 -->
    <el-dialog v-model="guideVisible" title="找指导老师" width="min(760px, 94vw)">
      <div class="guide-intro">
        按本团队岗位需求的技术方向排序。契合度依据教师本人技能标签与其指导过的团队需求计算。
      </div>
      <div class="guide-search">
        <el-input v-model="guideKeyword" placeholder="按姓名或学院筛选" clearable
          @input="debouncedLoadGuide" @keydown.enter="loadGuide" />
      </div>
      <div v-loading="guideLoading" class="guide-list">
        <div v-if="!guideLoading && !teacherGuide.length" class="dim guide-empty">
          没有匹配的教师。可先发布招募岗位,系统会根据岗位技能需求推荐方向接近的老师。
        </div>
        <div v-for="t in teacherGuide" :key="t.teacherId" class="guide-card"
          :class="{ bound: t.bound }">
          <el-avatar :size="38" class="guide-avatar">{{ (t.realName || '?').slice(0, 1) }}</el-avatar>
          <div class="guide-main">
            <div class="guide-top">
              <b>{{ t.realName }}</b>
              <span class="guide-college">{{ t.college || '教师' }}</span>
              <el-tag v-if="t.bound" size="small" type="success" effect="plain">本团队指导教师</el-tag>
              <el-tag v-else-if="t.invited" size="small" type="warning" effect="plain">已邀请待确认</el-tag>
              <span class="guide-score" :class="scoreTone(t.directionScore)">{{ t.directionScore }} 分</span>
            </div>
            <div class="guide-reason">{{ t.reason }}</div>
            <div class="guide-tags">
              <span v-for="tag in t.matchedTags" :key="tag" class="gtag hit">{{ tag }}</span>
              <span v-for="tag in t.missingTags" :key="tag" class="gtag miss">{{ tag }}</span>
            </div>
          </div>
          <div class="guide-ops">
            <el-button v-if="t.available" type="primary" size="small"
              :loading="guideInviting === t.teacherId" @click="inviteGuide(t)">邀请</el-button>
            <el-button v-if="!t.bound && !t.invited" size="small" plain @click="chatGuide(t)">沟通</el-button>
          </div>
        </div>
      </div>
      <template #footer>
        <el-button @click="guideVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 岗位测评题库 -->
    <el-dialog v-model="questionVisible" :title="`测评题库 · ${questionRecruitment?.positionName || ''}`"
      width="min(920px, 94vw)" class="question-dialog" :before-close="beforeQuestionClose">
      <el-alert v-if="questionRequired && !questions.length" type="warning" :closable="false" show-icon class="q-tip"
        title="岗位已发布。请先为本岗位出至少 1 道测评题,学生才能提交申请;建议出满 5 道,避免题目重复。" />
      <el-alert v-else type="info" :closable="false" show-icon class="q-tip"
        title="这里的题只用于本岗位:学生完成测评后才能提交申请,从你出的题中随机抽 5 道(不足 5 道则全部使用)。支持选择题和文字/开放题,文字题只记录答案、不计自动分。" />
      <div class="q-editor">
        <el-form :model="questionForm" label-position="top">
          <el-row :gutter="16">
            <el-col :span="10">
              <el-form-item label="题型">
                <el-select v-model="questionForm.type" style="width:100%">
                  <el-option label="选择题（自动判分）" value="CHOICE" />
                  <el-option label="文字 / 开放题（不计自动分）" value="TEXT" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="难度">
                <el-select v-model="questionForm.difficulty" style="width:100%">
                  <el-option v-for="d in [1,2,3,4,5]" :key="d" :label="`${d} 级`" :value="d" />
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="题干" required>
            <el-input v-model="questionForm.question" type="textarea" :rows="2" maxlength="500"
              show-word-limit placeholder="例如：请描述一个你实际做过的 NLP 项目，并说明你的角色和最终效果。" />
          </el-form-item>
          <template v-if="questionForm.type === 'CHOICE'">
            <el-row :gutter="16">
              <el-col :span="12">
                <el-form-item label="选项 A" required>
                  <el-input v-model="questionForm.optionA" maxlength="255" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="选项 B" required>
                  <el-input v-model="questionForm.optionB" maxlength="255" />
                </el-form-item>
              </el-col>
            </el-row>
            <el-row :gutter="16">
              <el-col :span="12">
                <el-form-item label="选项 C" required>
                  <el-input v-model="questionForm.optionC" maxlength="255" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="选项 D" required>
                  <el-input v-model="questionForm.optionD" maxlength="255" />
                </el-form-item>
              </el-col>
            </el-row>
            <el-form-item label="正确答案" required>
              <el-select v-model="questionForm.correctOption" style="width:180px">
                <el-option v-for="l in ['A','B','C','D']" :key="l" :label="l" :value="l" />
              </el-select>
            </el-form-item>
          </template>
          <el-form-item :label="questionForm.type === 'TEXT' ? '评分参考 / 解析' : '解析'">
            <el-input v-model="questionForm.explanation" type="textarea" :rows="2" maxlength="500"
              :placeholder="questionForm.type === 'TEXT' ? '选填，负责人查看候选人作答时会看到这段参考要点' : '选填，学生查看测评详情时会看到'" />
          </el-form-item>
          <div class="q-form-actions">
            <el-button type="primary" :loading="questionSaving" @click="onAddQuestion">
              {{ editingQuestionId ? '保存修改' : '添加题目' }}
            </el-button>
            <el-button v-if="editingQuestionId" @click="resetQuestionForm">取消修改</el-button>
          </div>
        </el-form>
      </div>
      <div class="q-list-head">
        <span>已配置 <b>{{ questions.length }}</b> 题</span>
        <span class="dim">同一岗位题目超过 5 道时，每次测评随机抽取 5 道</span>
      </div>
      <el-table v-if="questions.length" :data="questions" v-loading="questionsLoading" size="small" max-height="260">
        <el-table-column type="index" width="45" />
        <el-table-column label="题型" width="86">
          <template #default="{ row }">
            <el-tag size="small" :type="row.type === 'TEXT' ? 'warning' : 'info'" effect="plain">
              {{ row.type === 'TEXT' ? '开放题' : '选择题' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="question" label="题干" min-width="300" show-overflow-tooltip />
        <el-table-column label="答案" width="80" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.type !== 'TEXT'" size="small" type="success" effect="light">{{ row.correctOption }}</el-tag>
            <span v-else class="dim">不计分</span>
          </template>
        </el-table-column>
        <el-table-column prop="difficulty" label="难度" width="70" align="center" />
        <el-table-column width="110" align="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="onEditQuestion(row)">编辑</el-button>
            <el-button link type="danger" @click="onDeleteQuestion(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <EmptyState v-else-if="!questionsLoading" title="尚未配置题目"
        description="添加题目后，申请该岗位的学生将参加你定制的测评。" icon="EditPen" />
      <template #footer>
        <el-button @click="closeQuestionDialog">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 智能稳定匹配 -->
    <el-dialog v-model="matchVisible" title="智能稳定匹配" width="720px">
      <div v-loading="matchLoading">
        <div v-if="matchResult" class="match-meta">
          <span>运行时间:{{ (matchResult.runTime || '').replace('T', ' ') || '-' }}</span>
          <span>候选人 {{ matchResult.candidateCount }} 人</span>
          <span>匹配成功 <b>{{ matchResult.matchedCount }}</b> 对</span>
        </div>
        <el-table v-if="matchPairs.length" :data="matchPairs" size="small">
          <el-table-column prop="realName" label="学生" width="90" />
          <el-table-column prop="college" label="学院" min-width="120" />
          <el-table-column prop="positionName" label="岗位" min-width="120" />
          <el-table-column label="匹配分" width="80" align="center">
            <template #default="{ row }">{{ Math.round(row.matchScore || 0) }}</template>
          </el-table-column>
          <el-table-column label="测评" width="80" align="center">
            <template #default="{ row }">
              {{ row.hasAssessment ? Math.round(row.assessmentScore || 0) : '-' }}
            </template>
          </el-table-column>
          <el-table-column label="综合分" width="80" align="center">
            <template #default="{ row }"><b>{{ Math.round(row.score || 0) }}</b></template>
          </el-table-column>
        </el-table>
        <EmptyState v-else-if="!matchLoading" title="暂无可匹配的学生"
          description="学生需先填报志愿,系统才能进行双向志愿稳定匹配。" icon="MagicStick" />
      </div>
      <template #footer>
        <el-button @click="matchVisible = false">关闭</el-button>
        <el-button type="primary" :disabled="!matchPairs.length" :loading="matchInviting" @click="onInviteAll">
          一键邀请全部
        </el-button>
      </template>
    </el-dialog>
    <!-- 转让队长 -->
    <el-dialog v-model="transferVisible" title="转让队长" width="440px">
      <el-alert type="warning" :closable="false" show-icon
        title="转让需对方确认后才会生效;确认后你将成为普通成员。" style="margin-bottom:14px" />
      <el-form label-width="90px">
        <el-form-item label="接任成员">
          <el-select v-model="transferTargetId" placeholder="选择接任成员" style="width:100%">
            <el-option v-for="m in transferCandidates" :key="m.userId"
              :label="`${m.realName}(${roleLabel(m.role)})`" :value="m.userId" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="transferVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!transferTargetId" @click="onConfirmTransfer">发送转让请求</el-button>
      </template>
    </el-dialog>
    </template>
    <ApplyRecruitmentDialog v-model="applyVisible" :recruitment="currentRec" @submitted="load" />
    <ReportDialog v-model="reportVisible" :target="reportTarget" />
  </div>
</template>

<script setup>
import { computed, reactive, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getTeamDetail, getTeamApplications, reviewApplication, createRecruitment, closeRecruitment,
  updateTeam, dissolveTeam, removeTeamMember, sendInvitation, getMyProfile, getSkillLibrary,
  getCandidates, getTeachers, bindTeamTeacher, inviteTeamTeacher, unbindTeamTeacher, getRecruitmentDiagnostics,
  downloadApplicationEvidence, getStableMatch, batchSendInvitations,
  getRecruitmentQuestions, createRecruitmentQuestion, updateRecruitmentQuestion, deleteRecruitmentQuestion,
  updateMemberRole, leaveTeam, requestLeaderTransfer, getLeaderTransfer,
  respondLeaderTransfer, cancelLeaderTransfer,
  openRecruitmentChatWithCandidate, getTeacherCandidates, openDirectChat,
} from '../api'
import request from '../api/request'
import ApplyRecruitmentDialog from '../components/ApplyRecruitmentDialog.vue'
import ReportDialog from '../components/ReportDialog.vue'
import { useAssessmentGate } from '../composables/useAssessmentGate'
import { useChatStore } from '../store/chat'

const route = useRoute()
const router = useRouter()
const chat = useChatStore()
const teamId = route.params.id
const team = ref(null)
const members = ref([])
const recruitments = ref([])
const applications = ref([])
const skillLibrary = ref([])
const authUser = JSON.parse(localStorage.getItem('user') || 'null')
const isLeader = computed(() => team.value && authUser && team.value.leaderId === authUser.id)
const myRole = computed(() => {
  if (!authUser) return null
  return members.value.find(m => m.userId === authUser.id)?.role || null
})
const isManager = computed(() => isLeader.value || myRole.value === 'VICE_LEADER')
const canLeave = computed(() => !!myRole.value && myRole.value !== 'LEADER')
const isStudent = computed(() => ['STUDENT', 'LEADER'].includes(authUser?.role))
const roleLabel = role => ({ LEADER: '负责人', VICE_LEADER: '副队长', MEMBER: '成员' }[role] || '成员')
const { ensureAssessed, load: loadAssessments } = useAssessmentGate()

const reportVisible = ref(false)
const reportTarget = ref({ type: 'TEAM', id: null, name: '' })
const openReport = () => {
  reportTarget.value = { type: 'TEAM', id: teamId, name: team.value?.name || '该团队' }
  reportVisible.value = true
}

const recVisible = ref(false)
const recFormRef = ref()
const recForm = reactive({
  positionName: '', skills: [], neededNumber: 1, assessmentMode: 'REQUIRED', deadline: null, jobDescription: '',
})
const recRules = {
  positionName: [{ required: true, message: '请输入岗位名称', trigger: 'blur' }],
  neededNumber: [{ required: true, message: '请填写需求人数', trigger: 'change' }],
}
const editVisible = ref(false)
const editForm = reactive({ name: '', maxSize: 5, status: '', description: '' })
const inviteVisible = ref(false)
const inviteForm = reactive({ userId: null, message: '' })
const userOptions = ref([])
const userSearching = ref(false)

// 指导教师
const teacherVisible = ref(false)
const teacherSaving = ref(false)
const teachers = ref([])
const teacherForm = reactive({ teacherId: null })

// 找指导老师
const guideVisible = ref(false)
const guideLoading = ref(false)
const guideInviting = ref(null)
const guideKeyword = ref('')
const teacherGuide = ref([])

// 候选人推荐
const candidates = ref([])
const candidateLoading = ref(false)
const candidateRecId = ref(null)
const openRecruitments = computed(() => recruitments.value.filter(r => r.status === 'OPEN'))

// 招募诊断
const diagnostics = ref([])

// 队长转让
const pendingTransfer = ref(null)
const transferVisible = ref(false)
const transferTargetId = ref(null)
const transferCandidates = computed(() => members.value.filter(m => m.role !== 'LEADER'))

// 岗位测评题库
const questionVisible = ref(false)
const questionRecruitment = ref(null)
const questionRequired = ref(false)
const questions = ref([])
const questionsLoading = ref(false)
const questionSaving = ref(false)
const editingQuestionId = ref(null)
const questionForm = reactive({
  type: 'CHOICE', question: '', optionA: '', optionB: '', optionC: '', optionD: '',
  correctOption: 'A', difficulty: 1, explanation: '',
})

// 智能稳定匹配
const matchVisible = ref(false)
const matchLoading = ref(false)
const matchInviting = ref(false)
const matchResult = ref(null)
const matchPairs = computed(() => matchResult.value?.pairs || [])

const scoreType = s => (s >= 75 ? 'success' : s >= 50 ? 'warning' : 'info')

const statusLabel = s => ({ RECRUITING: '招募中', FULL: '已满员', CLOSED: '已关闭' }[s] || s)
const statusType = s => ({ RECRUITING: 'success', FULL: 'warning', CLOSED: 'info' }[s] || 'info')
const recLabel = s => ({ OPEN: '开放中', CLOSED: '已关闭', FULL: '已满' }[s] || s)
const recType = s => ({ OPEN: 'success', CLOSED: 'info', FULL: 'warning' }[s] || 'info')
const assessmentModeLabel = m => ({ OPTIONAL: '选测', AFTER_APPLY: '先申请后测', REQUIRED: '必测' }[m] || m)
const appLabel = s => ({ PENDING: '待审核', APPROVED: '已通过', REJECTED: '已拒绝', WAITLIST: '候补', LEFT: '已离队' }[s] || s)
const appType = s => ({ PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger', WAITLIST: 'warning', LEFT: 'info' }[s] || 'info')

const load = async () => {
  const { data } = await getTeamDetail(teamId)
  team.value = data.team
  members.value = data.members
  recruitments.value = data.recruitments
  if (isManager.value) {
    const { data: page } = await getTeamApplications(teamId, { pageNum: 1, pageSize: 50 })
    applications.value = page.list
  }
  if (isLeader.value) {
    await Promise.all([loadCandidates(), loadDiagnostics()])
  }
  if (myRole.value) {
    loadPendingTransfer()
  }
}

const loadPendingTransfer = async () => {
  try {
    const { data } = await getLeaderTransfer(Number(teamId))
    pendingTransfer.value = data || null
  } catch { pendingTransfer.value = null }
}

const onSetRole = async (row, role) => {
  const label = role === 'VICE_LEADER' ? '副队长' : '普通成员'
  try {
    await ElMessageBox.confirm(`确定将「${row.realName}」设为${label}?`, '设置角色', { type: 'info' })
  } catch { return }
  try {
    await updateMemberRole(Number(teamId), row.id, role)
    ElMessage.success('角色已更新')
    load()
  } catch { /* 拦截器已提示 */ }
}

const openTransfer = row => {
  transferTargetId.value = row.userId
  transferVisible.value = true
}

const onConfirmTransfer = async () => {
  const target = transferCandidates.value.find(m => m.userId === transferTargetId.value)
  try {
    await ElMessageBox.confirm(`确定将队长转让给「${target?.realName || ''}」?需对方确认后生效。`,
      '转让队长', { type: 'warning' })
  } catch { return }
  try {
    await requestLeaderTransfer(Number(teamId), transferTargetId.value)
    ElMessage.success('转让请求已发送,等待对方确认')
    transferVisible.value = false
    loadPendingTransfer()
  } catch { /* 拦截器已提示 */ }
}

const respondTransfer = async accept => {
  if (!pendingTransfer.value) return
  try {
    await respondLeaderTransfer(Number(teamId), pendingTransfer.value.id, accept)
    ElMessage.success(accept ? '已接受转让,你已成为负责人' : '已拒绝转让')
    pendingTransfer.value = null
    await load()
  } catch { /* 拦截器已提示 */ }
}

const cancelTransfer = async () => {
  if (!pendingTransfer.value) return
  try {
    await cancelLeaderTransfer(Number(teamId), pendingTransfer.value.id)
    ElMessage.success('已取消转让')
    pendingTransfer.value = null
  } catch { /* 拦截器已提示 */ }
}

const onLeaveTeam = async () => {
  try {
    await ElMessageBox.confirm('确定退出该团队?退出后需重新申请才能加入。', '退出团队', { type: 'warning' })
  } catch { return }
  try {
    await leaveTeam(Number(teamId))
    ElMessage.success('已退出团队')
    router.push('/teams')
  } catch { /* 拦截器已提示 */ }
}

const loadDiagnostics = async () => {
  if (!isLeader.value) return
  try {
    const { data } = await getRecruitmentDiagnostics(Number(teamId))
    diagnostics.value = data || []
  } catch { diagnostics.value = [] }
}

const resetQuestionForm = () => {
  editingQuestionId.value = null
  Object.assign(questionForm, {
    type: 'CHOICE', question: '', optionA: '', optionB: '', optionC: '', optionD: '',
    correctOption: 'A', difficulty: 1, explanation: '',
  })
}

const onEditQuestion = q => {
  editingQuestionId.value = q.id
  Object.assign(questionForm, {
    type: q.type || 'CHOICE',
    question: q.question || '',
    optionA: q.optionA || '', optionB: q.optionB || '',
    optionC: q.optionC || '', optionD: q.optionD || '',
    correctOption: q.correctOption || 'A',
    difficulty: q.difficulty || 1,
    explanation: q.explanation || '',
  })
}

const loadQuestions = async recruitmentId => {
  questionsLoading.value = true
  try {
    const { data } = await getRecruitmentQuestions(recruitmentId)
    questions.value = data || []
  } catch { questions.value = [] } finally {
    questionsLoading.value = false
  }
}

const openQuestionBank = (r, required = false) => {
  questionRecruitment.value = r
  questionRequired.value = required
  questionVisible.value = true
  resetQuestionForm()
  loadQuestions(r.id)
}

const beforeQuestionClose = done => {
  if (questionRequired.value && !questions.value.length) {
    ElMessage.warning('请先为本岗位添加至少 1 道测评题,学生才能提交申请')
    return
  }
  done()
}

const closeQuestionDialog = () => {
  beforeQuestionClose(() => { questionVisible.value = false })
}

const onAddQuestion = async () => {
  const labels = { question: '题干' }
  if (questionForm.type === 'CHOICE') {
    Object.assign(labels, {
      optionA: '选项A', optionB: '选项B', optionC: '选项C', optionD: '选项D',
    })
  }
  for (const [key, label] of Object.entries(labels)) {
    if (!questionForm[key] || !questionForm[key].trim()) {
      ElMessage.warning(`请填写${label}`)
      return
    }
  }
  questionSaving.value = true
  try {
    if (editingQuestionId.value) {
      await updateRecruitmentQuestion(questionRecruitment.value.id, editingQuestionId.value, { ...questionForm })
      ElMessage.success('题目已更新,后续测评将使用新题目')
    } else {
      await createRecruitmentQuestion(questionRecruitment.value.id, { ...questionForm })
      ElMessage.success('题目已添加')
    }
    resetQuestionForm()
    loadQuestions(questionRecruitment.value.id)
  } catch { /* 拦截器已提示 */ } finally {
    questionSaving.value = false
  }
}

const onDeleteQuestion = async q => {
  try {
    await ElMessageBox.confirm('删除后不可恢复，确定删除这道题？', '删除题目', { type: 'warning' })
  } catch { return }
  try {
    await deleteRecruitmentQuestion(questionRecruitment.value.id, q.id)
    ElMessage.success('题目已删除')
    loadQuestions(questionRecruitment.value.id)
  } catch { /* 拦截器已提示 */ }
}

const loadCandidates = async () => {
  if (!isLeader.value) return
  candidateLoading.value = true
  try {
    const { data } = await getCandidates(Number(teamId), candidateRecId.value || undefined)
    candidates.value = data || []
  } catch { candidates.value = [] } finally {
    candidateLoading.value = false
  }
}

const inviteCandidate = async c => {
  try {
    await ElMessageBox.confirm(`向「${c.realName}」发送入队邀请?邀请 7 天内有效。`, '发送邀请', { type: 'info' })
  } catch { return }
  try {
    await sendInvitation({
      teamId: Number(teamId),
      recruitmentId: candidateRecId.value || c.recruitmentId || undefined,
      userId: c.userId,
      message: '看到你的能力档案与团队岗位很匹配,欢迎加入!',
    })
    ElMessage.success('邀请已发送')
  } catch { /* 拦截器已提示 */ }
}

// 与候选人直接沟通:需针对具体岗位,因此要求先选中岗位
const chatCandidate = async c => {
  if (!candidateRecId.value) {
    ElMessage.warning('请先在上方选择具体岗位,再发起沟通')
    return
  }
  try {
    const { data } = await openRecruitmentChatWithCandidate(Number(candidateRecId.value), c.userId)
    await chat.loadChats()
    await chat.showChat(data)
  } catch { /* 拦截器已提示 */ }
}

const downloadEvidence = async row => {
  try {
    const blob = await downloadApplicationEvidence(row.id)
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = row.attachmentName || 'evidence'
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(url)
    ElMessage.success('已开始下载')
  } catch { ElMessage.error('下载失败') }
}

const openStableMatch = async () => {
  matchVisible.value = true
  matchResult.value = null
  matchLoading.value = true
  try {
    const { data } = await getStableMatch(Number(teamId))
    matchResult.value = data
  } catch { matchResult.value = null } finally {
    matchLoading.value = false
  }
}

const onInviteAll = async () => {
  if (!matchPairs.value.length) return
  try {
    await ElMessageBox.confirm(`向匹配出的 ${matchPairs.value.length} 位学生批量发送入队邀请?`, '一键邀请', { type: 'info' })
  } catch { return }
  matchInviting.value = true
  try {
    await batchSendInvitations({
      teamId: Number(teamId),
      userIds: matchPairs.value.map(p => p.userId),
      message: '根据双向志愿匹配结果,邀请你加入团队!',
    })
    ElMessage.success('邀请已批量发送')
    matchVisible.value = false
  } catch { /* 拦截器已提示 */ } finally {
    matchInviting.value = false
  }
}

const openTeacher = async () => {
  teacherForm.teacherId = team.value.teacherId || null
  teacherVisible.value = true
  if (!teachers.value.length) {
    try {
      const { data } = await getTeachers()
      teachers.value = data || []
    } catch { /* 拦截器已提示 */ }
  }
}

const onBindTeacher = async () => {
  if (!teacherForm.teacherId) {
    ElMessage.warning('请选择指导教师')
    return
  }
  teacherSaving.value = true
  try {
    await inviteTeamTeacher(Number(teamId), teacherForm.teacherId)
    ElMessage.success('指导邀请已发送,等待教师确认')
    teacherVisible.value = false
    load()
  } catch { /* 拦截器已提示 */ } finally {
    teacherSaving.value = false
  }
}

/* ---------- 找指导老师 ---------- */
const scoreTone = score => (score >= 70 ? 'high' : score >= 40 ? 'mid' : 'low')

const loadGuide = async () => {
  guideLoading.value = true
  try {
    const { data } = await getTeacherCandidates(Number(teamId), {
      keyword: guideKeyword.value || undefined,
    })
    teacherGuide.value = data || []
  } catch {
    teacherGuide.value = []
  } finally {
    guideLoading.value = false
  }
}

let guideTimer = null
const debouncedLoadGuide = () => {
  clearTimeout(guideTimer)
  guideTimer = setTimeout(loadGuide, 260)
}

const openTeacherGuide = () => {
  guideVisible.value = true
  loadGuide()
}

const inviteGuide = async t => {
  try {
    await ElMessageBox.confirm(
      `向「${t.realName}」发出指导教师邀请?教师确认接受后才会成为本团队指导教师。`,
      '邀请指导教师', { type: 'info' })
  } catch { return }
  guideInviting.value = t.teacherId
  try {
    await inviteTeamTeacher(Number(teamId), t.teacherId)
    ElMessage.success('指导邀请已发送,等待教师确认')
    t.invited = true
    t.available = false
    load()
  } catch { /* 拦截器已提示 */ } finally {
    guideInviting.value = null
  }
}

/** 邀请前先沟通:直接打开与这位老师的私聊 */
const chatGuide = async t => {
  try {
    const { data } = await openDirectChat(t.teacherId, 'TEACHER')
    await chat.loadChats()
    await chat.showDirectChat(data)
  } catch { /* 拦截器已提示 */ }
}

const onUnbindTeacher = async () => {
  try {
    await ElMessageBox.confirm('确定解除该团队的指导教师绑定?', '解除绑定', { type: 'warning' })
  } catch { return }
  try {
    await unbindTeamTeacher(Number(teamId))
    ElMessage.success('已解除绑定')
    teacherVisible.value = false
    load()
  } catch { /* 拦截器已提示 */ }
}

const openEdit = () => {
  Object.assign(editForm, {
    name: team.value.name, maxSize: team.value.maxSize, status: team.value.status, description: team.value.description,
  })
  editVisible.value = true
}

const onSaveEdit = async () => {
  await updateTeam(teamId, { ...editForm })
  ElMessage.success('保存成功')
  editVisible.value = false
  load()
}

const onDissolve = () => {
  ElMessageBox.confirm('解散后团队将不可恢复,确定解散?', '解散团队', { type: 'warning' })
    .then(async () => {
      await dissolveTeam(teamId)
      ElMessage.success('团队已解散')
      team.value.status = 'CLOSED'
    })
    .catch(() => {})
}

const onRemoveMember = row => {
  ElMessageBox.confirm(`确定移除成员「${row.realName}」?`, '移除成员', { type: 'warning' })
    .then(async () => {
      await removeTeamMember(teamId, row.id)
      ElMessage.success('已移除')
      load()
    })
    .catch(() => {})
}

const onPublishRec = () => {
  recFormRef.value.validate(async valid => {
    if (!valid) return
    const { data } = await createRecruitment({ teamId: Number(teamId), ...recForm })
    recVisible.value = false
    Object.assign(recForm, {
      positionName: '', skills: [], neededNumber: 1, assessmentMode: 'REQUIRED', deadline: null, jobDescription: '',
    })
    await load()
    const created = recruitments.value.find(r => String(r.id) === String(data?.id))
    if (created) {
      ElMessage.success('岗位已发布,请先出题,学生才能申请')
      openQuestionBank(created, true)
    } else {
      ElMessage.success('发布成功')
    }
  })
}

const onCloseRec = r => {
  ElMessageBox.confirm(`确定关闭岗位「${r.positionName}」?`, '关闭招募', { type: 'warning' })
    .then(async () => {
      await closeRecruitment(r.id)
      ElMessage.success('已关闭')
      load()
    })
    .catch(() => {})
}

const onReview = (row, approved) => {
  if (approved) {
    ElMessageBox.confirm(`通过「${row.realName}」的申请并加入团队?`, '审核申请', { type: 'success' })
      .then(async () => {
        await reviewApplication(row.id, { approved: true })
        ElMessage.success('已通过')
        load()
      }).catch(() => {})
  } else {
    ElMessageBox.prompt('请输入拒绝原因(可空)', '拒绝申请')
      .then(async ({ value }) => {
        await reviewApplication(row.id, { approved: false, rejectReason: value || null })
        ElMessage.success('已拒绝')
        load()
      }).catch(() => {})
  }
}

const onInvite = () => {
  inviteVisible.value = true
  ElMessageBox.prompt('输入对方的用户名', '邀请成员', { confirmButtonText: '查询' })
    .then(async ({ value }) => {
      if (!value) return
      try {
        // 无用户搜索接口,通过公开的用户详情接口按 ID 无法搜索;使用用户名登录接口不可行,
        // 这里提示通过用户 ID 邀请
        const id = Number(value)
        if (Number.isNaN(id)) {
          ElMessage.info('请输入对方用户的数字 ID(可在对方个人中心查看)')
          return
        }
        const { data: user } = await request.get(`/users/${id}`)
        if (!['STUDENT', 'LEADER'].includes(user.role)) {
          ElMessage.warning('该用户是教师或管理员,不能作为团队成员邀请;教师请使用「绑定指导教师」')
          return
        }
        inviteForm.userId = user.id
        userOptions.value = [{ id: user.id, realName: user.realName, username: user.username }]
        ElMessage.success(`已找到用户:${user.realName}(${user.username})`)
      } catch { /* 拦截器已提示 */ }
    }).catch(() => {})
}

const onSendInvite = async () => {
  if (!inviteForm.userId) {
    ElMessage.warning('请先查询并选择用户')
    return
  }
  await sendInvitation({ teamId: Number(teamId), userId: inviteForm.userId, message: inviteForm.message || null })
  ElMessage.success('邀请已发送')
  inviteVisible.value = false
  inviteForm.userId = null
  inviteForm.message = ''
}

// 申请弹窗与招募大厅共用同一组件,保证申请体验一致
const applyVisible = ref(false)
const currentRec = ref(null)

// 选测/先申请后测岗位:学生可主动前往测评,提前取得成绩
const goAssessment = r => router.push({ path: '/assessments', query: { recruitmentId: r.id } })

const onApply = async r => {
  if (!r.questionCount) {
    ElMessage.warning('该岗位队长还在准备测评题,暂时不能申请')
    return
  }
  // 未完成该岗位测评时,先提示去测评或退出
  if (!(await ensureAssessed(r))) {
    return
  }
  currentRec.value = r
  applyVisible.value = true
}

onMounted(async () => {
  try {
    await load()
  } catch { /* 拦截器已提示 */ }
  try {
    const { data } = await getSkillLibrary()
    skillLibrary.value = data
  } catch { /* 忽略 */ }
  if (isStudent.value && !isLeader.value) {
    loadAssessments().catch(() => {})
  }
})
</script>

<style scoped>
/* 找指导老师 */
.guide-intro { font-size: 12px; color: var(--ink-2); line-height: 1.7; margin-bottom: 10px; }
.guide-search { margin-bottom: 10px; }
.guide-list { max-height: 52vh; overflow-y: auto; display: flex; flex-direction: column; gap: 10px; }
.guide-empty { padding: 24px; text-align: center; }
.guide-card {
  display: flex; gap: 12px; align-items: flex-start; padding: 12px;
  border: 1px solid var(--line); border-radius: var(--radius); background: var(--card);
  transition: border-color var(--motion-fast) ease, box-shadow var(--motion-fast) ease;
}
.guide-card:hover { border-color: var(--brand-400); box-shadow: var(--shadow-1); }
.guide-card.bound { background: var(--brand-50); border-color: var(--brand-100); }
.guide-avatar { background: linear-gradient(135deg, var(--brand-500), var(--accent)); color: #fff; font-weight: 600; flex-shrink: 0; }
.guide-main { flex: 1; min-width: 0; }
.guide-top { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.guide-top b { font-size: 14px; color: var(--ink); }
.guide-college { font-size: 12px; color: var(--ink-3); }
.guide-score { margin-left: auto; font-size: 12px; font-weight: 700; padding: 1px 8px; border-radius: 999px; }
.guide-score.high { color: #2f6b46; background: #e3f1e8; }
.guide-score.mid { color: var(--accent-strong); background: var(--accent-soft); }
.guide-score.low { color: var(--ink-3); background: var(--paper); }
.guide-reason { font-size: 12px; color: var(--ink-2); line-height: 1.7; margin-top: 4px; }
.guide-tags { display: flex; gap: 5px; flex-wrap: wrap; margin-top: 6px; }
.gtag { font-size: 11px; padding: 1px 8px; border-radius: 999px; border: 1px solid var(--line); color: var(--ink-3); }
.gtag.hit { color: var(--brand-700); background: var(--brand-50); border-color: var(--brand-100); }
.gtag.miss { opacity: 0.7; }
.guide-ops { display: flex; flex-direction: column; gap: 6px; flex-shrink: 0; }

.team-hero {
  background:
    radial-gradient(110% 130% at 100% 0%, rgba(102, 131, 111, 0.12) 0%, transparent 55%),
    linear-gradient(135deg, #ffffff 0%, #f7fbfa 100%);
  margin-bottom: 16px;
}
.hero-top {
  display: flex; justify-content: space-between; align-items: flex-start;
  gap: 24px 32px; flex-wrap: wrap;
}
.hero-main { flex: 1 1 520px; min-width: 0; }
.head-title { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.team-title { font-size: 21px; color: var(--ink); letter-spacing: 0.2px; }
.head-meta { display: flex; gap: 8px 18px; flex-wrap: wrap; margin: 10px 0 8px; }
.meta-item {
  display: inline-flex; align-items: center; gap: 5px;
  color: var(--ink-2); font-size: 13px;
}
.meta-item .el-icon { color: var(--brand-400); }
.meta-item.muted { color: var(--ink-3); }
.head-desc { color: var(--ink-2); font-size: 13px; line-height: 1.7; max-width: 68em; }
.head-actions {
  flex: 0 0 auto; display: flex; align-items: center; gap: 8px;
  flex-wrap: wrap; justify-content: flex-end; padding-top: 2px;
}
.head-actions :deep(.el-button + .el-button) { margin-left: 0; }
.hero-foot {
  display: flex; align-items: center; gap: 12px; flex-wrap: wrap;
  margin-top: 16px; padding-top: 14px; border-top: 1px dashed var(--line-soft);
}
.size-bar { display: flex; align-items: center; gap: 12px; margin-top: 0; max-width: 460px; flex: 1 1 300px; }
.bar-track {
  flex: 1; height: 8px; border-radius: 999px; background: var(--brand-50);
  overflow: hidden; border: 1px solid var(--brand-100);
}
.bar-fill {
  height: 100%; border-radius: 999px;
  background: linear-gradient(90deg, var(--brand-400), var(--brand-600));
  transition: width 0.4s ease;
}
.bar-text { font-size: 12px; color: var(--ink-3); white-space: nowrap; }
.hero-remain { font-size: 12px; color: var(--ink-3); white-space: nowrap; }
.hero-remain.done { color: var(--brand-600); }
.card-head { display: flex; justify-content: space-between; align-items: center; }
.rec-grid {
  display: grid; gap: 10px;
  grid-template-columns: repeat(auto-fit, minmax(300px, 1fr));
}
.rec-block {
  padding: 14px 16px; border-radius: var(--radius);
  background: var(--brand-50); border: 1px solid var(--brand-100);
}
.rec-head { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.rec-head-tags { display: flex; gap: 6px; align-items: center; }
.rec-desc { color: var(--ink-2); font-size: 13px; margin: 6px 0; line-height: 1.6; overflow-wrap: anywhere; }
.rec-tags { display: flex; gap: 6px; flex-wrap: wrap; }
.rec-foot {
  display: flex; justify-content: space-between; align-items: center;
  gap: 6px 10px; flex-wrap: wrap;
  color: var(--ink-3); font-size: 12px; margin-top: 10px;
}
:deep(.el-table__header th) { background: var(--brand-50); color: var(--brand-800); font-weight: 600; }

.q-tip { margin-bottom: 14px; }
.q-editor {
  padding: 14px 16px 4px; border-radius: var(--radius);
  background: var(--brand-50); border: 1px solid var(--brand-100);
}
.q-form-actions { display: flex; justify-content: flex-end; margin-bottom: 6px; }
.q-list-head {
  display: flex; justify-content: space-between; align-items: center;
  gap: 12px; margin: 16px 0 8px; font-size: 13px; color: var(--ink-2);
}

.composite-score { font-size: 14px; color: var(--brand-700); }
.composite-sub { font-size: 11px; color: var(--ink-3); margin-top: 2px; }
.evidence-link { font-size: 12px; color: var(--brand-600); margin-right: 6px; text-decoration: none; }
.evidence-link:hover { text-decoration: underline; }
.evidence-file {
  display: inline-block; max-width: 96px; overflow: hidden; text-overflow: ellipsis;
  white-space: nowrap; vertical-align: bottom;
}
.waitlist-hint { font-size: 12px; line-height: 1.5; }

.diag-head-tip { font-size: 11.5px; }
.diag-grid {
  display: grid; gap: 10px;
  grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
}
.diag {
  padding: 12px 14px; border-radius: var(--radius);
  background: var(--brand-50); border: 1px solid var(--brand-100);
}
.diag.stale { background: var(--accent-soft); border-color: rgba(181, 154, 97, 0.35); }
.diag-head { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.diag-head b { font-size: 13.5px; color: var(--ink); }
.diag-tags { display: flex; gap: 6px; }
.diag-meta { display: flex; gap: 14px; flex-wrap: wrap; margin-top: 6px; font-size: 12px; color: var(--ink-2); }
.diag-suggestion { margin-top: 8px; font-size: 12px; color: var(--accent-strong); line-height: 1.6; }

.match-meta {
  display: flex; gap: 18px; flex-wrap: wrap; margin-bottom: 12px;
  font-size: 12px; color: var(--ink-2);
}
.match-meta b { color: var(--brand-700); }

.transfer-tip { margin-bottom: 16px; }
.transfer-actions { margin-top: 10px; display: flex; gap: 8px; }

/* 两列布局防溢出:长文本与固定宽度控件在窄列内换行,避免卡片相互重叠 */
.el-col { min-width: 0; }
.page-card { min-width: 0; overflow: hidden; }
.diag-head b { overflow-wrap: anywhere; }
.diag-meta, .diag-suggestion { overflow-wrap: anywhere; }
</style>
