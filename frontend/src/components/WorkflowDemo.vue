<script setup lang="ts">
import { ref, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { API_BASE_URL, getStaticPreviewUrl } from '@/config/env'
import { useLoginUserStore } from '@/stores/loginUser'

const props = defineProps<{ prompt: string; disabled: boolean }>()
const emit = defineEmits<{ busy: [boolean] }>()
const store = useLoginUserStore()
const router = useRouter()
const open = ref(false)
const working = ref(false)
const stages = ref<string[]>([])
const warning = ref('')
const preview = ref('')
const description = ref('')
let request: AbortController | undefined
function reset() {
  if (working.value) return
  preview.value = ''
  warning.value = ''
  stages.value = []
  description.value = props.prompt.trim()
}
function show() {
  if (!store.loginUser.id) {
    void router.push('/user/login')
    return
  }
  if (!working.value && !preview.value && !warning.value) {
    description.value = props.prompt.trim()
    preview.value = ''
    warning.value = ''
    stages.value = []
  }
  open.value = true
}
function handle(frame: string) {
  const lines = frame.split('\n')
  const event = lines
    .find((x) => x.startsWith('event:'))
    ?.slice(6)
    .trim()
  const body = lines
    .filter((x) => x.startsWith('data:'))
    .map((x) => x.slice(5).trimStart())
    .join('\n')
  if (!event || !body) return
  const data = JSON.parse(body)
  if (event === 'business-error' || event === 'workflow_error')
    throw new Error(data.message || '生成失败')
  if (
    event === 'step_completed' &&
    data.currentStep &&
    stages.value[stages.value.length - 1] !== data.currentStep
  )
    stages.value.push(data.currentStep)
  if (event === 'workflow_completed') {
    if (
      !['html', 'multi_file', 'vue_project'].includes(data.generationType) ||
      !/^\d+$/.test(data.generationId)
    )
      throw new Error('工作流没有返回有效的预览地址')
    preview.value = getStaticPreviewUrl(data.generationType, String(data.generationId))
  }
}
async function run() {
  if (working.value || !description.value.trim()) return
  working.value = true
  emit('busy', true)
  stages.value = []
  warning.value = ''
  preview.value = ''
  request = new AbortController()
  try {
    const response = await fetch(API_BASE_URL + '/workflow/execute-flux', {
      method: 'POST',
      credentials: 'include',
      signal: request.signal,
      headers: { Accept: 'text/event-stream' },
      body: new URLSearchParams({ prompt: description.value.trim() }),
    })
    if (
      !response.ok ||
      !response.body ||
      !response.headers.get('content-type')?.includes('text/event-stream')
    )
      throw new Error('工作流服务不可用，请检查单体后端和登录状态')
    const reader = response.body.getReader()
    let buffer = ''
    const decoder = new TextDecoder()
    while (true) {
      const { value, done } = await reader.read()
      buffer += decoder.decode(value, { stream: !done })
      const events = buffer.replace(/\r\n/g, '\n').split('\n\n')
      buffer = events.pop() || ''
      events.forEach(handle)
      if (done) break
    }
    if (buffer.trim()) handle(buffer)
    if (!preview.value) throw new Error('连接已结束，未收到生成结果。')
  } catch (error) {
    warning.value = error instanceof Error ? error.message : '工作流执行失败'
  } finally {
    working.value = false
    emit('busy', false)
  }
}
onBeforeUnmount(() => request?.abort())
</script>
<template>
  <a-button class="workflow-entry" :disabled="disabled" @click="show">{{
    working ? '查看进度' : preview ? '查看成果' : 'AI 工作流'
  }}</a-button>
  <a-modal
    v-model:open="open"
    :title="preview ? '工作流预览' : 'AI 工作流'"
    :width="preview ? 960 : 580"
    :mask-closable="false"
    :closable="!working"
    :keyboard="!working"
  >
    <p>按需收集素材、优化描述、生成代码并质检。适合带 Logo 的单页或网站原型。</p>
    <a-textarea
      v-if="!preview"
      v-model:value="description"
      :disabled="working"
      :maxlength="1000"
      :rows="4"
      placeholder="描述网站需求，也可以使用下方示例"
    />
    <a-button
      v-if="!working && !preview"
      type="link"
      @click="
        description =
          '生成单文件 HTML 品牌名片。请生成一个蓝色山峰 Logo，页面仅展示 Logo 和标题 SKYDIVE，使用内联 CSS，无外部依赖。'
      "
      >填入 Logo 名片示例</a-button
    >
    <p v-if="!preview" class="note">
      运行将调用真实模型，可能产生费用。本次结果可在离开首页前重复查看，不会加入「我的作品」。
    </p>
    <div v-if="stages.length" class="stages" aria-live="polite">{{ stages.join(' → ') }}</div>
    <a-alert v-if="warning" type="error" :message="warning" show-icon />
    <iframe
      v-if="preview"
      title="工作流成果"
      :src="preview"
      sandbox="allow-scripts"
      referrerpolicy="no-referrer"
    ></iframe>
    <template #footer>
      <a-button v-if="preview || warning" @click="reset">新建工作流</a-button>
      <a-button @click="open = false">{{ working ? '后台运行' : '关闭' }}</a-button>
      <a-button
        v-if="!preview"
        type="primary"
        :disabled="!description.trim()"
        :loading="working"
        @click="run"
        >{{ working ? '生成中' : '运行工作流' }}</a-button
      >
    </template>
  </a-modal>
</template>
<style scoped>
.workflow-entry {
  color: #4f50c5;
  border-color: #dbe1fe;
  border-radius: 10px;
  height: 40px;
}
.stages {
  color: #4050bb;
  background: #f1f5ff;
  border-radius: 8px;
  padding: 12px;
  margin: 12px 0;
  line-height: 1.8;
}
.note {
  color: #65718c;
  font-size: 13px;
}
iframe {
  width: 100%;
  height: min(52vh, 520px);
  border: 1px solid #e0e7f6;
  border-radius: 14px;
}
</style>
