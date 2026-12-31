"""界面验证:私聊入口、新消息提示、群聊点名私聊、找指导老师。"""
from playwright.sync_api import sync_playwright, expect

CHROME = r"C:/Users/Y/AppData/Local/ms-playwright/chromium-1255/chrome-win64/chrome.exe"
BASE = "http://localhost:5173"
results = []


def check(name, cond, extra=""):
    results.append((name, bool(cond)))
    print(("  PASS  " if cond else "  FAIL  ") + name + ("" if cond else "  " + str(extra)))


def login(page, user, pwd):
    page.goto(BASE + "/login")
    page.wait_for_load_state("networkidle")
    page.fill("#login-username", user)
    page.fill("#login-password", pwd)
    page.click("button.submit")
    page.wait_for_url("**/dashboard", timeout=15000)
    page.wait_for_load_state("networkidle")


with sync_playwright() as p:
    # 假摄像头 / 假麦克风:无头环境下也能真正走到 getUserMedia 成功分支
    browser = p.chromium.launch(
        headless=True,
        executable_path=CHROME,
        args=["--use-fake-device-for-media-stream", "--use-fake-ui-for-media-stream"],
    )

    # 学生上下文:用于接收教师消息,验证提示
    student_ctx = browser.new_context(viewport={"width": 1440, "height": 900})
    student = student_ctx.new_page()
    errors = []
    student.on("console", lambda m: errors.append(m.text) if m.type == "error" else None)
    login(student, "student001", "student123")

    # 教师上下文
    teacher_ctx = browser.new_context(viewport={"width": 1440, "height": 900})
    teacher = teacher_ctx.new_page()
    t_errors = []
    teacher.on("console", lambda m: t_errors.append(m.text) if m.type == "error" else None)
    login(teacher, "teacher01", "teacher123")

    # 1. 侧边栏「沟通」入口
    nav = teacher.locator("button.nav-action", has_text="沟通")
    check("侧边栏出现「沟通」入口", nav.count() == 1, nav.count())
    nav.click()
    teacher.wait_for_timeout(800)
    panel = teacher.locator('section.chat-panel[role="dialog"]')
    check("点击「沟通」展开悬浮窗", panel.is_visible())
    check("悬浮窗有三个分栏", teacher.locator(".panel-tab").count() == 3,
          teacher.locator(".panel-tab").count())
    teacher.screenshot(path="/tmp/ui-chat-1-panel.png")

    # 2. 联系人分栏:教师可见全部团队成员
    teacher.locator(".panel-tab", has_text="联系人").click()
    teacher.wait_for_timeout(1500)
    contacts = teacher.locator(".contact-item")
    check("教师联系人有数据", contacts.count() > 0, contacts.count())
    check("联系人带身份说明", teacher.locator(".contact-title").first.inner_text().strip() != "")

    # 3. 点联系人 → 打开私聊
    # 选中学生001(张三)那一行,确保对端就是接收方
    target = None
    for i in range(contacts.count()):
        if contacts.nth(i).locator(".contact-main b").inner_text().strip() == "张三":
            target = contacts.nth(i)
            break
    target = target or contacts.first
    first_name = target.locator(".contact-main b").inner_text().strip()
    target.click()
    teacher.wait_for_timeout(1200)
    check("点击联系人打开私聊", "私聊" in teacher.locator(".panel-tab.active").inner_text())
    check("私聊窗口显示对端姓名", first_name in teacher.locator(".detail-who").inner_text(),
          teacher.locator(".detail-who").inner_text())

    # 4. 互动按钮存在
    btns = teacher.locator(".interact-btn")
    labels = [btns.nth(i).inner_text().strip() for i in range(btns.count())]
    check("聊天框有四个互动选项", btns.count() == 4, labels)
    check("包含视频面试", any("视频面试" in l for l in labels), labels)
    check("包含预约面试", any("预约面试" in l for l in labels), labels)

    # 5. 发送消息
    marker = "UI 验证消息 1739"
    teacher.locator(".msg-composer textarea").fill(marker)
    teacher.locator(".msg-composer button").click()
    teacher.wait_for_timeout(1500)
    check("消息发送后出现在会话中", marker in teacher.locator(".msg-list").inner_text())
    teacher.screenshot(path="/tmp/ui-chat-2-sent.png")

    # 6. 学生侧收到提示(学生的沟通窗默认收起)
    student.wait_for_timeout(2500)
    notes = student.locator(".el-notification")
    check("学生收到新消息提示", notes.count() > 0, notes.count())
    check("同一条消息只弹一次提示", notes.count() == 1, notes.count())
    print("   提示内容:", [x.replace(chr(10), " | ") for x in notes.all_inner_texts()])
    if notes.count() > 0:
        check("提示含发送人姓名", first_name in notes.first.inner_text()
              or "老师" in notes.first.inner_text(), notes.first.inner_text()[:60])
    student.screenshot(path="/tmp/ui-chat-3-toast.png")

    # 7. 学生打开提示直达会话
    if notes.count() > 0:
        notes.first.click()
        student.wait_for_timeout(1500)
        check("点击提示打开对应会话", marker in student.locator(".msg-list").inner_text())

    # 8. 找指导老师(学生是负责人)
    panel_close = student.locator(".panel-close")
    if panel_close.count() and panel_close.first.is_visible():
        panel_close.first.click()
        student.wait_for_timeout(400)
    student.goto(BASE + "/my-teams?scope=created")
    student.wait_for_load_state("networkidle")
    link = student.locator("article.team-card").first
    if link.count() > 0:
        link.click()
        student.wait_for_timeout(2500)
        guide_btn = student.locator("button", has_text="找指导老师")
        check("团队详情有「找指导老师」按钮", guide_btn.count() > 0, guide_btn.count())
        if guide_btn.count() > 0:
            guide_btn.first.click()
            student.wait_for_timeout(1800)
            dlg = student.locator(".el-dialog", has_text="找指导老师")
            check("弹窗打开", dlg.is_visible())
            cards = student.locator(".guide-card")
            check("候选教师列表有数据", cards.count() > 0, cards.count())
            check("候选显示契合度分数", student.locator(".guide-score").count() > 0)
            check("候选显示匹配理由", student.locator(".guide-reason").first.inner_text().strip() != "")
            student.screenshot(path="/tmp/ui-chat-4-guide.png")
    else:
        check("团队详情有「找指导老师」按钮", False, "无法进入团队详情")

    # 9. 项目群聊点击成员 → 私聊
    student.goto(BASE + "/projects")
    student.wait_for_load_state("networkidle")
    plink = student.locator("article.proj-card").first
    if plink.count() > 0:
        plink.click()
        student.wait_for_load_state("networkidle")
        student.wait_for_timeout(1200)
        chips = student.locator(".member-chip:not([disabled])")
        if chips.count() > 0:
            chips.first.click()
            student.wait_for_timeout(1500)
            check("群聊点成员名打开私聊", student.locator('section.chat-panel[role="dialog"]').is_visible()
                  and "私聊" in student.locator(".panel-tab.active").inner_text(),
                  student.locator(".panel-tab.active").inner_text() if student.locator(".panel-tab.active").count() else "无")
            student.screenshot(path="/tmp/ui-chat-5-groupdm.png")
        else:
            check("群聊点成员名打开私聊", False, "该用户不是项目成员,无成员标签")
    else:
        check("群聊点成员名打开私聊", False, "无项目")

    # 10. 前端无运行时报错
    real_errors = [e for e in t_errors if "404" not in e and "favicon" not in e.lower()]
    check("教师端无控制台错误", len(real_errors) == 0, real_errors[:2])
    real_errors_s = [e for e in errors if "404" not in e and "favicon" not in e.lower()]
    check("学生端无控制台错误", len(real_errors_s) == 0, real_errors_s[:2])

    browser.close()

total = len(results)
passed = sum(1 for _, ok in results if ok)
print(f"\n合计: {passed} 通过 / {total - passed} 失败")
