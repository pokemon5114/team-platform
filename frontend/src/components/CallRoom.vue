<template>
  <teleport to="body">
    <div v-if="call.visible" class="call-mask" role="dialog" aria-label="音视频通话">
      <section class="call-room" :class="call.kind.toLowerCase()">
        <header class="call-head">
          <div class="call-who">
            <el-avatar :size="30" class="call-avatar">{{ (call.peerName || '?').slice(0, 1) }}</el-avatar>
            <div>
              <b>{{ call.peerName }}</b>
              <span class="call-kind">{{ call.kindLabel() }}</span>
            </div>
          </div>
          <span class="call-state" :class="call.phase">
            <i />{{ call.phase === 'active' ? call.timeoutText() : stateText }}
          </span>
        </header>

        <div class="call-stage">
          <!-- 远端画面 -->
          <video ref="remoteVideo" class="video-remote" autoplay playsinline
            :class="{ hidden: call.phase !== 'active' || call.kind === 'VOICE' }" />

          <!-- 远端未出画面时的占位 -->
          <div v-if="call.phase !== 'active' || call.kind === 'VOICE'" class="call-placeholder">
            <el-avatar :size="76" class="placeholder-avatar">{{ (call.peerName || '?').slice(0, 1) }}</el-avatar>
            <p class="placeholder-name">{{ call.peerName }}</p>
            <p class="placeholder-hint">{{ call.statusText }}</p>
            <div v-if="call.kind === 'VOICE' && call.phase === 'active'" class="voice-wave">
              <span v-for="n in 5" :key="n" :style="{ animationDelay: `${n * 0.12}s` }" />
            </div>
          </div>

          <!-- 本地小窗 -->
          <video v-show="call.localStream && !call.cameraOff" ref="localVideo" class="video-local" autoplay playsinline muted />

          <div v-if="call.error" class="call-error">{{ call.error }}</div>
          <div v-if="call.phase === 'ended'" class="call-ended">{{ call.statusText }}</div>
        </div>

        <footer class="call-actions">
          <button class="call-btn" :class="{ off: call.muted }" :title="call.muted ? '取消静音' : '静音'"
            @click="call.toggleMute()">
            <el-icon :size="18"><Microphone /></el-icon>
          </button>
          <!-- 语音通话只保留静音与挂断:摄像头与屏幕共享属于视频通话能力 -->
          <button v-if="call.kind !== 'VOICE'" class="call-btn" :class="{ off: call.cameraOff }"
            :title="call.cameraOff ? '打开摄像头' : '关闭摄像头'" @click="call.toggleCamera()">
            <el-icon :size="18"><VideoCamera /></el-icon>
          </button>
          <button v-if="call.kind !== 'VOICE'" class="call-btn" :class="{ on: call.sharing }"
            :title="call.sharing ? '停止共享' : '共享屏幕'" @click="call.toggleScreenShare()">
            <el-icon :size="18"><Monitor /></el-icon>
          </button>
          <button class="call-btn hangup" title="挂断" @click="call.hangup()">
            <el-icon :size="18"><SwitchButton /></el-icon>
          </button>
        </footer>
      </section>
    </div>
  </teleport>
</template>

<script setup>
import { computed, ref, watch, onBeforeUnmount } from 'vue'
import { Microphone, VideoCamera, Monitor, SwitchButton } from '@element-plus/icons-vue'
import { useCallStore } from '../store/call'

const call = useCallStore()
const remoteVideo = ref()
const localVideo = ref()

const stateText = computed(() => {
  if (call.phase === 'ended') return call.statusText || '通话已结束'
  if (call.phase === 'active') return '通话中'
  return call.statusText || '等待接通…'
})

/** MediaStream 不能直接写在模板里,用 ref 绑定 srcObject */
const bindStream = (el, stream) => {
  if (el && el.srcObject !== stream) {
    el.srcObject = stream || null
  }
}

watch(() => call.localStream, stream => bindStream(localVideo.value, stream))
watch(() => call.remoteStream, stream => bindStream(remoteVideo.value, stream))

/** 弹窗渲染后 video 元素才存在,需要补一次绑定 */
const rebind = () => {
  bindStream(localVideo.value, call.localStream)
  bindStream(remoteVideo.value, call.remoteStream)
}
watch(() => call.visible, visible => {
  if (visible) setTimeout(rebind, 0)
})

onBeforeUnmount(() => {
  if (call.visible) call.hangup()
})
</script>

