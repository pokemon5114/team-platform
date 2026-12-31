import { defineStore } from 'pinia'
import { ref, shallowRef } from 'vue'
import { useChatStore } from './chat'

/** 公共 STUN 服务器:局域网内通常可直接连通,跨网段时由 STUN 协助打洞 */
const RTC_CONFIG = {
  iceServers: [
    { urls: 'stun:stun.l.google.com:19302' },
    { urls: 'stun:stun1.l.google.com:19302' },
    { urls: 'stun:stun.miwifi.com:3478' },
  ],
}

const TYPE_TO_KIND = {
  VIDEO: 'VIDEO',
  VOICE: 'VOICE',
  SCREEN: 'SCREEN',
  INTERVIEW: 'VIDEO',
}

/**
 * 音视频通话 store。
 *
 * <p>负责真正打开摄像头 / 麦克风 / 屏幕:点击「视频面试」「语音通话」「共享屏幕」时
 * 立即采集本地媒体并进入等待接通状态;对方接受互动请求后,双方各自建立
 * RTCPeerConnection,通过聊天通道(/ws/chat)的 CALL_SIGNAL 帧交换 offer / answer / ICE。
 *
 * <p>接受方负责发起 offer,发起方只负责应答,避免双方同时协商产生冲突。
 * 若浏览器拒绝授权或设备不可用,界面会给出明确提示而不是静默失败。
 */
