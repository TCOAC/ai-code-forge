<script setup lang="ts">
import { ref, reactive, onMounted, watch, nextTick, computed } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { useLoginUserStore } from '@/stores/loginUser'
import { addApp, listMyAppVoByPage, listGoodAppVoByPage } from '@/api/appController'
import { getDeployUrl } from '@/config/env'
import AppCard from '@/components/AppCard.vue'
import WorkflowDemo from '@/components/WorkflowDemo.vue'
import DemoGallery from '@/components/DemoGallery.vue'

const router = useRouter()
const loginUserStore = useLoginUserStore()

// 用户提示词
const draftKey = 'forge:prompt'
const userPrompt = ref(sessionStorage.getItem(draftKey) || '')
const editor = ref<HTMLTextAreaElement>()
watch(userPrompt, (value) => sessionStorage.setItem(draftKey, value))

const examples = [
  {
    id: 'html',
    title: '云端明信片',
    type: 'HTML 单页',
    prompt:
      '制作一张深色的 SKYDIVE 电子明信片，使用渐变夜空、白色山脉剪影和居中标题，用一个 HTML 文件实现。',
  },
  {
    id: 'multi_file',
    title: '日出与日落',
    type: '多文件网站',
    prompt:
      '用独立的 HTML、CSS 和 JavaScript 文件创建一个日出主题的风景网站，可以一键切换日出和日落。',
  },
  {
    id: 'vue_project',
    title: '云端影展',
    type: 'Vue 应用',
    prompt:
      '用 Vue 3 开发一个在线影展，展示渐变色作品卡片，支持搜索、收藏、取消收藏和查看收藏列表。',
  },
]
const active = ref<(typeof examples)[number]>()

const creating = ref(false)
const runningWorkflow = ref(false)
const showWorkflow = import.meta.env.VITE_WORKFLOW_ENABLED !== 'false'

const sourceFile = ref('')
const sourceText = ref('')
const files = computed(() =>
  active.value?.id === 'vue_project'
    ? ['src/App.vue']
    : active.value?.id === 'multi_file'
      ? ['index.html', 'style.css', 'script.js']
      : ['index.html'],
)
watch(active, () => {
  sourceFile.value = ''
})
watch(sourceFile, async (file, _, onCleanup) => {
  if (!file || !active.value) return
  const controller = new AbortController()
  onCleanup(() => controller.abort())
  sourceText.value = '加载中…'
  try {
    const path = active.value.id === 'vue_project' ? 'App.vue.txt' : file
    const res = await fetch('/examples/' + active.value.id + '/' + path, {
      signal: controller.signal,
    })
    if (!res.ok) throw new Error()
    const content = await res.text()
    if (!controller.signal.aborted) sourceText.value = content
  } catch {
    if (!controller.signal.aborted) sourceText.value = '源码预览暂不可用，请下载源码查看。'
  }
})
// 我的应用数据
const myApps = ref<API.AppVO[]>([])
const myAppsPage = reactive({
  current: 1,
  pageSize: 6,
  total: 0,
})

// 精选应用数据
const featuredApps = ref<API.AppVO[]>([])
const featuredAppsPage = reactive({
  current: 1,
  pageSize: 6,
  total: 0,
})

// 设置提示词
const setPrompt = (prompt: string) => {
  active.value = undefined
  userPrompt.value = prompt
  nextTick(() => {
    editor.value?.focus()
    editor.value?.scrollIntoView({ block: 'center', behavior: 'smooth' })
  })
}

// 创建应用
const createApp = async () => {
  if (creating.value || runningWorkflow.value) return
  if (!userPrompt.value.trim()) {
    message.warning('请输入应用描述')
    return
  }

  if (!loginUserStore.loginUser.id) {
    message.info('已保留描述，登录后可继续生成')
    await router.push('/user/login')
    return
  }

  creating.value = true
  try {
    const res = await addApp({
      initPrompt: userPrompt.value.trim(),
    })

    if (res.data.code === 0 && res.data.data) {
      sessionStorage.removeItem(draftKey)
      message.success('应用创建成功')
      // 跳转到对话页面，确保ID是字符串类型
      const appId = String(res.data.data)
      await router.push(`/app/chat/${appId}`)
    } else {
      message.error('创建失败：' + res.data.message)
    }
  } catch (error) {
    console.error('创建应用失败：', error)
    message.error('创建失败，请重试')
  } finally {
    creating.value = false
  }
}