<style scoped>
.call-mask {
  position: fixed; inset: 0; z-index: 3000; background: rgba(24, 30, 26, 0.62);
  display: flex; align-items: center; justify-content: center; backdrop-filter: blur(3px);
}
.call-room {
  width: 720px; max-width: calc(100vw - 40px); height: 460px; max-height: calc(100vh - 60px);
  background: #121915; border-radius: 18px; overflow: hidden;
  display: flex; flex-direction: column; box-shadow: 0 24px 60px rgba(0, 0, 0, 0.45);
  color: #eef2ee;
}
.call-head {
  display: flex; align-items: center; justify-content: space-between; gap: 12px;
  padding: 12px 16px; background: linear-gradient(100deg, #1d2a22, #2b3d31);
}
.call-who { display: flex; align-items: center; gap: 10px; min-width: 0; }
.call-avatar { background: linear-gradient(135deg, #66836f, #b59a61); color: #fff; font-weight: 600; }
.call-who b { font-size: 14px; }
.call-kind { display: block; font-size: 11.5px; color: rgba(238, 242, 238, 0.6); }
.call-state {
  display: inline-flex; align-items: center; gap: 6px; font-size: 12px;
  color: rgba(238, 242, 238, 0.72); font-variant-numeric: tabular-nums;
}
.call-state i { width: 7px; height: 7px; border-radius: 50%; background: #d8b26a; animation: pulse 1.6s infinite; }
.call-state.active i { background: #7ddc9a; }
.call-state.ended i { background: #c98a8a; animation: none; }
@keyframes pulse { 0%, 100% { opacity: 1; } 50% { opacity: 0.35; } }

.call-stage { position: relative; flex: 1; min-height: 0; background: #0b110d; }
.video-remote { width: 100%; height: 100%; object-fit: cover; background: #0b110d; }
.video-remote.hidden { visibility: hidden; }
.video-local {
  position: absolute; right: 14px; bottom: 14px; width: 170px; height: 106px;
  object-fit: cover; border-radius: 10px; border: 2px solid rgba(255, 255, 255, 0.22);
  background: #1b241e; box-shadow: 0 6px 18px rgba(0, 0, 0, 0.4); transform: scaleX(-1);
}
.call-placeholder {
  position: absolute; inset: 0; display: flex; flex-direction: column;
  align-items: center; justify-content: center; gap: 6px; text-align: center; padding: 20px;
}
.placeholder-avatar { background: linear-gradient(135deg, #506f5b, #b59a61); color: #fff; font-size: 30px; font-weight: 600; }
.placeholder-name { font-size: 16px; margin: 6px 0 0; }
.placeholder-hint { font-size: 12.5px; color: rgba(238, 242, 238, 0.62); margin: 0; max-width: 360px; line-height: 1.6; }
.voice-wave { display: flex; gap: 4px; height: 26px; align-items: flex-end; margin-top: 14px; }
.voice-wave span {
  width: 4px; height: 8px; border-radius: 2px; background: #7ddc9a;
  animation: wave 1s ease-in-out infinite;
}
@keyframes wave { 0%, 100% { height: 8px; opacity: 0.5; } 50% { height: 26px; opacity: 1; } }

.call-error {
  position: absolute; left: 14px; top: 14px; right: 14px; padding: 8px 12px;
  background: rgba(155, 121, 107, 0.92); border-radius: 8px; font-size: 12px; line-height: 1.5;
}
.call-ended {
  position: absolute; inset: 0; display: flex; align-items: center; justify-content: center;
  background: rgba(11, 17, 13, 0.72); font-size: 13.5px; color: rgba(238, 242, 238, 0.85);
}

.call-actions { display: flex; align-items: center; justify-content: center; gap: 14px; padding: 14px; background: #16201a; }
.call-btn {
  width: 46px; height: 46px; border-radius: 50%; border: none; cursor: pointer;
  background: rgba(255, 255, 255, 0.1); color: #eef2ee;
  display: flex; align-items: center; justify-content: center;
  transition: background 140ms ease, transform 140ms ease;
}
.call-btn:hover { background: rgba(255, 255, 255, 0.2); transform: translateY(-1px); }
.call-btn.off { background: rgba(181, 154, 97, 0.35); color: #f3ecde; }
.call-btn.on { background: #3f6b52; }
.call-btn.hangup { background: #a94f45; }
.call-btn.hangup:hover { background: #bf5a4f; }
</style>
