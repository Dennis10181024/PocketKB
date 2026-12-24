'use strict';

async function finishChoiceCoach(page, reason = '我根據目前看到的情況做判斷。', inspect) {
  const panel = page.locator('.choice-coach');
  if (!await panel.count()) return;
  const skip = page.locator('#choice-coach-skip');
  if (await skip.count()) await skip.click();
  else if (await page.locator('#choice-coach-reason').count()) {
    await page.locator('#choice-coach-reason').fill(reason);
    await panel.getByRole('button', {name:'送出理由'}).click();
  }
  const reflection = page.locator('[data-reflect]');
  await page.locator('[data-reflect], #choice-coach-continue').first().waitFor();
  if (await reflection.count()) await reflection.first().click();
  const next = page.locator('#choice-coach-continue');
  if (inspect) {
    await next.waitFor();
    await inspect();
  }
  await next.click();
}

module.exports = { finishChoiceCoach };
