// 控制日出/日落视图切换
const root = document.body, titleEl = document.getElementById('title'), btn = document.getElementById('btn');
let isSunrise = true;
btn.addEventListener('click', () => {
  isSunrise = !isSunrise;
  root.className = isSunrise ? 'sunrise' : 'sunset';
  titleEl.textContent = isSunrise ? '日出 · SUNRISE' : '日落 · SUNSET';
});
