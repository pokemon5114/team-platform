<template>
  <div class="ai-page">
    <PageHeader title="AI 助手" subtitle="基于平台知识库的智能问答，大模型不可用时自动切换本地检索" icon="MagicStick">
      <template #actions>
        <el-tag :type="modeType" effect="plain" size="small">{{ modeLabel }}</el-tag>
        <el-button plain :disabled="!messages.length" @click="clearHistory">清空历史</el-button>
      </template>
    </PageHeader>

    <div class="ai-layout">
      <section class="chat-card page-card">
        <div class="chat-head">
          <span class="ai-mark">AI</span>
          <div class="chat-title">
            <b>平台智能助手</b>
            <span>回答会标注知识库来源，便于核对</span>
          </div>
        </div>

        <div ref="scrollRef" class="chat-body">
          <div v-if="!messages.length" class="welcome">
            <div class="welcome-mark">AI</div>
            <h3>你好，我是平台智能助手</h3>
            <p>我可以回答组队、申请、测评、项目协作与成果登记等平台规则问题。</p>
            <div class="welcome-chips">
              <button v-for="q in recommendations" :key="q" class="recommend" @click="send(q)">{{ q }}</button>
            </div>
          </div>

          <div v-for="(m, i) in messages" :key="m.id || i" class="msg" :class="m.role === 'USER' ? 'user' : 'assistant'">
            <span v-if="m.role !== 'USER'" class="msg-avatar">AI</span>
            <div class="msg-main">
              <div v-if="m.role === 'USER'" class="bubble">{{ m.content }}</div>
              <div v-else class="bubble markdown" :class="{ 'is-streaming': m.streaming }"
                v-html="renderMarkdown(m.content || (m.streaming ? '正在生成回答…' : ''))" />
              <div v-if="m.role !== 'USER'" class="msg-meta">
                <el-tag v-if="!m.streaming && !m.stopped" size="small" :type="m.mode === 'LLM' ? 'success' : 'info'" effect="plain">
                  {{ m.mode === 'LLM' ? '大模型生成' : '本地检索' }}
                </el-tag>
                <el-tag v-else-if="m.stopped" size="small" type="warning" effect="plain">已停止生成</el-tag>
                <span v-else class="meta-label">正在生成…</span>
                <template v-if="m.sources && m.sources.length">
                  <span class="meta-label">来源</span>
                  <el-tooltip v-for="s in m.sources" :key="s.documentId + '-' + s.seqNo" placement="top" :show-after="200">
                    <template #content>
                      <div class="tooltip-content">{{ s.snippet }}<span v-if="s.chunkId != null" class="tooltip-tip">点击标签查看原文</span></div>
                    </template>
                    <button class="source-chip" :class="{ clickable: s.chunkId != null }" @click="openSource(s)">
                      《{{ s.title }}》{{ s.seqNo != null ? ' · 片段 ' + (s.seqNo + 1) : '' }}
                    </button>
                  </el-tooltip>
                </template>
                <span v-else class="meta-label">未引用知识片段</span>
                <span v-if="!m.streaming && !m.stopped" class="feedback-group">
                  <el-button link size="small" class="feedback-btn" :class="{ active: m.feedback === 1 }"
                    @click="sendFeedback(m, 1)">
                    <el-icon><CaretTop /></el-icon>有帮助
                  </el-button>
                  <el-button link size="small" class="feedback-btn" :class="{ active: m.feedback === -1 }"
                    @click="sendFeedback(m, -1)">
                    <el-icon><CaretBottom /></el-icon>不准确
                  </el-button>
                </span>
              </div>
              <div v-if="m.role !== 'USER' && !m.streaming" class="msg-actions">
                <el-button link size="small" @click="copyMessage(m)">复制</el-button>
                <el-button v-if="!sending" link size="small" @click="regenerate(m)">重新生成</el-button>
                <el-button v-if="!sending" link size="small" @click="deleteMessage(m)">删除</el-button>
              </div>
              <div v-else-if="m.role === 'USER' && !sending" class="msg-actions user-actions">
                <el-button link size="small" @click="deleteMessage(m)">删除</el-button>
              </div>
            </div>
            <span v-if="m.role === 'USER'" class="msg-avatar user-avatar">{{ (auth.user?.realName || '我').slice(0, 1) }}</span>
          </div>
        </div>

        <div class="chat-input">
          <el-input v-model="input" type="textarea" :rows="3" resize="none" maxlength="500" show-word-limit
            placeholder="输入你的问题，例如：申请加入团队需要满足什么条件？"
            @keydown.enter.exact.prevent="send()" />
          <div class="input-actions">
            <span class="hint">Enter 发送 · Shift + Enter 换行</span>
            <div class="send-buttons">
              <el-button v-if="sending" plain @click="stopGenerate">停止生成</el-button>
              <el-button type="primary" :loading="sending" @click="send()">发送</el-button>
            </div>
          </div>
        </div>
      </section>

      <aside class="ai-side">
        <div class="side-card">
          <div class="side-card-head">
            <h4>会话</h4>
            <el-button link size="small" @click="newChat">+ 新对话</el-button>
          </div>
          <div v-if="sessions.length" class="session-list">
            <div v-for="s in sessions" :key="s.id" class="session-item"
              :class="{ active: s.id === activeSessionId }" @click="openSession(s)">
              <span class="session-title">{{ s.title }}</span>
              <el-icon class="session-del" title="删除会话" @click.stop="removeSession(s)"><Delete /></el-icon>
            </div>
          </div>
          <p v-else class="side-tip">暂无历史会话，发送第一条提问即可创建。</p>
        </div>

        <div class="side-card">
          <h4>推荐提问</h4>
          <button v-for="q in recommendations" :key="'s-' + q" class="side-question" @click="send(q)">
            <el-icon :size="14"><ArrowRight /></el-icon>
            <span>{{ q }}</span>
          </button>
        </div>
      </aside>
    </div>

    <el-dialog v-model="sourceDialog.visible" title="知识来源原文" width="640px" append-to-body>
      <div v-loading="sourceDialog.loading" class="source-dialog">
        <div class="source-dialog-head">
          <b>《{{ sourceDialog.title }}》</b>
          <span v-if="sourceDialog.seqNo != null">
            片段 {{ sourceDialog.seqNo + 1 }}<template v-if="sourceDialog.chunkCount"> / 共 {{ sourceDialog.chunkCount }} 段</template>
          </span>
        </div>
        <pre class="source-dialog-body">{{ sourceDialog.content }}</pre>
      </div>
      <template #footer>
        <el-button type="primary" @click="sourceDialog.visible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, nextTick, onMounted, reactive } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowRight, CaretTop, CaretBottom, Delete } from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import { useAuthStore } from '../store/auth'
