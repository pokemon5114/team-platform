"""音视频验证:视频通话打开摄像头、语音通话只有麦克风、共享屏幕、预约面试按约定时间进入。

使用 Chromium 的假摄像头 / 假麦克风,无需真实设备即可验证 getUserMedia 与信令链路。
"""
import json
import urllib.request
from playwright.sync_api import sync_playwright

CHROME = r"C:/Users/Y/AppData/Local/ms-playwright/chromium-1255/chrome-win64/chrome.exe"
BASE = "http://localhost:5173"
results = []


def check(name, cond, extra=""):
    results.append((name, bool(cond)))
    print(("  PASS  " if cond else "  FAIL  ") + name + ("" if cond else "  " + str(extra)))


API = "http://localhost:8080/api/v1"


def _post(path, token, body):
    req = urllib.request.Request(
        API + path,
        data=json.dumps(body).encode(),
        headers={"Content-Type": "application/json", "Authorization": "Bearer " + token},
        method="POST",
    )
    return json.loads(urllib.request.urlopen(req).read())


def _call(method, path, token):
    req = urllib.request.Request(
        API + path, headers={"Authorization": "Bearer " + token}, method=method)
    return json.loads(urllib.request.urlopen(req).read())


def clean_pending(user, pwd):
    """清掉上一轮遗留的待处理互动,避免新请求被 409 挡住。"""
    auth = _post("/auth/login", "", {"username": user, "password": pwd})["data"]
    token, me = auth["token"], auth["user"]["id"]
    req = urllib.request.Request(API + "/chat-interactions/pending",
                                 headers={"Authorization": "Bearer " + token})
    for i in json.loads(urllib.request.urlopen(req).read()).get("data", []):
        base = "/direct-chats" if i["chatKind"] == "DIRECT" else "/recruitment-chats"
        try:
            if i["peerId"] == me:
                _post(f"{base}/interactions/{i['id']}/response", token, {"accept": False})
            else:
                _call("DELETE", f"{base}/interactions/{i['id']}", token)
        except Exception:  # noqa: BLE001 - 已处理过的忽略
            pass


def login(page, user, pwd):
    page.goto(BASE + "/login")
    page.wait_for_load_state("networkidle")
    page.fill("#login-username", user)
    page.fill("#login-password", pwd)
    page.click("button.submit")
    page.wait_for_url("**/dashboard", timeout=15000)
    page.wait_for_load_state("networkidle")


def open_peer(page, name):
    page.locator("button.nav-action", has_text="沟通").click()
    page.wait_for_timeout(700)
    page.locator(".panel-tab", has_text="联系人").click()
    page.wait_for_timeout(1400)
    page.locator(".contact-item", has_text=name).first.click()
    page.wait_for_timeout(1300)


MEDIA_PROBE = """() => {
  const v = document.querySelector('.video-local')
  const s = v && v.srcObject
  return {
    hasStream: !!s,
    video: s ? s.getVideoTracks().length : 0,
    audio: s ? s.getAudioTracks().length : 0,
  }
}"""

REMOTE_PROBE = """() => {
  const v = document.querySelector('.video-remote')
  const s = v && v.srcObject
  return { hasStream: !!s, tracks: s ? s.getTracks().length : 0 }
}"""


for _u, _p in [("teacher01", "teacher123"), ("student002", "student123")]:
    clean_pending(_u, _p)

