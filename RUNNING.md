# ai-code-forge 运行指南

## 本地启动（Windows PowerShell）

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

在已被 Git 忽略的 `src/main/resources/application-local.yml` 中合并以下配置，将占位值换成本人的密钥并重启后端。注册、登录和应用列表无需调用模型。

```yaml
langchain4j:
  open-ai:
    chat-model:
      api-key: "DeepSeek 密钥"
    streaming-chat-model:
      api-key: "DeepSeek 密钥"
    reasoning-streaming-chat-model:
      api-key: "DeepSeek 密钥"
    routing-chat-model:
      api-key: "DashScope 密钥"
```

Pexels 配图和 COS 封面上传另需对应的服务配置。接口文档位于 http://127.0.0.1:8124/api/doc.html 。

## 本地查看部署结果

从项目根目录启动单体后端，再另开终端执行 `npm --prefix frontend run serve:deploy`。在应用对话页点击部署后，使用返回的链接访问已发布快照。服务仅监听 `127.0.0.1:8181`，读取 `tmp/code_deploy/<六位部署码>/`，无需安装 Nginx。只在本机预览可信的生成内容。生产环境请同时配置后端 `CODE_DEPLOY_HOST` 与前端 `VITE_DEPLOY_DOMAIN` 为独立静态站点地址。

## 微服务版

先启动 Nacos（默认 `127.0.0.1:8848`），再依次启动 `forge-user`、`forge-app`、`forge-screenshot` 三个服务，服务间通过 Dubbo 调用。各模块配置见对应 `application.yml`，数据库与单体版共用。

```bash
cd microservice
../mvnw -pl forge-user -am spring-boot:run
```

## 监控

后端暴露 `/api/actuator/prometheus`。用仓库内 `prometheus.yml` 启动 Prometheus，再导入 `grafana/` 下的面板配置，可查看 AI 调用耗时、token 用量与限流命中情况。

## 测试

```bash
./mvnw test
```

测试覆盖代码解析、文件保存、工作流编排与截图工具；涉及真实模型调用的用例需先在配置中填入可用 key。