import { renderMarkdown } from '../utils/markdown'
import { aiChat, getAiMessages, clearAiMessages, deleteAiMessage, getAiSource, feedbackAiMessage,
  getAiSessions, deleteAiSession } from '../api'

const auth = useAuthStore()
const messages = ref([])
const sessions = ref([])
const activeSessionId = ref(null)
const input = ref('')
const sending = ref(false)
// 当前流式请求的中断控制器，用于「停止生成」
let activeController = null
const scrollRef = ref()
const sourceDialog = ref({ visible: false, loading: false, title: '', seqNo: null, chunkCount: 0, content: '' })

const recommendations = [
  '如何创建团队并发布招募岗位？',
  '申请加入团队需要满足什么条件？',
  '竞赛报名截止后系统会怎么处理？',
  '成果登记需要填写哪些信息？',
]

const lastAssistant = computed(() => [...messages.value].reverse().find(m => m.role !== 'USER'))
const modeLabel = computed(() => (lastAssistant.value?.mode === 'LLM' ? '当前：大模型生成' : '当前：本地检索'))
const modeType = computed(() => (lastAssistant.value?.mode === 'LLM' ? 'success' : 'info'))

const scrollToBottom = async () => {
  await nextTick()
  const el = scrollRef.value
  if (el) el.scrollTop = el.scrollHeight
}

const loadHistory = async () => {
  if (activeSessionId.value == null) {
    messages.value = []
    return
  }
  try {
    const { data } = await getAiMessages({ sessionId: activeSessionId.value, limit: 100 })
    messages.value = data || []
    scrollToBottom()
  } catch { /* 拦截器已提示 */ }
}

