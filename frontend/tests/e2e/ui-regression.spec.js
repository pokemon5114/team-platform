import { test, expect } from '@playwright/test'
import { loginAs } from './helpers.js'

test('登录页保留清晰字段标签与视觉基线', async ({ page }) => {
  await page.goto('/login')

  await expect(page.getByLabel('用户名')).toBeVisible()
  await expect(page.getByLabel('密码')).toBeVisible()
  await expect(page.getByRole('heading', { name: '登录' })).toBeVisible()
  await expect(page).toHaveScreenshot('login-desktop.png', { fullPage: true })
})

test('列表页公共结构与键盘导航可用', async ({ page }) => {
  await loginAs(page)
  await page.goto('/teams')

  const teamLink = page.getByRole('link', { name: /数学建模美赛集训队/ }).first()
  await expect(teamLink).toBeVisible()
  await teamLink.focus()
  await expect(teamLink).toBeFocused()
  await page.keyboard.press('Enter')
  await expect(page).toHaveURL(/\/teams\/\d+$/)
})

test('管理后台视觉基线', async ({ page }) => {
  await loginAs(page)
  await page.goto('/admin')
  await expect(page.getByRole('heading', { name: '管理后台' })).toBeVisible()
  await expect(page.getByText('数据概览', { exact: true })).toBeVisible()
  await expect(page).toHaveScreenshot('admin-overview-desktop.png', { fullPage: true })
})
