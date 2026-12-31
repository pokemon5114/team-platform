# 面向高校项目组建与过程管理的双向组队平台

基于《系统分析与设计报告》实现的完整可运行系统,覆盖 **基础信息管理、双向组队匹配、能力测评、项目过程管理、成果与反馈、平台治理、实时通知与 AI 知识库** 等模块。

## 运行前提

| 依赖 | 说明 |
| --- | --- |
| JDK 17+ | 必需。仓库自带 Maven Wrapper,首次构建会自动下载 Maven,无需预装 |
| MySQL 8.0 | 默认数据库,需先启动本机 MySQL;账号密码见 `backend/src/main/resources/application-mysql.yml`(默认 `root` / `123456`),首次启动自动建库建表 |
| Node.js 18+ | 仅在修改前端并重新构建时需要;仓库已内置构建好的前端静态资源,只跑后端不需要 Node |

> 没有 MySQL:启动命令追加 `--spring.profiles.active=h2` 即可改用内存库,无需安装数据库。
> 首次构建需要联网下载 Maven 与 Maven 依赖;`node_modules`、`target`、`dist` 等体积较大的构建产物未包含在包内,属正常。

## 技术栈

| 层次 | 技术 |
| --- | --- |
| 前端 | Vue 3 + Vite 5 + Element Plus + Pinia + Vue Router 4 + Axios |
| 后端 | Spring Boot 3.3 + Spring Security 6.1 + MyBatis 3.5 + JWT(JJWT) |
| 实时通道 | 原生 Spring WebSocket(TextWebSocketHandler + JWT 握手拦截) |
| 数据库 | 默认 MySQL 8.0(自动建库、数据持久化);无 MySQL 时可用 `h2` profile 切回内存库 |
| 交付 | Docker 多阶段构建 + docker-compose + CodeArts 流水线(`.codearts.yml`) |

## 目录结构

```
team-platform/
├── .codearts.yml                   # CodeArts 流水线:构建 → 镜像 → 部署
├── Dockerfile                      # 多阶段构建(前端 dist 内嵌进后端静态资源)
├── docker-compose.yml              # 单容器编排 + 附件卷持久化
├── backend/                        # 后端(Spring Boot)
│   ├── mvnw.cmd / mvnw             # Maven Wrapper(首次运行自动下载 Maven)
│   ├── pom.xml
│   ├── smoke-test.mjs              # 一代核心业务 API 冒烟测试(33 项断言)
│   ├── verify-iteration2.mjs      # 二代新增功能 API 验证(40 项)
│   ├── verify-websocket.mjs        # WebSocket 实时推送端到端验证(8 项)
│   ├── verify-new-features.mjs     # 匹配推荐与候选人沟通验证(36 项)
│   ├── verify-direct-chat.mjs      # 私聊与联系人权限验证(64 项)
│   ├── verify-call-signal.mjs      # 音视频信令验证(32 项)
│   ├── verify-permission-report.mjs # 互动权限与举报链路验证(39 项)
│   └── src/main/java/com/competition/team/
│       ├── config/                 # Security/Cors/WebSocket/Jackson/任务调度 + 演示数据初始化
│       ├── controller/             # REST 控制层(28 个,183 个端点)
│       ├── service/                # 服务接口(interfaces)与实现(impl)
│       ├── repository/             # MyBatis 数据访问层(39 个 Mapper)
│       ├── entity/                 # 领域实体(36 个)+ 枚举(21 个)
│       ├── dto/                    # request / response DTO
│       ├── security/               # JWT 过滤器、Token 工具、角色守卫
│       ├── ws/                     # WebSocket 处理器 + 握手拦截 + 配置
│       ├── matching/               # 匹配引擎(标签匹配器 + 匹配规则 + 稳定匹配)
│       └── common/                 # Result/PageResult/错误码/全局异常/工具
└── frontend/                       # 前端(Vue 3)
    ├── src/
    │   ├── api/                    # axios 封装(request.js) + 全部接口(index.js)
    │   ├── store/                  # Pinia:认证、通知(WebSocket 重连)、音视频与聊天状态
    │   ├── router/                 # 路由 + 登录守卫 + 角色守卫
    │   ├── layout/MainLayout.vue   # 分组侧边栏 + 通知气泡 + 实时状态灯
    │   ├── composables/            # 可复用组合式函数
    │   ├── utils/                  # 通用工具
    │   ├── components/             # PageHeader / StatTile / EmptyState / 图表组件
    │   │                           # ChatWidget 悬浮沟通窗 / CallRoom 音视频 / ReportDialog 举报
    │   │                           # MatchExplainDialog 匹配说明 / TeamCandidatePanel 候选人面板
    │   └── views/                  # 18 个页面,见下
    ├── verify-ui-chat.py           # 浏览器实测:沟通窗与会话
    ├── verify-ui-call.py           # 浏览器实测:通话与摘要(假摄像头/麦克风)
    ├── verify-ui-call-interview.py # 浏览器实测:预约面试与窗口布局
    ├── verify-ui-report.py         # 浏览器实测:举报入口与互动权限
    └── verify-ui-admin.py          # 浏览器实测:管理台账号管理

```

### 前端页面