with sync_playwright() as p:
    browser = p.chromium.launch(
        headless=True,
        executable_path=CHROME,
        args=[
            "--use-fake-device-for-media-stream",
            "--use-fake-ui-for-media-stream",
            "--auto-select-desktop-capture-source=Entire screen",
        ],
    )

    teacher_ctx = browser.new_context(viewport={"width": 1440, "height": 900},
                                      permissions=["camera", "microphone"])
    teacher = teacher_ctx.new_page()
    t_errors = []
    teacher.on("console", lambda m: t_errors.append(m.text) if m.type == "error" else None)
    login(teacher, "teacher01", "teacher123")

    student_ctx = browser.new_context(viewport={"width": 1440, "height": 900},
                                      permissions=["camera", "microphone"])
    student = student_ctx.new_page()
    s_errors = []
    student.on("console", lambda m: s_errors.append(m.text) if m.type == "error" else None)
    login(student, "student002", "student123")

    # 双方都打开与对方的私聊
    open_peer(teacher, "李四")
    open_peer(student, "王老师")
    check("教师打开与李四的私聊", "私聊" in teacher.locator(".panel-tab.active").inner_text())
    check("学生打开与王老师的私聊", "私聊" in student.locator(".panel-tab.active").inner_text())

    # ---------- 1. 视频通话:点击即打开摄像头 ----------
    teacher.locator(".interact-btn", has_text="视频面试").click()
    teacher.wait_for_timeout(2600)
    check("点击视频面试弹出通话窗口", teacher.locator(".call-room").is_visible())
    local = teacher.evaluate(MEDIA_PROBE)
    check("本地摄像头已打开", local["video"] > 0, local)
    check("本地麦克风已打开", local["audio"] > 0, local)
    check("摄像头画面在本地窗口可见", teacher.locator(".video-local").is_visible())
    teacher.screenshot(path="/tmp/ui-call-1-caller.png")

    # 接收方收到互动请求并出现待处理卡片
    student.wait_for_timeout(2200)
    cards = student.locator(".interact-card")
    check("学生侧出现来电请求", cards.count() > 0, cards.count())
    if cards.count() > 0:
        student.locator(".interact-card", has_text="视频面试").first \
            .locator("button", has_text="接受").click()
    student.wait_for_timeout(7000)

    check("学生接听后打开摄像头", student.evaluate(MEDIA_PROBE)["video"] > 0, student.evaluate(MEDIA_PROBE))
    t_state = teacher.locator(".call-state").inner_text()
    check("主叫方进入通话中", "通话中" in t_state or ":" in t_state, t_state)
    remote = teacher.evaluate(REMOTE_PROBE)
    check("主叫方收到远端画面", remote["tracks"] > 0, remote)
    check("学生侧收到远端画面", student.evaluate(REMOTE_PROBE)["tracks"] > 0,
          student.evaluate(REMOTE_PROBE))
    teacher.screenshot(path="/tmp/ui-call-2-connected.png")

    # 静音与关摄像头(验证开关真的作用到轨道)
    teacher.locator(".call-actions .call-btn").first.click()
    teacher.wait_for_timeout(500)
    check("静音按钮生效", teacher.evaluate(
        "() => { const v = document.querySelector('.video-local');"
        " return v && v.srcObject ? v.srcObject.getAudioTracks()[0].enabled === false : false }"))
    teacher.locator(".call-actions .call-btn").first.click()
    teacher.wait_for_timeout(400)

    # 挂断
    teacher.locator(".call-actions .call-btn.hangup").click()
    teacher.wait_for_timeout(2200)
    check("挂断后窗口关闭", teacher.locator(".call-room").count() == 0)
    check("对方侧通话也结束", student.locator(".call-room").count() == 0)

    # ---------- 2. 语音通话:只开麦克风 ----------
    teacher.locator(".interact-btn", has_text="语音通话").click()
    teacher.wait_for_timeout(2600)
    voice = teacher.evaluate(MEDIA_PROBE)
    check("语音通话打开麦克风", voice["audio"] > 0, voice)
    check("语音通话不采集摄像头", voice["video"] == 0, voice)
    check("语音通话显示对方占位", teacher.locator(".call-placeholder").is_visible())
    teacher.screenshot(path="/tmp/ui-call-3-voice.png")

    student.wait_for_timeout(2200)
    voice_card = student.locator(".interact-card", has_text="语音通话").first
    if voice_card.count() > 0:
        voice_card.locator("button", has_text="拒绝").click()
    student.wait_for_timeout(2500)
    check("拒绝后主叫方通话结束", teacher.locator(".call-room").count() == 0,
          teacher.locator(".call-state").inner_text() if teacher.locator(".call-state").count() else "no room")

    # ---------- 3. 共享屏幕 ----------
    teacher.locator(".interact-btn", has_text="共享屏幕").click()
    teacher.wait_for_timeout(3000)
    share_ok = teacher.locator(".call-room").is_visible()
    check("共享屏幕打开通话窗口", share_ok)
    sharing = teacher.evaluate(
        "() => !!document.querySelector('.call-btn.on')")
    blocked = teacher.locator(".call-error").count() > 0
    check("共享屏幕开始共享或给出明确原因", sharing or blocked, f"sharing={sharing} blocked={blocked}")
    teacher.screenshot(path="/tmp/ui-call-4-screen.png")
    if teacher.locator(".call-actions .call-btn.hangup").count() > 0:
        teacher.locator(".call-actions .call-btn.hangup").click()
    teacher.wait_for_timeout(2000)

    student.wait_for_timeout(1000)
    share_card = student.locator(".interact-card", has_text="共享屏幕").first
    if share_card.count() > 0:
        share_card.locator("button", has_text="拒绝").click()
    student.wait_for_timeout(1500)

    # ---------- 4. 预约面试:接受后不立即接通,到约定时间才可进入 ----------
    token = teacher.evaluate("() => localStorage.getItem('token')")
    chat_id = teacher.evaluate("""async (t) => {
      const r = await fetch('/api/v1/direct-chats', { headers: { Authorization: 'Bearer ' + t } })
      const j = await r.json()
      const c = (j.data || []).find(x => x.peerName === '李四')
      return c ? c.chatId : null
    }""", token)
    check("可定位到与李四的会话", chat_id is not None, chat_id)
    if chat_id:
        created = teacher.evaluate("""async ([t, cid]) => {
          const d = new Date(Date.now() + 3600 * 1000)
          const pad = n => String(n).padStart(2, '0')
          const at = d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate()) +
            'T' + pad(d.getHours()) + ':' + pad(d.getMinutes()) + ':00'
          const r = await fetch('/api/v1/direct-chats/' + cid + '/interactions', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + t },
            body: JSON.stringify({ type: 'INTERVIEW', title: '第一次技术面', scheduleAt: at }),
          })
          const j = await r.json()
          return { code: j.code, id: j.data && j.data.id }
        }""", [token, chat_id])
        inter_ok = created.get("code") == 200 or (created.get("code") == 409 and created.get("id"))
        check("可预约面试", bool(inter_ok), created)

        student.wait_for_timeout(3500)
        student.locator(".panel-tab", has_text="私聊").click()
        student.wait_for_timeout(900)
        student.locator(".chat-item", has_text="王老师").first.click()
        student.wait_for_timeout(2200)
        interview_card = student.locator(".interact-card", has_text="预约面试").first
        check("学生侧出现预约面试卡片", interview_card.count() > 0,
              student.locator(".interact-card").count())
        if interview_card.count() > 0:
            interview_card.locator("button", has_text="接受").click()
            student.wait_for_timeout(3000)
            check("接受预约后不会自动打开摄像头",
                  student.evaluate(MEDIA_PROBE)["video"] == 0, student.evaluate(MEDIA_PROBE))
            check("接受预约后不进入通话界面", student.locator(".call-room").count() == 0)
            accepted_card = student.locator(".interact-card", has_text="约定").first
            check("已接受的预约仍在会话中显示约定时间", accepted_card.count() > 0)
            enter_btn = accepted_card.locator("button", has_text="进入面试")
            check("已接受的预约显示进入面试按钮", enter_btn.count() > 0)
            check("未到约定时间时进入面试不可点击",
                  enter_btn.count() == 0 or enter_btn.first.is_disabled())
            student.screenshot(path="/tmp/ui-call-5-interview.png")

    # ---------- 5. 智能摘要 ----------
    teacher.wait_for_timeout(1500)
    if teacher.locator(".panel-tab", has_text="私聊").count() > 0:
        teacher.locator(".panel-tab", has_text="私聊").click()
        teacher.wait_for_timeout(800)
        teacher.locator(".chat-item", has_text="李四").first.click()
        teacher.wait_for_timeout(1500)
    summary_btn = teacher.locator("button", has_text="智能摘要")
    check("聊天窗口有「智能摘要」入口", summary_btn.count() > 0, summary_btn.count())
    if summary_btn.count() > 0:
        summary_btn.first.click()
        # 摘要走接口异步返回,这里等卡片真正渲染出来
        try:
            teacher.wait_for_selector(".insight-card", timeout=10000)
            shown = True
        except Exception:  # noqa: BLE001
            shown = False
        check("摘要卡片展示", shown)
        check("摘要文字非空", shown and teacher.locator(".insight-text").inner_text().strip() != "")
        if shown:
            mode = teacher.locator(".insight-mode").inner_text()
            check("摘要标注生成方式", "大模型" in mode or "本地" in mode, mode)
        teacher.screenshot(path="/tmp/ui-call-6-insight.png")

    # ---------- 6. 控制台无错误 ----------
    t_real = [e for e in t_errors if "404" not in e and "favicon" not in e.lower()]
    s_real = [e for e in s_errors if "404" not in e and "favicon" not in e.lower()]
    check("教师端无控制台错误", len(t_real) == 0, t_real[:2])
    check("学生端无控制台错误", len(s_real) == 0, s_real[:2])

    browser.close()

total = len(results)
passed = sum(1 for _, ok in results if ok)
print(f"\n合计: {passed} 通过 / {total - passed} 失败")
