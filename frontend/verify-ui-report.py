"""举报入口与互动发起权限的浏览器验证。

- 团队详情 / 项目详情 / 成果中心 / 招募大厅都应能看到「举报」按钮,并能真正提交。
- 普通学生(非负责人)在聊天窗口看不到视频/语音/预约面试按钮,只看到「由负责人发起」的提示。
- 团队负责人在同样位置能看到互动按钮。
"""
import json
import urllib.request
from playwright.sync_api import sync_playwright

CHROME = r"C:/Users/Y/AppData/Local/ms-playwright/chromium-1255/chrome-win64/chrome.exe"
BASE = "http://localhost:5173"
API = "http://localhost:8080/api/v1"
results = []


def check(name, cond, extra=""):
    results.append((name, bool(cond)))
    print(("  PASS  " if cond else "  FAIL  ") + name + ("" if cond else "  " + str(extra)))


def api(token, path, payload):
    req = urllib.request.Request(API + path, data=json.dumps(payload).encode(), method="POST")
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    with urllib.request.urlopen(req) as res:
        return json.loads(res.read().decode())["data"]


def token_of(user, pwd):
    req = urllib.request.Request(API + "/auth/login",
                                 data=json.dumps({"username": user, "password": pwd}).encode(),
                                 method="POST")
    req.add_header("Content-Type", "application/json")
    with urllib.request.urlopen(req) as res:
        return json.loads(res.read().decode())["data"]["token"]


def seed_chats():
    """私聊列表默认是空的,先按正式接口建立好两条会话再进入界面验证"""
    student = token_of("student002", "student123")
    leader = token_of("student001", "student123")
    api(student, "/direct-chats/open", {"peerId": 2, "scope": "TEACHER"})
    api(leader, "/direct-chats/open", {"peerId": 4, "scope": "TEAM"})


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


seed_chats()

with sync_playwright() as p:
    browser = p.chromium.launch(headless=True, executable_path=CHROME)

    # ---------- 普通学生:看不到互动按钮,看得到举报 ----------
    ctx = browser.new_context(viewport={"width": 1440, "height": 900})
    page = ctx.new_page()
    errors = []
    page.on("console", lambda m: errors.append(m.text) if m.type == "error" else None)
    login(page, "student002", "student123")

    # 1. 团队详情:非负责人能看到举报(团队 1 的负责人是 student001)
    page.goto(BASE + "/teams/1")
    page.wait_for_load_state("networkidle")
    page.wait_for_timeout(700)
    report_btn = page.locator(".report-link", has_text="举报")
    check("团队详情对非负责人显示举报", report_btn.count() > 0, report_btn.count())
    check("团队详情对非负责人不显示管理按钮",
          page.locator("button", has_text="邀请成员").count() == 0)

    if report_btn.count() > 0:
        report_btn.first.click()
        page.wait_for_timeout(900)
        check("点击举报打开弹窗", page.locator(".el-dialog", has_text="举报内容").is_visible())
        page.locator(".el-dialog .el-select").first.click()
        page.wait_for_timeout(600)
        page.locator(".el-select-dropdown__item", has_text="虚假信息").first.click()
        page.wait_for_timeout(400)
        page.locator(".el-dialog button", has_text="提交举报").click()
        page.wait_for_timeout(2200)
        msg = page.locator(".el-message").first
        check("提交举报有成功提示", msg.count() > 0 and "举报已提交" in msg.inner_text(),
              msg.inner_text() if msg.count() else "no message")
        page.screenshot(path="/tmp/ui-report-1-team.png")

    # 2. 项目详情:非创建人能看到举报
    page.goto(BASE + "/projects/1")
    page.wait_for_load_state("networkidle")
    page.wait_for_timeout(700)
    check("项目详情对非创建人显示举报", page.locator(".report-link", has_text="举报").count() > 0)
    check("项目详情对非创建人不显示删除", page.locator("button", has_text="删除项目").count() == 0)

    # 3. 成果中心:每条成果有举报入口
    page.goto(BASE + "/achievements")
    page.wait_for_load_state("networkidle")
    page.wait_for_timeout(1200)
    ach_report = page.locator(".ach-ops .report-link")
    check("成果中心每条成果有举报入口", ach_report.count() > 0, ach_report.count())

    # 4. 招募大厅:举报入口收在岗位卡片标题栏
    page.goto(BASE + "/recruitments")
    page.wait_for_load_state("networkidle")
    page.wait_for_timeout(1500)
    rec_report = page.locator(".rec-head .report-link")
    check("招募大厅岗位卡片有举报入口", rec_report.count() > 0, rec_report.count())

    # 5. 聊天窗口:普通学生只能文字沟通
    open_direct_chat(page, "王老师")
    btns = page.locator(".interact-btn")
    hint = page.locator(".interact-hint")
    check("普通学生看不到视频/语音/预约面试按钮", btns.count() == 0, btns.count())
    check("普通学生看到由负责人发起的提示", hint.count() > 0,
          hint.inner_text() if hint.count() else "no hint")
    if hint.count() > 0:
        text = hint.inner_text()
        check("提示说明由负责人发起", "负责人" in text, text)
    check("普通学生仍可输入文字", page.locator(".msg-composer textarea, .msg-composer input").count() > 0)
    page.screenshot(path="/tmp/ui-report-2-student-chat.png")

    s_real = [e for e in errors if "404" not in e and "favicon" not in e.lower()]
    check("学生端无控制台错误", len(s_real) == 0, s_real[:2])
    ctx.close()

    # ---------- 负责人:能看到互动按钮 ----------
    ctx2 = browser.new_context(viewport={"width": 1440, "height": 900})
    leader = ctx2.new_page()
    l_errors = []
    leader.on("console", lambda m: l_errors.append(m.text) if m.type == "error" else None)
    login(leader, "student001", "student123")

    # 自己的团队详情不该出现举报
    leader.goto(BASE + "/recruitments")
    leader.wait_for_load_state("networkidle")
    leader.wait_for_timeout(1500)
    open_direct_chat(leader, "李四")
    l_btns = leader.locator(".interact-btn")
    check("负责人在私聊中看到互动按钮", l_btns.count() == 4, l_btns.count())
    labels = [l_btns.nth(i).inner_text() for i in range(l_btns.count())] if l_btns.count() else []
    check("互动按钮包含视频/语音/共享/预约",
          all(any(k in t for t in labels) for k in ["视频面试", "语音通话", "共享屏幕", "预约面试"]), labels)
    check("负责人不显示受限提示", leader.locator(".interact-hint").count() == 0)
    leader.screenshot(path="/tmp/ui-report-3-leader-chat.png")

    l_real = [e for e in l_errors if "404" not in e and "favicon" not in e.lower()]
    check("负责人端无控制台错误", len(l_real) == 0, l_real[:2])
    ctx2.close()

    browser.close()

total = len(results)
passed = sum(1 for _, ok in results if ok)
print(f"\n合计: {passed} 通过 / {total - passed} 失败")