| 路由 | 页面 | 说明 |
| --- | --- | --- |
| `/login` `/register` | 登录 / 注册 | 渐变品牌背景,角色选择 |
| `/dashboard` | 工作台 | 按角色切换的 hero 横幅 + 快捷入口 + 统计磁贴 |
| `/teams` `/my-teams` `/teams/:id` | 团队广场 / 我的团队 / 团队详情 | 卡片墙、进度条、成员与招募管理;支持关键词、招募状态、团队类型与竞赛类别筛选;从竞赛中心「去组队」进入时只显示该竞赛的团队;「我的团队」默认展示我加入的团队,`?scope=created` 切换为我创建的团队,工作台统计磁贴可直达;负责人可看招募诊断、反向推荐与稳定匹配,并管理副队长、队长转让、成员退出与团队群聊;「找指导老师」按方向契合度推荐教师并可直接邀请 |
| `/recruitments` | 招募大厅 | 岗位列表 + 申请资格预检(名额/候补提示) + 双向志愿填报(最多 5 个,顺序即优先级);支持必测/选测/先申请后测的门槛标签;「为我推荐」与匹配度仅学生可见,教师/管理员只浏览岗位 |
| `/my-applications` | 我的申请 / 我的邀请 | 学生:申请与邀请双向处理、综合分展示、待审核可取消申请、候补可退出候补、我的测评与答题详情回看;教师:仅展示学生团队的指导教师邀请并可接受/拒绝;管理员不显示该入口 |
| `/assessments` | 能力测评 | 限时答题、自动判分、测评记录与答题解析回看;可重复参加,岗位取最新一次已提交成绩 |
| `/projects` `/projects/:id` | 项目中心 / 项目详情 | 里程碑时间线、任务看板、任务依赖、项目周报、风险提示、成果上传、教师反馈与团队群聊;群聊中点击成员姓名可直接发起私聊;学生仅见本人所在团队与本人创建的项目 |
| `/my-tasks` | 我的待办 | 跨项目汇总分配给我的任务,按状态/逾期筛选,展示完成率环形进度与五项统计磁贴,可直接完成任务 |
| `/competitions` | 竞赛中心 | 竞赛卡片墙 + 时间轴 + 赛季/类别,管理员可增删改与上下架;仅学生在报名窗口内可「去组队」,跳转团队广场时自动按该竞赛筛选并提示当前范围 |
| `/achievements` | 成果中心 | 成果统计、分类筛选、附件上传与下载;支持关联竞赛/里程碑、登记获奖信息与贡献人;学生仅见本人上传、所在团队或本人创建项目下的成果,并可查看指导教师的示例模板 |
| `/ai-assistant` | AI 助手 | 多会话问答、SSE 流式输出、Markdown 渲染、来源片段查看、回答反馈、复制/重新生成/单条删除;支持个人数据问答与本地知识库降级;回答正文不输出「依据片段N」等来源标注 |
| `/feedbacks` | 指导教师工作台 | 反馈记录 + 可反馈项目双栏、指导团队与工作量统计(仅教师可见入口) |
| `/notifications` | 通知中心 | 全部/未读筛选、单条与批量已读 |
| `/profile` | 个人中心 | 基本信息、能力档案、技能标签 |
| `/admin` | 管理后台 | 数据概览、数据看板、举报审核、统计报表与快照、技能标签库、规则配置、知识库、AI 配置、AI 质量、AI 用量、审计日志(仅管理员) |

## 快速启动

> 默认连接本机 MySQL 8.0(连接参数见下文)。若本机没有 MySQL,任意启动命令追加 `--spring.profiles.active=h2` 即可改用内存库,功能完全一致,仅重启后数据重置。

### 方式一:一体化运行(推荐,只启动一个进程)

包内已带构建好的 `backend/team-platform.jar`(内嵌前端与全部配置),只需 JDK + MySQL 即可直接运行:

```bat
cd backend
java -jar team-platform.jar
```

> 修改源码后需重新打包:`mvnw.cmd -DskipTests package`,再用 `target\team-platform-0.1.0.jar` 启动(或复制覆盖 `team-platform.jar`)。

从源码构建的方式:

```bat
cd backend
mvnw.cmd -DskipTests package
java -jar target\team-platform-0.1.0.jar
```

