# AI Code Forge

AI 零代码应用生成平台。输入一句自然语言需求，平台自动选择生成模式，通过工具调用逐步创建项目文件，以 SSE 流式回传生成过程，最终产出可预览、可部署的网站应用。

个人全栈项目，包含单体后端、Vue 3 前端和一套 Spring Cloud 微服务版实现。

## 核心功能

- **智能代码生成**：路由模型先判断任务复杂度，在 HTML 单页、多文件原生项目、Vue 工程三种生成模式间选择；生成过程通过 Tool Calling 分步写文件，SSE 实时推送思考与执行进度。
- **可视化编辑**：在预览页点选页面元素，结合追加需求让 AI 定向修改对应代码。
- **实时预览与封面**：生成的静态资源即时可预览；部署时用 Selenium 自动截取页面封面图。
- **部署与分享**：一键部署生成产物，返回可访问链接；支持应用下载为压缩包。
- **应用与对话管理**：应用增删改查、精选设置、管理员后台；对话历史按应用存入 MySQL，对话记忆在 Redis 持久化（独立 7 天 TTL），记忆过期或丢失时自动从历史回填，多轮上下文不中断。
- **稳定性与可观测**：Redisson 分布式限流注解、Redis 聊天记忆与多级缓存、Micrometer + Prometheus + Grafana 监控 AI 调用指标。

## 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Java 21、Spring Boot 3.5、LangChain4j、LangGraph4j、MyBatis-Flex、MySQL、Redis、Redisson |
| AI 接入 | DeepSeek（生成/推理）、通义千问（智能路由）、DashScope 万相（配图）、Pexels（图片搜索） |
| 前端 | Vue 3、TypeScript、Vite、Ant Design Vue、Pinia、Vue Router |
| 微服务版 | Spring Cloud Alibaba、Dubbo、Nacos |
| 其他 | Selenium（截图）、腾讯云 COS（封面存储）、Knife4j（接口文档）、Prometheus + Grafana（监控） |

## 仓库结构

```
├── src/                  # 单体后端（Spring Boot）
├── frontend/             # Vue 3 前端
├── microservice/         # 微服务版后端
│   ├── forge-common/     # 通用响应、异常、鉴权注解、工具
│   ├── forge-model/      # 实体与 DTO
│   ├── forge-client/     # Dubbo 内部服务接口
│   ├── forge-user/       # 用户服务（8124）
│   ├── forge-app/        # 应用与对话主服务（8125）
│   ├── forge-ai/         # AI 生成能力库
│   └── forge-screenshot/ # 截图服务（8127）
├── sql/                  # 建表脚本
├── grafana/              # 监控面板配置
└── prometheus.yml        # 抓取配置
```

## 快速开始（单体版）

环境要求：JDK 21、MySQL 8、Redis、Node.js 22+。

1. 建库并导入脚本：

```sql
CREATE DATABASE ai_code_forge DEFAULT CHARSET utf8mb4;
```

```bash
mysql -u root -p ai_code_forge < sql/create_table.sql
```

2. 修改 `src/main/resources/application.yml`：数据库账号密码、各模型 `api-key`（DeepSeek、DashScope）、Pexels key、COS 配置。仅验证生成流程时，COS 与 Pexels 可留空，对应的封面上传与配图搜索能力不可用。
3. 启动后端（端口 8123，上下文路径 `/api`）：

```bash
./mvnw spring-boot:run
```

4. 启动前端：

```bash
cd frontend
npm install
npm run dev
```

浏览器访问 `http://localhost:5173`，注册账号后即可创建应用。接口文档见 `http://localhost:8123/api/doc.html`。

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

## 作者

YuanXin