const loadSessions = async () => {
  try {
    const { data } = await getAiSessions()
    sessions.value = data || []
  } catch { /* 拦截器已提示 */ }
}

const openSession = async session => {
  if (sending.value || session.id === activeSessionId.value) return
  activeSessionId.value = session.id
  await loadHistory()
}

/** 新对话:清空当前视图,首个提问时由后端创建会话 */
const newChat = () => {
  if (sending.value) return
  activeSessionId.value = null
  messages.value = []
  input.value = ''
}

const removeSession = async session => {
  if (sending.value) return
  try {
    await ElMessageBox.confirm(`删除会话「${session.title}」及其全部消息？`, '删除会话', { type: 'warning' })
  } catch { return }
  try {
    await deleteAiSession(session.id)
    sessions.value = sessions.value.filter(item => item.id !== session.id)
    if (activeSessionId.value === session.id) newChat()
    ElMessage.success('会话已删除')
  } catch { /* 拦截器已提示 */ }
}

const applyStreamEvent = (event, reply) => {
  if (!event || typeof event !== 'object') return
  if (event.type === 'session') {
    activeSessionId.value = event.sessionId
  } else if (event.type === 'sources') {
    reply.sources = event.sources || []
  } else if (event.type === 'delta') {
    reply.content += event.content || ''
  } else if (event.type === 'done') {
    reply.id = event.messageId
    reply.mode = event.mode || 'LOCAL'
  } else if (event.type === 'error') {
    reply.error = event.message || 'AI 服务暂时不可用'
  }
}

/** 用户点击「停止生成」：中断流式读取，已生成内容保留 */
const stopGenerate = () => {
  if (activeController) activeController.abort()
}

const copyMessage = async m => {
  const text = m.content || ''
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
  } catch {
    // 非安全上下文（http）回退到隐藏文本框复制
    const el = document.createElement('textarea')
    el.value = text
    document.body.appendChild(el)
    el.select()
    document.execCommand('copy')
    document.body.removeChild(el)
  }
  ElMessage.success('回答已复制')
}

const deleteMessage = async m => {
  try {
    await ElMessageBox.confirm('删除这条消息？删除后不可恢复。', '删除消息', { type: 'warning' })
  } catch {
    return
  }
  if (typeof m.id === 'number') {
    try {
      await deleteAiMessage(m.id)
    } catch {
      return
    }
  }
  messages.value = messages.value.filter(item => item !== m)
}

/** 重新生成:先删除当前回答与其提问,再重新发起,避免历史中重复提问 */
const regenerate = async m => {
  if (sending.value) return
  const index = messages.value.indexOf(m)
  if (index < 0) return
  let qi = index - 1
  while (qi >= 0 && messages.value[qi].role !== 'USER') qi--
  if (qi < 0) return
  const questionMsg = messages.value[qi]
  const question = questionMsg.content
  if (typeof m.id === 'number') {
    try {
      await deleteAiMessage(m.id)
    } catch {
      return
    }
  }
  if (typeof questionMsg.id === 'number') {
    try {
      await deleteAiMessage(questionMsg.id)
    } catch { /* 提问删除失败不阻止重新生成 */ }
  }
  messages.value = messages.value.filter(item => item !== m && item !== questionMsg)
  await ask(question)
}

const send = async preset => {
  const question = String(preset ?? input.value).trim()
  if (!question || sending.value) return
  input.value = ''
  await ask(question)
}

