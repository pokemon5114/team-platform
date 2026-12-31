"""通话按钮、预约面试时间、招募大厅布局、悬浮窗拖动缩放的浏览器验证。"""
import json
import time
import urllib.request
from datetime import datetime, timedelta

from playwright.sync_api import sync_playwright

CHROME = r"C:/Users/Y/AppData/Local/ms-playwright/chromium-1255/chrome-win64/chrome.exe"
BASE = "http://localhost:5173"
API = "http://localhost:8080/api/v1"
results = []


def check(name, cond, extra=""):
    results.append((name, bool(cond)))
    print(("  PASS  " if cond else "  FAIL  ") + name + ("" if cond else "  " + str(extra)))


def api(token, path, payload=None, method=None):
    data = json.dumps(payload).encode() if payload is not None else None
    req = urllib.request.Request(API + path, data=data,
                                 method=method or ("POST" if data else "GET"))
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    with urllib.request.urlopen(req) as res:
        return json.loads(res.read().decode())


def login_api(user, pwd):
    return api(None, "/auth/login", {"username": user, "password": pwd})["data"]


def login(page, user, pwd):
    page.goto(BASE + "/login")
    page.wait_for_load_state("networkidle")
    page.fill("#login-username", user)
    page.fill("#login-password", pwd)
    page.click("button.submit")
    page.wait_for_url("**/dashboard", timeout=15000)
    page.wait_for_load_state("networkidle")


def open_direct_chat(page, name):
    page.locator("button.nav-action", has_text="沟通").click()
    page.wait_for_timeout(700)
    page.locator(".panel-tab", has_text="私聊").click()
    page.wait_for_timeout(1200)
    page.locator(".chat-item", has_text=name).first.click()
    page.wait_for_timeout(1500)


def local_dt(minutes):
    return (datetime.now() + timedelta(minutes=minutes)).strftime("%Y-%m-%dT%H:%M:00")


# ---------- 先通过接口造数据:一条远期预约、一条 2 分钟后的预约 ----------
leader_auth = login_api("student001", "student123")
member_auth = login_api("student002", "student123")
leader = leader_auth["token"]
member = member_auth["token"]
leader_id = leader_auth["user"]["id"]
member_id = member_auth["user"]["id"]

chat_id = api(leader, "/direct-chats/open", {"peerId": member_id, "scope": "TEAM"})["data"]

far = api(leader, f"/direct-chats/{chat_id}/interactions",
          {"type": "INTERVIEW", "title": "远期预约", "scheduleAt": local_dt(120)})["data"]
api(member, f"/direct-chats/interactions/{far['id']}/response", {"accept": True}, "PUT")
# 同一会话同一类型只允许一条待处理请求,第一条接受后才能再建第二条
near = api(leader, f"/direct-chats/{chat_id}/interactions",
           {"type": "INTERVIEW", "title": "即将开始", "scheduleAt": local_dt(2)})["data"]
api(member, f"/direct-chats/interactions/{near['id']}/response", {"accept": True}, "PUT")
print(f"造数据完成:chat={chat_id} far={far['id']} near={near['id']}")

