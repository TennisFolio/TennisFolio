// Capture-only helper: no scripted clicks, input, or form submissions.
const fs = require('node:fs/promises');
const path = require('node:path');
const { pathToFileURL } = require('node:url');
const { createRequire } = require('node:module');

const HELP = `Usage: node capture.cjs (--url URL --ready SELECTOR | --file HTML) [options]
  --widths 320,375,768,1280   Viewport widths, comma separated
  --height 900               Viewport height
  --out DIRECTORY            New output directory (must not already exist)
  --playwright MODULE_PATH   Installed playwright module/package directory
  --storage-state FILE       Authorized Playwright auth state; never copied
  --timeout 15000            Navigation/readiness timeout in milliseconds
  --help                    Print usage without opening a browser

Run from the repository root. No dependency installation or server startup.
Live pages require --ready: a selector identifying the loaded target screen.
Outputs screenshots and observations.json; CAPTURED is not a visual/flow PASS.`;

function parseOptions(args) {
  if (args.includes('--help')) return null;
  const allowed = new Set(['url', 'file', 'ready', 'widths', 'height', 'out', 'playwright', 'storage-state', 'timeout']);
  const options = {};
  for (let i = 0; i < args.length; i += 2) {
    const key = args[i].slice(2);
    if (!args[i].startsWith('--') || !allowed.has(key) || !args[i + 1] || args[i + 1].startsWith('--') || key in options) {
      throw new Error('Invalid arguments. Use --help.');
    }
    options[key] = args[i + 1];
  }
  if (Boolean(options.url) === Boolean(options.file)) throw new Error('Provide exactly one of --url or --file.');
  if (options.url) {
    const url = new URL(options.url);
    if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password) throw new Error('Use an HTTP(S) URL without credentials.');
    if (!options.ready) throw new Error('Live capture requires --ready for the loaded target screen.');
  }
  options.widths = [...new Set((options.widths || '320,375,768,1280').split(',').map(Number))];
  options.height = Number(options.height || 900);
  options.timeout = Number(options.timeout || 15000);
  if (!options.widths.length || options.widths.length > 20 || options.widths.some(n => !Number.isInteger(n) || n < 240 || n > 3840)
    || !Number.isInteger(options.height) || options.height < 240 || options.height > 3840
    || !Number.isInteger(options.timeout) || options.timeout < 1000 || options.timeout > 60000) {
    throw new Error('Invalid viewport or timeout. Width/height: 240..3840; timeout: 1000..60000; up to 20 widths.');
  }
  return options;
}

function findPlaywright(modulePath) {
  if (modulePath) return require(path.resolve(modulePath));
  for (const base of [process.cwd(), path.join(process.cwd(), 'src/tennisFolio')]) {
    const localRequire = createRequire(path.join(base, 'package.json'));
    for (const name of ['playwright', '@playwright/test']) {
      try { return localRequire(name); } catch (error) {
        if (error.code !== 'MODULE_NOT_FOUND') throw error;
      }
    }
  }
  throw new Error('Playwright is unavailable. Provide --playwright pointing to an existing installation.');
}

function publicUrl(value) {
  const url = new URL(value);
  url.search = '';
  url.hash = '';
  return url.href;
}

async function main() {
  const options = parseOptions(process.argv.slice(2));
  if (!options) { console.log(HELP); return; }
  if (options.file) await fs.access(path.resolve(options.file));
  if (options['storage-state']) await fs.access(path.resolve(options['storage-state']));
  const { chromium } = findPlaywright(options.playwright);
  const browser = await chromium.launch({ headless: true });
  try {
    const out = path.resolve(options.out || path.join('qa-artifacts', `ui-qa-${new Date().toISOString().replace(/[:.]/g, '-')}`));
    await fs.mkdir(path.dirname(out), { recursive: true });
    await fs.mkdir(out); // Fail on collision; preserve earlier evidence.
    const target = options.url || pathToFileURL(path.resolve(options.file)).href;
    const report = { mode: options.file ? 'static-html' : 'live-browser', target: publicUrl(target), captures: [] };
    const writeReport = () => fs.writeFile(path.join(out, 'observations.json'), JSON.stringify(report, null, 2));
    for (const width of options.widths) {
      const context = await browser.newContext({
        viewport: { width, height: options.height }, deviceScaleFactor: 1,
        reducedMotion: 'reduce',
        ...(options['storage-state'] ? { storageState: path.resolve(options['storage-state']) } : {}),
      });
      const page = await context.newPage();
      let runtimeErrors = 0;
      let consoleErrors = 0;
      let failedRequests = 0;
      let httpErrors = 0;
      page.on('pageerror', () => runtimeErrors++);
      page.on('console', message => { if (message.type() === 'error') consoleErrors++; });
      page.on('requestfailed', () => failedRequests++);
      page.on('response', response => { if (response.status() >= 400) httpErrors++; });
      const result = { width, height: options.height, status: 'BLOCKED' };
      try {
        page.setDefaultTimeout(options.timeout);
        const response = await page.goto(target, { waitUntil: 'load', timeout: options.timeout });
        result.httpStatus = response?.status() ?? null;
        if (response && !response.ok()) throw new Error('DocumentHttpError');
        if (options.ready) await page.locator(options.ready).first().waitFor({ state: 'visible' });
        await page.waitForFunction(() => document.fonts.status === 'loaded', null, { timeout: options.timeout });
        result.finalUrl = publicUrl(page.url());
        result.observations = await page.evaluate(() => {
          const describe = element => element.tagName.toLowerCase() + [...element.classList].slice(0, 3).map(name => '.' + name).join('');
          const elements = [...document.body.querySelectorAll('*')];
          return {
            documentWidth: document.documentElement.scrollWidth,
            horizontalOverflow: document.documentElement.scrollWidth > innerWidth + 1,
            outsideViewport: elements.filter(element => {
              const rect = element.getBoundingClientRect();
              return rect.width > 0 && rect.height > 0 && (rect.right > innerWidth + 1 || rect.left < -1);
            }).slice(0, 20).map(describe),
            horizontalScrollContainers: elements.filter(element => {
              const style = getComputedStyle(element);
              return ['auto', 'scroll'].includes(style.overflowX) && element.clientWidth > 0 && element.scrollWidth > element.clientWidth + 1;
            }).slice(0, 20).map(describe),
            fontsStatus: document.fonts.status,
          };
        });
        result.screenshot = `screen-${width}x${options.height}.png`;
        await page.screenshot({ path: path.join(out, result.screenshot), fullPage: true, animations: 'disabled' });
        result.status = 'CAPTURED';
      } catch (error) {
        // Avoid persisting URL query strings, console text, tokens, or field values.
        result.reason = error.name === 'TimeoutError' ? 'Navigation/readiness timeout' : 'Navigation/capture error';
      } finally {
        result.errors = { runtimeErrors, consoleErrors, failedRequests, httpErrors };
        report.captures.push(result);
        await context.close();
        await writeReport();
      }
      console.log(JSON.stringify({ width, status: result.status, horizontalOverflow: result.observations?.horizontalOverflow }));
    }
    console.log(`Evidence: ${out}`);
    if (report.captures.some(result => result.status === 'BLOCKED')) process.exitCode = 1;
  } finally { await browser.close(); }
}

main().catch(() => {
  console.error('Capture setup failed. Check --help, dependencies, browser installation, file paths, and output directory permissions. No automatic installation was attempted.');
  process.exitCode = 1;
});
