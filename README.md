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

注册、登录和查看应用无需模型密钥。生成应用前请先[配置模型](RUNNING.md#启用-ai-生成)。

[模型配置与部署](RUNNING.md) · [前端](frontend/) · [微服务](microservice/)
