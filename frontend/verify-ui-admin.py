"""管理员侧验证:举报待办通知、通讯录覆盖全部账号、私聊无面试邀约、账号管理。"""
import json
import urllib.request
from playwright.sync_api import sync_playwright

CHROME = r"C:/Users/Y/AppData/Local/ms-playwright/chromium-1255/chrome-win64/chrome.exe"
BASE = "http://localhost:5173"
API = "http://localhost:8080/api/v1"
results = []


def check(name, cond, extra=""):
    results.append((name, bool(cond)))
    print(("  PASS  " if cond else "  FAIL  ") + name + ("" if cond else "  " + str(extra)[:300]))


def post(path, token, body):
    req = urllib.request.Request(API + path, data=json.dumps(body).encode(), method="POST")
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    with urllib.request.urlopen(req) as res:
        return json.loads(res.read().decode())


def login(page, user, pwd):
    page.goto(BASE + "/login", wait_until="load", timeout=60000)
    page.wait_for_load_state("networkidle")
    page.fill("#login-username", user)
    page.fill("#login-password", pwd)
    page.click("button.submit")
    page.wait_for_url("**/dashboard", timeout=20000)
    page.wait_for_load_state("networkidle")


# 先用学生账号提交一条举报,管理员登录后应能看到待办通知
stu = post("/auth/login", None, {"username": "student002", "password": "student123"})["data"]["token"]
post("/reports", stu, {"targetType": "TEAM", "targetId": 1, "reason": "虚假信息",
                       "detail": "浏览器验证-管理员待办"})

with sync_playwright() as p:
    browser = p.chromium.launch(headless=True, executable_path=CHROME)
    ctx = browser.new_context(viewport={"width": 1440, "height": 900})
    page = ctx.new_page()
    errors = []
    page.on("console", lambda m: errors.append(m.text) if m.type == "error" else None)

    login(page, "admin", "admin123")

    # 1. 通知中心能看到审核待办
    page.goto(BASE + "/notifications")
    page.wait_for_load_state("networkidle")
    page.wait_for_timeout(1500)
    body = page.locator("body").inner_text()
    check("管理员通知中心出现举报待办", "有新的举报待处理" in body, body[:200])
    page.screenshot(path="/tmp/ui-admin-1-notify.png")

    # 2. 账号管理页
    page.goto(BASE + "/admin?tab=users")
    page.wait_for_load_state("networkidle")
    page.wait_for_timeout(1800)
    rows = page.locator(".el-table__row")
    check("账号管理列出全部账号", rows.count() >= 10, rows.count())
    check("账号管理有角色筛选", page.locator(".admin-toolbar .el-select").count() > 0)
    page.screenshot(path="/tmp/ui-admin-2-users.png")

    # 重置密码弹窗
    btn = page.locator("button", has_text="重置密码").first
    check("账号列表有重置密码入口", btn.count() > 0)
    if btn.count() > 0:
        btn.click()
        page.wait_for_timeout(900)
        dlg = page.locator(".el-dialog", has_text="重置账号密码")
        check("重置密码弹窗打开", dlg.is_visible())
        dlg.locator("input[type=password]").first.fill("abc")
        dlg.locator("button", has_text="确认重置").click()
        page.wait_for_timeout(800)
        check("过短密码被前端拦截", dlg.is_visible())
        page.screenshot(path="/tmp/ui-admin-3-pwd.png")
        page.locator(".el-dialog__headerbtn").first.click()
        page.wait_for_timeout(600)

    # 3. 沟通联系人覆盖全部账号
    page.locator("button.nav-action", has_text="沟通").click()
    page.wait_for_timeout(800)
    page.locator(".panel-tab", has_text="联系人").click()
    page.wait_for_timeout(2000)
    items = page.locator(".contact-item")
    names = [items.nth(i).inner_text() for i in range(min(items.count(), 40))]
    check("管理员通讯录覆盖全部账号", items.count() >= 10, items.count())
    check("通讯录包含已解散团队成员张三", any("张三" in n for n in names), names[:6])
    check("通讯录标注平台角色", any("平台管理员" in n or "指导教师" in n for n in names), names[:6])
    page.screenshot(path="/tmp/ui-admin-4-contacts.png")

    # 4. 打开私聊:没有面试邀约按钮,只有管理员提示
    target = page.locator(".contact-item", has_text="张三").first
    target.click()
    page.wait_for_timeout(1800)
    check("管理员可打开与任意账号的私聊", page.locator(".panel-tab.active").inner_text().find("私聊") >= 0)
    check("管理员私聊没有视频/语音/预约按钮", page.locator(".interact-btn").count() == 0,
          page.locator(".interact-btn").count())
    hint = page.locator(".interact-hint")
    check("管理员看到专属提示", hint.count() > 0 and "管理员" in hint.inner_text(),
          hint.inner_text() if hint.count() else "no hint")
    check("管理员仍可发送文字", page.locator(".msg-composer textarea, .msg-composer input").count() > 0)
    page.screenshot(path="/tmp/ui-admin-5-chat.png")

    real = [e for e in errors if "404" not in e and "favicon" not in e.lower()]
    check("管理员端无控制台错误", len(real) == 0, real[:2])
    ctx.close()
    browser.close()

total = len(results)
passed = sum(1 for _, ok in results if ok)
print(f"\n合计: {passed} 通过 / {total - passed} 失败")
