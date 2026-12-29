# ai-code-forge 运行指南

## Windows 一键启动

双击仓库根目录的 [start-ai-code-forge.cmd](start-ai-code-forge.cmd)。脚本启动单体后端、前端、Redis 和部署预览服务，健康检查通过后打开 [AI Code Forge](http://127.0.0.1:5174/)。双击 [stop-ai-code-forge.cmd](stop-ai-code-forge.cmd) 关闭服务并保留数据。已运行时可重复启动。

```powershell
.\start-ai-code-forge.cmd --no-open  # 只启动服务
.\stop-ai-code-forge.cmd
```

需要 Python 3 和 psutil（`python -m pip install psutil`）、JDK 21、Maven 3.9、Node.js 24 和 MySQL 8 工具。请将 `mysqld`、`mysql`、`mysqladmin` 加入 PATH。还需将 redis-server.exe 加入 PATH，或在本地 local-launch.json 中指定 redis_server 的路径。

新检出的仓库默认在 `.local-demo` 下初始化演示 MySQL（13308），只导入本项目的表。已有 `local-launch.json` 时，优先使用其中的 `data_dir` 和 `mysql_port`。首次启动会在依赖缺失时运行 `npm ci`。日志也在演示数据目录中。Redis 使用 16379，部署服务使用 8181。生成应用前请按下文配置模型密钥。

首次安装依赖可能需要几分钟，请等到窗口显示 `Ready`。如果安装中断，重新运行启动脚本即可。脚本会检查 npm 的安装记录和主要依赖，发现缺失或锁文件更新时重新执行 `npm ci`。如前端仍在运行，先用停止脚本关闭项目。

## 本地演示顺序

1. 从[示例作品](http://127.0.0.1:5174/#examples)查看示例，或登录后输入需求创建应用。真实生成需要模型配置，可能计费。
2. 在对话页观察流式输出。预览加载完成后点「编辑模式」，选中标题等元素，核对选择器和当前文字，再输入修改要求。生成完成后可刷新预览、下载代码或部署。
3. 从「我的作品」返回项目。管理员在「应用管理」中设置精选后，可从[精选案例](http://127.0.0.1:5174/#featured)查看对话。已部署的案例可以直接打开作品。
4. 管理员进入[系统监控](http://127.0.0.1:5174/admin/monitor)，查看当前单体实例的 CPU、JVM 堆、HTTP 平均响应时间和各模型的调用统计。页面每 10 秒采样，历史趋势请看 Grafana。进程重启后累计值清零。

## 手动启动（使用自备数据库）

准备 JDK 21、Maven 3.9、Node.js 24 和运行中的 MySQL 8（3306）。先启动 Redis，默认使用本机 6379。如已设置密码，在后端终端设置 SPRING_DATA_REDIS_PASSWORD。这里运行单体版。 以下两个终端都从仓库根目录打开。

### 终端一 · 数据库和后端

仅首次使用空库时执行两条 mysql 命令，已有数据时跳过建库和导入。

```powershell
mysql -h 127.0.0.1 -P 3306 -u root -p -e "CREATE DATABASE IF NOT EXISTS ai_code_forge CHARACTER SET utf8mb4"
mysql -h 127.0.0.1 -P 3306 -u root -p --default-character-set=utf8mb4 ai_code_forge -e "source sql/create_table.sql"
```

每次启动在仓库根目录执行以下命令，输入本机 MySQL 密码，等待日志出现 Started。

```powershell
$env:SPRING_DATASOURCE_USERNAME = 'root'
$env:SPRING_DATASOURCE_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'MySQL password' -AsSecureString)).Password
$env:SPRING_DATA_REDIS_HOST = '127.0.0.1'
$env:SPRING_DATA_REDIS_PORT = '6379'
$env:SERVER_ADDRESS = '127.0.0.1'
$env:SERVER_PORT = '8124'
mvn.cmd spring-boot:run
```

### 终端二 · 前端

```powershell
Set-Location frontend
npm.cmd ci  # 首次运行或锁文件变化后执行
$env:FORGE_API_TARGET = 'http://127.0.0.1:8124'
$env:VITE_API_BASE_URL = '/api'
npm.cmd run dev -- --host 127.0.0.1 --port 5174 --strictPort
```

打开 [首页](http://127.0.0.1:5174/)，注册并登录后查看“我的应用”。新账号的列表可以为空。 [健康检查](http://127.0.0.1:5174/api/health) 返回 code 为 0 表示前端能访问后端。若代理连接失败，检查后端是否已监听 8124。关闭时在两个终端分别按 Ctrl+C。

### 启用 AI 生成

按 [README 的 API 配置](README.md#api-配置)设置北京地域 `DASHSCOPE_API_KEY`，重启后端。路由、对话和代码生成已默认使用百炼。登录和查看应用列表无需密钥。

单体版接口文档位于 http://127.0.0.1:8124/api/doc.html 。

## 本地查看部署结果

如需在本机生成应用封面，可在启动单体后端之前设置 `$env:CODE_LOCAL_BROWSER = 'C:\Program Files\Google\Chrome\Application\chrome.exe'`。本地模式只截取 `http://127.0.0.1:8181/` 下的六位部署码页面，图片保存在 `tmp/code_output/covers/`。不设置该变量时走 Selenium 和 COS。

从项目根目录启动单体后端，再另开终端执行 `npm --prefix frontend run serve:deploy`。在应用对话页点击部署后，使用返回的链接访问已发布快照。服务仅监听 `127.0.0.1:8181`，读取 `tmp/code_deploy/<六位部署码>/`，无需安装 Nginx。只在本机预览可信的生成内容。生产环境请同时配置后端 `CODE_DEPLOY_HOST` 与前端 `VITE_DEPLOY_DOMAIN` 为独立静态站点地址。

## 微服务版

先启动 MySQL、Redis 和 Nacos（默认 `127.0.0.1:8848`）。在各服务的本地配置中设置连接信息，用户服务与应用服务共用数据库及 Redis 会话。默认用户服务与单体后端都占用 8124，同时使用时请另设端口。

在 `microservice/` 执行 `mvn.cmd -DskipTests install`，再用三个终端分别启动以下模块。先启动用户与截图服务，最后启动应用服务。

```powershell
mvn.cmd -pl forge-user spring-boot:run
mvn.cmd -pl forge-screenshot spring-boot:run
mvn.cmd -pl forge-app spring-boot:run
```

默认 HTTP 端口依次为 8124、8127、8125。用户服务和应用服务需使用同一 Redis 会话命名空间。Nacos 的连接地址、用户名和密码请通过本机环境变量 `DUBBO_REGISTRY_ADDRESS`、`DUBBO_REGISTRY_USERNAME`、`DUBBO_REGISTRY_PASSWORD` 设置。

### 同机预览与封面

在仓库根目录执行以下命令，再从同一终端启动应用服务和截图服务，或在各自的终端重复设置。两个服务和部署预览进程需要访问同一个 `tmp` 目录。

```powershell
$env:FORGE_WORKSPACE = (Get-Location).Path
$env:CODE_DEPLOY_HOST = 'http://127.0.0.1:8181'
$env:CODE_LOCAL_BROWSER = 'C:\Program Files\Google\Chrome\Application\chrome.exe'
```

本地截图只接受上述地址下已发布的六位应用路径。未设置 `CODE_LOCAL_BROWSER` 时，截图服务沿用 Selenium 和 COS，需要自行配置对象存储。跨主机部署请使用可访问的部署域名和 COS。

在 `frontend/` 目录运行 `node serve-deploy.mjs`。如果 8181 上已启动本项目的预览服务，可以复用。在另一个终端进入 `frontend/` 启动前端，端口按实际启动值填写。

```powershell
$env:FORGE_USER_TARGET = 'http://127.0.0.1:8124'
$env:FORGE_API_TARGET = 'http://127.0.0.1:8125'
$env:VITE_API_BASE_URL = '/api'
npm.cmd run dev
```

用户请求由 `/api/user/` 转发，应用、历史和预览请求发往应用服务。未设置单独的用户服务地址时，所有请求仍由单体处理。登录后创建应用，生成并部署，回到首页确认封面和访问链接均可用。

## Docker 部署

在仓库根目录用 PowerShell 执行。需要 Docker Compose v2、JDK 21、Maven 3.9 和 Node.js 24。请先确认没有为前端设置包含密钥的 Vite 变量。

```powershell
if (!(Test-Path .env)) { "DB_PASSWORD=$([guid]::NewGuid().ToString('N'))" | Set-Content .env -Encoding ascii }
mvn.cmd clean package -DskipTests
Push-Location frontend
npm.cmd ci
npm.cmd run build
Pop-Location
docker compose up -d
docker compose ps -a
```

首次启动前，在本地 `.env` 中另加一行 `DASHSCOPE_API_KEY` 并用等号填写百炼密钥。未配置时仍可验证注册、登录和应用列表。容器不会读取宿主机的 `application-local.yml`。修改环境变量后重新执行 `docker compose up -d`。

打开 [工作台](http://127.0.0.1:8081/)，等待 [健康检查](http://127.0.0.1:8081/api/health) 返回 `code=0`。可在 `.env` 设置 `PORT`。Nginx 转发流式对话，并从 `/dist/` 提供已发布应用。MySQL、Redis、生成文件和 Node 运行时分别用命名卷保存。初始化容器 `node-runtime` 显示 `Exited (0)` 属于正常情况。Vue 项目首次构建需要容器能访问 npm 仓库或已缓存全部依赖。

运行 `docker compose logs --tail 80 backend` 排查启动问题。运行 `docker compose down` 停止并保留数据，重新打包前也先停止容器。首次建库后保留原数据库密码。不要提交 `.env`，也不要分享包含环境变量的 Compose 配置输出。此配置用于本机开发，仅运行可信的生成代码。

### 在 Docker 中验证百炼生成

在宿主机的私有配置文件中设置 `DASHSCOPE_API_KEY` 后运行 `docker compose up -d --force-recreate backend frontend`。如果使用 `--env-file`，每次部署时都要指定同一份私有文件。真实请求会消耗模型额度。密钥仅供后端使用，不要把它粘贴到生成提示词里。

| 验证项 | 操作与检查 |
| --- | --- |
| 单文件 HTML | 生成一张静态海报，再要求修改副标题。刷新页面，核对两轮对话、预览和下载包中的 HTML。 |
| 多文件网站 | 要求将页面、样式、脚本分开，并提供切换日出和日落的按钮。发布后点击按钮，下载包应包含 HTML、CSS 和 JS。 |
| Vue 项目 | 生成带搜索、收藏和收藏计数的 Vue 3 画廊。发布后检查筛选、收藏切换和计数。构建子进程只接收必要的系统与 npm 配置。 |
| Logo 与 AI 质检 | 向 `POST /api/workflow/execute` 传入查询参数 `prompt`，例如「制作单文件品牌卡，生成一张蓝色山峰 Logo 并放在标题上方」。检查 `imageList`、`generationType` 与 `qualityResult.isValid`。 |

工作流为每次请求分配独立目录。质检不通过时最多自动修复一次，质检服务异常时停止。新生成的 Logo 存入 `generated` 数据卷，通过 `/api/static/logos/` 访问。将网页单独部署到其他域名时也要迁移图片并更新引用。旧页面中的临时链接不会自动改写。

## 监控

以下步骤使用本机 Prometheus 3.5 和 Grafana 11.6 的 Windows 发行包。两者均在宿主机运行。先启动 Forge，再从仓库根目录分别打开两个 PowerShell 终端。

1. 将 Prometheus 加入 PATH，运行以下命令。仓库配置每 10 秒抓取一次单体后端的 `/api/actuator/prometheus`。如使用 Docker 版，先将 `prometheus.yml` 中的 `localhost:8124` 改为 `127.0.0.1:8081` 或实际映射端口。

```powershell
prometheus.exe --config.file=prometheus.yml --storage.tsdb.path=.local-demo/prometheus --web.listen-address=127.0.0.1:9090
```

2. 在另一终端设置 Grafana 解压目录。请使用独立的测试实例，避免覆盖已有数据源。以下配置自动加载数据源和仪表盘，只允许在本机匿名查看。

```powershell
$homeDir = 'D:\tools\grafana'
$env:GF_SERVER_HTTP_ADDR = '127.0.0.1'
$env:GF_PATHS_PROVISIONING = (Resolve-Path .\monitoring\provisioning).Path
$env:FORGE_DASHBOARD_DIR = (Resolve-Path .\grafana).Path
$env:GF_AUTH_ANONYMOUS_ENABLED = 'true'
$env:GF_AUTH_ANONYMOUS_ORG_ROLE = 'Viewer'
$env:GF_SECURITY_ADMIN_PASSWORD = [guid]::NewGuid().ToString('N')
& "$homeDir\bin\grafana.exe" server --homepath $homeDir
```

3. 在 [抓取状态](http://127.0.0.1:9090/targets) 确认 `ai-code-forge` 为 UP。登录工作台并完成一次生成，等待至少一个抓取周期，打开 [模型监控](http://127.0.0.1:3000/d/ai-model-monitoring/forge)。按模型、应用或用户筛选请求、Token 和耗时。没有失败请求时，错误趋势和类型分布可能为空。两个终端分别按 Ctrl+C 停止监控。

## 测试

```bash
./mvnw test
```

测试覆盖代码解析、文件保存、工作流编排与截图工具；涉及真实模型调用的用例需先在配置中填入可用 key。

### 本地生成流程测试

在测试数据库上运行。脚本会创建账号、应用、生成文件和部署快照。只在本机启动，使用固定的模型响应，验证生成与发布流程。测试不衡量模型输出质量。

1. 保持 MySQL、Redis 和静态部署服务（8181）运行。安装 Python 依赖 `python -m pip install requests`。
2. 在项目根目录执行 `python tests/model_fixture.py`，本地模型接口监听 18124。
3. 在另一个终端设置与前文相同的数据库、Redis 和 `CODE_LOCAL_BROWSER`，再执行下面的启动命令。确认后端使用 8125，关闭占用该端口的微服务。
4. 在第三个终端执行 `python tests/generation_smoke.py`。测试 HTML 多轮修改、多文件生成、Vue 工具写入和 npm 构建，并检查历史、预览、ZIP、部署链接及封面。测试还会在 Prometheus 指标中按用户和应用核对请求次数，包括工具执行后的第二次模型调用。首次安装 Vue 依赖需访问 npm。结束后分别按 Ctrl+C 关闭临时服务。

```powershell
mvn.cmd spring-boot:run '-Dspring-boot.run.arguments=--spring.config.additional-location=file:./tests/fixture.yml --server.port=8125 --server.address=127.0.0.1'
```

### 对话页面回归

启动 5174 前端后，在仓库根目录执行以下命令。需要本机 Chrome。测试在浏览器内模拟历史分页与流式响应，验证加载旧消息时回复位置不变，切换应用后原连接关闭。无需模型密钥。

```powershell
npm.cmd install --no-save --package-lock=false --prefix tests playwright
node tests/chat_stream.cjs
```
