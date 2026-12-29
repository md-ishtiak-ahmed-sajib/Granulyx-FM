// Offline design preview smoke checks and screenshots, using the bundled runtime.
const { chromium } = require(process.env.GRANULYX_NODE_MODULES + '/playwright');
const { pathToFileURL } = require('url');
const fs = require('fs');
let browser;
(async () => {
  fs.mkdirSync('output/premium-ui', { recursive: true });
  browser = await chromium.launch({ channel: 'chrome', headless: true });
  const page = await browser.newPage({ viewport: { width: 412, height: 900 } });
  const errors = [];
  page.on('pageerror', e => errors.push(e.message));
  await page.goto(pathToFileURL(require('path').resolve('design/premium-preview.html')).href);
  await page.waitForTimeout(250);
  await page.screenshot({ path: 'output/premium-ui/preview-light.png', fullPage: true });
  await page.getByRole('button', { name: 'Switch to dark theme', exact: true }).click();
  await page.screenshot({ path: 'output/premium-ui/preview-dark.png', fullPage: true });
  await page.getByRole('button', { name: 'New analysis', exact: true }).click();
  await page.getByRole('button', { name: 'Continue to demo camera', exact: true }).click();
  await page.getByRole('button', { name: 'View example result', exact: true }).click();
  await page.getByRole('tab', { name: 'Gradation', exact: true }).click();
  await page.screenshot({ path: 'output/premium-ui/preview-gradation.png', fullPage: true });
  await page.getByRole('button', { name: 'Save example', exact: true }).click();
  await page.getByRole('button', { name: 'Saved example', exact: true }).waitFor();
  for (const width of [320, 600]) {
    await page.setViewportSize({ width, height: 900 });
    await page.screenshot({ path: `output/premium-ui/preview-${width}.png`, fullPage: true });
    if (await page.evaluate(() => document.documentElement.scrollWidth > innerWidth)) throw Error(`Overflow at ${width}px`);
  }
  await browser.close();
  if (errors.length) throw Error(errors.join('\n'));
  console.log('Preview navigation/theme/result tabs/save and 320/600px checks passed.');
})().catch(async error => { console.error(error); if (browser) await browser.close(); process.exitCode = 1; });
