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
        constructor() {
          super()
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
      let data = path.endsWith('/user/get/login')
        ? { id: '23', userName: 'QA', userRole: 'user' }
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
    await p.locator('textarea').first().fill('regression')
    await p.locator('textarea').first().press('Enter')
    await p.waitForFunction(() => !!window.stream)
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
    assert.deepEqual(errors, [])
  } finally {
    await b.close()
  }
})().catch((e) => {
  console.error(e)
  process.exitCode = 1
})