export const useCallStore = defineStore('callRoom', () => {
  const visible = ref(false)
  const phase = ref('idle') // waiting / connecting / active / ended
  const kind = ref('VIDEO')
  const chatId = ref(null)
  const chatKind = ref('DIRECT')
  const peerId = ref(null)
  const peerName = ref('')
  const interactionId = ref(null)
  const isOfferer = ref(false)
  const muted = ref(false)
  const cameraOff = ref(false)
  const sharing = ref(false)
  const error = ref('')
  const statusText = ref('')
  const elapsed = ref(0)
  const localStream = shallowRef(null)
  const remoteStream = shallowRef(null)

  let pc = null
  let callId = ''
  let pendingCandidates = []
  let timer = null
  let screenTrack = null
  let bound = false

  const chat = () => useChatStore()

  const kindLabel = () => ({ VIDEO: '视频通话', VOICE: '语音通话', SCREEN: '屏幕共享' }[kind.value] || '通话')

  const startTimer = () => {
    stopTimer()
    timer = setInterval(() => { elapsed.value += 1 }, 1000)
  }

  const stopTimer = () => {
    if (timer) {
      clearInterval(timer)
      timer = null
    }
  }

  const timeoutText = () => {
    const m = String(Math.floor(elapsed.value / 60)).padStart(2, '0')
    const s = String(elapsed.value % 60).padStart(2, '0')
    return `${m}:${s}`
  }

  /** 与聊天通道绑定,接收 CALL_SIGNAL 与互动应答事件 */
  function bind () {
    if (bound) return
    bound = true
    chat().registerCallSignal(handleSignal)
    chat().registerCallResponded(handleResponded)
  }

  function sendSignal (signalType, payload) {
    chat().sendFrame({
      event: 'CALL_SIGNAL',
      data: {
        callId,
        chatKind: chatKind.value,
        chatId: chatId.value,
        signalType,
        payload,
        fromName: chat().selfName || '',
      },
    })
  }

  async function openLocalMedia (type) {
    if (!navigator.mediaDevices) {
      error.value = '当前浏览器不支持音视频采集,请使用 Chrome / Edge 打开'
      return false
    }
    try {
      if (type === 'SCREEN') {
        const display = await navigator.mediaDevices.getDisplayMedia({ video: true, audio: false })
        localStream.value = display
        sharing.value = true
        // 用户点浏览器自带的「停止共享」时同步结束共享
        display.getVideoTracks().forEach(track => {
          track.onended = () => stopScreenShare()
        })
        return true
      }
      const stream = await navigator.mediaDevices.getUserMedia({
        audio: true,
        video: type === 'VIDEO' ? { width: { ideal: 1280 }, height: { ideal: 720 } } : false,
      })
      localStream.value = stream
      muted.value = false
      cameraOff.value = type !== 'VIDEO'
      return true
    } catch (e) {
      // 摄像头被占用或未授权时,视频通话降级为仅语音,尽量让通话能继续
      if (type === 'VIDEO') {
        try {
          const audioOnly = await navigator.mediaDevices.getUserMedia({ audio: true, video: false })
          localStream.value = audioOnly
          cameraOff.value = true
          error.value = '未能打开摄像头,已降级为语音通话'
          return true
        } catch { /* 继续按失败处理 */ }
      }
      error.value = permissionHint(e, type)
      return false
    }
  }

  function permissionHint (e, type) {
    const name = e && e.name ? e.name : ''
    if (name === 'NotAllowedError') {
      return type === 'SCREEN' ? '已取消屏幕共享' : '浏览器拒绝了摄像头 / 麦克风权限,请在地址栏允许后重试'
    }
    if (name === 'NotFoundError') {
      return type === 'SCREEN' ? '没有可共享的屏幕' : '未检测到摄像头或麦克风设备'
    }
    if (name === 'NotReadableError') {
      return '设备正被其他程序占用,请关闭占用后重试'
    }
    return '无法启动媒体设备:' + (e && e.message ? e.message : '未知错误')
  }

  /** 准备通话:采集本地媒体,进入等待接通 */
  async function prepare (opts) {
    if (visible.value && phase.value !== 'ended') return
    resetConnection()
    kind.value = TYPE_TO_KIND[opts.kind] || opts.kind || 'VIDEO'
    chatId.value = opts.chatId
    chatKind.value = opts.chatKind || 'DIRECT'
    peerId.value = opts.peerId
    peerName.value = opts.peerName || '对方'
    interactionId.value = opts.interactionId || null
    isOfferer.value = !!opts.isOfferer
    callId = opts.callId || `call-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`
    visible.value = true
    phase.value = 'waiting'
    elapsed.value = 0
    error.value = ''
    statusText.value = isOfferer.value ? '正在接通…' : `已打开${kind.value === 'VOICE' ? '麦克风' : '摄像头'},等待对方接听…`

    const ok = await openLocalMedia(kind.value)
    if (!ok && !localStream.value) {
      statusText.value = error.value
      return false
    }
    return true
  }

  /** 接听方同意后发起协商,开始交换 offer / answer */
  async function negotiate () {
    if (!visible.value || phase.value === 'ended') return
    isOfferer.value = true
    await startNegotiation()
  }

  function syncTracks () {
    const conn = ensurePc()
    const stream = localStream.value
    if (!stream) return
    const existing = conn.getSenders().map(s => s.track).filter(Boolean)
    stream.getTracks().forEach(track => {
      const same = existing.find(t => t.kind === track.kind)
      if (same) {
        const sender = conn.getSenders().find(s => s.track === same)
        sender.replaceTrack(track).catch(() => {})
      } else {
        conn.addTrack(track, stream)
      }
    })
  }

  function ensurePc () {
    if (pc) return pc
    pc = new RTCPeerConnection(RTC_CONFIG)
    remoteStream.value = new MediaStream()
    pc.ontrack = event => {
      const incoming = event.streams && event.streams[0]
      if (incoming) {
        incoming.getTracks().forEach(track => {
          if (!remoteStream.value.getTracks().some(t => t.id === track.id)) {
            remoteStream.value.addTrack(track)
          }
        })
      }
      // 重新赋值触发视图刷新
      remoteStream.value = remoteStream.value
      if (phase.value !== 'active') {
        phase.value = 'active'
        startTimer()
      }
    }
    pc.onicecandidate = event => {
      if (event.candidate && chatId.value != null) {
        sendSignal('ice', event.candidate.toJSON())
      }
    }
    pc.onconnectionstatechange = () => {
      if (!pc) return
      const state = pc.connectionState
      if (state === 'connected') {
        phase.value = 'active'
        startTimer()
        statusText.value = '通话中'
      } else if (state === 'failed') {
        statusText.value = '网络连接失败,已结束通话'
        finish('网络连接失败')
      } else if (state === 'disconnected') {
        statusText.value = '网络不稳定,正在重连…'
      }
    }
    return pc
  }

  async function startNegotiation () {
    const conn = ensurePc()
    syncTracks()
    const offer = await conn.createOffer()
    await conn.setLocalDescription(offer)
    sendSignal('offer', { type: conn.localDescription.type, sdp: conn.localDescription.sdp })
  }

  async function handleSignal (data) {
    if (!data) return
    const type = data.signalType
    if (type === 'hangup' || type === 'cancel') {
      if (String(data.chatId) === String(chatId.value)) {
        finish(type === 'cancel' ? '对方已取消' : '对方已挂断')
      }
      return
    }
    if (type === 'offer') {
      const incomingKind = detectKind(data)
      if (!visible.value || phase.value === 'ended' || String(data.chatId) !== String(chatId.value)) {
        // 对方先发起:自动打开本地媒体并接入
        await prepare({
          kind: incomingKind,
          chatId: data.chatId,
          chatKind: data.chatKind,
          peerId: data.fromUserId,
          peerName: data.fromName || '对方',
          isOfferer: false,
          callId: data.callId,
        })
      }
      await acceptOffer(data)
      return
    }
    if (type === 'answer') {
      const conn = ensurePc()
      try {
        await conn.setRemoteDescription(new RTCSessionDescription(data.payload))
        phase.value = 'connecting'
        statusText.value = '正在建立连接…'
        await flushCandidates()
      } catch (e) {
        statusText.value = '接通失败:' + (e.message || '协商异常')
      }
      return
    }
    if (type === 'ice') {
      const candidate = data.payload
      if (!candidate) return
      const conn = ensurePc()
      if (conn.remoteDescription) {
        try { await conn.addIceCandidate(new RTCIceCandidate(candidate)) } catch { /* 忽略过期候选 */ }
      } else {
        pendingCandidates.push(candidate)
      }
    }
  }

  async function acceptOffer (data) {
    const conn = ensurePc()
    syncTracks()
    try {
      await conn.setRemoteDescription(new RTCSessionDescription(data.payload))
      const answer = await conn.createAnswer()
      await conn.setLocalDescription(answer)
      sendSignal('answer', { type: conn.localDescription.type, sdp: conn.localDescription.sdp })
      phase.value = 'connecting'
      statusText.value = '正在建立连接…'
      await flushCandidates()
    } catch (e) {
      statusText.value = '接听失败:' + (e.message || '协商异常')
    }
  }

  async function flushCandidates () {
    const conn = ensurePc()
    const list = pendingCandidates
    pendingCandidates = []
    for (const c of list) {
      try { await conn.addIceCandidate(new RTCIceCandidate(c)) } catch { /* 忽略 */ }
    }
  }

  function detectKind (data) {
    const sdp = data && data.payload && data.payload.sdp ? data.payload.sdp : ''
    return sdp.includes('m=video') ? 'VIDEO' : 'VOICE'
  }

  /** 对方接受互动请求:发起方在这里进入通话 */
  function handleResponded (view) {
    if (!view || String(view.chatId) !== String(chatId.value)) return
    // 预约面试只是约定了时间,接受后不立刻通话,等到了约定时间再进入
    if (view.type === 'INTERVIEW') {
      if (view.status === 'REJECTED' || view.status === 'CANCELLED') {
        finish(view.status === 'REJECTED' ? '对方已拒绝预约' : '预约已取消')
      }
      return
    }
    if (view.status === 'ACCEPTED') {
      if (!visible.value || phase.value === 'ended') {
        prepare({
          kind: TYPE_TO_KIND[view.type] || 'VIDEO',
          chatId: view.chatId,
          chatKind: view.chatKind,
          peerId: view.peerId,
          peerName: view.peerName,
          isOfferer: false,
        })
      } else if (phase.value === 'waiting') {
        statusText.value = '对方已接受,正在建立连接…'
      }
    } else if (view.status === 'REJECTED' || view.status === 'CANCELLED') {
      finish(view.status === 'REJECTED' ? '对方已拒绝' : '对方已取消')
    }
  }

  function toggleMute () {
    const track = localStream.value && localStream.value.getAudioTracks()[0]
    if (!track) return
    track.enabled = !track.enabled
    muted.value = !track.enabled
    statusText.value = muted.value ? '麦克风已静音' : '麦克风已开启'
  }

  async function toggleCamera () {
    // 语音通话不提供摄像头开关,摄像头只属于视频通话
    if (kind.value === 'VOICE') return
    const track = localStream.value && localStream.value.getVideoTracks()[0]
    if (!track) return
    track.enabled = !track.enabled
    cameraOff.value = !track.enabled
    statusText.value = cameraOff.value ? '摄像头已关闭' : '摄像头已开启'
  }

  /** 通话中切换为共享屏幕:用屏幕轨道替换视频轨道,不重建连接 */
  async function toggleScreenShare () {
    // 共享屏幕建立在视频通话之上,语音通话不提供
    if (kind.value === 'VOICE') return
    if (sharing.value) {
      stopScreenShare()
      return
    }
    try {
      const display = await navigator.mediaDevices.getDisplayMedia({ video: true, audio: false })
      screenTrack = display.getVideoTracks()[0]
      if (!screenTrack) return
      screenTrack.onended = () => stopScreenShare()
      if (pc) {
        const sender = pc.getSenders().find(s => s.track && s.track.kind === 'video')
        if (sender) await sender.replaceTrack(screenTrack)
        else pc.addTrack(screenTrack, display)
      }
      const base = localStream.value || new MediaStream()
      if (!base.getVideoTracks().some(t => t.id === screenTrack.id)) {
        base.addTrack(screenTrack)
      }
      localStream.value = new MediaStream([screenTrack, ...base.getAudioTracks()])
      sharing.value = true
      kind.value = 'SCREEN'
      cameraOff.value = false
      statusText.value = '正在共享屏幕'
    } catch (e) {
      statusText.value = permissionHint(e, 'SCREEN')
    }
  }

  function stopScreenShare () {
    if (screenTrack) {
      try { screenTrack.stop() } catch { /* 已停止 */ }
    }
    const audio = localStream.value && localStream.value.getAudioTracks()[0]
    if (pc && audio) {
      const sender = pc.getSenders().find(s => s.track === screenTrack || (s.track && s.track.kind === 'video'))
      if (sender) sender.replaceTrack(null).catch(() => {})
    }
    sharing.value = false
    screenTrack = null
    statusText.value = '已停止共享屏幕'
  }

  /** 到了约定时间后进入预约面试:与普通视频通话一致,由点击方发起协商 */
  async function joinInterview (opts) {
    const ready = await prepare({
      kind: 'VIDEO',
      chatId: opts.chatId,
      chatKind: opts.chatKind,
      peerId: opts.peerId,
      peerName: opts.peerName,
      interactionId: opts.interactionId,
      isOfferer: true,
    })
    if (ready !== false) {
      await negotiate()
    }
    return ready
  }

  function hangup () {
    sendSignal('hangup', null)
    finish('通话已结束')
  }

  function finish (reason) {
    if (!visible.value) return
    statusText.value = reason || '通话已结束'
    phase.value = 'ended'
    stopTimer()
    stopTracks()
    if (pc) {
      try { pc.close() } catch { /* 已关闭 */ }
      pc = null
    }
    pendingCandidates = []
    setTimeout(() => {
      if (phase.value === 'ended') {
        visible.value = false
        phase.value = 'idle'
        localStream.value = null
        remoteStream.value = null
        error.value = ''
        statusText.value = ''
      }
    }, 1400)
  }

  function stopTracks () {
    [localStream.value, remoteStream.value].forEach(stream => {
      if (!stream) return
      stream.getTracks().forEach(track => {
        try { track.stop() } catch { /* 已停止 */ }
      })
    })
  }

  function resetConnection () {
    stopTimer()
    if (pc) {
      try { pc.close() } catch { /* 已关闭 */ }
      pc = null
    }
    stopTracks()
    pendingCandidates = []
    localStream.value = null
    remoteStream.value = null
    sharing.value = false
    muted.value = false
    cameraOff.value = false
    screenTrack = null
  }

  return {
    visible, phase, kind, chatId, chatKind, peerId, peerName, interactionId, isOfferer,
    muted, cameraOff, sharing, error, statusText, elapsed, localStream, remoteStream,
    bind, prepare, negotiate, handleSignal, joinInterview, toggleMute, toggleCamera, toggleScreenShare,
    hangup, finish,
    kindLabel, timeoutText,
  }
})
