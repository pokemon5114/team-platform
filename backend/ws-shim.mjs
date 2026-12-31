// 本地验证用的 WebSocket 垫片:Node 20 未内置 WebSocket 客户端。
// 浏览器 WebSocket 在握手被拒时只触发 close、不抛错,这里对齐该行为,
// 避免校验脚本因 'error' 事件未处理而中断。
import WSLib from 'ws'

class BrowserLikeWebSocket extends WSLib {
  constructor(url, protocols) {
    super(url, protocols)
    this.addEventListener('error', () => {
      // 握手被拒(如无 token)时,浏览器只会触发 close
      if (this.readyState === WSLib.CLOSED) {
        this.dispatchEvent(new this.__shimCloseEvent())
      }
    })
  }
  __shimCloseEvent() {
    const evt = new Event('close')
    evt.code = 1006
    evt.reason = ''
    evt.wasClean = false
    return evt
  }
}

globalThis.WebSocket = BrowserLikeWebSocket
