<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import request from '@/request'

interface ModelUsage {
  model: string
  started: number
  success: number
  failed: number
  input: number
  output: number
  tokens: number
  latencyMs: number | null
}
interface Overview {
  timestamp: number
  cpu: number | null
  heapUsed: number
  heapMax: number
  httpMs: number | null
  models: ModelUsage[]
}
const data = ref<Overview>()
const selected = ref('')
const auto = ref(true)
const busy = ref(false)
const error = ref('')
const samples = ref<Overview[]>([])
const abort = new AbortController()
let interval: number
async function refresh() {
  if (busy.value) return
  busy.value = true
  try {
    const { data: response } = await request.get<{ code: number; data: Overview; message: string }>(
      '/admin/monitor/overview', { signal: abort.signal, timeout: 8000 },
    )
    if (response.code !== 0) throw new Error(response.message)
    const snapshot = response.data
    // Backend serializes long fields as strings to preserve database IDs.
    snapshot.models = snapshot.models.map(r => ({
      model: r.model, started: Number(r.started), success: Number(r.success),
      failed: Number(r.failed), input: Number(r.input), output: Number(r.output),
      tokens: Number(r.tokens), latencyMs: r.latencyMs,
    }))
    if (!snapshot.models.some(r => r.model === selected.value)) selected.value = ''
    data.value = snapshot
    samples.value = [...samples.value.slice(-29), snapshot]
    error.value = ''
  } catch (e) {
    if (!abort.signal.aborted) error.value = (e as Error).message || '监控数据加载失败'
  } finally {
    busy.value = false
  }
}
onMounted(() => {
  void refresh()
  interval = window.setInterval(() => { if (auto.value && !document.hidden) void refresh() }, 10000)
})
onUnmounted(() => { clearInterval(interval); abort.abort() })
const rows = computed(() => (data.value?.models || []).filter(r => !selected.value || r.model === selected.value))
const total = (key: 'success' | 'failed' | 'started' | 'tokens') => rows.value.reduce((n, r) => n + r[key], 0)
const rate = (s: number, f: number) => s + f ? (s / (s + f) * 100).toFixed(1) + '%' : '—'
const ms = (n: number | null) => n === null ? '—' : n.toFixed(1) + ' ms'
const pct = (v: number | null) => v === null ? '—' : (v * 100).toFixed(1) + '%'
const clock = (t: number) => new Date(Number(t)).toLocaleTimeString('zh-CN', { hour12: false })
</script>

<template>
  <section class="monitor">
    <div class="monitor-head">
      <div><h1>系统监控</h1><p>当前后端实例 · 自启动以来的累计值<span v-if="data"> · 更新于 {{ clock(data.timestamp) }}</span></p></div>
      <a-space><a-switch v-model:checked="auto" />每 10 秒刷新<a-button :loading="busy" @click="refresh">立即刷新</a-button></a-space>
    </div>
    <a-alert v-if="error" type="warning" :message="error" description="暂时无法更新，已显示的数据保留上次采样值。" show-icon />
    <template v-if="data">
      <div class="tiles">
        <div>进程 CPU<strong>{{ pct(data.cpu) }}</strong></div>
        <div>JVM 已用堆 / 上限<strong>{{ Math.round(data.heapUsed / 1048576) }} / {{ Math.round(data.heapMax / 1048576) }} MB</strong></div>
        <div>HTTP 平均响应时间<strong>{{ ms(data.httpMs) }}</strong></div>
        <div>CPU 近期采样<div class="bars">
          <span v-for="(s,i) in samples" :key="i" :title="clock(s.timestamp)+' · '+pct(s.cpu)" :style="{height: s.cpu == null ? '0' : Math.max(3,100*s.cpu)+'%'}"></span>
        </div></div>
      </div>
      <div class="monitor-head">
        <h2>模型调用</h2>
        <a-select v-model:value="selected" aria-label="筛选模型" style="min-width: 185px; max-width: 100%">
          <a-select-option value="">全部模型</a-select-option>
          <a-select-option v-for="m in data.models" :key="m.model" :value="m.model">{{ m.model }}</a-select-option>
        </a-select>
      </div>
      <div class="tiles">
        <div>发起请求<strong>{{ total('started') }}</strong></div>
        <div>已完成请求成功率<strong>{{ rate(total('success'), total('failed')) }}</strong></div>
        <div>失败请求<strong>{{ total('failed') }}</strong></div>
        <div>累计 Token<strong>{{ total('tokens').toLocaleString() }}</strong></div>
      </div>
      <div v-if="rows.length" class="grid">
        <table><thead><tr><th>模型</th><th>成功 / 失败</th><th>成功率</th><th>平均耗时</th><th>输入 Token</th><th>输出 Token</th></tr></thead>
          <tbody><tr v-for="r in rows" :key="r.model"><td>{{ r.model }}</td><td>{{ r.success }} / {{ r.failed }}</td><td>{{ rate(r.success,r.failed) }}</td><td>{{ ms(r.latencyMs) }}</td><td>{{ r.input }}</td><td>{{ r.output }}</td></tr></tbody>
        </table>
      </div>
      <a-empty v-else description="当前实例尚未记录模型请求。发起一次真实生成后，可在这里查看统计。" />
      <p>数据来自 Micrometer。一次生成可能调用模型多次。成功率只统计已完成请求，Token 以模型上报为准。历史趋势请在 Grafana 查看。</p>
    </template>
    <a-skeleton v-else-if="busy" active />
  </section>
</template>
<style scoped>
.monitor{max-width:1180px;margin:24px auto;padding:0 18px;color:#14263a}
.monitor-head{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap}
h1,h2{margin:0;font-weight:650}h1{font-size:26px}h2{font-size:20px}
p{color:#596a80;font-size:13px;margin:10px 0 15px}
.tiles{display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:15px;margin:16px 0 28px}
.tiles>div,.grid{border:1px solid #dfe6ee;border-radius:13px;background:white}
.tiles>div{padding:18px;color:#596a80}.tiles strong{display:block;color:#153b65;font-size:23px;margin-top:9px;font-variant-numeric:tabular-nums}
.bars{height:35px;margin-top:9px;display:flex;align-items:end;gap:2px}.bars span{background:#357bd3;width:3%;border-radius:3px}
.grid{overflow:auto}table{width:100%;white-space:nowrap;border-collapse:collapse}th,td{text-align:right;padding:14px;border-bottom:1px solid #edf1f5}th{background:#f4f8fd}th:first-child,td:first-child{text-align:left}
</style>
