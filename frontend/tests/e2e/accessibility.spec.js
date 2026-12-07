import { test, expect } from '@playwright/test'
import AxeBuilder from '@axe-core/playwright'
import { loginAs } from './helpers.js'

async function expectNoSeriousViolations(page) {
  const result = await new AxeBuilder({ page }).analyze()
  const blocking = result.violations.filter(v => ['serious', 'critical'].includes(v.impact))
  expect(blocking, blocking.map(v => `${v.id}: ${v.help}`).join('\n')).toEqual([])
}

test('登录页无严重可访问性问题', async ({ page }) => {
  await page.goto('/login')
  await expectNoSeriousViolations(page)
})

test('团队列表无严重可访问性问题', async ({ page }) => {
  await loginAs(page)
  await page.goto('/teams')
  await expect(page.getByRole('link', { name: /数学建模美赛集训队/ }).first()).toBeVisible()
  await expectNoSeriousViolations(page)
})
