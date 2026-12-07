import { test, expect } from '@playwright/test'

test('移动端登录表单保持可读', async ({ page }) => {
  await page.goto('/login')
  await expect(page.getByLabel('用户名')).toBeVisible()
  await expect(page.getByLabel('密码')).toBeVisible()

  const bodyWidth = await page.locator('body').evaluate(el => el.scrollWidth)
  const viewportWidth = page.viewportSize().width
  expect(bodyWidth).toBeLessThanOrEqual(viewportWidth)
  await expect(page).toHaveScreenshot('login-mobile.png', { fullPage: true })
})