// 加载我的应用
const loadMyApps = async () => {
  if (!loginUserStore.loginUser.id) {
    return
  }

  try {
    const res = await listMyAppVoByPage({
      pageNum: myAppsPage.current,
      pageSize: myAppsPage.pageSize,
      sortField: 'createTime',
      sortOrder: 'desc',
    })

    if (res.data.code === 0 && res.data.data) {
      myApps.value = res.data.data.records || []
      myAppsPage.total = Number(res.data.data.totalRow ?? 0)
    }
  } catch (error) {
    console.error('加载我的应用失败：', error)
  }
}

// 加载精选应用
const loadFeaturedApps = async () => {
  try {
    const res = await listGoodAppVoByPage({
      pageNum: featuredAppsPage.current,
      pageSize: featuredAppsPage.pageSize,
      sortField: 'createTime',
      sortOrder: 'desc',
    })

    if (res.data.code === 0 && res.data.data) {
      featuredApps.value = res.data.data.records || []
      featuredAppsPage.total = Number(res.data.data.totalRow ?? 0)
    }
  } catch (error) {
    console.error('加载精选应用失败：', error)
  }
}

// 查看对话
const viewChat = (appId: string | number | undefined) => {
  if (appId) {
    router.push(`/app/chat/${appId}?view=1`)
  }
}

// 查看作品
const viewWork = (app: API.AppVO) => {
  if (app.deployKey) {
    const url = getDeployUrl(app.deployKey)
    window.open(url, '_blank')
  }
}

onMounted(() => {
  Promise.allSettled([loadFeaturedApps(), loadMyApps()]).then(() => {
    const hash = router.currentRoute.value.hash
    if (hash === '#works' || hash === '#examples' || hash === '#featured')
      nextTick(() => document.getElementById(hash.slice(1))?.scrollIntoView())
  })
})
</script>

