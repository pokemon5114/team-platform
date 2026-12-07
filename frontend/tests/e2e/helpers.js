import { expect } from '@playwright/test'

export async function loginAs(page, account = 'admin') {
  await page.goto('/login')
  await page.getByRole('button', { name: account, exact: true }).click()
  await page.getByRole('button', { name: '登 录' }).click()
  await expect(page).toHaveURL(/\/dashboard$/)
  await expect(page.getByRole('heading', { name: /系统管理员|工作台/ }).first()).toBeVisible()
}
