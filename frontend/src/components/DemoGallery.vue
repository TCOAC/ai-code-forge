<template>
  <div class="app">
    <header>
      <h1>SKYDIVE 云端影展</h1>
      <nav>
        <button :class="{ on: view === 'list' }" @click="view = 'list'">作品列表</button
        ><button :class="{ on: view === 'fav' }" @click="view = 'fav'">
          收藏({{ favs.size }})
        </button>
      </nav>
    </header>
    <input v-model="kw" placeholder="搜索作品..." class="search" />
    <div class="grid">
      <div v-for="w in filtered" :key="w.id" class="card" :style="{ background: w.bg }">
        <h3>{{ w.title }}</h3>
        <p>{{ w.desc }}</p>
        <button @click="toggle(w.id)">{{ favs.has(w.id) ? '取消收藏' : '收藏' }}</button>
      </div>
    </div>
  </div>
</template>
<script setup lang="ts">
import { ref, computed } from 'vue'
const view = ref('list'),
  kw = ref(''),
  favs = ref(new Set<number>())
const works = [
  {
    id: 1,
    title: '暮光之城',
    desc: '黄昏时分的城市天际线',
    bg: 'linear-gradient(135deg,#667eea,#764ba2)',
  },
  {
    id: 2,
    title: '深海探秘',
    desc: '蔚蓝深处的神秘世界',
    bg: 'linear-gradient(135deg,#f093fb,#f5576c)',
  },
  {
    id: 3,
    title: '极光幻境',
    desc: '北极圈内的绚丽光影',
    bg: 'linear-gradient(135deg,#4facfe,#00f2fe)',
  },
]
const filtered = computed(() =>
  works
    .filter((w) => w.title.includes(kw.value) || w.desc.includes(kw.value))
    .filter((w) => view.value === 'list' || favs.value.has(w.id)),
)
const toggle = (id: number) => {
  if (favs.value.has(id)) favs.value.delete(id)
  else favs.value.add(id)
  favs.value = new Set(favs.value)
}
</script>
<style scoped>
* {
  margin: 0;
  box-sizing: border-box;
}
body {
  font-family: sans-serif;
  background: #f5f5f5;
  color: #333;
}
.app {
  max-width: 800px;
  margin: 0 auto;
  padding: 20px;
}
header {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}
h1 {
  color: #4a4e8a;
  font-size: 24px;
}
nav button {
  padding: 8px 16px;
  border: none;
  border-radius: 20px;
  cursor: pointer;
  margin-left: 8px;
  background: #ddd;
  color: #666;
}
nav button.on {
  background: #4a4e8a;
  color: #fff;
}
.search {
  width: 100%;
  padding: 10px 16px;
  border: 2px solid #ddd;
  border-radius: 25px;
  margin-bottom: 20px;
  font-size: 14px;
  outline: none;
}
.search:focus {
  border-color: #4a4e8a;
}
.grid {
  display: grid;
  gap: 20px;
}
.card {
  padding: 30px;
  border-radius: 16px;
  color: #fff;
  text-align: center;
}
.card h3 {
  font-size: 20px;
  margin-bottom: 8px;
}
.card p {
  opacity: 0.9;
  margin-bottom: 16px;
}
.card button {
  padding: 8px 20px;
  border: 2px solid #fff;
  background: transparent;
  color: #fff;
  border-radius: 20px;
  cursor: pointer;
}
.card button:hover {
  background: rgba(255, 255, 255, 0.2);
}
@media (max-width: 600px) {
  .card {
    padding: 20px;
  }
  h1 {
    font-size: 18px;
  }
}
</style>
