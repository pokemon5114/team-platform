<template>
  <div>
    <PageHeader title="管理后台" subtitle="平台内容审核、基础数据维护与运行概览" icon="Setting">
      <template #actions>
        <el-button plain @click="refresh">刷新</el-button>
      </template>
    </PageHeader>

    <el-card class="page-card">
      <el-tabs v-model="tab">
        <!-- 概览 -->
        <el-tab-pane label="数据概览" name="overview">
          <div class="stats" v-loading="loading">
            <StatTile label="注册用户" :value="o.userCount" icon="User" tone="brand" />
            <StatTile label="学生 / 队长" :value="o.studentCount" icon="Avatar" tone="grey" />
            <StatTile label="指导教师" :value="o.teacherCount" icon="Reading" tone="green" />
            <StatTile label="团队总数" :value="o.teamCount" icon="OfficeBuilding" tone="brand" />
            <StatTile label="招募中团队" :value="o.recruitingTeamCount" icon="Promotion" tone="amber" />
            <StatTile label="项目总数" :value="o.projectCount" icon="FolderOpened" tone="green" />
            <StatTile label="开放岗位" :value="o.openRecruitmentCount" icon="Position" tone="grey" />
            <StatTile label="成果归档" :value="o.achievementCount" icon="Files" tone="brand" />
            <StatTile label="教师反馈" :value="o.feedbackCount" icon="ChatLineSquare" tone="green" />
            <StatTile label="待处理举报" :value="o.pendingReportCount" icon="WarnTriangleFilled" tone="amber" />
          </div>
        </el-tab-pane>

        <!-- 数据看板 -->
        <el-tab-pane label="数据看板" name="dashboard">
          <div class="dash-top">
            <div>
              <h3 class="dash-title">平台运营数据</h3>
              <p class="dash-sub">汇总用户、团队、项目、申请与成果数据 · 统计时间 {{ dashTime }}</p>
            </div>
            <el-button plain size="small" :loading="dashLoading" @click="loadDashboard">刷新数据</el-button>
          </div>

          <div class="dash-tiles" v-loading="dashLoading">
            <div v-for="t in dashTiles" :key="t.label" class="dash-tile" :class="t.tone">
              <span class="dash-tile-value">{{ t.value }}</span>
              <span class="dash-tile-label">{{ t.label }}</span>
              <span v-if="t.hint" class="dash-tile-hint">{{ t.hint }}</span>
            </div>
          </div>

          <div class="dash-grid" v-loading="dashLoading">
            <div class="dash-card span-2">
              <div class="dash-card-head">
                <b>近 30 天申请趋势</b>
                <span>合计 {{ trendTotal }} 条</span>
              </div>
              <TrendChart :points="dash.applicationTrend" />
            </div>

            <div class="dash-card">
              <div class="dash-card-head"><b>团队状态</b><span>{{ dash.overview.teamCount }} 个团队</span></div>
              <DonutChart :items="dash.teamStatus" :label-map="teamStatusMap" />
            </div>

            <div class="dash-card">
              <div class="dash-card-head"><b>项目状态</b><span>{{ dash.overview.projectCount }} 个项目</span></div>
              <BarList :items="dash.projectStatus" :label-map="projectStatusMap" />
            </div>

            <div class="dash-card">
              <div class="dash-card-head"><b>成果分类</b><span>{{ dash.overview.achievementCount }} 项成果</span></div>
              <BarList :items="dash.achievementCategory" :label-map="achCategoryMap" color="var(--accent)" />
            </div>

            <div class="dash-card">
              <div class="dash-card-head"><b>成果审核状态</b></div>
              <BarList :items="dash.achievementStatus" :label-map="achStatusMap" color="#7a8f9a" />
            </div>

            <div class="dash-card">
              <div class="dash-card-head"><b>任务状态</b><span>完成率 {{ taskRate }}%</span></div>
              <BarList :items="dash.taskStatus" :label-map="taskStatusMap" color="#8aa67f" />
            </div>

            <div class="dash-card">
              <div class="dash-card-head"><b>竞赛团队数 TOP8</b></div>
              <BarList :items="dash.competitionTeams" color="#b59a61" />
            </div>

            <div class="dash-card span-2">
              <div class="dash-card-head"><b>教师指导工作量</b><span>团队 / 项目 / 反馈 / 成果审核</span></div>
              <el-table :data="dash.teacherWorkload" size="small" empty-text="暂无教师数据">
                <el-table-column prop="name" label="教师" width="110" />
                <el-table-column prop="teams" label="指导团队" width="90" />
                <el-table-column prop="projects" label="指导项目" width="90" />
                <el-table-column prop="feedbacks" label="反馈" width="70" />
                <el-table-column prop="reviews" label="成果审核" width="90" />
                <el-table-column label="投入度">
                  <template #default="{ row }">
                    <div class="workload-track"><span :style="{ width: workloadPercent(row) + '%' }" /></div>
                  </template>
                </el-table-column>
              </el-table>
            </div>
          </div>
        </el-tab-pane>

        <!-- 举报审核 -->
        <el-tab-pane label="举报审核" name="reports">
          <div class="filter-toolbar admin-toolbar">
            <el-radio-group v-model="status" size="small" @change="loadReports">
              <el-radio-button value="">全部</el-radio-button>
              <el-radio-button value="PENDING">待处理</el-radio-button>
              <el-radio-button value="RESOLVED">已处理</el-radio-button>
              <el-radio-button value="REJECTED">已驳回</el-radio-button>
            </el-radio-group>
            <el-select v-model="targetType" size="small" placeholder="全部类型" clearable style="width:140px" @change="loadReports">
              <el-option label="团队" value="TEAM" />
              <el-option label="项目" value="PROJECT" />
              <el-option label="成果" value="ACHIEVEMENT" />
              <el-option label="招募岗位" value="RECRUITMENT" />
            </el-select>
          </div>

          <el-table :data="reports" v-loading="loadingReports" style="width:100%">
            <el-table-column label="对象" min-width="180">
              <template #default="{ row }">
                <div class="cell-title">{{ row.targetName || '未知对象' }}</div>
                <div class="dim" style="font-size:12px">{{ typeLabel(row.targetType) }} #{{ row.targetId }}</div>
              </template>
            </el-table-column>
            <el-table-column label="举报原因" width="120">
              <template #default="{ row }">{{ row.reason }}</template>
            </el-table-column>
            <el-table-column label="说明" min-width="200" show-overflow-tooltip>
              <template #default="{ row }">{{ row.detail || '—' }}</template>
            </el-table-column>
            <el-table-column label="举报人" width="110">
              <template #default="{ row }">{{ row.reporterName }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="提交时间" width="150">
              <template #default="{ row }">{{ fmt(row.createTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <el-button v-if="row.status === 'PENDING'" link type="primary" @click="openHandle(row)">处理</el-button>
                <span v-else class="dim" style="font-size:12px">{{ row.handleNote || '已归档' }}</span>
              </template>
            </el-table-column>
          </el-table>

          <div class="pagination-bar" v-if="total > pageSize">
            <el-pagination background layout="prev, pager, next" :total="total" :page-size="pageSize"
              :current-page="pageNum" @current-change="onPage" />
          </div>
        </el-tab-pane>

        <!-- 账号管理:管理员可查看全部账号、调整角色、重置密码 -->
        <el-tab-pane label="账号管理" name="users">
          <div class="filter-toolbar admin-toolbar">
            <el-input v-model="userKeyword" size="small" placeholder="搜索姓名 / 用户名 / 学号 / 学院" clearable
              style="width:260px" @keyup.enter="onUserFilter" @clear="onUserFilter">
              <template #prefix><el-icon><Search /></el-icon></template>
            </el-input>
            <el-select v-model="userRole" size="small" placeholder="全部角色" clearable style="width:140px" @change="onUserFilter">
              <el-option label="管理员" value="ADMIN" />
              <el-option label="指导教师" value="TEACHER" />
              <el-option label="团队负责人" value="LEADER" />
              <el-option label="学生" value="STUDENT" />
            </el-select>
            <el-button type="primary" size="small" @click="onUserFilter">搜索</el-button>
            <div class="toolbar-spacer" />
            <span class="result-count">共 <b>{{ userTotal }}</b> 个账号</span>
          </div>

          <el-table :data="users" v-loading="loadingUsers" style="width:100%">
            <el-table-column label="账号" min-width="180">
              <template #default="{ row }">
                <div class="cell-title">{{ row.realName || row.username }}</div>
                <div class="dim" style="font-size:12px">{{ row.username }}<span v-if="row.studentNo"> · {{ row.studentNo }}</span></div>
              </template>
            </el-table-column>
            <el-table-column label="学院" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ row.college || '—' }}</template>
            </el-table-column>
            <el-table-column label="角色" width="150">
              <template #default="{ row }">
                <el-select :model-value="row.role" size="small" :disabled="row.id === myId"
                  @change="v => onChangeRole(row, v)">
                  <el-option label="管理员" value="ADMIN" />
                  <el-option label="指导教师" value="TEACHER" />
                  <el-option label="团队负责人" value="LEADER" />
                  <el-option label="学生" value="STUDENT" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="联系方式" min-width="190">
              <template #default="{ row }">
                <div class="dim" style="font-size:12px">{{ row.phone || '—' }}</div>
                <div class="dim" style="font-size:12px">{{ row.email || '—' }}</div>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="170" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openResetPassword(row)">重置密码</el-button>
                <el-button link type="primary" @click="contactUser(row)">沟通</el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="pagination-bar" v-if="userTotal > userPageSize">
            <el-pagination background layout="prev, pager, next" :total="userTotal" :page-size="userPageSize"
              :current-page="userPageNum" @current-change="onUserPage" />
          </div>
        </el-tab-pane>

        <!-- 统计报表 -->
        <el-tab-pane label="统计报表" name="statistics">
          <div class="filter-toolbar admin-toolbar">
            <el-radio-group v-model="statDimension" size="small" @change="loadStats">
              <el-radio-button value="OVERVIEW">平台概览</el-radio-button>
              <el-radio-button value="COLLEGE">学院分布</el-radio-button>
              <el-radio-button value="TAG">热门标签</el-radio-button>
            </el-radio-group>
            <el-radio-group v-model="statPeriod" size="small" @change="loadStats">
              <el-radio-button value="WEEK">近 7 天</el-radio-button>
              <el-radio-button value="MONTH">近 30 天</el-radio-button>
              <el-radio-button value="ALL">全部</el-radio-button>
            </el-radio-group>
            <el-button size="small" type="primary" :loading="statLoading" @click="loadStats">刷新</el-button>
            <el-button size="small" plain :loading="snapshotSaving" @click="saveSnapshot">生成快照</el-button>
          </div>

          <div class="report-grid" v-loading="statLoading">
            <div class="report-main">
              <div class="report-kpis">
                <div class="kpi"><span class="kpi-num">{{ stats.totalUsers }}</span><span class="kpi-label">注册用户</span></div>
                <div class="kpi"><span class="kpi-num">{{ stats.totalTeams }}</span><span class="kpi-label">团队</span></div>
                <div class="kpi"><span class="kpi-num">{{ stats.totalProjects }}</span><span class="kpi-label">项目</span></div>
                <div class="kpi"><span class="kpi-num">{{ stats.totalAchievements }}</span><span class="kpi-label">成果</span></div>
                <div class="kpi accent"><span class="kpi-num">{{ stats.pendingAchievements }}</span><span class="kpi-label">待审核成果</span></div>
                <div class="kpi accent"><span class="kpi-num">{{ stats.publishedCompetitions }}</span><span class="kpi-label">在架竞赛</span></div>
              </div>

              <div class="report-charts">
                <div v-for="card in statCharts" :key="card.title" class="chart-card">
                  <h4>{{ card.title }}<span>{{ card.sub }}</span></h4>
                  <div v-for="item in card.list" :key="item.name" class="bar-row">
                    <span class="bar-label" :title="item.name">{{ item.name }}</span>
                    <div class="bar-track"><i :style="{ width: barWidth(item.cnt, card.list) }" /></div>
                    <span class="bar-num">{{ item.cnt }}</span>
                  </div>
                  <div v-if="!card.list.length" class="dim chart-empty">暂无数据</div>
                </div>
              </div>
            </div>

            <aside class="report-side">
              <div class="side-head">
                <span>快照历史</span>
                <span class="dim">共 {{ snapshots.length }} 条</span>
              </div>
              <div v-for="s in snapshots" :key="s.id" class="snap"
                role="button" tabindex="0"
                @click="applySnapshot(s)" @keyup.enter="applySnapshot(s)" @keyup.space.prevent="applySnapshot(s)">
                <div class="snap-main">
                  <b>{{ dimLabel(s.dimension) }} · {{ periodLabel(s.period) }}</b>
                  <span>{{ fmt(s.createTime) }}</span>
                </div>
                <el-button link type="danger" @click.stop="removeSnapshot(s.id)">删除</el-button>
              </div>
              <el-empty v-if="!snapshots.length" description="暂无快照,点击「生成快照」落库" :image-size="60" />
            </aside>
          </div>
        </el-tab-pane>

        <!-- 技能标签库 -->
        <el-tab-pane label="技能标签库" name="skills">
          <div class="filter-toolbar admin-toolbar">
            <el-input v-model="keyword" placeholder="搜索标签" size="small" clearable style="width:200px" @input="renderSkills" />
            <el-button type="primary" size="small" @click="openSkill()">新增标签</el-button>
          </div>

          <div class="skills">
            <div v-for="s in filteredSkills" :key="s.id" class="skill hoverable">
              <div class="skill-name">
                {{ s.tagName }}
                <el-tag size="small" effect="plain" type="info">{{ s.category }}</el-tag>
              </div>
              <div class="skill-desc">{{ s.description || '暂无描述' }}</div>
              <div class="skill-ops">
                <el-button link type="primary" size="small" @click="openSkill(s)">编辑</el-button>
                <el-button link type="danger" size="small" @click="removeSkill(s)">删除</el-button>
              </div>
            </div>
            <EmptyState v-if="!filteredSkills.length" title="暂无标签" description="添加技能标签,方便团队在招募时描述所需技能。"
              icon="Collection" />
          </div>
        </el-tab-pane>
        <!-- 规则配置 -->
        <el-tab-pane label="规则配置" name="configs">
          <el-alert type="info" :closable="false" show-icon
            title="以下规则直接影响测评门槛、综合分权重、候补与占坑限制,保存后立即生效" style="margin-bottom:14px" />
          <div class="config-grid" v-loading="configLoading">
            <div v-for="c in configs" :key="c.key" class="config-card">
              <div class="config-head">
                <b>{{ c.label }}</b>
                <code>{{ c.key }}</code>
              </div>
              <p class="config-desc">{{ c.description }}</p>
              <div class="config-edit">
                <el-select v-if="c.type === 'ENUM'" v-model="c.value" size="small" style="width:180px">
                  <el-option v-for="opt in c.options || []" :key="opt" :label="configOptionLabel(opt)" :value="opt" />
                </el-select>
                <el-input v-else v-model="c.value" size="small" style="width:180px" />
                <el-button type="primary" size="small" :loading="configSavingKey === c.key"
                  @click="saveConfig(c)">保存</el-button>
              </div>
            </div>
            <EmptyState v-if="!configs.length" title="暂无规则配置" description="平台规则将在管理员首次进入时自动初始化。" icon="Setting" />
          </div>
        </el-tab-pane>

        <!-- 知识库 -->
        <el-tab-pane label="知识库" name="knowledge">
          <div class="knowledge-stats">
            <StatTile label="知识文档" :value="kStats.totalDocuments" icon="Document" tone="brand" />
            <StatTile label="知识片段" :value="kStats.totalChunks" icon="Files" tone="green" />
            <StatTile label="平台同步文档" :value="kStats.platformDocuments" icon="Refresh" tone="amber" />
          </div>

          <div class="sync-bar">
            <el-tag size="small" :type="kStats.syncEnabled ? 'success' : 'info'">
              {{ kStats.syncEnabled ? '自动同步：开启' : '自动同步：关闭' }}
            </el-tag>
            <span>计划 {{ cronLabel(kStats.syncCron) }}</span>
            <span v-if="kStats.lastSyncTime" :class="{ 'sync-failed': kStats.lastSyncStatus === 'FAILED' }">
              最近同步 {{ kStats.lastSyncTime }} · {{ kStats.lastSyncResult || '已完成' }}
            </span>
            <span v-else>尚未执行过同步</span>
            <span class="dim">可在「规则配置」调整开关与执行时间</span>
          </div>

          <div class="filter-toolbar admin-toolbar">
            <el-input v-model="kKeyword" size="small" placeholder="搜索标题或正文" clearable
              style="width:220px" @keyup.enter="onKnowledgeFilter" />
            <el-select v-model="kCategory" size="small" placeholder="全部分类" clearable style="width:150px"
              @change="onKnowledgeFilter">
              <el-option v-for="c in knowledgeCategories" :key="c" :label="c" :value="c" />
            </el-select>
            <el-button size="small" type="primary" @click="onKnowledgeFilter">查询</el-button>
            <div class="toolbar-spacer" />
            <el-button size="small" plain :loading="kSyncLoading" @click="syncPlatformKnowledge">同步平台数据</el-button>
            <el-button size="small" plain :loading="kReindexLoading" @click="reindexAllDocs">重建全部索引</el-button>
            <el-button size="small" plain @click="openUpload">上传文档</el-button>
            <el-button size="small" type="primary" @click="openDoc()">新增文档</el-button>
          </div>

          <el-table :data="kDocs" v-loading="kLoading" style="width:100%">
            <el-table-column label="标题" min-width="240">
              <template #default="{ row }">
                <div class="cell-title">{{ row.title }}</div>
                <div class="dim" style="font-size:12px">{{ sourceLabel(row.sourceType) }}</div>
              </template>
            </el-table-column>
            <el-table-column prop="category" label="分类" width="110" />
            <el-table-column label="分块" width="80">
              <template #default="{ row }">{{ row.chunkCount || 0 }}</template>
            </el-table-column>
            <el-table-column label="字数" width="90">
              <template #default="{ row }">{{ row.contentLength || 0 }}</template>
            </el-table-column>
            <el-table-column label="更新人" width="110">
              <template #default="{ row }">{{ row.uploaderName || '系统同步' }}</template>
            </el-table-column>
            <el-table-column label="更新时间" width="150">
              <template #default="{ row }">{{ fmt(row.updateTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="200" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openDoc(row)">编辑</el-button>
                <el-button link type="primary" @click="reindexDoc(row)">重新索引</el-button>
                <el-button link type="danger" @click="removeDoc(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="pagination-bar" v-if="kTotal > kPageSize">
            <el-pagination background layout="prev, pager, next" :total="kTotal" :page-size="kPageSize"
              :current-page="kPageNum" @current-change="onKnowledgePage" />
          </div>
        </el-tab-pane>

        <!-- AI 配置 -->
        <el-tab-pane label="AI 配置" name="ai">
          <el-alert type="info" :closable="false" show-icon
            title="兼容 OpenAI 协议的对话与向量接口；未启用或调用失败时自动降级为本地知识库检索。首次启用向量模型后，请到「知识库」点击「重建全部索引」为已有文档补充向量"
            style="margin-bottom:16px" />
          <div class="ai-config-card" v-loading="aiLoading">
            <el-form :model="aiForm" label-width="120px">
              <el-form-item label="启用大模型">
                <el-switch v-model="aiForm.enabled" />
                <span class="dim" style="margin-left:10px;font-size:12px">
                  {{ aiForm.enabled ? '优先调用大模型，失败自动回退本地检索' : '仅使用本地知识库检索' }}
                </span>
              </el-form-item>
              <el-form-item label="接口地址">
                <el-input v-model="aiForm.apiBase" placeholder="https://api.openai.com/v1" style="max-width:460px" />
              </el-form-item>
              <el-form-item label="API Key">
                <el-input v-model="aiForm.apiKey" type="password" show-password :placeholder="aiKeyPlaceholder"
                  style="max-width:460px" />
                <div class="dim" style="font-size:12px;margin-top:4px">密钥仅管理员可见；留空表示保持原密钥不变</div>
              </el-form-item>
              <el-form-item label="对话模型">
                <el-input v-model="aiForm.model" placeholder="gpt-4o-mini" style="max-width:320px" />
              </el-form-item>
              <el-form-item label="向量模型">
                <el-input v-model="aiForm.embeddingModel" placeholder="text-embedding-3-small" style="max-width:320px" />
                <div class="dim" style="font-size:12px;margin-top:4px">清空后知识库仅用关键词检索</div>
              </el-form-item>
              <el-form-item label="检索片段数">
                <el-input-number v-model="aiForm.maxContextChunks" :min="1" :max="10" />
                <span class="dim" style="margin-left:10px;font-size:12px">每次回答最多引用的知识片段数量</span>
              </el-form-item>
              <el-form-item label="分块大小">
                <el-input-number v-model="aiForm.chunkSize" :min="200" :max="2000" :step="20" />
                <span class="dim" style="margin-left:10px;font-size:12px">每个知识片段的字符数，修改后对之后入库或重建索引的文档生效</span>
              </el-form-item>
              <el-form-item label="分块重叠">
                <el-input-number v-model="aiForm.chunkOverlap" :min="0" :max="500" :step="10" />
                <span class="dim" style="margin-left:10px;font-size:12px">相邻片段的重叠字符数，减少跨块语义丢失</span>
              </el-form-item>
              <el-form-item label="关键词阈值">
                <el-input-number v-model="aiForm.keywordThreshold" :min="0" :max="1" :step="0.01" :precision="2" />
                <span class="dim" style="margin-left:10px;font-size:12px">未启用向量时关键词检索的最低得分，越低召回越多</span>
              </el-form-item>
              <el-form-item label="混合检索阈值">
                <el-input-number v-model="aiForm.hybridThreshold" :min="0" :max="1" :step="0.01" :precision="2" />
                <span class="dim" style="margin-left:10px;font-size:12px">启用向量后混合检索的最低得分</span>
              </el-form-item>
              <el-form-item label="每文档片段上限">
                <el-input-number v-model="aiForm.maxChunksPerDocument" :min="1" :max="5" />
                <span class="dim" style="margin-left:10px;font-size:12px">同一篇文档最多贡献的片段数，避免单文档占满上下文</span>
              </el-form-item>
              <el-form-item>
                <el-button type="primary" :loading="aiSaving" @click="saveAiConfig">保存配置</el-button>
                <el-button plain @click="loadAiConfig">重置</el-button>
              </el-form-item>
            </el-form>
          </div>
        </el-tab-pane>

        <!-- AI 质量 -->
        <el-tab-pane label="AI 质量" name="aiQuality">
          <div class="dash-top">
            <div>
              <h3 class="dash-title">AI 回答质量</h3>
              <p class="dash-sub">基于用户点赞 / 点踩反馈统计；点踩回答保留问题原文与知识来源，便于排查</p>
            </div>
            <el-button plain size="small" :loading="aiqLoading" @click="loadAiQuality">刷新数据</el-button>
          </div>

          <div class="stats" v-loading="aiqLoading" style="margin-bottom:16px">
            <StatTile label="AI 回答总数" :value="aiq.answeredTotal" icon="ChatDotRound" tone="brand" />
            <StatTile label="已评价回答" :value="aiq.ratedTotal" icon="Checked" tone="grey" />
            <StatTile label="好评率" :value="aiq.positiveRate + '%'" icon="TrendCharts" tone="green" />
            <StatTile label="点踩回答" :value="aiq.negativeTotal" icon="Warning" tone="amber" />
          </div>

          <div class="aiq-head">
            <h4>最近点踩回答</h4>
            <span class="dim">最多展示 20 条，点击来源标签可查看知识原文</span>
          </div>
          <el-table :data="aiq.negativeMessages" v-loading="aiqLoading" empty-text="暂无点踩记录">
            <el-table-column label="用户" prop="userName" width="110" />
            <el-table-column label="提问" prop="question" min-width="160" show-overflow-tooltip />
            <el-table-column label="回答" min-width="260">
              <template #default="{ row }">
                <div class="aiq-answer">{{ row.answer }}</div>
              </template>
            </el-table-column>
            <el-table-column label="模式" width="96">
              <template #default="{ row }">
                <el-tag size="small" effect="plain" :type="row.mode === 'LLM' ? 'success' : 'info'">
                  {{ row.mode === 'LLM' ? '大模型' : '本地检索' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="知识来源" min-width="180">
              <template #default="{ row }">
                <template v-if="row.sources && row.sources.length">
                  <button v-for="s in row.sources" :key="(s.chunkId || s.documentId) + '-' + s.seqNo"
                    class="source-chip" :disabled="s.chunkId == null" @click="openQualitySource(s)">
                    《{{ s.title }}》{{ s.seqNo != null ? '·片段 ' + (s.seqNo + 1) : '' }}
                  </button>
                </template>
                <span v-else class="dim">未引用</span>
              </template>
            </el-table-column>
            <el-table-column label="时间" width="150">
              <template #default="{ row }">{{ fmt(row.createTime) }}</template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- AI 用量 -->
        <el-tab-pane label="AI 用量" name="aiUsage">
          <div class="dash-top">
            <div>
              <h3 class="dash-title">AI 用量统计</h3>
              <p class="dash-sub">统计提问规模、大模型成功率、平均响应耗时与 Token 估算；趋势按近 30 天逐日汇总</p>
            </div>
            <el-button plain size="small" :loading="aiuLoading" @click="loadAiUsage">刷新数据</el-button>
          </div>

          <div class="stats" v-loading="aiuLoading" style="margin-bottom:16px">
            <StatTile label="提问次数" :value="aiu.totalQuestions" icon="ChatDotRound" tone="brand"
              :hint="'今日 ' + aiu.todayQuestions" />
            <StatTile label="回答次数" :value="aiu.totalAnswers" icon="ChatLineSquare" tone="grey" />
            <StatTile label="大模型成功率" :value="aiu.successRate + '%'" icon="TrendCharts" tone="green" />
            <StatTile label="平均耗时" :value="aiu.avgLatencyMs" unit="ms" icon="Timer" tone="amber" />
            <StatTile label="Token 估算" :value="aiu.totalTokens" icon="Coin" tone="brand" />
          </div>

          <div class="aiu-grid">
            <div class="chart-card">
              <h4>近 30 天提问趋势 <span>每日提问次数</span></h4>
              <TrendChart :points="aiuTrendPoints" empty-text="近 30 天暂无提问" />
            </div>
            <div class="chart-card">
              <h4>回答来源分布 <span>按回答状态</span></h4>
              <BarList :items="aiuModeItems" color="var(--brand-500)" />
            </div>
          </div>

          <div class="aiq-head" style="margin-top:18px">
            <h4>活跃用户排行</h4>
            <span class="dim">按提问次数排序，最多展示 10 位</span>
          </div>
          <el-table :data="aiu.topUsers" v-loading="aiuLoading" empty-text="暂无提问记录">
            <el-table-column label="排名" width="70">
              <template #default="{ $index }">{{ $index + 1 }}</template>
            </el-table-column>
            <el-table-column prop="userName" label="用户" width="150" />
            <el-table-column prop="questions" label="提问次数" width="120" />
            <el-table-column prop="answers" label="回答次数" width="120" />
            <el-table-column prop="tokens" label="Token 估算" min-width="120" />
          </el-table>
        </el-tab-pane>

        <!-- 审计日志 -->
        <el-tab-pane label="审计日志" name="logs">
          <div class="filter-toolbar admin-toolbar">
            <el-select v-model="logAction" size="small" placeholder="全部动作" clearable style="width:190px" @change="onLogFilter">
              <el-option v-for="a in logActions" :key="a.value" :label="a.label" :value="a.value" />
            </el-select>
            <el-input v-model="logKeyword" size="small" placeholder="搜索操作人 / 详情" clearable
              style="width:240px" @keyup.enter="onLogFilter" />
            <el-button size="small" type="primary" @click="onLogFilter">查询</el-button>
          </div>
          <el-table :data="logs" v-loading="logLoading" style="width:100%">
            <el-table-column label="时间" width="160">
              <template #default="{ row }">{{ fmt(row.createTime) }}</template>
            </el-table-column>
            <el-table-column prop="operatorName" label="操作人" width="110" />
            <el-table-column label="动作" width="180">
              <template #default="{ row }">
                <el-tag size="small" effect="plain">{{ actionLabel(row.action) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="对象" width="150">
              <template #default="{ row }">
                {{ targetLabel(row.targetType) }}<span v-if="row.targetId"> #{{ row.targetId }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="detail" label="详情" min-width="320" show-overflow-tooltip />
          </el-table>
          <div class="pagination-bar" v-if="logTotal > logPageSize">
            <el-pagination background layout="prev, pager, next" :total="logTotal" :page-size="logPageSize"
              :current-page="logPageNum" @current-change="onLogPage" />
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 账号管理:重置密码 -->
    <el-dialog v-model="pwdDialog" title="重置账号密码" width="440px">
      <div class="dim" style="margin-bottom:14px;font-size:13px">
        为「{{ pwdTarget?.realName || pwdTarget?.username }}」设置新密码,设置后对方需使用新密码登录。
      </div>
      <el-form ref="pwdRef" :model="pwdForm" :rules="pwdRules" label-width="80px">
        <el-form-item label="新密码" prop="password">
          <el-input v-model="pwdForm.password" type="password" show-password maxlength="50"
            placeholder="6-50 位" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdDialog = false">取消</el-button>
        <el-button type="primary" :loading="pwdSaving" @click="submitResetPassword">确认重置</el-button>
      </template>
    </el-dialog>

    <!-- 处理举报 -->
    <el-dialog v-model="handleDialog" title="处理举报" width="520px">
      <el-descriptions :column="1" border size="small" v-if="current">
        <el-descriptions-item label="举报对象">{{ current.targetName }}（{{ typeLabel(current.targetType) }}）</el-descriptions-item>
        <el-descriptions-item label="举报原因">{{ current.reason }}</el-descriptions-item>
        <el-descriptions-item label="举报说明">{{ current.detail || '—' }}</el-descriptions-item>
        <el-descriptions-item label="举报人">{{ current.reporterName }} · {{ fmt(current.createTime) }}</el-descriptions-item>
      </el-descriptions>
      <el-form :model="handleForm" label-width="90px" style="margin-top:16px">
        <el-form-item label="处理结果">
          <el-radio-group v-model="handleForm.status">
            <el-radio value="RESOLVED">举报成立(下架内容)</el-radio>
            <el-radio value="REJECTED">举报不成立</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="处理说明">
          <el-input v-model="handleForm.handleNote" type="textarea" :rows="3" maxlength="500" show-word-limit
            placeholder="填写处理结论,会同步通知举报人" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="handleDialog = false">取消</el-button>
        <el-button type="primary" :loading="handling" @click="submitHandle">提交处理</el-button>
      </template>
    </el-dialog>

    <!-- 标签维护 -->
    <el-dialog v-model="skillDialog" :title="editingSkill ? '编辑标签' : '新增标签'" width="460px">
      <el-form ref="skillRef" :model="skillForm" :rules="skillRules" label-width="90px">
        <el-form-item label="标签名称" prop="tagName">
          <el-input v-model="skillForm.tagName" maxlength="50" show-word-limit />
        </el-form-item>
        <el-form-item label="分类" prop="category">
          <el-input v-model="skillForm.category" placeholder="如:前端 / 算法 / 设计" maxlength="50" />
        </el-form-item>
        <el-form-item label="描述" prop="description">
          <el-input v-model="skillForm.description" type="textarea" :rows="3" maxlength="255" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="skillDialog = false">取消</el-button>
        <el-button type="primary" :loading="savingSkill" @click="saveSkill">保存</el-button>
      </template>
    </el-dialog>

    <!-- 知识文档 -->
    <el-dialog v-model="docDialog" :title="editingDoc ? '编辑知识文档' : '新增知识文档'" width="720px">
      <el-form label-width="80px">
        <el-form-item label="标题">
          <el-input v-model="docForm.title" maxlength="200" show-word-limit placeholder="例如：竞赛报名与截止规则" />
        </el-form-item>
        <el-form-item label="分类">
          <el-select v-model="docForm.category" filterable allow-create default-first-option style="width:240px">
            <el-option v-for="c in knowledgeCategories" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="正文">
          <el-input v-model="docForm.content" type="textarea" :rows="14" maxlength="20000" show-word-limit
            placeholder="填写平台规则、操作说明或常见问题，保存后会自动分块索引" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="docDialog = false">取消</el-button>
        <el-button type="primary" :loading="docSaving" @click="saveDoc">保存</el-button>
      </template>
    </el-dialog>

    <!-- 上传知识文档 -->
    <el-dialog v-model="uploadDialog" title="上传知识文档" width="520px">
      <el-form label-width="80px">
        <el-form-item label="分类">
          <el-select v-model="uploadCategory" filterable allow-create default-first-option style="width:240px">
            <el-option v-for="c in knowledgeCategories" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="文件">
          <el-upload drag :auto-upload="false" :limit="1" accept=".md,.txt,.pdf,.docx"
            :on-change="onKnowledgeFileChange" :on-remove="() => knowledgeFile = null" style="width:100%">
            <div class="el-upload__text">将 .md / .txt / .pdf / .docx 拖到此处，或<em>点击选择</em></div>
            <div class="el-upload__tip">文本不超过 1MB，PDF / Word 不超过 5MB；扫描件或图片型 PDF 无法提取文字，请上传文本版。上传后自动提取文本并分块索引</div>
          </el-upload>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="uploadDialog = false">取消</el-button>
        <el-button type="primary" :loading="uploadSaving" :disabled="!knowledgeFile" @click="submitUpload">上传</el-button>
      </template>
    </el-dialog>

    <!-- AI 质量:知识来源原文 -->
    <el-dialog v-model="aiqSource.visible" title="知识来源原文" width="640px" append-to-body>
      <div v-loading="aiqSource.loading">
        <div class="aiq-source-head">
          <b>《{{ aiqSource.title }}》</b>
          <span v-if="aiqSource.seqNo != null">片段 {{ aiqSource.seqNo + 1 }}</span>
        </div>
        <pre class="aiq-source-body">{{ aiqSource.content }}</pre>
      </div>
      <template #footer>
        <el-button type="primary" @click="aiqSource.visible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '../components/PageHeader.vue'
import StatTile from '../components/StatTile.vue'
import EmptyState from '../components/EmptyState.vue'
import TrendChart from '../components/charts/TrendChart.vue'
import BarList from '../components/charts/BarList.vue'
import DonutChart from '../components/charts/DonutChart.vue'
import {
  getAdminOverview, getAdminReports, handleReport,
  getSkillLibrary, createSkillTag, updateSkillTag, deleteSkillTag,
  getStatistics, createStatisticsSnapshot, getStatisticsSnapshots, deleteStatisticsSnapshot,
  getSystemConfigs, updateSystemConfig, getOperationLogs,
  getKnowledgeDocuments, getKnowledgeDocument, createKnowledgeDocument, updateKnowledgeDocument,
  deleteKnowledgeDocument, reindexKnowledgeDocument, reindexAllKnowledge,
  uploadKnowledgeDocument, syncKnowledge, getKnowledgeStats,
  getAiConfig, updateAiConfig, getAiQuality, getAiUsage, getAiSource, getAdminDashboard,
  getAdminUsers, updateAdminUserRole, resetAdminUserPassword, openDirectChat,
} from '../api'
import { useAuthStore } from '../store/auth'
import { useChatStore } from '../store/chat'

const route = useRoute()
const tab = ref(typeof route.query.tab === 'string' && route.query.tab ? route.query.tab : 'overview')
const o = reactive({
  userCount: 0, studentCount: 0, teacherCount: 0, teamCount: 0, recruitingTeamCount: 0,
  projectCount: 0, openRecruitmentCount: 0, achievementCount: 0, pendingReportCount: 0, feedbackCount: 0,
})
const loading = ref(false)

const reports = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const status = ref('')
const targetType = ref('')
const loadingReports = ref(false)

const handleDialog = ref(false)
const handling = ref(false)
const current = ref(null)
const handleForm = reactive({ status: 'RESOLVED', handleNote: '' })

const skills = ref([])
const keyword = ref('')
const skillDialog = ref(false)
const savingSkill = ref(false)
const editingSkill = ref(null)
const skillRef = ref()
const skillForm = reactive({ tagName: '', category: '', description: '' })
const skillRules = { tagName: [{ required: true, message: '请输入标签名称', trigger: 'blur' }] }

// 统计报表
const statDimension = ref('OVERVIEW')
const statPeriod = ref('ALL')
const statLoading = ref(false)
const snapshotSaving = ref(false)
const snapshots = ref([])
const stats = reactive({
  totalUsers: 0, totalStudents: 0, totalTeachers: 0, totalTeams: 0, totalProjects: 0,
  totalAchievements: 0, pendingAchievements: 0, publishedCompetitions: 0,
  collegeDistribution: [], hotTags: [], competitionDistribution: [], teamStatusDistribution: [],
})

const dimLabel = d => ({ OVERVIEW: '平台概览', COLLEGE: '学院分布', TAG: '热门标签' }[d] || d)
const periodLabel = p => ({ WEEK: '近7天', MONTH: '近30天', ALL: '全部' }[p] || p)

const statCharts = computed(() => {
  const cards = [
    { key: 'college', title: '学院分布', sub: '用户数', list: stats.collegeDistribution || [] },
    { key: 'tag', title: '热门技能标签', sub: '使用人数', list: stats.hotTags || [] },
    { key: 'competition', title: '竞赛团队分布', sub: '团队数', list: stats.competitionDistribution || [] },
    { key: 'team', title: '团队状态', sub: '团队数', list: (stats.teamStatusDistribution || []).map(i => ({ ...i, name: teamStatusLabel(i.name) })) },
  ]
  if (statDimension.value === 'COLLEGE') cards.sort((a, b) => (a.key === 'college' ? -1 : b.key === 'college' ? 1 : 0))
  if (statDimension.value === 'TAG') cards.sort((a, b) => (a.key === 'tag' ? -1 : b.key === 'tag' ? 1 : 0))
  return cards
})

const teamStatusLabel = s => ({ RECRUITING: '招募中', FULL: '已满员', CLOSED: '已关闭' }[s] || s)

// 规则配置
const configs = ref([])
const configLoading = ref(false)
const configSavingKey = ref('')
const configOptionLabel = v => ({
  REQUIRED: '必测(申请前完成)', OPTIONAL: '选测(不强制)', AFTER_APPLY: '先申请后测',
  SCORE: '综合分优先', FIFO: '申请先后优先',
}[v] || v)

const loadConfigs = async () => {
  configLoading.value = true
  try {
    const { data } = await getSystemConfigs()
    configs.value = data || []
  } catch { /* 拦截器已提示 */ } finally {
    configLoading.value = false
  }
}

const saveConfig = async c => {
  configSavingKey.value = c.key
  try {
    await updateSystemConfig(c.key, c.value)
    ElMessage.success(`「${c.label}」已更新`)
  } catch { /* 拦截器已提示 */ } finally {
    configSavingKey.value = ''
  }
}

// 审计日志
const logs = ref([])
const logTotal = ref(0)
const logPageNum = ref(1)
const logPageSize = 15
const logKeyword = ref('')
const logAction = ref('')
const logLoading = ref(false)
const logActions = [
  { value: 'TEAM_ROLE_SET_VICE', label: '设为副队长' },
  { value: 'TEAM_ROLE_SET_MEMBER', label: '取消副队长' },
  { value: 'TEAM_LEADER_TRANSFER_REQUEST', label: '发起队长转让' },
  { value: 'TEAM_LEADER_TRANSFER_ACCEPT', label: '接受队长转让' },
  { value: 'TEAM_LEADER_TRANSFER_REJECT', label: '拒绝队长转让' },
  { value: 'TEAM_LEADER_TRANSFER_CANCEL', label: '取消队长转让' },
  { value: 'TEAM_MEMBER_REMOVE', label: '移除成员' },
  { value: 'TEAM_MEMBER_LEAVE', label: '成员退出' },
  { value: 'TEAM_DISSOLVE', label: '解散团队' },
  { value: 'APPLICATION_APPROVE', label: '通过申请' },
  { value: 'APPLICATION_REJECT', label: '拒绝申请' },
  { value: 'CONFIG_UPDATE', label: '修改规则配置' },
  { value: 'AI_CONFIG_UPDATE', label: '修改 AI 配置' },
  { value: 'KNOWLEDGE_DOC_CREATE', label: '新增知识文档' },
  { value: 'KNOWLEDGE_DOC_UPDATE', label: '编辑知识文档' },
  { value: 'KNOWLEDGE_DOC_DELETE', label: '删除知识文档' },
  { value: 'KNOWLEDGE_SYNC', label: '同步平台知识' },
  { value: 'KNOWLEDGE_REINDEX_ALL', label: '重建知识索引' },
]
const actionLabel = a => (logActions.find(i => i.value === a)?.label || a)
const targetLabel = t => ({ TEAM: '团队', APPLICATION: '入队申请', CONFIG: '规则配置', KNOWLEDGE: '知识库' }[t] || t || '—')

const loadLogs = async () => {
  logLoading.value = true
  try {
    const { data } = await getOperationLogs({
      keyword: logKeyword.value || undefined,
      action: logAction.value || undefined,
      pageNum: logPageNum.value,
      pageSize: logPageSize,
    })
    logs.value = data.list || []
    logTotal.value = data.total || 0
  } catch { /* 拦截器已提示 */ } finally {
    logLoading.value = false
  }
}

const onLogFilter = () => { logPageNum.value = 1; loadLogs() }
const onLogPage = p => { logPageNum.value = p; loadLogs() }

// ---------- 账号管理:管理员可查看并管理平台内全部账号 ----------
const auth = useAuthStore()
const chatStore = useChatStore()
const myId = computed(() => auth.user?.id)

const users = ref([])
const userTotal = ref(0)
const userPageNum = ref(1)
const userPageSize = 12
const userKeyword = ref('')
const userRole = ref('')
const loadingUsers = ref(false)

const roleLabel = r => ({ ADMIN: '管理员', TEACHER: '指导教师', LEADER: '团队负责人', STUDENT: '学生' }[r] || r)

const loadUsers = async () => {
  loadingUsers.value = true
  try {
    const { data } = await getAdminUsers({
      keyword: userKeyword.value || undefined,
      role: userRole.value || undefined,
      pageNum: userPageNum.value,
      pageSize: userPageSize,
    })
    users.value = data.list || []
    userTotal.value = data.total || 0
  } catch { /* 拦截器已提示 */ } finally {
    loadingUsers.value = false
  }
}

const onUserFilter = () => { userPageNum.value = 1; loadUsers() }
const onUserPage = p => { userPageNum.value = p; loadUsers() }

const onChangeRole = async (row, role) => {
  if (role === row.role) return
  try {
    await ElMessageBox.confirm(
      `确定把「${row.realName || row.username}」的角色从「${roleLabel(row.role)}」调整为「${roleLabel(role)}」吗?`,
      '调整角色', { type: 'warning' })
  } catch { return }
  try {
    await updateAdminUserRole(row.id, role)
    ElMessage.success('角色已更新')
    loadUsers()
  } catch { /* 拦截器已提示 */ }
}

const pwdDialog = ref(false)
const pwdSaving = ref(false)
const pwdTarget = ref(null)
const pwdRef = ref()
const pwdForm = reactive({ password: '' })
const pwdRules = {
  password: [{ required: true, min: 6, message: '密码至少 6 位', trigger: 'blur' }],
}

const openResetPassword = row => {
  pwdTarget.value = row
  pwdForm.password = ''
  pwdDialog.value = true
}

const submitResetPassword = async () => {
  try { await pwdRef.value.validate() } catch { return }
  pwdSaving.value = true
  try {
    await resetAdminUserPassword(pwdTarget.value.id, pwdForm.password)
    ElMessage.success(`已重置「${pwdTarget.value.realName || pwdTarget.value.username}」的密码`)
    pwdDialog.value = false
  } catch { /* 拦截器已提示 */ } finally {
    pwdSaving.value = false
  }
}

/** 从账号列表直接发起私聊:管理员可以联系任意账号 */
const contactUser = async row => {
  try {
    const { data } = await openDirectChat(row.id, 'OTHER')
    await chatStore.loadChats()
    await chatStore.showDirectChat(data)
  } catch { /* 拦截器已提示 */ }
}

const barWidth = (value, list) => {
  const max = Math.max(...list.map(i => Number(i.cnt) || 0), 1)
  return `${Math.max(6, Math.round((Number(value) || 0) * 100 / max))}%`
}

const loadStats = async () => {
  statLoading.value = true
  try {
    const { data } = await getStatistics({ dimension: statDimension.value, period: statPeriod.value })
    if (data) Object.assign(stats, data)
  } catch { /* 拦截器已提示 */ } finally {
    statLoading.value = false
  }
}

const loadSnapshots = async () => {
  try {
    const { data } = await getStatisticsSnapshots({ limit: 20 })
    snapshots.value = data || []
  } catch { /* 拦截器已提示 */ }
}

const saveSnapshot = async () => {
  snapshotSaving.value = true
  try {
    await createStatisticsSnapshot({ dimension: statDimension.value, period: statPeriod.value })
    ElMessage.success('报表快照已生成并落库')
    loadSnapshots()
  } catch { /* 拦截器已提示 */ } finally {
    snapshotSaving.value = false
  }
}

const applySnapshot = s => {
  if (s.statistics) Object.assign(stats, s.statistics)
  statDimension.value = s.dimension || 'OVERVIEW'
  statPeriod.value = s.period || 'ALL'
  ElMessage.success('已载入快照数据')
}

const removeSnapshot = async id => {
  try {
    await ElMessageBox.confirm('确定删除该报表快照吗?', '删除确认', { type: 'warning' })
  } catch { return }
  try {
    await deleteStatisticsSnapshot(id)
    ElMessage.success('快照已删除')
    loadSnapshots()
  } catch { /* 拦截器已提示 */ }
}

const fmt = v => (v ? String(v).replace('T', ' ').slice(0, 16) : '')
const typeLabel = t => ({ TEAM: '团队', PROJECT: '项目', ACHIEVEMENT: '成果', RECRUITMENT: '招募岗位' }[t] || t)
const statusLabel = s => ({ PENDING: '待处理', RESOLVED: '已处理', REJECTED: '已驳回' }[s] || s)
const statusType = s => ({ PENDING: 'warning', RESOLVED: 'success', REJECTED: 'info' }[s] || 'info')

const filteredSkills = computed(() => {
  const k = keyword.value.trim().toLowerCase()
  if (!k) return skills.value
  return skills.value.filter(s =>
    s.tagName.toLowerCase().includes(k) || (s.description || '').toLowerCase().includes(k))
})

// ---------- 数据看板 ----------
const emptyDashboard = () => ({
  overview: {
    userCount: 0, studentCount: 0, teacherCount: 0, teamCount: 0, projectCount: 0,
    applicationCount: 0, achievementCount: 0, competitionCount: 0, taskTotal: 0, taskDone: 0,
  },
  applicationTrend: [], teamStatus: [], projectStatus: [], achievementCategory: [],
  achievementStatus: [], taskStatus: [], competitionTeams: [], teacherWorkload: [],
})
const dash = ref(emptyDashboard())
const dashLoading = ref(false)
const dashTime = ref('—')
const teamStatusMap = { RECRUITING: '招募中', FULL: '已满员', CLOSED: '已关闭' }
const projectStatusMap = { PLANNING: '规划中', IN_PROGRESS: '进行中', COMPLETED: '已完成' }
const achCategoryMap = { DOCUMENT: '文档', CODE: '源码', DATA: '数据集', AWARD: '获奖证明', OTHER: '其他' }
const achStatusMap = { PENDING: '待审核', APPROVED: '已通过', REJECTED: '已驳回' }
const taskStatusMap = { TODO: '待办', IN_PROGRESS: '进行中', DONE: '已完成' }

const taskRate = computed(() => {
  const o = dash.value.overview
  return o.taskTotal ? Math.round(o.taskDone * 100 / o.taskTotal) : 0
})
const trendTotal = computed(() =>
  dash.value.applicationTrend.reduce((acc, p) => acc + (Number(p.value) || 0), 0))
const dashTiles = computed(() => {
  const o = dash.value.overview
  return [
    { label: '注册用户', value: o.userCount, tone: 'green', hint: `学生 ${o.studentCount} · 教师 ${o.teacherCount}` },
    { label: '团队总数', value: o.teamCount, tone: 'brand' },
    { label: '项目总数', value: o.projectCount, tone: 'brand' },
    { label: '申请总数', value: o.applicationCount, tone: 'amber' },
    { label: '成果归档', value: o.achievementCount, tone: 'amber' },
    { label: '竞赛总数', value: o.competitionCount, tone: 'grey' },
    { label: '任务总数', value: o.taskTotal, tone: 'green', hint: `已完成 ${o.taskDone}` },
    { label: '任务完成率', value: taskRate.value + '%', tone: 'brand' },
  ]
})
const workloadPercent = row => {
  const max = Math.max(1, ...dash.value.teacherWorkload.map(r =>
    r.teams + r.projects + r.feedbacks + r.reviews))
  const total = row.teams + row.projects + row.feedbacks + row.reviews
  return Math.max(4, Math.round(total * 100 / max))
}
const loadDashboard = async () => {
  dashLoading.value = true
  try {
    const { data } = await getAdminDashboard()
    dash.value = { ...emptyDashboard(), ...(data || {}) }
    dashTime.value = new Date().toLocaleString('zh-CN', { hour12: false })
  } catch { /* 拦截器已提示 */ } finally {
    dashLoading.value = false
  }
}

// ---------- 知识库 ----------
const knowledgeCategories = ['平台指南', '竞赛规则', '项目管理', '成果规范', '成果案例', '上传文档', '其他']
const kDocs = ref([])
const kTotal = ref(0)
const kPageNum = ref(1)
const kPageSize = 8
const kKeyword = ref('')
const kCategory = ref('')
const kLoading = ref(false)
const kSyncLoading = ref(false)
const kReindexLoading = ref(false)
const kStats = reactive({
  totalDocuments: 0, totalChunks: 0, platformDocuments: 0,
  syncEnabled: false, syncCron: '', lastSyncTime: '', lastSyncStatus: '', lastSyncResult: '',
})

const docDialog = ref(false)
const docSaving = ref(false)
const editingDoc = ref(null)
const docForm = reactive({ title: '', category: '平台指南', content: '' })

const uploadDialog = ref(false)
const uploadSaving = ref(false)
const uploadCategory = ref('上传文档')
const knowledgeFile = ref(null)

const sourceLabel = t => ({ MANUAL: '手工录入', FILE: '文件上传', COMPETITION: '竞赛同步', ACHIEVEMENT: '成果同步' }[t] || t || '手工录入')

const cronLabel = c => {
  if (!c) return '未配置执行时间'
  const parts = c.trim().split(/\s+/)
  if (parts.length === 6) {
    const [sec, min, hour, day, month, week] = parts
    if (sec === '0' && /^\d+$/.test(min) && /^\d+$/.test(hour) && day === '*' && month === '*' && week === '*') {
      return `每天 ${String(hour).padStart(2, '0')}:${String(min).padStart(2, '0')}`
    }
  }
  return c
}

const loadKnowledgeStats = async () => {
  try {
    const { data } = await getKnowledgeStats()
    Object.assign(kStats, data || {})
  } catch { /* 拦截器已提示 */ }
}

const loadKnowledge = async () => {
  kLoading.value = true
  try {
    const { data } = await getKnowledgeDocuments({
      keyword: kKeyword.value || undefined,
      category: kCategory.value || undefined,
      pageNum: kPageNum.value,
      pageSize: kPageSize,
    })
    kDocs.value = data.list || []
    kTotal.value = data.total || 0
    loadKnowledgeStats()
  } catch { /* 拦截器已提示 */ } finally {
    kLoading.value = false
  }
}

const onKnowledgeFilter = () => { kPageNum.value = 1; loadKnowledge() }
const onKnowledgePage = p => { kPageNum.value = p; loadKnowledge() }

const openDoc = async (row = null) => {
  editingDoc.value = null
  Object.assign(docForm, { title: '', category: '平台指南', content: '' })
  if (row) {
    try {
      const { data } = await getKnowledgeDocument(row.id)
      editingDoc.value = data
      Object.assign(docForm, {
        title: data.title, category: data.category || '平台指南', content: data.content || '',
      })
    } catch { return }
  }
  docDialog.value = true
}

const saveDoc = async () => {
  if (!docForm.title.trim() || !docForm.content.trim()) {
    ElMessage.warning('请填写标题和正文')
    return
  }
  docSaving.value = true
  try {
    if (editingDoc.value) {
      await updateKnowledgeDocument(editingDoc.value.id, { ...docForm })
      ElMessage.success('文档已更新并重新索引')
    } else {
      await createKnowledgeDocument({ ...docForm })
      ElMessage.success('文档已创建并完成分块索引')
    }
    docDialog.value = false
    loadKnowledge()
  } catch { /* 拦截器已提示 */ } finally {
    docSaving.value = false
  }
}

const reindexDoc = async row => {
  try {
    await reindexKnowledgeDocument(row.id)
    ElMessage.success('已重新分块索引')
    loadKnowledge()
  } catch { /* 拦截器已提示 */ }
}

const removeDoc = async row => {
  try {
    await ElMessageBox.confirm(`确定删除知识文档「${row.title}」吗？相关分块会一并移除。`, '删除确认', { type: 'warning' })
  } catch { return }
  try {
    await deleteKnowledgeDocument(row.id)
    ElMessage.success('文档已删除')
    loadKnowledge()
  } catch { /* 拦截器已提示 */ }
}

const openUpload = () => {
  knowledgeFile.value = null
  uploadCategory.value = '上传文档'
  uploadDialog.value = true
}

const onKnowledgeFileChange = f => { knowledgeFile.value = f.raw }

const submitUpload = async () => {
  if (!knowledgeFile.value) return
  uploadSaving.value = true
  try {
    await uploadKnowledgeDocument(knowledgeFile.value, { category: uploadCategory.value })
    ElMessage.success('文档已上传并完成分块索引')
    uploadDialog.value = false
    loadKnowledge()
  } catch { /* 拦截器已提示 */ } finally {
    uploadSaving.value = false
  }
}

const reindexAllDocs = async () => {
  try {
    await ElMessageBox.confirm('将重新分块并向量化全部知识文档，启用向量模型时耗时较长，是否继续？',
      '重建索引', { type: 'warning' })
  } catch { return }
  kReindexLoading.value = true
  try {
    const { data } = await reindexAllKnowledge()
    ElMessage.success(`已重建 ${data} 篇文档的索引`)
    loadKnowledge()
  } catch { /* 拦截器已提示 */ } finally {
    kReindexLoading.value = false
  }
}

const syncPlatformKnowledge = async () => {  try {
    await ElMessageBox.confirm('将把全部竞赛与已通过成果同步为知识文档，同名来源会更新内容并重新索引，是否继续？',
      '同步确认', { type: 'info' })
  } catch { return }
  kSyncLoading.value = true
  try {
    const { data } = await syncKnowledge()
    ElMessage.success(`同步完成：竞赛 ${data.competitionDocuments} 篇、成果 ${data.achievementDocuments} 篇`)
    loadKnowledge()
  } catch { /* 拦截器已提示 */ } finally {
    kSyncLoading.value = false
  }
}

// ---------- AI 配置 ----------
const aiLoading = ref(false)
const aiSaving = ref(false)
const aiKeyConfigured = ref(false)
const aiKeyMasked = ref('')
const aiForm = reactive({
  enabled: false, apiBase: '', apiKey: '', model: '', embeddingModel: '', maxContextChunks: 4,
  chunkSize: 480, chunkOverlap: 80, keywordThreshold: 0.08, hybridThreshold: 0.2, maxChunksPerDocument: 2,
})
const aiKeyPlaceholder = computed(() =>
  aiKeyConfigured.value ? `已配置 ${aiKeyMasked.value}，留空保持不变` : '未配置，可留空')

const loadAiConfig = async () => {
  aiLoading.value = true
  try {
    const { data } = await getAiConfig()
    Object.assign(aiForm, {
      enabled: !!data.enabled,
      apiBase: data.apiBase || '',
      apiKey: '',
      model: data.model || '',
      embeddingModel: data.embeddingModel || '',
      maxContextChunks: data.maxContextChunks || 4,
      chunkSize: data.chunkSize || 480,
      chunkOverlap: data.chunkOverlap == null ? 80 : data.chunkOverlap,
      keywordThreshold: data.keywordThreshold == null ? 0.08 : data.keywordThreshold,
      hybridThreshold: data.hybridThreshold == null ? 0.2 : data.hybridThreshold,
      maxChunksPerDocument: data.maxChunksPerDocument || 2,
    })
    aiKeyConfigured.value = !!data.keyConfigured
    aiKeyMasked.value = data.apiKeyMasked || ''
  } catch { /* 拦截器已提示 */ } finally {
    aiLoading.value = false
  }
}

const saveAiConfig = async () => {
  aiSaving.value = true
  try {
    await updateAiConfig({ ...aiForm, apiKey: aiForm.apiKey ? aiForm.apiKey : null })
    ElMessage.success('AI 配置已保存')
    loadAiConfig()
  } catch { /* 拦截器已提示 */ } finally {
    aiSaving.value = false
  }
}

// AI 质量看板
const aiqLoading = ref(false)
const aiq = reactive({
  answeredTotal: 0, ratedTotal: 0, positiveTotal: 0, negativeTotal: 0,
  positiveRate: 0, negativeMessages: [],
})
const aiqSource = ref({ visible: false, loading: false, title: '', seqNo: null, content: '' })

const loadAiQuality = async () => {
  aiqLoading.value = true
  try {
    const { data } = await getAiQuality()
    Object.assign(aiq, data || {})
  } catch { /* 拦截器已提示 */ } finally {
    aiqLoading.value = false
  }
}

const openQualitySource = async source => {
  if (source.chunkId == null) return
  aiqSource.value = { visible: true, loading: true, title: source.title, seqNo: source.seqNo, content: '' }
  try {
    const { data } = await getAiSource(source.chunkId)
    aiqSource.value = { visible: true, loading: false, title: data.title, seqNo: data.seqNo, content: data.content }
  } catch {
    aiqSource.value.loading = false
  }
}

// AI 用量统计
const aiuLoading = ref(false)
const aiu = reactive({
  totalQuestions: 0, totalAnswers: 0, successAnswers: 0, fallbackAnswers: 0, localAnswers: 0,
  successRate: 0, totalTokens: 0, avgLatencyMs: 0, activeUsers: 0, todayQuestions: 0,
  trend: [], topUsers: [],
})
const aiuTrendPoints = computed(() =>
  (aiu.trend || []).map(p => ({ label: (p.date || '').slice(5), value: p.questions })))
const aiuModeItems = computed(() => [
  { label: '大模型回答', value: aiu.successAnswers },
  { label: '降级本地', value: aiu.fallbackAnswers },
  { label: '本地检索', value: aiu.localAnswers },
])

const loadAiUsage = async () => {
  aiuLoading.value = true
  try {
    const { data } = await getAiUsage()
    Object.assign(aiu, data || {})
  } catch { /* 拦截器已提示 */ } finally {
    aiuLoading.value = false
  }
}

const refresh = async () => {
  loading.value = true
  try {
    const { data } = await getAdminOverview()
    Object.assign(o, data || {})
  } catch { /* 拦截器已提示 */ } finally {
    loading.value = false
  }
}

const loadReports = async () => {
  loadingReports.value = true
  try {
    const { data } = await getAdminReports({
      status: status.value || undefined,
      targetType: targetType.value || undefined,
      pageNum: pageNum.value, pageSize,
    })
    reports.value = data.list || []
    total.value = data.total || 0
  } catch { /* 拦截器已提示 */ } finally {
    loadingReports.value = false
  }
}

const onPage = p => { pageNum.value = p; loadReports() }

const openHandle = row => {
  current.value = row
  handleForm.status = 'RESOLVED'
  handleForm.handleNote = ''
  handleDialog.value = true
}

const submitHandle = async () => {
  handling.value = true
  try {
    await handleReport(current.value.id, { ...handleForm })
    ElMessage.success('处理完成')
    handleDialog.value = false
    loadReports()
    refresh()
  } catch { /* 拦截器已提示 */ } finally {
    handling.value = false
  }
}

const loadSkills = async () => {
  try {
    const { data } = await getSkillLibrary()
    skills.value = data || []
  } catch { /* 拦截器已提示 */ }
}

const renderSkills = () => { /* computed 驱动,输入即过滤 */ }

const openSkill = (s = null) => {
  editingSkill.value = s
  Object.assign(skillForm, {
    tagName: s?.tagName || '', category: s?.category || '', description: s?.description || '',
  })
  skillDialog.value = true
}

const saveSkill = () => {
  skillRef.value.validate(async valid => {
    if (!valid) return
    savingSkill.value = true
    try {
      if (editingSkill.value) {
        await updateSkillTag(editingSkill.value.id, { ...skillForm })
        ElMessage.success('标签已更新')
      } else {
        await createSkillTag({ ...skillForm })
        ElMessage.success('标签已创建')
      }
      skillDialog.value = false
      loadSkills()
    } catch { /* 拦截器已提示 */ } finally {
      savingSkill.value = false
    }
  })
}

const removeSkill = async s => {
  try {
    await ElMessageBox.confirm(`确定删除标签「${s.tagName}」吗?`, '删除确认', { type: 'warning' })
  } catch { return }
  try {
    await deleteSkillTag(s.id)
    ElMessage.success('标签已删除')
    loadSkills()
  } catch { /* 拦截器已提示 */ }
}

onMounted(() => {
  refresh()
  loadReports()
  loadSkills()
  loadStats()
  loadSnapshots()
  loadConfigs()
  loadLogs()
  loadKnowledge()
  loadAiConfig()
  loadAiQuality()
  loadAiUsage()
  loadDashboard()
  loadUsers()
})
</script>

<style scoped>
.stats { display: grid; grid-template-columns: repeat(5, 1fr); gap: 12px; }
.admin-toolbar { margin-bottom: 14px; }
.cell-title { font-weight: 600; color: var(--ink); }

.skills { display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 12px; }
.skill {
  padding: 14px 16px; border: 1px solid var(--line); border-radius: var(--radius); background: var(--card);
}
.skill-name { display: flex; align-items: center; gap: 8px; font-size: 14px; font-weight: 600; color: var(--ink); }
.skill-desc {
  margin-top: 8px; font-size: 12.5px; color: var(--ink-2); line-height: 1.7; min-height: 42px;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
}
.skill-ops { margin-top: 8px; display: flex; gap: 4px; }

.report-grid { display: grid; grid-template-columns: minmax(0, 1fr) 300px; gap: 16px; }
.report-kpis {
  display: grid; grid-template-columns: repeat(6, 1fr); gap: 10px; margin-bottom: 14px;
}
.kpi {
  background: linear-gradient(160deg, #f7fbfa, #fff); border: 1px solid var(--line);
  border-radius: var(--radius); padding: 12px 14px; display: flex; flex-direction: column; gap: 3px;
}
.kpi-num { font-size: 22px; font-weight: 700; color: var(--brand-700); font-variant-numeric: tabular-nums; }
.kpi-label { font-size: 12px; color: var(--ink-2); }
.kpi.accent .kpi-num { color: var(--accent); }
.report-charts { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
.chart-card {
  border: 1px solid var(--line); border-radius: var(--radius); padding: 14px 16px; background: var(--card);
}
.chart-card h4 {
  font-size: 13.5px; font-weight: 650; color: var(--ink); margin-bottom: 12px;
  display: flex; justify-content: space-between; align-items: baseline;
}
.chart-card h4 span { font-size: 11.5px; font-weight: 400; color: var(--ink-3); }
.bar-row { display: flex; align-items: center; gap: 10px; margin-bottom: 9px; }
.bar-label {
  width: 96px; flex-shrink: 0; font-size: 12px; color: var(--ink-2);
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
}
.bar-track { flex: 1; height: 8px; border-radius: 999px; background: #eef3f1; overflow: hidden; }
.bar-track i {
  display: block; height: 100%; border-radius: 999px;
  background: linear-gradient(90deg, var(--brand-500), var(--brand-700));
  transition: width 0.4s ease;
}
.bar-num { width: 34px; text-align: right; font-size: 12px; color: var(--ink); font-variant-numeric: tabular-nums; }
.chart-empty { font-size: 12px; padding: 12px 0; text-align: center; }

.report-side { border: 1px solid var(--line); border-radius: var(--radius); padding: 14px 16px; background: var(--card); }
.side-head {
  display: flex; justify-content: space-between; align-items: baseline;
  font-size: 13.5px; font-weight: 650; color: var(--ink); margin-bottom: 10px;
}
.snap {
  display: flex; justify-content: space-between; align-items: center; gap: 8px;
  padding: 10px 4px; border-bottom: 1px dashed var(--line-soft); cursor: pointer;
}
.snap:hover { background: #f8fbfa; }
.snap:last-child { border-bottom: none; }
.snap-main { display: flex; flex-direction: column; gap: 3px; min-width: 0; }
.snap-main b { font-size: 12.5px; color: var(--ink); }
.snap-main span { font-size: 11.5px; color: var(--ink-3); }

.config-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(320px, 1fr)); gap: 12px; }
.config-card {
  border: 1px solid var(--line); border-radius: var(--radius); background: var(--card);
  padding: 14px 16px; display: flex; flex-direction: column; gap: 8px;
}
.config-head { display: flex; justify-content: space-between; align-items: baseline; gap: 10px; }
.config-head b { font-size: 13.5px; color: var(--ink); }
.config-head code { font-size: 11px; color: var(--ink-3); background: #f4f8f7; padding: 2px 6px; border-radius: 6px; }
.config-desc { font-size: 12.5px; color: var(--ink-2); line-height: 1.7; min-height: 38px; margin: 0; }
.config-edit { display: flex; align-items: center; gap: 8px; }

.dash-top { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; margin-bottom: 16px; }
.dash-title { font-size: 16px; color: var(--ink); }
.dash-sub { font-size: 12.5px; color: var(--ink-3); margin-top: 4px; }
.dash-tiles { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; margin-bottom: 16px; }
.dash-tile {
  display: flex; flex-direction: column; gap: 2px; padding: 14px 16px;
  border: 1px solid var(--line); border-radius: var(--radius);
  background: linear-gradient(135deg, #fff 65%, var(--brand-50));
}
.dash-tile.amber { background: linear-gradient(135deg, #fff 65%, var(--accent-soft)); }
.dash-tile.grey { background: linear-gradient(135deg, #fff 65%, var(--line-soft)); }
.dash-tile-value { font-size: 24px; font-weight: 700; color: var(--ink); font-variant-numeric: tabular-nums; line-height: 1.15; }
.dash-tile-label { font-size: 12px; color: var(--ink-2); }
.dash-tile-hint { font-size: 11px; color: var(--ink-3); }
.dash-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
.dash-card {
  min-height: 180px; padding: 16px; border: 1px solid var(--line);
  border-radius: var(--radius); background: var(--card); box-shadow: var(--shadow-1);
}
.dash-card.span-2 { grid-column: span 2; }
.dash-card-head { display: flex; justify-content: space-between; align-items: baseline; gap: 8px; margin-bottom: 12px; }
.dash-card-head b { font-size: 13.5px; color: var(--ink); }
.dash-card-head span { font-size: 11.5px; color: var(--ink-3); }
.workload-track { height: 8px; border-radius: 999px; background: var(--line-soft); overflow: hidden; }
.workload-track span {
  display: block; height: 100%; border-radius: inherit;
  background: linear-gradient(90deg, var(--brand-400), var(--accent));
}

.knowledge-stats { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; margin-bottom: 12px; }
.sync-bar {
  display: flex; align-items: center; flex-wrap: wrap; gap: 10px;
  margin-bottom: 14px; font-size: 12px; color: var(--ink-2);
}
.sync-bar .sync-failed { color: var(--accent-strong); }
.ai-config-card {
  max-width: 760px; border: 1px solid var(--line); border-radius: var(--radius-lg);
  background: var(--card); padding: 20px 22px 6px; box-shadow: var(--shadow-1);
}

@media (max-width: 1200px) {
  .dash-tiles, .dash-grid { grid-template-columns: repeat(2, 1fr); }
  .dash-card.span-2 { grid-column: span 2; }
  .report-kpis { grid-template-columns: repeat(3, 1fr); }
  .report-grid { grid-template-columns: 1fr; }
}
@media (max-width: 820px) { .report-charts { grid-template-columns: 1fr; } }

@media (max-width: 1100px) { .stats { grid-template-columns: repeat(3, 1fr); } }
@media (max-width: 720px) { .stats { grid-template-columns: repeat(2, 1fr); } }

.aiu-grid { display: grid; grid-template-columns: 1.4fr 1fr; gap: 12px; }
@media (max-width: 960px) { .aiu-grid { grid-template-columns: 1fr; } }
.aiq-head { display: flex; justify-content: space-between; align-items: baseline; margin: 4px 0 10px; }
.aiq-head h4 { font-size: 14px; color: var(--ink); }
.aiq-answer {
  font-size: 12.5px; color: var(--ink-2); line-height: 1.7;
  display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden;
}
.source-chip {
  font-size: 11.5px; font-family: inherit; line-height: 1.6; cursor: pointer;
  color: var(--accent-strong); background: var(--accent-soft);
  border: 1px solid rgba(181, 154, 97, .28); border-radius: 999px;
  padding: 2px 8px; margin: 2px 4px 2px 0; max-width: 200px;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
}
.source-chip:hover { background: var(--accent); color: #fff; }
.aiq-source-head {
  display: flex; justify-content: space-between; align-items: baseline;
  padding-bottom: 10px; border-bottom: 1px dashed var(--line-soft); font-size: 13px;
}
.aiq-source-body {
  margin: 12px 0 0; max-height: 52vh; overflow-y: auto; white-space: pre-wrap;
  font-family: inherit; font-size: 13px; line-height: 1.9; color: var(--ink-2);
  background: var(--line-soft); padding: 14px 16px; border-radius: 10px;
}
</style>