const ask = async question => {
  if (!question || sending.value) return
  messages.value.push({ id: 'local-' + Date.now(), role: 'USER', content: question })
  sending.value = true
  const reply = reactive({
    id: 'streaming-' + Date.now(), role: 'ASSISTANT', content: '',
    mode: 'LOCAL', feedback: 0, sources: [], streaming: true, stopped: false, error: '',
  })
  messages.value.push(reply)
  scrollToBottom()

  const controller = new AbortController()
  activeController = controller
  let streamed = false
  let aborted = false
  try {
    const token = localStorage.getItem('token')
    const response = await fetch('/api/v1/ai/chat/stream', {
      method: 'POST',
      signal: controller.signal,
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: 'Bearer ' + token } : {}),
      },
      body: JSON.stringify({ question, sessionId: activeSessionId.value }),
    })
    if (!response.ok || !response.body) throw new Error('stream unavailable')
    const reader = response.body.getReader()
    const decoder = new TextDecoder('utf-8')
    let buffer = ''
    while (true) {
      const { value, done } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })
      let index
      while ((index = buffer.indexOf('\n\n')) >= 0) {
        const block = buffer.slice(0, index)
        buffer = buffer.slice(index + 2)
        for (const line of block.split('\n')) {
          if (!line.startsWith('data:')) continue
          const raw = line.slice(5).trim()
          if (!raw) continue
          try {
            applyStreamEvent(JSON.parse(raw), reply)
          } catch { /* 忽略不完整事件 */ }
        }
      }
      scrollToBottom()
    }
    streamed = reply.content !== '' || Boolean(reply.error)
  } catch {
    aborted = controller.signal.aborted
    streamed = false
  } finally {
    if (activeController === controller) activeController = null
  }

  if (aborted) {
    reply.stopped = true
    reply.streaming = false
    sending.value = false
    scrollToBottom()
    await loadSessions()
    return
  }

  if (reply.error) {
    reply.content = reply.error
    reply.mode = 'LOCAL'
  } else if (!streamed) {
    // 流式通道不可用时回退到普通接口
    try {
      const { data } = await aiChat({ question, sessionId: activeSessionId.value })
      activeSessionId.value = data.sessionId || activeSessionId.value
      Object.assign(reply, {
        id: data.messageId,
        content: data.answer,
        mode: data.mode,
        feedback: 0,
        sources: data.sources || [],
      })
    } catch { /* 拦截器已提示 */ }
  }
  reply.streaming = false
  sending.value = false
  scrollToBottom()
  await loadSessions()
}

const openSource = async source => {
  if (source.chunkId == null) return
  sourceDialog.value = {
    visible: true, loading: true, title: source.title,
    seqNo: source.seqNo, chunkCount: 0, content: '',
  }
  try {
    const { data } = await getAiSource(source.chunkId)
    sourceDialog.value = {
      visible: true, loading: false, title: data.title,
      seqNo: data.seqNo, chunkCount: data.chunkCount, content: data.content,
    }
  } catch {
    sourceDialog.value.loading = false
  }
}

const sendFeedback = async (message, value) => {
  if (typeof message.id !== 'number') return
  const next = message.feedback === value ? 0 : value
  try {
    await feedbackAiMessage(message.id, next)
    message.feedback = next
    ElMessage.success(next === 0 ? '已取消反馈' : next === 1 ? '感谢你的反馈' : '已记录，会继续改进')
  } catch { /* 拦截器已提示 */ }
}

const clearHistory = async () => {
  try {
    await ElMessageBox.confirm('确定清空当前账号的全部 AI 对话记录吗？', '清空确认', { type: 'warning' })
  } catch { return }
  try {
    await clearAiMessages()
    messages.value = []
    sessions.value = []
    activeSessionId.value = null
    ElMessage.success('对话历史已清空')
  } catch { /* 拦截器已提示 */ }
}

const init = async () => {
  await loadSessions()
  if (sessions.value.length) {
    activeSessionId.value = sessions.value[0].id
    await loadHistory()
  }
}

onMounted(init)
</script>

<style scoped>
.ai-layout { display: grid; grid-template-columns: minmax(0, 1fr) 300px; gap: 16px; align-items: start; }

.chat-card {
  display: flex; flex-direction: column; height: calc(100vh - 190px); min-height: 520px;
  margin-bottom: 0; overflow: hidden;
}
.chat-head {
  display: flex; align-items: center; gap: 12px; padding: 14px 20px;
  border-bottom: 1px solid var(--line-soft);
  background: linear-gradient(90deg, rgba(240, 244, 240, 0.7), rgba(243, 236, 222, 0.45));
}
.ai-mark {
  width: 38px; height: 38px; border-radius: 11px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center;
  color: #fff; font-size: 13px; font-weight: 700; letter-spacing: 0.5px;
  background: linear-gradient(135deg, var(--brand-500), var(--brand-700) 65%, var(--accent));
  box-shadow: 0 6px 16px rgba(80, 111, 91, 0.28), inset 0 1px 0 rgba(255, 255, 255, 0.25);
}
.chat-title { display: flex; flex-direction: column; gap: 2px; }
.chat-title b { font-size: 14.5px; color: var(--ink); }
.chat-title span { font-size: 12px; color: var(--ink-3); }

