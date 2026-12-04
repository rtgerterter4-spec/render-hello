# Hello X Reader

一个基于 Java 8 + Spring Boot 2.7 的私人 X 时间线阅读页。Spring Boot 同时提供页面和 API，无需 Node.js、数据库或 X 官方 API Key。

## 功能
- Google 风格的 Hello 彩色字母首页。
- 搜索框密码验证，服务端 Session 登录；未登录不能访问 `/feed` 和 `/api/posts`。
- 从 FxTwitter API v2 获取配置账号的最新帖子，每个账号抓取最多 10 条候选帖子，合并后按时间倒序，只展示全体账号最新的 10 条。
- 瀑布流卡片；帖子文字先显示，图片 URL 仅在用户点击“点击加载图片”后才赋给浏览器图片元素。
- 手机和桌面端自适应。

## 本地运行
需要 JDK 8 和 Maven 3.6+。

Windows PowerShell 示例：

```powershell
$env:APP_ACCESS_PASSWORD="换成你自己的密码"
$env:FXTWITTER_USERS="账号1,账号2,账号3"
$env:FXTWITTER_POSTS_PER_USER="10"
mvn spring-boot:run
```

浏览器访问 `http://localhost:8080`。注意：`FXTWITTER_USERS` 只写用户名，不带 `@`。

也可以直接修改 `src/main/resources/application.yml` 中的环境变量默认值，但真实密码不要提交到 GitHub。

## Render 部署
1. 将整个项目提交到 GitHub。
2. Render → New → Web Service → 连接该 GitHub 仓库。
3. Runtime 选择 Docker（推荐），或使用 Native Environment：Build Command `./mvnw clean package`（本项目未附 Maven Wrapper，Native 可用 `mvn clean package`），Start Command `java -jar target/hello-x-reader-1.0.0.jar`。
4. Render Environment 添加：
   - `APP_ACCESS_PASSWORD`：你自己设置的访问密码（必须修改，不要使用默认值）。
   - `FXTWITTER_USERS`：例如 `elonmusk,OpenAI`，替换成你要关注的账号。
   - `FXTWITTER_POSTS_PER_USER`：`10`。
5. 部署完成后访问 Render 提供的 `https://你的服务.onrender.com`。

## Docker 部署
项目附带 Dockerfile，Render 可选择 Docker Runtime。

## 配置说明
| 配置 | 环境变量 | 默认值 | 说明 |
|---|---|---|---|
| 访问密码 | `APP_ACCESS_PASSWORD` | `change-this-password` | 请务必设置强密码 |
| X 用户列表 | `FXTWITTER_USERS` | 空 | 逗号分隔，不带 @ |
| 每个用户候选帖子数 | `FXTWITTER_POSTS_PER_USER` | `10` | 每个用户最多取多少条参与排序 |
| 全站展示数量 | `FXTWITTER_MAX_POSTS` | `10` | 合并后最终展示的最新帖子总数 |
| API 地址 | `FXTWITTER_BASE_URL` | `https://api.fxtwitter.com` | FxTwitter API v2 |

## 重要说明
- 这里的“我关注的博主”通过配置 `FXTWITTER_USERS` 指定，并不是自动读取你 X 账号的 Following 列表；FxTwitter 不需要你的 X 登录态或官方 API Key。
- 当前实现按“每个配置账号最多 10 条”抓取，因此总帖子数约为账号数 × 10。例如配置 5 个账号，最多显示约 50 条。若你希望全体账号合计只显示 10 条，可在服务端合并排序后再截取。
- FxTwitter 是第三方服务，不是 X 官方 API。可用性、返回字段和上游限制可能变化；抓取失败的单个账号会记日志，不会阻断其他账号。
- 图片延迟加载只控制浏览器是否下载图片；FxTwitter 返回 JSON 时仍会把图片 URL 元数据带回服务器。
- 首页密码是单一共享密码。请使用长随机密码，并通过 Render Environment 设置。若用于多人或公开互联网环境，建议后续加登录限流、CSRF 防护和更完整的认证方案。
