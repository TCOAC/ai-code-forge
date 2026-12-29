const { chromium } = require('playwright')
const assert = require('node:assert/strict')
;(async () => {
  const b = await chromium.launch({ channel: 'chrome', headless: true })
  try {
    const p = await b.newPage()
    p.setDefaultTimeout(18000)
    const errors = []
    p.on('pageerror', (e) => errors.push(e.message))
    await p.addInitScript(() => {
      window.EventSource = class extends EventTarget {
        constructor(url) {
          super()
          this.url = url
          window.stream = this
        }
        close() {
          this.closed = true
        }
        chunk(d) {
          this.onmessage({ data: JSON.stringify({ d }) })
        }
      }
    })
    let reads = 0
    await p.route(/^http:\/\/[^/]+\/api\//, (r) => {
      let path = new URL(r.request().url()).pathname
      if (path.startsWith('/api/static/')) {
        return r.fulfill({ contentType: 'text/html', body: '<main><h1 id="hero">First title</h1></main>' })
      }
      if (path.endsWith('/admin/monitor/overview')) {
        return r.fulfill({ json: { code: 0, data: {
          timestamp: String(Date.now()), cpu: 0.12, heapUsed: '1048576', heapMax: '2097152', httpMs: 42,
          models: [{ model: 'qa-model', started: '4', success: '3', failed: '1',
            input: '18', output: '12', tokens: '30', latencyMs: 100 }],
        } } })
      }
      let data = path.endsWith('/user/get/login')
        ? { id: '23', userName: 'QA', userRole: 'admin' }
        : path.endsWith('/app/get/vo')
          ? {
              id: new URL(r.request().url()).searchParams.get('id'),
              userId: '23',
              appName: 'Test',
              codeGenType: 'html',
            }
          : path.includes('/chatHistory/')
            ? {
                records: Array.from({ length: ++reads === 1 ? 10 : 2 }, (_, i) => ({
                  message: 'history' + reads + 'x' + i,
                  messageType: 'user',
                  createTime: '2026-01-01T12:12:12',
                })),
              }
            : {}
      return r.fulfill({ json: { code: 0, data } })
    })
    await p.goto('http://127.0.0.1:5174/app/chat/77')
    await p.locator('.load-more-container button').waitFor()
    const preview = p.locator('iframe.preview-iframe')
    const initialUrl = await preview.getAttribute('src')
    await p.getByRole('button', { name: '刷新预览' }).click()
    await p.waitForFunction(url => document.querySelector('iframe.preview-iframe')?.getAttribute('src') !== url, initialUrl)
    await p.getByRole('button', { name: '编辑模式' }).click()
    const frame = p.frameLocator('.preview-iframe')
    await frame.locator('#visual-edit-script').waitFor({ state: 'attached' })
    await frame.locator('#hero').click()
    await p.locator('.element-selector-code').getByText('h1#hero').waitFor()
    await p.locator('textarea').first().fill('regression')
    await p.locator('textarea').first().press('Enter')
    await p.waitForFunction(() => !!window.stream)
    const prompt = await p.evaluate(() => new URL(window.stream.url, location.href).searchParams.get('message'))
    assert.match(prompt, /h1#hero/)
    assert.match(prompt, /First title/)
    assert.doesNotMatch(prompt, /_forgePreview/)
    console.log('PASS Forge preview refresh and targeted edit')
    await p.evaluate(() => window.stream.chunk('first'))
    await p.locator('.load-more-container button').click()
    await p.waitForFunction(() => document.querySelectorAll('.message-item').length === 14)
    await p.evaluate(() => {
      window.stream.chunk('second')
      window.stream.dispatchEvent(new Event('done'))
    })
    await p.locator('.message-item').last().getByText('firstsecond').waitFor()
    assert(await p.evaluate(() => stream.closed))
    assert.equal(await p.locator('.message-item').count(), 14)
    console.log('PASS Forge history during streaming')
    await p.locator('textarea').first().fill('next')
    await p.locator('textarea').first().press('Enter')
    await p.waitForFunction(() => !stream.closed)
    await p.evaluate(() => {
      history.pushState({}, '', '/app/chat/78')
      dispatchEvent(new PopStateEvent('popstate'))
    })
    await p.waitForFunction(() => stream.closed)
    console.log('PASS Forge closes stream on app switch')
    await p.goto('http://127.0.0.1:5174/admin/monitor')
    await p.getByText('qa-model', { exact: true }).first().waitFor()
    await p.getByText('75.0%', { exact: true }).first().waitFor()
    await p.getByText('42.0 ms', { exact: true }).waitFor()
    console.log('PASS Forge admin monitor')
    assert.deepEqual(errors, [])
  } finally {
    await b.close()
  }
})().catch((e) => {
  console.error(e)
  process.exitCode = 1
})