<template>
  <div id="homePage">
    <div class="container">
      <!-- 网站标题和描述 -->
      <div class="hero-section">
        <h1 class="hero-title">AI 应用生成平台</h1>

        <p class="hero-description">描述你的想法，生成可编辑、可下载、可发布的网站。</p>
      </div>
      <div class="input-section">
        <textarea
          v-model="userPrompt"
          ref="editor"
          aria-label="应用描述"
          placeholder="想做一个什么样的网站？例如，帮我做一个旅行摄影作品集…"
          rows="3"
          maxlength="1000"
          @keydown.ctrl.enter.prevent="createApp"
        />
        <div class="input-actions">
          <span>{{ userPrompt.length }} / 1000</span>
          <a-space :size="8">
            <WorkflowDemo
              v-if="showWorkflow"
              :prompt="userPrompt"
              :disabled="creating"
              @busy="runningWorkflow = $event"
            />
            <a-button
              type="primary"
              size="large"
              @click="createApp"
              :loading="creating"
              :disabled="runningWorkflow"
              >开始生成 ↑</a-button
            ></a-space
          >
        </div>
      </div>
      <!-- 快捷按钮 -->
      <div class="quick-actions">
        <a-button
          type="default"
          @click="
            setPrompt(
              '创建一个现代化的个人博客网站，包含文章列表、详情页、分类标签、搜索功能、评论系统和个人简介页面。采用简洁的设计风格，支持响应式布局，文章支持Markdown格式，首页展示最新文章和热门推荐。',
            )
          "
          >个人博客网站</a-button
        >
        <a-button
          type="default"
          @click="
            setPrompt(
              '设计一个专业的企业官网，包含公司介绍、产品服务展示、新闻资讯、联系我们等页面。采用商务风格的设计，包含轮播图、产品展示卡片、团队介绍、客户案例展示，支持多语言切换和在线客服功能。',
            )
          "
          >企业官网</a-button
        >
        <a-button
          type="default"
          @click="
            setPrompt(
              '构建一个功能完整的在线商城，包含商品展示、购物车、用户注册登录、订单管理、支付结算等功能。设计现代化的商品卡片布局，支持商品搜索筛选、用户评价、优惠券系统和会员积分功能。',
            )
          "
          >在线商城</a-button
        >
        <a-button
          type="default"
          @click="
            setPrompt(
              '制作一个精美的作品展示网站，适合设计师、摄影师、艺术家等创作者。包含作品画廊、项目详情页、个人简历、联系方式等模块。采用瀑布流或网格布局展示作品，支持图片放大预览和作品分类筛选。',
            )
          "
          >作品展示网站</a-button
        >
      </div>

      <div v-if="myApps.length" id="works" class="section">
        <h2 class="section-title">我的作品</h2>
        <div class="app-grid">
          <AppCard
            v-for="app in myApps"
            :key="app.id"
            :app="app"
            @view-chat="viewChat"
            @view-work="viewWork"
          />
        </div>
        <div class="pagination-wrapper" v-if="myAppsPage.total > myAppsPage.pageSize">
          <a-pagination
            v-model:current="myAppsPage.current"
            v-model:page-size="myAppsPage.pageSize"
            :total="myAppsPage.total"
            :show-size-changer="false"
            :show-total="(total: number) => `共 ${total} 个应用`"
            @change="loadMyApps"
          />
        </div>
      </div>

      <section class="section" id="examples">
        <div class="section-head">
          <h2 class="section-title">示例作品</h2>
          <span>点击预览 · 无需登录</span>
        </div>
        <div class="app-grid">
          <article class="example" v-for="sample in examples" :key="sample.id">
            <button class="cover" :aria-label="'预览' + sample.title" @click="active = sample">
              <img :src="'/examples/' + sample.id + '.png'" :alt="sample.title" />
              <span>查看演示 ↗</span>
            </button>
            <div class="caption">
              <div>
                <h3>{{ sample.title }}</h3>
                <small>{{ sample.type }}</small>
              </div>
              <a-button @click="setPrompt(sample.prompt)">使用同款</a-button>
            </div>
          </article>
        </div>
      </section>
      <div v-if="!myApps.length" id="works" class="section mine">
        <h2 class="section-title">我的作品</h2>
        <RouterLink v-if="!loginUserStore.loginUser.id" to="/user/login"
          >登录后查看作品，继续编辑与发布 →</RouterLink
        >
        <button v-else @click="editor?.focus()">
          从上方示例选择「使用同款」，开始创建第一个作品 ↑
        </button>
      </div>
      <a-modal
        :transition-name="''"
        :open="!!active"
        :title="active?.title"
        width="980px"
        :destroy-on-close="true"
        @cancel="active = undefined"
      >
        <div v-if="active" class="source-files">
          <button :aria-pressed="!sourceFile" @click="sourceFile = ''">运行预览</button>
          <button
            v-for="file in files"
            :key="file"
            :aria-pressed="sourceFile === file"
            @click="sourceFile = file"
          >
            {{ file }}
          </button>
        </div>
        <pre v-if="sourceFile" class="preview-stage source-code">{{ sourceText }}</pre>
        <div v-if="active" v-show="!sourceFile" class="preview-stage">
          <DemoGallery v-if="active.id === 'vue_project'" />
          <iframe
            v-else
            sandbox="allow-scripts"
            :title="active.title"
            :src="'/examples/' + active.id + '/index.html'"
          ></iframe>
        </div>
        <template #footer
          ><a-space v-if="active">
            <a :href="'/examples/' + active.id + '.zip'" download>下载源码</a>
            <a-button type="primary" @click="setPrompt(active.prompt)">使用同款</a-button>
          </a-space></template
        >
      </a-modal>
      <div id="featured" class="section">
        <h2 class="section-title">精选案例</h2>
        <a-empty v-if="!featuredApps.length" description="暂无精选案例，管理员可在应用管理中设置精选。">
          <a href="#examples">浏览示例作品</a>
        </a-empty>
        <div class="featured-grid">
          <AppCard
            v-for="app in featuredApps"
            :key="app.id"
            :app="app"
            :featured="true"
            @view-chat="viewChat"
            @view-work="viewWork"
          />
        </div>
        <div class="pagination-wrapper" v-if="featuredAppsPage.total > featuredAppsPage.pageSize">
          <a-pagination
            v-model:current="featuredAppsPage.current"
            v-model:page-size="featuredAppsPage.pageSize"
            :total="featuredAppsPage.total"
            :show-size-changer="false"
            :show-total="(total: number) => `共 ${total} 个案例`"
            @change="loadFeaturedApps"
          />
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
@media (max-width: 440px) {
  .input-actions > span {
    display: none;
  }
  .input-actions {
    justify-content: flex-end !important;
  }
}

.source-files {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin: 14px 0;
}
.source-files button {
  padding: 6px 11px;
  border: none;
  border-radius: 8px;
  color: #394565;
  background: #f4f6fc;
  cursor: pointer;
  font-size: 14px;
}
.source-files button[aria-pressed='true'] {
  background: #4558df;
  color: white;
}
.preview-stage.source-code {
  background: #111b36;
  color: #d4ebff;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  font:
    14px/1.7 Consolas,
    monospace;
  padding: 20px;
}