启动后访问 [http://localhost:8080](http://localhost:8080) 即为完整系统(前端由后端托管)。

> 修改了前端代码后需要重新打包:先 `cd frontend && npm run build`,再把 `frontend\dist` 内容复制到 `backend\src\main\resources\static`,重新 package 即可。
> 启动时会自动创建数据库 `team_platform` 并建表、写入演示数据,无需手工执行 SQL。

### 方式二:前后端分离开发(热更新)

1. 启动后端(端口 8080):

```bat
cd backend
mvnw.cmd spring-boot:run
```

2. 启动前端(端口 5173,Vite 已配置 `/api` 与 `/ws` 代理到 8080):

```bat
cd frontend
npm install
npm run dev
```

浏览器访问 [http://localhost:5173](http://localhost:5173)。

> 若中文路径导致 `spring-boot:run` 报“找不到主类”,改用方式一的 `java -jar` 运行。

### 方式三:Docker 运行

```bash
docker build -t team-platform:latest .
docker compose up -d
```

访问 [http://localhost:8080](http://localhost:8080)。

> 镜像内默认使用 H2(`SPRING_PROFILES_ACTIVE=h2`,容器无需外部数据库);若要让容器连接 MySQL,把该环境变量覆盖为 `mysql`,并传入 `MYSQL_USERNAME` / `MYSQL_PASSWORD` 与可达的数据库地址。

### 演示账号与演示数据(启动时自动创建)

| 账号 | 密码 | 角色 | 演示数据亮点 |
| --- | --- | --- | --- |
| student001(张三) | student123 | 队长 | 团队「智创未来·AI二手交易平台」,有待审核申请、已招满前端岗、完整项目(4 里程碑 7 任务)、**3 项带附件的成果** |
| student002(李四) | student123 | 学生 | 张三团队成员,在孙七团队有 1 份待处理申请,项目内有任务,有通知 |
| student003(王五) | student123 | 学生 | 受邀请入队,项目内有 2 个任务,有 UI/文档技能档案 |
| student004(赵六) | student123 | 学生 | 1 份待审核 + 1 份被拒绝申请,推荐列表 100 分命中岗位 |
| student005(孙七) | student123 | 队长 | 团队「数学建模美赛集训队」+ 备赛项目,有待审核申请 |
| student006 ~ student012 | student123 | 学生 | 扩充演示账号(周雨/吴迪/郑楠/冯雪/陈昊/林小满/何俊),覆盖 5 个团队、10 个招募岗位、18 份申请(含候补/拒绝/已离队)、5 份测评与作答记录、12 项成果、10 条志愿 |
| teacher01(王老师) | teacher123 | 教师 | 毕业设计项目(文献调研 + 系统实现)、**1 条已给出的教师反馈**、可反馈项目列表 |
| teacher02(李老师) | teacher123 | 教师 | 扩充演示教师,可查看其指导团队的项目进度 |
| admin | admin123 | 管理员 | 系统管理员、**1 条待审核举报**、可维护技能标签库与竞赛;成果中心只读,无「申请与邀请」入口 |

演示场景通过业务 Service 层在启动时自动创建,均为幂等初始化:

- `DemoDataInitializer`:基础演示数据(2 个团队、3 个招募岗位、4 份申请、1 份邀请、3 个项目、9 个里程碑、12 个任务、1 条教师反馈、3 项带附件成果、1 条待审核举报与配套通知、能力档案与技能标签)。
- `DemoEnrichmentInitializer`:全表数据扩充(8 个账号、5 个团队、10 个招募岗位、5 个项目、14 个里程碑、24 个任务、18 份申请、5 条邀请、12 项成果、4 条教师反馈、14 条通知、4 条举报、24 道测评题、5 份测评与 25 条作答、10 条志愿、3 份报表快照等),启动日志会输出「演示数据扩充完成」。
- `SmartMatchDataInitializer`:为演示学生预置双向志愿,打开团队详情即可直接看到「稳定匹配」结果。

另在竞赛种子数据中保留 1 项报名窗口覆盖 2026-09 ~ 2027-03 的赛事,便于演示「报名中 → 去组队」流程。

**工作台按角色区分**:学生/队长看到我的团队、待处理事务、岗位推荐;教师(指导教师视角)看到指导项目进度、学生团队进展、我的待办任务;管理员(管理员视角)看到平台团队/项目/招募概览。学生/队长的团队统计磁贴可直达「我的团队」的加入/创建范围。

## MySQL 8.0 配置(默认数据库)

项目默认使用 MySQL,数据持久化,可用 DataGrip 等工具直接查看。启动时自动建库建表并写入演示数据。

1. 确认本机 MySQL 已启动(默认 `localhost:3306`),数据库 `team_platform` 会在首次连接时自动创建。
2. 配置账号密码(二选一):
   - 直接修改 `backend/src/main/resources/application-mysql.yml` 中 `${MYSQL_USERNAME:root}` / `${MYSQL_PASSWORD:123456}` 的默认值;
   - 或用环境变量覆盖:`$env:MYSQL_USERNAME="root"; $env:MYSQL_PASSWORD="你的密码"`。
3. 直接启动(无需额外参数):

```bat
cd backend
mvnw.cmd -DskipTests package
java -jar target\team-platform-0.1.0.jar
```

> 没有 MySQL 时追加 `--spring.profiles.active=h2` 退回内存库,配置见 `application-h2.yml`。
> 单元测试(`mvnw.cmd test`)固定使用 h2 profile,不会读写本机 MySQL。
> 中文路径下 `mvnw.cmd spring-boot:run` 可能报“找不到主类”,推荐上面的 `java -jar` 方式。
> 建表与种子数据由 `schema.sql` / `data.sql` 自动执行;MySQL 不支持 `CREATE INDEX IF NOT EXISTS`、种子数据二次启动会主键冲突,已通过 `continue-on-error: true` 忽略,可安全重复启动。

**DataGrip 连接参数**

| 项 | 值 |
| --- | --- |
| Host / Port | `localhost` / `3306` |
| Database | `team_platform` |
| User / Password | `root` / 本机 root 密码(当前配置为 `123456`) |
| JDBC URL | `jdbc:mysql://localhost:3306/team_platform?useSSL=false&serverTimezone=Asia/Shanghai` |

连接后在 `team_platform` 库可见 38 张表:`user`、`ability_profile`、`skill_tag`、`user_skill_tag`、`competition`、`team`、`team_member`、`recruitment`、`application`、`skill_question`、`assessment`、`assessment_answer`、`match_preference`、`invitation`、`project`、`milestone`、`task`、`project_weekly_report`、`notification`、`team_chat_message`、`teacher_feedback`、`achievement`、`achievement_contributor`、`platform_report`、`content_report`、`system_config`、`leadership_transfer`、`operation_log`、`knowledge_document`、`knowledge_chunk`、`ai_chat_session`、`ai_chat_message`、`rate_limit_counter`、`recruitment_chat`、`recruitment_chat_message`、`direct_chat`、`direct_chat_message`、`chat_interaction`。

## 已实现功能

### 基础信息管理
- 注册 / 登录 / 登出(JWT Bearer Token,BCrypt 密码加密)
- 用户基本信息维护、能力档案(自我介绍/项目经历/获奖记录/每周投入)
- 技能标签库与用户技能标签管理
- 竞赛信息查询(种子数据 6 项大赛,含 1 项长期开放报名的赛事)

### 双向组队匹配
- **团队**:创建(竞赛/自定义)、编辑、解散、成员列表、移除成员;「我的团队」集中展示我加入与我创建的团队,支持范围切换与关键词/状态/类型筛选;关联竞赛时校验竞赛在架且处于报名窗口内
- **招募**:发布岗位(技能要求 JSON 数组)、关闭、分页检索
- **申请**(学生 → 团队):提交、取消、负责人审核通过/拒绝(含拒绝原因)、重复申请 409、满员校验;申请列表展示四维匹配度;待审核可「取消申请」,候补中可「取消候补」,取消后回退岗位在招人数
- **竞赛定向组队**:从竞赛中心「去组队」跳转团队广场时携带 `competitionId`,只展示该竞赛下的团队并显示范围提示条,可一键查看全部团队;在该范围内创建团队会自动预选并锁定该竞赛
- **邀请**(团队 → 学生):负责人邀请、学生接受/拒绝,邀请 7 天自动过期
- **智能推荐**:`MatchingEngine` 按技能 50 + 方向 20 + 时间 15 + 竞赛类型 15 四维加权评分(0-100),输出匹配标签与推荐列表
- **申请资格预检**:申请前返回能力档案完整度、技能覆盖率、剩余名额与候补提示,避免「填完才被拒」
- **名额筛选与候补**:岗位满员时新申请自动进入候补队列(`WAITLIST`);名额空出后按申请时间自动递补为待审核并推送通知;招募列表展示待处理申请数与候补数
- **反向推荐与批量邀请**:负责人可按综合分查看岗位候选人,一键批量发送入队邀请(自动跳过已邀请/已入队)
- **招募诊断**:按岗位输出申请量、转化率、候补人数与优化建议,长期无人申请时给出预警
- **指导教师邀请**:负责人在团队详情中发起「邀请指导教师」,教师收到站内通知后在「我的邀请」接受/拒绝,接受后完成绑定;教师工作台仅展示自己指导的团队与项目
- **找指导老师**:团队详情新增「找指导老师」,按教师本人技能标签与其指导过的团队需求,计算与本团队岗位需求的方向契合度(0-100),给出命中/缺失标签与理由说明;可直接邀请,也可先私聊沟通
- **一对一私聊**:除岗位会话外新增任意两人私聊,教师与管理员可从「沟通 → 联系人」联系所有团队负责人及成员,学生可联系本团队成员与本团队的指导教师,负责人还可先联系尚未指导本团队的候选教师;会话按用户对唯一,重复开聊复用同一会话,后端同时校验发起方与对方确有团队关联,避免绕过通讯录直接开聊
- **新消息提示**:收到对方消息时右下角弹出提示并可点击直达会话;悬浮窗按「岗位沟通 / 私聊 / 联系人」分栏,两类会话分别显示未读数
- **聊天互动**:会话内可发起视频面试、语音通话、屏幕共享与预约面试,对端在聊天窗口内接受/拒绝,发起人可撤回;互动记录按状态(待响应/已接受/已拒绝/已取消/已过期)留痕,并同步站内通知
- **真实音视频通话**:点击「视频面试」立即调用摄像头与麦克风并进入等待接通,「语音通话」只开麦克风,「共享屏幕」直接调起屏幕选择;对端接受后双方通过聊天信令通道交换 SDP / ICE 建立 WebRTC 连接,通话中可静音、开关摄像头、随时切换共享屏幕,挂断或对方取消时自动释放设备;预约面试被接受后也会自动打开摄像头接通,不再停留在「已接受」状态
- **团队角色与治理**:团队角色分负责人 / 副队长 / 成员三级;负责人可设置副队长、发起队长转让(接任人确认后生效),副队长可审核入队申请与下载佐证附件;非负责人可主动退出团队,自动释放名额并触发候补递补
- **团队群聊**:团队成员均可在团队 / 项目内发言,消息持久化
- **测评门槛分级**:岗位支持必测 / 选测 / 先申请后测三种门槛,前端按门槛跳转测评,后端在审核环节兜底校验
- **候补与占坑规则**:同时在队上限、被拒申请冷却、审核超时自动关闭、候补有效期、候补递补顺序均可在线配置
- **角色边界**:仅学生(含学生负责人)可创建团队/项目、加入团队、申请岗位、接受邀请;教师与管理员可浏览但不能组队,教师通过「邀请指导教师」参与;管理员成果中心只读,且不显示「申请与邀请」入口
- 站内通知:申请/审核/邀请/团队变动等关键事件自动通知

### 能力测评与智能匹配
- **岗位自定义题库**:团队负责人可在「团队详情 → 招募岗位 → 测评题库」按岗位自行出题、查看答案与解析、删除题目;配置后该岗位测评只从负责人题库抽题,未配置时回退到按技能标签抽取公共题库(默认 5 题 / 10 分钟)
- **限时测评**:按岗位题库生成试卷,服务端计时,超时禁止交卷,提交后自动判分并写入逐题作答明细
- **候选人过滤**:智能候选人只返回未加入任何有效团队的学生,已入队学生不会出现在推荐榜;申请、邀请、入队接口同步拦截重复加入
- **测评前置**:申请岗位前必须完成该岗位测评,未完成时后端返回 409「请先完成该岗位的能力测评后再提交申请」,申请弹窗同步显示提示与「去测评」入口并禁用提交按钮
- **测评门槛**:必测岗位申请前必须完成测评;选测岗位成绩仅作参考;先申请后测岗位可在审核通过前补测,未完成时后端拦截
- **测评可重复参加**:同一岗位可多次参加,综合分与匹配取最新一次已提交成绩
- **综合分**:综合分 = 匹配度权重 × 技能匹配度 + 测评权重 × 测评得分,两项权重可通过系统配置在线调整(默认 0.6 / 0.4),用于候选人排序、申请列表展示与稳定匹配
- **双向志愿稳定匹配**:Gale-Shapley 算法按学生志愿顺序与团队综合分排序,输出稳定配对建议,支持一键批量邀请
- **答题详情回看**:「我的申请 → 我的能力测评」与「能力测评 → 我的测评记录」均可点开详情,查看每道题、本人选择、正确答案、对错与解析;仅本人可见,越权访问返回 403
- **可见范围隔离**:学生/队长在项目中心只能看到本人所在团队与本人创建的项目,成果中心只能看到本人上传、所在团队或本人创建项目下的成果,并可查看指导教师上传的示例模板;教师仅见指导团队;管理员可见全量但成果中心只读(不提供上传/审核/删除)

### 项目过程管理
- 项目:创建(可关联团队)、编辑、删除、分页检索;列表按可见范围过滤(学生=所在团队或本人创建,教师=指导团队,管理员=全部)
- 里程碑:按顺序号编排、状态流转(待开始/进行中/已完成)
- 任务:创建、分配负责人、成员自主认领、编辑、完成(需填写成果说明);按优先级 + 截止时间排序;看板视图(待办/进行中/已完成);超期未完成自动标记「已逾期」
- **任务依赖与看板增强**:任务可指定同项目前置任务,前置未完成时禁用完成并返回 409;看板显示逾期高亮、完成率与「只看逾期」
- **我的待办**:跨项目汇总分配给我的任务,支持状态/逾期筛选与直接完成
- **项目周报**:成员提交 → 队长汇总 → 教师批阅;支持周次切换、成员提交情况徽章与逾期未交提示
- **项目风险预警**:按逾期任务、逾期里程碑、临期完成率实时计算 HIGH/MEDIUM/LOW 风险分与中文原因,每日 08:30 巡检并通知高风险项目创建者与团队负责人
- **团队群聊**:项目成员可查看与发言
- 权限控制:团队/招募/申请审核仅负责人,项目操作仅创建者/参与者

### 指导教师反馈
- 教师针对指导项目提交评分(1-5 星)、评价正文与改进建议
- 教师工作台双栏:已给出的反馈记录 + 可反馈项目清单(含进度条)
- 反馈提交后通过 WebSocket 实时推送给项目创建者与团队负责人
- 反馈可按项目维度查询,可删除
- **教师工作量统计**:指导团队数、指导项目数、已给反馈数、成果审核数,教师工作台与管理后台看板同步展示

### 成果管理与文件上传
- 成果实体:名称、分类(文档/代码/数据/奖项/示例模板/其他)、描述、附件、下载次数
- **示例模板**:指导教师上传的模板(分类 `TEMPLATE`)直接置为已通过,免审核;仅其指导团队的成员在成果中心可见与下载,用于文档、代码等产出参考
- 上传:multipart 附件写入本地存储目录(`app.upload.dir`,默认 `uploads`),带路径穿越校验
- 下载:按成果 ID 授权校验后回传文件,带 `Content-Disposition`
- 成果列表支持分类筛选、按项目聚合统计,成果可删除(同时清理附件);学生列表返回本人上传、所在团队、本人创建项目下的成果,以及指导教师的示例模板
- 成果审核:提交后为「待审核」,由团队负责人或绑定指导教师通过/驳回(驳回需填写原因),重复审核返回 409;管理员仅查看全部成果及状态,不上传、不审核、不删除
- **成果关联与获奖登记**:成果可关联竞赛与里程碑,登记获奖级别、奖项名称、证书编号、获奖日期;可添加多名项目成员作为贡献人并填写贡献说明(后端校验贡献人必须是项目创建者或团队成员)
- 项目详情页内嵌「项目成果」卡片,上传后即时可见

### AI 助手与知识库
- **双模式回答**(界面不展示模式说明卡片):优先调用 OpenAI 兼容大模型;未配置、调用失败或超时时自动降级为本地知识库检索,保证离线演示可用
- **回答文案**:回答正文不输出「依据片段N」「根据片段」等来源标注;知识库来源以回答下方标签展示,可点开查看原文
- **多会话**:支持新建、切换、删除会话,标题取首条提问前 30 字,删除会话级联删除消息,用户之间完全隔离
- **流式输出**:基于 SSE 依次推送来源、增量内容、完成与错误事件;支持「停止生成」,客户端断开或超时自动取消上游请求
- **个人数据问答**:可回答当前用户的团队、项目、任务、申请、邀请、成果、测评、通知与志愿等问题,个人问题不附带知识库来源
- **回答操作**:Markdown 渲染、来源片段原文查看、有帮助/不准确反馈、复制、重新生成、单条删除
- **知识库管理**:支持手工录入、上传 `.md` / `.txt` / `.pdf` / `.docx`、一键同步竞赛与已通过成果;文档增删改自动重建分块,支持全量重建索引
- **自动同步**:默认每日 03:30 同步竞赛与成果,可在管理后台开关、修改 Cron;启动时补跑超过 20 小时的同步任务
- **分块与检索可配**:分块大小、重叠、检索关键词阈值、混合检索阈值、单文档片段上限均可在「AI 配置」在线调整
- **混合检索**:启用向量模型时按 `0.7 × 余弦相似度 + 0.3 × 关键词重合度` 评分;无向量时使用中文二元组关键词匹配;分块快照缓存 10 分钟
- **文档解析边界**:空文件、空白文本、扫描件、加密 PDF、伪装扩展名、超长正文均给出明确提示;文本自动处理 UTF-8、BOM 与空字符
- **调用限流**:按用户设置每分钟与每日提问上限,采用数据库双窗口计数,多实例共享,超限返回 429
- **AI 配置安全**:API Key 采用 AES-256/GCM 加密存储,页面上脱敏展示;密钥优先读取 `AI_CONFIG_SECRET`
- **质量看板**:统计回答总数、已评价数、好评/点踩数与好评率,展示最近 20 条点踩回答及来源原文
- **用量统计**:记录每条回答的耗时、Token 估算与调用状态,展示概览、近 30 天趋势、来源分布与活跃用户排行

- **会话智能摘要**:聊天窗口内一键生成当前会话摘要、关键词与下一步回复建议,点击建议可直接填入输入框;
  已配置大模型时由模型生成(与 AI 助手共用接口地址、密钥与限流),未配置或调用失败时退回本地规则(发言统计 + 高频词 + 建议),离线演示同样可用;仅会话参与方可获取,非参与方与未登录请求均被拒绝

- **互动发起权限**:视频面试、语音通话、屏幕共享与预约面试只能由团队负责人与指导教师发起;招募会话按「该会话里你是不是负责人」判定,候选人只能先文字沟通。发起入口在无权限时整体隐藏,改为一行提示;服务端 `POST /chat-interactions/capability` 与发起接口共用同一套判定,越权发起返回 403。接受、拒绝、取消与文字消息不受限制

### 管理后台与平台治理
- 数据概览:用户/团队/项目/招募/申请/成果/反馈/举报等 10 项指标
- **数据看板**:8 项核心指标 + 近 30 天申请趋势、团队/项目/成果/任务状态分布、竞赛团队 TOP8,以及教师指导工作量
- **规则配置**:测评门槛、综合分权重、同时在队上限、申请冷却、审核超时、候补有效期与排序等规则通过 `system_config` 在线调整,保存即生效
- **知识库管理**:文档/片段/平台同步统计,文档筛选、增删改、上传、重新索引、同步平台数据与自动同步状态
- **AI 配置**:启用开关、接口地址、API Key(加密脱敏)、对话模型、向量模型与检索片段数
- **AI 质量**:回答总数、已评价数、好评/点踩数、好评率与最近点踩回答明细
- **AI 用量**:提问/回答量、大模型成功率、平均耗时、Token 估算、近 30 天趋势、来源分布与活跃用户排行
- **审计日志**:记录设/取消副队长、队长转让、成员移除/退出、审核申请、修改规则等关键动作,支持按动作筛选、关键词搜索与分页
- 内容举报:团队详情、项目详情、成果卡片与招募岗位卡片都有「举报」入口(团队与项目对非负责人/非创建人可见),提交后管理员在「管理后台 → 举报审核」分页查看并按状态筛选,处理结果通过站内通知告知举报人
- 审核动作:标记「举报成立(下架)」或「举报不成立」,记录处理人与处理说明
- 技能标签库 CRUD:新增/编辑/删除标签,删除前校验是否仍被用户引用
- 竞赛管理 CRUD:新增/编辑/删除竞赛,维护赛季、类别、报名起止时间与团队人数上限,支持上架/下架
- 统计报表:按「平台概览 / 学院分布 / 热门标签」三个维度与「近 7 天 / 近 30 天 / 全部」三个周期汇总;「生成快照」会把当前维度与周期的全部指标(用户/学生/教师、团队、项目、成果、待审核成果、在架竞赛、学院分布、热门标签、竞赛与团队状态分布)序列化为 JSON 落库 `platform_report`,右侧快照历史可点击载回当时数据或删除
- 成果中心只读:管理员可查看全部成果及审核状态,不能上传、审核或删除,也不显示「申请与邀请」入口与「我上传的」筛选
- 管理员定位:平台治理与数据看板,不参与创建团队/项目,团队广场与项目中心仅保留浏览权限

### WebSocket 实时通知
- 服务端:`/ws/notification` 端点,握手阶段校验 JWT(查询参数或 Authorization 头)
- 推送:用户维度定向推送,通知落库后立即通过 socket 下发
- 客户端:Pinia store 维护连接状态,指数退避重连(最多 5 次),顶栏实时状态灯
- 顶栏通知气泡面板实时插入新通知并弹出轻提示
- 业务通知覆盖:申请结果、邀请、候补递补、竞赛截止失效、招募遇冷、项目风险预警、周报流转等

### CodeArts 部署流水线
- `.codearts.yml`:前端构建 → 后端打包 → 单元测试 → 镜像构建推送 → 服务器部署
- `Dockerfile`:三阶段构建(node 构建前端 → maven 构建后端并内嵌静态资源 → JRE 运行)
- `docker-compose.yml`:镜像编排、`/app/uploads` 卷持久化、`JWT_SECRET` 环境变量覆盖
- `GET /api/v1/health` 健康检查端点,供容器 HEALTHCHECK 与部署探针使用

## 接口约定(与设计报告 7.x 一致)

- Base URL:`/api/v1`,统一响应 `{code, message, data}`,错误码 200/400/401/403/404/409/500
- 注册登录:`POST /auth/register`、`POST /auth/login`
- 健康检查:`GET /health`
- 用户:`GET/PUT /users/me`、`PUT /users/me/profile`、`POST/GET/DELETE /users/me/tags...`
- 团队:`POST/GET /teams`、`GET/PUT/DELETE /teams/{id}`、成员管理、`/teams/my-created|my-joined`;列表支持 `keyword`、`status`、`teamType`、`competitionId`、`category` 组合筛选;角色调整 `PUT /teams/{id}/members/{memberId}/role`、队长转让 `/teams/{id}/leader-transfer`、主动退出 `POST /teams/{id}/leave`
- 招募:`POST/GET /recruitments`、`GET /recruitments/recommendations`、`GET /recruitments/candidates?teamId=&recruitmentId=`、`GET/POST /recruitments/{id}/questions`、`DELETE /recruitments/{id}/questions/{questionId}`
- 能力测评:`GET /assessments/paper?recruitmentId=`、`POST /assessments/{id}/submit`、`GET /assessments/my`、`GET /assessments/{id}`(本人答题详情)
- 申请/邀请:`POST /applications`(需先完成该岗位测评,否则 409)、`DELETE /applications/{id}`(待审核/候补均可取消)、`GET /recruitments/{id}/eligibility`、`PUT /applications/{id}/review`、`POST /invitations`、`POST /invitations/batch`、`PUT /invitations/{id}/response`、`POST /teams/{teamId}/teacher-invitations`(邀请教师担任指导教师,教师确认后绑定)
- 招募诊断与稳定匹配:`GET /teams/{id}/recruitment-diagnostics`、`GET /teams/{id}/stable-match`、`POST/GET /match/preferences`
- 项目:`POST /projects`、`/projects/{id}/milestones`、`/projects/{id}/tasks`、`/tasks/{id}/assign|complete`、`GET /tasks/mine?status=`(我的待办)、`GET /projects/{id}/risk`(风险)、项目周报 `/projects/{projectId}/weekly-reports`(查询/成员提交/队长汇总)
- 竞赛:`GET /competitions`、`GET /competitions/{id}`、`POST/PUT/DELETE /competitions/{id}`(写操作仅管理员)
- 技能标签:`GET /skills`、`POST/PUT/DELETE /skills/{id}`(写操作仅管理员)
- 教师反馈:`POST/GET /projects/{id}/feedbacks`、`GET /feedbacks/mine`
- 成果:`POST/GET /achievements`、`POST /achievements/{id}/file`、`GET /achievements/{id}/download`、`PUT /achievements/{id}/review`、`DELETE /achievements/{id}`;教师上传 `category=TEMPLATE` 为示例模板,管理员上传/审核/删除返回 403;支持关联竞赛/里程碑、获奖信息与贡献人
- 统计报表:`GET /admin/statistics?dimension=&period=`、`POST /admin/statistics/snapshot?dimension=&period=`、`GET /admin/statistics/snapshots?limit=`、`DELETE /admin/statistics/snapshots/{id}`
- 举报:`POST /reports`、`GET /reports/mine`、`GET /admin/reports`、`PUT /admin/reports/{id}`、`GET /admin/overview`
- 通知:`GET /notifications?unreadOnly=`、`GET /notifications/unread-count`、`PUT /notifications/{id}/read`、`PUT /notifications/read-all`
- WebSocket:`GET /ws/notification?token=<JWT>`、`GET /ws/chat?token=<JWT>`(聊天消息、互动应答、通话信令 CALL_SIGNAL)
- 会话摘要:`GET /chat-insight?kind=DIRECT|RECRUITMENT&chatId=`
- 互动权限:`GET /chat-interactions/capability?kind=DIRECT|RECRUITMENT&chatId=`(返回 `canInitiate` 与受限提示,仅会话参与方可查)
- AI 助手:`POST /ai/chat`、`POST /ai/chat/stream`(SSE)、`GET/DELETE /ai/messages`、`GET /ai/sessions`、`DELETE /ai/sessions/{id}`、`GET /ai/sources/{chunkId}`、`PUT /ai/messages/{id}/feedback`、`DELETE /ai/messages/{id}`
- 知识库:`GET/POST /knowledge/documents`、`GET/PUT/DELETE /knowledge/documents/{id}`、`POST /knowledge/documents/{id}/reindex`、`POST /knowledge/reindex-all`、`POST /knowledge/upload`、`POST /knowledge/sync`、`GET /knowledge/stats`
- 平台治理:`GET /admin/dashboard`、`GET /admin/configs`、`PUT /admin/configs/{key}`、`GET/PUT /admin/ai-config`、`GET /admin/ai-quality`、`GET /admin/ai-usage`、`GET /admin/operation-logs`

## 质量验证

- **单元测试**:`mvnw.cmd test` — 7 个测试类、29 个用例(标签匹配、熟练度加权、竞赛规则、注册登录、申请-审核闭环、权限校验、招募会话流程等)
- **API 冒烟测试**:后端启动后执行 `node backend/smoke-test.mjs` — 33 项断言全部通过(完整业务闭环,可重复执行;自动选用报名期内的竞赛与一次性申请人,并对拒绝后 24 小时冷却做断言)
- **二代功能验证**:执行 `node backend/verify-iteration2.mjs` — 40 项断言全部通过(竞赛/标签 CRUD、教师反馈、成果上传下载、举报审核、通知未读筛选、角色越权)
- **实时推送验证**:执行 `node backend/verify-websocket.mjs` — 8 项断言全部通过(握手、推送内容、无 token 拒绝)
- **音视频信令验证**:执行 `node backend/verify-call-signal.mjs` — 32 项断言全部通过(信令转发、越权拦截、非法帧容错、互动接受后推送、会话摘要权限与降级)
- **匹配推荐与候选人沟通验证**:执行 `node backend/verify-new-features.mjs` — 36 项断言全部通过(技能熟练度加权、匹配原因四维拆解、权重可配置、候选人会话收发与权限)
- **私聊与联系人权限验证**:执行 `node backend/verify-direct-chat.mjs` — 64 项断言全部通过(会话按用户对唯一复用、越权开聊被拒、联系人范围、教师候选发现)
- **浏览器实测(通话与摘要)**:执行 `python frontend/verify-ui-call.py` — 34 项断言全部通过(假摄像头/麦克风验证视频通话开摄像头、语音通话仅麦克风与挂断、共享屏幕、拒绝与挂断、预约面试接受后不立即接通、智能摘要展示)
- **浏览器实测(预约时间与窗口布局)**:执行 `python frontend/verify-ui-call-interview.py` — 23 项断言全部通过(语音通话不出现摄像头与共享屏幕、视频通话保留四个按钮、已接受预约不自动接通、未到时间「进入面试」禁用、到点可进入、悬浮窗拖动与缩放并记忆位置、招募大厅操作区不再混排举报)
- **互动权限与举报链路验证**:执行 `node backend/verify-permission-report.mjs` — 39 项断言全部通过(负责人/教师可发起、普通学生与候选人四类互动均被拒、文字沟通不受限、能力查询越权与未登录拦截、举报提交与管理员处理闭环)
- **浏览器实测(权限与举报)**:执行 `python frontend/verify-ui-report.py` — 17 项断言全部通过(团队/项目/成果/招募四处举报入口与提交动效、普通学生仅见「由负责人发起」提示且无互动按钮、负责人见四个互动按钮、控制台无错误)
- **管理员权限与账号管理验证**:执行 `node backend/verify-permission-report.mjs` 与 `python frontend/verify-ui-admin.py` — 39 项与 14 项断言全部通过(学生举报后管理员收到「有新的举报待处理」站内待办、管理员通讯录覆盖全部账号含已解散团队成员、管理员私聊不出现视频/语音/共享屏幕/预约面试且提示由文字沟通、账号管理列表按关键词与角色筛选、角色调整与重置密码生效并写入审计日志)
- **前端构建**:`npm run build` 构建通过,vendor 依赖分包
- **全量接口回归**:223 项断言全部通过(认证、资料/技能、团队、招募/申请、邀请过期、教师绑定、项目/里程碑/任务认领与逾期、成果审核、教师反馈、竞赛上下架、统计报表、举报处理、通知)
- **浏览器实测**:学生、教师、管理员三类角色逐页验证;重点覆盖竞赛报名窗口内外的「去组队」可用性、教师/管理员无法申请或邀请入队、管理员不显示教师工作台且无创建团队/项目入口、管理员在成果中心为只读(无上传按钮与通过/驳回/删除,仅显示「仅查看」)、管理员侧边栏无「申请与邀请」入口且成果筛选无「我上传的」,控制台无 Vue warn 与运行时错误
- **可见范围与测评回看**:学生列表仅返回本人相关数据(student006 / student012 项目分别为 2 个且不完全重合、成果 5 vs 4 条),教师 teacher01 项目 3 个 / 成果 8 条,管理员项目 8 个;`GET /assessments/{id}` 本人可看题目、选择、正确答案与解析,他人访问 403、记录不存在 404;浏览器实测「查看详情」弹窗正常展示
- **定向组队与测评前置**:浏览器实测「去组队」跳转后仅显示该竞赛 1 个团队并展示范围提示,清除后恢复全部 7 个;竞赛类别筛选「创新创业」命中 1 个;接口实测未测评学生申请返回 409「请先完成该岗位的能力测评后再提交申请」,完成测评后申请成功并正常计算综合分

### UI 自动化回归

前端已加入 Playwright 与 axe-core 回归测试，覆盖登录页、管理员概览、团队列表，以及桌面端和移动端布局。测试会自动启动 H2 后端与 Vite，无需连接本机 MySQL。

```powershell
cd frontend
npm install
npm run test:e2e       # 完整 UI、视觉、移动端与可访问性回归
npm run test:a11y      # 仅运行可访问性检查
npm run test:e2e:update # 确认设计调整后更新截图基线
```

测试默认调用系统 Chrome；视觉基线位于 `frontend/tests/e2e/*-snapshots`。

### UI 视觉与交互规范

- 主题采用低饱和“雾森林＋暖象牙＋哑光金”，鼠尾草绿与暖灰用于区分信息层级。
- 按钮、导航、卡片、输入框和通知提供悬停、按压、键盘焦点与状态反馈，动效控制在 150–260ms。
- 页面结构、业务入口与信息密度不变；所有非必要动效均响应 `prefers-reduced-motion` 系统设置。
- 修改视觉令牌时优先调整 `frontend/src/App.vue`，避免在页面中增加零散色值。