.chat-body { flex: 1; overflow-y: auto; padding: 20px; display: flex; flex-direction: column; gap: 18px; }

.welcome { margin: auto; max-width: 560px; text-align: center; display: flex; flex-direction: column; align-items: center; gap: 10px; }
.welcome-mark {
  width: 54px; height: 54px; border-radius: 16px; display: flex; align-items: center; justify-content: center;
  color: #fff; font-weight: 700; font-size: 17px;
  background: linear-gradient(135deg, var(--brand-400), var(--brand-600) 60%, var(--accent));
  box-shadow: 0 10px 24px rgba(80, 111, 91, 0.26);
}
.welcome h3 { font-size: 17px; color: var(--ink); }
.welcome p { font-size: 13px; color: var(--ink-2); line-height: 1.8; }
.welcome-chips { display: flex; flex-wrap: wrap; gap: 8px; justify-content: center; margin-top: 6px; }
.recommend {
  border: 1px solid var(--line); background: var(--card); color: var(--ink-2);
  padding: 7px 13px; border-radius: 999px; font-size: 12.5px; cursor: pointer;
  transition: all var(--motion-fast) ease;
}
.recommend:hover { border-color: var(--brand-300); color: var(--brand-700); background: var(--brand-50); transform: translateY(-1px); }

