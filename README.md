# AI Code Forge

用自然语言生成 HTML 单页、多文件网站或 Vue 工程。支持多轮修改、可视化编辑、实时预览、源码下载和部署。

| 模块 | 核心技术 |
| --- | --- |
| 模型与工作流 | LangChain4j、LangGraph4j、工具调用、SSE |
| 后端与数据 | Java 21、Spring Boot 3.5、MyBatis-Flex、MySQL、Redis、Redisson |
| 前端 | Vue 3、TypeScript、Vite、Ant Design Vue、Pinia |
| 微服务与监控 | Spring Cloud Alibaba、Dubbo、Nacos、Prometheus、Grafana |

## Windows 快速启动

按[运行指南](RUNNING.md)准备依赖后，在仓库根目录双击 [start-ai-code-forge.cmd](start-ai-code-forge.cmd)。脚本会启动单体后端、前端、MySQL、Redis 和部署预览服务，检查通过后自动打开[工作台](http://127.0.0.1:5174/)。双击 [stop-ai-code-forge.cmd](stop-ai-code-forge.cmd) 停止服务并保留数据。

[Docker 部署](RUNNING.md#docker-部署) · [Prometheus 与 Grafana 监控](RUNNING.md#监控)

## 管理员操作

管理员可以查询用户、调整应用信息与精选状态、删除应用、按应用查询对话记录。调用 `POST /api/user/add` 创建用户时，需在请求体中提供 12 至 72 位的 `userPassword`。用户详情接口不返回密码摘要。

## API 配置

注册、登录和查看应用无需密钥。单体版可用一个[阿里云百炼北京 API Key](https://bailian.console.aliyun.com/cn-beijing/model/settings/api-key)完成路由和代码生成。请在同一业务空间确认 [Flash](https://help.aliyun.com/zh/model-studio/qwen3-6-flash) 和 [Plus](https://help.aliyun.com/zh/model-studio/qwen3-6-plus) 的调用权限、额度及[地域设置](https://help.aliyun.com/zh/model-studio/get-api-key)。

<details>
<summary>配置百炼并生成第一个应用</summary>

默认使用 `qwen3.6-flash` 路由，`qwen3.6-plus` 负责对话、流式生成和 Vue 工具调用。四项配置和 Logo 生成均读取 `DASHSCOPE_API_KEY`。同一业务空间开通[万相图像编辑](https://help.aliyun.com/zh/model-studio/wanx-image-edit-api-reference)后，云图库也可以使用同一把 Key。

**1. 在 PowerShell 中启动。** 若服务已运行，先执行 `.\stop-ai-code-forge.cmd`。已有环境变量时可跳过第一行。若旧版 `config/application-local.yml` 覆盖了 `langchain4j.open-ai`，请移除不再使用的模型覆盖项。

```powershell
$env:DASHSCOPE_API_KEY = [System.Net.NetworkCredential]::new('', (Read-Host 'DashScope API Key' -AsSecureString)).Password
.\start-ai-code-forge.cmd
```

**2. 验证生成。** 登录后输入“生成一个仅含标题和按钮的 HTML 单页”，确认对话流、页面预览和源码下载正常。云端调用可能计费。无需真实模型时，可使用[本地模拟模型测试](RUNNING.md#本地生成流程测试)。

</details>

<details>
<summary>可选的配图、Logo 和云端封面</summary>

| 功能 | 配置方法 |
| --- | --- |
| Logo 生成 | 复用 `DASHSCOPE_API_KEY`，确认业务空间可调用 [wan2.2-t2i-flash](https://help.aliyun.com/zh/model-studio/wan2-2-t2i-flash)。 |
| 素材搜索 | 未配置 Pexels 时，配图工具默认通过 [Openverse](https://openverse.org/) 搜索 CC0 和公共领域标记的缩略图，无需额外密钥。可设置后端环境变量 `PEXELS_API_KEY` 切换到 Pexels。发布前请核对原图授权。 |
| 云端封面 | [创建 COS 存储桶](https://cloud.tencent.com/document/product/436/14106)，在同一配置文件的 `cos.client` 下设置 `host`（含 HTTPS 协议）、`bucket`（含 APPID）、`region`、`secretId` 和 `secretKey`。使用[限定权限的子账号](https://cloud.tencent.com/document/product/436/30749)。 |

一键脚本检测到 Chrome 时优先生成本地封面。验证云端封面时，按[手动启动指南](RUNNING.md)启动后端，不设置 `CODE_LOCAL_BROWSER`。密钥只供后端使用，请勿写入前端变量或提交至 Git。

</details>

[模型配置与部署](RUNNING.md) · [前端](frontend/) · [微服务](microservice/)
