# 第 9 章教学内容与实现对应

依据 Silberschatz、Korth、Sudarshan，《Database System Concepts》第 6 版，第 9 章 Application Design and Development。英文教材 PDF 第 402 页对应印刷第 375 页。

项目用“学生需要实验资源，管理员协调共享使用”的实际业务贯穿本章。主系统采用现代 React + Spring MVC；原生 Servlet 和 JSP 示例用于与教材代码对照。JDBC 的 API 细节主要属于教材第 5 章，本项目将其作为第 9 章 Web 应用的数据访问手段。

| 节 | 本章主题 | 项目落点 | 可演示的证据 |
| --- | --- | --- | --- |
| 9.1 | 应用程序与用户界面 | 资源卡片、预约表单、审批列表 | 用户通过表单完成数据库写入，无需直接执行 SQL |
| 9.2 | Web 基础 | HTML、CSS、JavaScript、GET/POST、JSON AJAX、Cookie 与 Session | 浏览器 Network 面板中的请求；登录响应的 Session Cookie |
| 9.3 | Servlet 与 JSP | Spring MVC 的 DispatcherServlet、`TeachingServlet`、`examples/jsp/index.jsp` | 打开 `/teaching/servlet`；可选启动 JSP 容器对照服务端 HTML 与 JSON API |
| 9.4 | 应用体系结构 | React → Controller → Service → JDBC → openGauss | 逐层追踪一次预约请求，解释业务规则为何必须在服务端实施 |
| 9.5 | 快速应用开发 | 可复用表单、弹窗、分页、错误提示；Spring 配置与校验 | 新增资源复用现有编辑表单与验证规则；统计图由实际 SQL 结果生成 |
| 9.6 | 应用性能 | HikariCP、目录缓存、分页、查询索引 | 教学页的真实连接池状态；资源目录 60 秒缓存及管理员更新后的失效 |
| 9.7 | 应用安全 | 参数化 SQL、认证、RBAC、记录归属、CSRF、XSS 防护、登录限流、审计 | 使用学生身份尝试审批被拒绝；缺少 CSRF 令牌被拒绝；注入字符串无法登录 |
| 9.8 | 加密及其应用 | BCrypt 加盐单向口令哈希、可选 HTTPS 和证书说明 | 数据库仅保存哈希；说明 Cookie、TLS 与哈希分别保护什么 |

## 一次预约请求

1. 浏览器从 Java 服务获取 CSRF 令牌，以 JSON 提交资源、时段、人数、用途和幂等键。
2. Spring Security 从服务端 Session 中恢复身份，验证 CSRF，用户身份不采信请求体。
3. Controller 做格式与字段校验，Service 校验北京时间、开放时段和容量。
4. JDBC 在事务中锁定资源记录，重新查询有效申请是否与所选时段重叠。
5. 无冲突时写入预约和审计日志后提交；冲突返回 409。
6. 浏览器更新列表和统计；数据库数据可在应用重启后继续读取。

## 原生 Servlet 与 JSP

`TeachingServlet` 直接继承 `HttpServlet`，通过 `HttpServletRequest` 接收 GET 参数，使用 `PreparedStatement` 查询数据库，再输出经过 HTML 转义的表格。该路由仍受主系统的登录保护。

JSP 示例需要显式启动：

```bash
docker compose --profile teaching up -d --build --wait
```

打开 http://localhost:8089，使用 `teacher` 与 `.env` 的 `APP_ADMIN_PASSWORD` 登录独立 Tomcat 的教学页面。这里的 Basic 认证账号属于 JSP 教学容器，与主系统的 Session 登录不同。端口只绑定本机，教学页面不提供写入能力。

JSP 文件经过容器编译为 Servlet，并在服务端使用环境变量中的数据库凭据。浏览器只收到生成的 HTML。JavaScript 主系统则获取 JSON，在客户端构造界面。两种方式读取同一个 `resource` 表。

## 9.8 的边界

BCrypt 是单向口令哈希，不是可解密的对称加密。Session Cookie 也不等于 HTTPS。默认 HTTP 只适合本机演示，不能宣称传输已经加密。

可选本地 HTTPS：

```bash
docker compose -f compose.yaml -f compose.tls.yaml up -d --build --wait
```

访问 https://localhost:8443。Caddy 使用本地 CA，浏览器需要信任该 CA；这不是公开受信任证书。公网部署应使用域名和受信任证书，并保持 `COOKIE_SECURE=true`。

本项目没有实现自定义加密算法、数字签名协议、双因素认证或单点登录，不把这些概念标记为已完成功能。教材中的 CGI、Applet、Flash 等历史技术作为对照背景，不作为项目依赖。