.msg { display: flex; gap: 10px; align-items: flex-start; }
.msg.user { justify-content: flex-end; }
.msg-avatar {
  width: 32px; height: 32px; border-radius: 10px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center;
  font-size: 11.5px; font-weight: 700; color: #fff;
  background: linear-gradient(135deg, var(--brand-500), var(--brand-700));
}
.msg-avatar.user-avatar { background: linear-gradient(135deg, var(--accent), var(--accent-strong)); }
.msg-main { max-width: 78%; display: flex; flex-direction: column; gap: 7px; }
.msg.user .msg-main { align-items: flex-end; }
.bubble {
  padding: 11px 15px; border-radius: 12px; font-size: 13.5px; line-height: 1.85;
  white-space: pre-wrap; word-break: break-word;
  background: var(--card); border: 1px solid var(--line); color: var(--ink);
  box-shadow: 0 2px 8px rgba(36, 55, 45, 0.04);
}
.msg.user .bubble {
  background: linear-gradient(135deg, var(--brand-600), var(--brand-500));
  border-color: var(--brand-600); color: #fff;
  box-shadow: 0 6px 16px rgba(80, 111, 91, 0.22);
}
.bubble.markdown :deep(p) { margin: 0 0 8px; }
.bubble.markdown :deep(p:last-child) { margin-bottom: 0; }
.bubble.markdown :deep(ul),
.bubble.markdown :deep(ol) { margin: 4px 0 8px; padding-left: 20px; }
.bubble.markdown :deep(li) { margin: 2px 0; }
.bubble.markdown :deep(h4) { font-size: 13.5px; margin: 6px 0; color: var(--ink); }
.bubble.markdown :deep(strong) { color: var(--brand-700); }
.bubble.markdown :deep(code) {
  padding: 1px 5px; border-radius: 4px; font-size: 12px;
  background: var(--line-soft); color: var(--ink-2);
}
.msg-meta { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; }
.meta-label { font-size: 11.5px; color: var(--ink-3); }
.source-chip {
  font-size: 11.5px; color: var(--accent-strong); background: var(--accent-soft);
  border: 1px solid rgba(181, 154, 97, 0.28); padding: 2px 8px; border-radius: 999px;
  cursor: default; max-width: 220px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
  font-family: inherit; line-height: 1.6;
}
.source-chip.clickable { cursor: pointer; transition: all var(--motion-fast) ease; }
.source-chip.clickable:hover { background: var(--accent); color: #fff; border-color: var(--accent); }
.tooltip-content { max-width: 340px; line-height: 1.7; font-size: 12px; }
.tooltip-tip { display: block; margin-top: 4px; font-size: 11px; opacity: 0.65; }

.feedback-group {
  display: inline-flex; align-items: center; gap: 2px; margin-left: 4px;
  padding-left: 8px; border-left: 1px solid var(--line-soft);
}
.feedback-btn { color: var(--ink-3); font-size: 11.5px; }
.feedback-btn :deep(.el-icon) { margin-right: 2px; }
.feedback-btn.active { color: var(--brand-700); }

.msg-actions {
  display: flex; gap: 2px; margin-top: 2px;
  opacity: 0; transition: opacity var(--motion-fast) ease;
}
.msg:hover .msg-actions { opacity: 1; }
.msg-actions .el-button { height: auto; padding: 0 6px; font-size: 11.5px; color: var(--ink-3); }
.msg-actions .el-button:hover { color: var(--brand-700); }
.user-actions { justify-content: flex-end; }
@media (max-width: 900px) { .msg-actions { opacity: 1; } }

.source-dialog-head {
  display: flex; align-items: center; justify-content: space-between; gap: 12px;
  padding-bottom: 10px; border-bottom: 1px dashed var(--line-soft);
}
.source-dialog-head b { font-size: 14px; color: var(--ink); }
.source-dialog-head span { font-size: 12px; color: var(--ink-3); }
.source-dialog-body {
  margin: 12px 0 0; max-height: 52vh; overflow-y: auto;
  white-space: pre-wrap; word-break: break-word; font-family: inherit;
  font-size: 13px; line-height: 1.9; color: var(--ink-2);
  background: var(--line-soft); padding: 14px 16px; border-radius: 10px;
}

.bubble.markdown.is-streaming::after {
  content: '▍'; margin-left: 2px; color: var(--brand-500);
  animation: caret-blink 1s steps(2) infinite;
}
@keyframes caret-blink { 0%, 50% { opacity: 1; } 51%, 100% { opacity: 0; } }

.chat-input { padding: 14px 18px 16px; border-top: 1px solid var(--line-soft); background: rgba(255, 254, 250, 0.8); }
.input-actions { display: flex; justify-content: space-between; align-items: center; margin-top: 10px; }
.send-buttons { display: flex; gap: 8px; }
.hint { font-size: 11.5px; color: var(--ink-3); }

.ai-side { display: flex; flex-direction: column; gap: 14px; }
.side-card {
  border: 1px solid var(--line); border-radius: var(--radius-lg); background: var(--card);
  padding: 16px; box-shadow: var(--shadow-1);
}
.side-card h4 { font-size: 13.5px; color: var(--ink); margin-bottom: 10px; }
.side-card-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 6px; }
.side-card-head h4 { margin: 0; }
.session-list { display: flex; flex-direction: column; gap: 3px; max-height: 240px; overflow-y: auto; }
.session-item {
  display: flex; align-items: center; gap: 6px; padding: 7px 8px;
  border: 1px solid transparent; border-radius: 8px; cursor: pointer;
  transition: all var(--motion-fast) ease;
}
.session-item:hover { background: var(--brand-50); }
.session-item.active { background: var(--accent-soft); border-color: rgba(181, 154, 97, .3); }
.session-title {
  flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
  font-size: 12.5px; color: var(--ink-2);
}
.session-item.active .session-title { color: var(--brand-700); font-weight: 600; }
.session-del { color: var(--ink-3); opacity: 0; transition: opacity var(--motion-fast) ease; }
.session-item:hover .session-del { opacity: 1; }
.session-del:hover { color: #c45656; }
.side-question {
  width: 100%; display: flex; align-items: flex-start; gap: 7px; text-align: left;
  border: none; background: transparent; color: var(--ink-2); font-size: 12.5px; line-height: 1.6;
  padding: 8px 6px; border-radius: 8px; cursor: pointer; transition: all var(--motion-fast) ease;
}
.side-question:hover { background: var(--brand-50); color: var(--brand-700); transform: translateX(2px); }
.side-question :deep(.el-icon) { margin-top: 3px; color: var(--brand-400); flex-shrink: 0; }
.side-tip { font-size: 11.5px; color: var(--ink-3); line-height: 1.7; padding-top: 10px; border-top: 1px dashed var(--line-soft); }

@media (max-width: 1080px) {
  .ai-layout { grid-template-columns: 1fr; }
  .chat-card { height: calc(100vh - 210px); }
  .ai-side { flex-direction: row; flex-wrap: wrap; }
  .side-card { flex: 1; min-width: 260px; }
}
</style>