with sync_playwright() as p:
    browser = p.chromium.launch(headless=True, executable_path=CHROME,
                                args=["--use-fake-ui-for-media-stream",
                                      "--use-fake-device-for-media-stream"])
    ctx = browser.new_context(viewport={"width": 1440, "height": 900},
                              permissions=["camera", "microphone"])
    page = ctx.new_page()
    errors = []
    page.on("console", lambda m: errors.append(m.text) if m.type == "error" else None)
    login(page, "student001", "student123")

    # ---------- 1. 语音通话只有静音和挂断 ----------
    open_direct_chat(page, "李四")
    page.locator(".interact-btn", has_text="语音通话").click()
    page.wait_for_timeout(1800)
    check("语音通话打开通话窗口", page.locator(".call-room").count() > 0)
    voice_btns = page.locator(".call-actions .call-btn")
    check("语音通话只有静音与挂断两个按钮", voice_btns.count() == 2, voice_btns.count())
    check("语音通话没有摄像头按钮",
          page.locator('.call-actions .call-btn[title="打开摄像头"]').count() == 0)
    check("语音通话没有共享屏幕按钮",
          page.locator('.call-actions .call-btn[title="共享屏幕"]').count() == 0)
    page.screenshot(path="/tmp/ui-call-voice.png")
    page.locator(".call-btn.hangup").click()
    page.wait_for_timeout(1600)

    # ---------- 2. 视频通话仍有摄像头与共享屏幕 ----------
    page.locator(".interact-btn", has_text="视频面试").click()
    page.wait_for_timeout(1800)
    check("视频通话打开通话窗口", page.locator(".call-room").count() > 0)
    check("视频通话有四个按钮", page.locator(".call-actions .call-btn").count() == 4,
          page.locator(".call-actions .call-btn").count())
    check("视频通话有摄像头按钮",
          page.locator('.call-actions .call-btn[title="关闭摄像头"]').count() > 0
          or page.locator('.call-actions .call-btn[title="打开摄像头"]').count() > 0)
    check("视频通话有共享屏幕按钮",
          page.locator('.call-actions .call-btn[title="共享屏幕"]').count() > 0)
    page.screenshot(path="/tmp/ui-call-video.png")
    page.locator(".call-btn.hangup").click()
    page.wait_for_timeout(1600)
    check("挂断后通话窗口关闭", page.locator(".call-room").count() == 0)

    # ---------- 3. 预约面试被接受后不立即开始 ----------
    open_direct_chat(page, "李四")
    page.reload()
    page.wait_for_load_state("networkidle")
    page.wait_for_timeout(1200)
    open_direct_chat(page, "李四")
    cards = page.locator(".interact-card")
    check("已接受的预约面试仍显示在会话中", cards.count() >= 2, cards.count())
    check("接受预约后没有自动开始通话", page.locator(".call-room").count() == 0)
    far_card = page.locator(".interact-card", has_text="远期预约").first
    near_card = page.locator(".interact-card", has_text="即将开始").first
    check("远期预约有进入面试按钮", far_card.locator("button", has_text="进入面试").count() > 0)
    far_btn = far_card.locator("button", has_text="进入面试").first
    check("未到时间的预约不能进入面试", far_btn.is_disabled())
    near_btn = near_card.locator("button", has_text="进入面试").first
    check("即将开始的预约可以进入面试", near_btn.is_enabled())
    page.screenshot(path="/tmp/ui-interview-card.png")

    # ---------- 4. 悬浮窗可以拖动和缩放 ----------
    panel = page.locator(".chat-panel")
    before = panel.bounding_box()
    header = page.locator(".panel-head")
    hb = header.bounding_box()
    page.mouse.move(hb["x"] + 120, hb["y"] + 12)
    page.mouse.down()
    page.mouse.move(hb["x"] + 20, hb["y"] - 80, steps=12)
    page.mouse.up()
    page.wait_for_timeout(400)
    moved = panel.bounding_box()
    check("拖动标题栏可以移动窗口",
          abs(moved["x"] - before["x"]) > 40 or abs(moved["y"] - before["y"]) > 40,
          f"{before} -> {moved}")
    check("移动后仍在视口内", moved["x"] >= 0 and moved["y"] >= 0 and
          moved["x"] + moved["width"] <= 1441 and moved["y"] + moved["height"] <= 901, moved)

    gripped = page.locator(".panel-resizer")
    gb = gripped.bounding_box()
    page.mouse.move(gb["x"] + 8, gb["y"] + 8)
    page.mouse.down()
    page.mouse.move(gb["x"] + 148, gb["y"] + 108, steps=12)
    page.mouse.up()
    page.wait_for_timeout(400)
    resized = panel.bounding_box()
    check("拖动右下角可以调整大小",
          resized["width"] > moved["width"] + 80 and resized["height"] > moved["height"] + 60,
          f"{moved} -> {resized}")
    saved = page.evaluate("localStorage.getItem('chat.panel.rect')")
    check("窗口位置与大小被记住", bool(saved) and "width" in str(saved), saved)
    page.screenshot(path="/tmp/ui-chat-resized.png")

    # ---------- 5. 招募大厅操作区 ----------
    page.goto(BASE + "/recruitments")
    page.wait_for_load_state("networkidle")
    page.wait_for_timeout(1800)
    check("岗位卡片标题栏有举报入口", page.locator(".rec-head .rec-report").count() > 0,
          page.locator(".rec-head .rec-report").count())
    check("操作区不再混入举报按钮", page.locator(".rec-foot-actions .report-link").count() == 0)
    check("操作区按钮不超过 4 个",
          page.locator(".rec-card").first.locator(".rec-foot-actions button").count() <= 4,
          page.locator(".rec-card").first.locator(".rec-foot-actions button").count())
    check("申请加入按钮在操作区最右",
          page.locator(".rec-card").first.locator(".rec-foot-actions button").last.inner_text().strip()
          in ("申请加入", "申请候补"))
    page.screenshot(path="/tmp/ui-recruit-actions.png")

    real = [e for e in errors if "404" not in e and "favicon" not in e.lower()]
    check("无控制台错误", len(real) == 0, real[:3])
    ctx.close()
    browser.close()

total = len(results)
passed = sum(1 for _, ok in results if ok)
print(f"\n合计: {passed} 通过 / {total - passed} 失败")
