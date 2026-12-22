import { expect, test } from '@playwright/test';

test('browse → filter → detail', async ({ page }) => {
  await page.goto('/cars');
  const results = page.getByRole('list').filter({ has: page.getByRole('article') });
  await expect(results.getByRole('article').first()).toBeVisible();
  const count = page.getByText(/\d+ cars? found/);
  const allText = await count.textContent();

  // Body type chip: URL and result count both change.
  await page.getByRole('button', { name: /^SUV \d+$/ }).click();
  await expect(page).toHaveURL(/bodyType=SUV/);
  await expect(count).not.toHaveText(allText!);

  // A make from the facets (the first one listed).
  const make = page.getByRole('group', { name: 'Make' }).getByRole('button').first();
  const makeName = (await make.textContent())!.trim().replace(/\s+\d+$/, '');
  await make.click();
  await expect(page).toHaveURL(new RegExp(`make=${encodeURIComponent(makeName).replace(/%20/g, '(%20|\\+)')}`));
  await expect(page.getByRole('button', { name: `Remove filter ${makeName}` })).toBeVisible();
  await expect(results.getByRole('article').first()).toContainText(makeName);

  // Open the first result.
  const link = results.getByRole('article').first().getByRole('heading').getByRole('link');
  const title = (await link.textContent())!.trim();
  await link.click();
  await expect(page).toHaveURL(/\/cars\/\d+$/);
  await expect(page.getByRole('heading', { level: 1, name: title })).toBeVisible();
  await expect(page.getByText(/^\$[\d,]+$|^Call for price$/).first()).toBeVisible();
  await expect(page.getByRole('region', { name: `Photos of ${title}` }).getByRole('img').first()).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Key specs' })).toBeVisible();
  await expect(page.getByText('VIN')).toBeVisible();
  await expect(page).toHaveTitle(`${title} · CarMart`);

  // The inquiry endpoint may not exist in every environment: only check the form is ready.
  await expect(page.getByLabel('Message')).toHaveValue(new RegExp(`interested in the ${title.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}`));
});

test('sort from the URL is shown in the select', async ({ page }) => {
  await page.goto('/cars?sort=price_asc');
  await expect(page.getByLabel('Sort by')).toHaveValue('price_asc');
});