#homePage {
  min-height: calc(100vh - 64px);
  padding: clamp(35px, 5vh, 78px) 20px 60px;
  background:
    linear-gradient(#fff0 30%, #f6f9ff 95%),
    linear-gradient(#4670dd09 1px, transparent 1px) 0 0/32px 32px,
    linear-gradient(90deg, #4670dd09 1px, transparent 1px) 0 0/32px 32px,
    radial-gradient(ellipse at 80% 35%, #e5e1ff, transparent 52%),
    radial-gradient(ellipse at 22% 38%, #d9f1ff, transparent 49%),
    #f3f6ff;
  color: #17264b;
}
.container {
  max-width: 1080px;
  margin: auto;
}
.hero-section {
  text-align: center;
}
.hero-title {
  font-weight: 800;
  font-size: clamp(30px, 4vw, 46px);
  line-height: 1.28;
  letter-spacing: 1px;
  background: linear-gradient(110deg, #336ff4 25%, #884ae7 65%, #5c78f5);
  background-clip: text;
  color: transparent;
  margin: 0;
}
.hero-description {
  font-size: 16px;
  margin: 12px 0 26px;
  color: #5b6b85;
}
.input-section {
  margin: auto;
  max-width: 780px;
  padding: 20px 20px 16px;
  border: 1px solid #fff;
  border-radius: 19px;
  background: white;
  box-shadow: 0 12px 42px #334b8421;
}
.input-section:focus-within {
  border-color: #9dabfa;
}
textarea {
  font: inherit;
  font-size: 16px;
  line-height: 1.6;
  outline: none;
  resize: none;
  width: 100%;
  border: none;
  color: #273353;
}
textarea::placeholder {
  color: #8995ae;
}
.input-actions,
.section-head,
.caption {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.input-actions {
  font-size: 12px;
  color: #75839d;
}
.input-actions button.ant-btn-primary {
  border-radius: 11px;
  background: #4164ef;
  font-size: 15px;
}
.quick-actions {
  display: flex;
  justify-content: center;
  flex-wrap: wrap;
  gap: 10px;
  margin: 18px auto 34px;
}
.quick-actions button {
  background: #ffffffc9;
  border-color: #dfe6fa;
  border-radius: 24px;
  color: #475778;
}
.quick-actions button:hover {
  color: #3459df;
  border-color: #7998ff;
}
.section {
  margin-top: 28px;
}
.section-title {
  font-weight: 700;
  font-size: 23px;
  color: #17264b;
  margin: 0;
}
.section-head span,
.caption small {
  font-size: 13px;
  color: #63728c;
}
.app-grid,
.featured-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 22px;
  margin-top: 15px;
}
.example {
  background: white;
  border-radius: 16px;
  box-shadow: 0 7px 26px #1c345410;
  overflow: hidden;
  border: 1px solid #e0e7fa;
}
.cover {
  position: relative;
  display: block;
  border: 0;
  padding: 0;
  width: 100%;
  cursor: pointer;
  overflow: hidden;
  aspect-ratio: 1.95;
}
.cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: top;
  transition: transform 0.25s;
}
.cover:hover img {
  transform: scale(1.045);
}
.cover span {
  position: absolute;
  bottom: 10px;
  right: 12px;
  border-radius: 16px;
  background: #091636b0;
  padding: 4px 11px;
  color: white;
  font-size: 12px;
}
.caption {
  padding: 14px 16px;
}
.caption h3 {
  margin: 0 0 3px;
  font-size: 17px;
  color: #16223e;
}
.caption button {
  color: #4055cc;
  border-color: #dfe5fb;
  border-radius: 8px;
}
.mine a,
.mine button {
  display: block;
  padding: 10px 0;
  color: #4357b9;
  border: 0;
  background: none;
  cursor: pointer;
}
.preview-stage {
  height: min(60vh, 600px);
  overflow: auto;
  background: #f8f9ff;
  border-radius: 10px;
}
.preview-stage iframe {
  width: 100%;
  height: 100%;
  border: 0;
}
.pagination-wrapper {
  text-align: center;
  margin-top: 20px;
}
@media (max-width: 760px) {
  .app-grid,
  .featured-grid {
    grid-template-columns: 1fr;
  }
  .hero-description {
    font-size: 14px;
  }
  .quick-actions {
    gap: 7px;
  }
  .quick-actions button {
    font-size: 13px;
    padding: 0 10px;
  }
  .section-title {
    font-size: 20px;
  }
  .input-section {
    padding: 14px;
  }
  .section-head span {
    font-size: 12px;
  }
}
</style>
