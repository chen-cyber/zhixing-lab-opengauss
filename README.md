# 知行 Lab · 实验室与设备预约系统

## 源码与下载

仓库以源码为主，不提交 backend/target 构建产物。预构建 Docker 路线请下载 Release 完整包；从仓库克隆则先运行 scripts/build.sh 或 scripts/build.ps1，或使用源码 Dockerfile。

- 项目仓库：https://github.com/chen-cyber/zhixing-lab-opengauss
- v1.0.0 完整应用源码包（含已构建 JAR）：https://github.com/chen-cyber/zhixing-lab-opengauss/releases/download/v1.0.0/zhixing-lab-1.0.0.zip
- 验收日期：2026-12-04。真实运行记录见 `docs/VALIDATION.md`。

可直接使用下列完整包；它包含 Docker 预构建路线需要的 JAR 与健康检查类。报告使用 A、B、C 标识三位成员，个人信息与学校报告单独交付，不放入本仓库。


面向《数据库系统概念》第 6 版第 9 章“应用设计与开发”的完整 Web 项目。浏览器通过 Java 中间件和 JDBC 访问 openGauss，业务数据持久化到数据库。

![系统工作台](docs/screenshots/02-dashboard.png)

## 功能

- 学生与教师：实验室检索、设备检索、查看占用时段、提交预约、跟踪审批、取消预约、设备领用与归还、CSV 导出。
- 管理员：批准与驳回申请、维护资源与开放状态、查看全部预约、查看操作审计。
- 教学页面：第 9 章知识点对应、实时 JDBC 连接状态、原生 Servlet 查询示例，另附独立 JSP 示例。
- 使用规则：北京时间，每日 08:00—22:00；提前 30 天预约；单次 30 分钟至 4 小时；整点与半点开始或结束。待审批申请保留时段。

## 快速部署：Docker

需要 Docker Engine 24+（或 Docker Desktop，使用 Linux x86_64 容器）、Docker Compose 2.24.4+，建议至少分配 4 GB 内存及 8 GB 磁盘空间。数据库默认不发布端口，Web 默认仅监听本机。

```bash
python scripts/init_env.py --demo
docker compose -f compose.yaml -f compose.prebuilt.yaml up -d --build --wait
```

打开 **http://localhost:8080**。

| 教学账号 | 密码 | 权限 |
| --- | --- | --- |
| student | LabDemo#2026 | 学生 |
| teacher | LabDemo#2026 | 教师 |
| admin | LabAdmin#2026 | 管理员 |

`--demo` 仅用于本机教学。省略它会随机生成登录密码，保存在本机 `.env`。数据库密码始终随机生成；已有 `.env` 会保留。初始化账号只在空库首次创建，修改环境变量不会重设已有账号的密码。

### 离线导入镜像

交付目录另有 `zhixing-lab-images-1.0.0.tar.gz`，包含通过验收的应用与数据库镜像，不含运行时密码或已有数据库卷。将镜像包放到当前目录，或在下面的 `docker load` 命令中填写它的实际路径。

```bash
docker load -i zhixing-lab-images-1.0.0.tar.gz
python scripts/init_env.py --demo
docker compose -f compose.yaml -f compose.prebuilt.yaml up -d --no-build --wait
```

这一部署路线不需要联网下载 Java、Node 或基础镜像。数据库首次启动仍会在本机的新卷中初始化教学账号与资源。独立 JSP、HTTPS 示例的可选镜像不包含在离线包中。

### 从源码重建镜像

上面的快捷部署使用交付版本附带的 JAR 和健康检查类，无需本机安装 Java / Node。需要直接从源码重建全部镜像时使用：

```bash
docker compose up -d --build --wait
```

### 接入已有 openGauss

修改 `.env` 的 `DB_URL`、`DB_USER`、`DB_PASSWORD`，然后运行：

```bash
docker compose -f compose.external.yaml up -d --build --wait
```

数据库管理员需先创建独立数据库及普通应用账号，并在该库授予 `USAGE, CREATE ON SCHEMA public`。`pg_hba.conf` 仅允许实际应用主机的具体 IP 使用密码认证。应用需要创建表，但不需要数据库超级用户权限。不要使用其他课程实验的业务库。外部数据库地址从容器可达；容器中的 `127.0.0.1` 指向容器自身。

默认镜像采用官方仓库中实际存在的 **openGauss 5.0.0** 标签；项目也在课程 **openGauss 6.0.2** 实例上进行 JDBC 联调和集成测试。数据库镜像封装了首次口令轮换、应用账号创建和最低内存参数；应用使用独立低权限账号。

### 日常操作

```bash
docker compose ps
docker compose logs --tail=80 app
docker compose stop
docker compose start
```

`stop` / `start` 会保留数据库卷。升级前备份数据库；不要把 `docker compose down -v` 当作普通重启命令。初始化过程失败时先检查 `docker compose logs db`，保留卷检查问题，不要直接删除数据。

## 本地开发

工具：JDK 17+、Maven 3.6.3+、Node.js 22.12+、Python 3（初始化配置与可选 API 测试）。交付目录旁的 `chapter9-tools` 是此次环境使用的隔离工具目录，不属于项目依赖。

```bash
python scripts/init_env.py --demo
# 编辑 .env，连接独立的 openGauss 库
```

Windows：

```powershell
.\scripts\build.ps1
.\scripts\start.ps1
```

Linux / macOS：

```bash
bash scripts/build.sh
bash scripts/start.sh
```

开发前后端时，先加载 `.env` 环境变量并在 `backend` 运行 `mvn spring-boot:run`；再在 `frontend` 运行 `npm ci && npm run dev`，浏览器访问终端显示的地址。Vite 将 `/api`、`/teaching` 请求代理到 Java 的 8080 端口。

## 测试

```bash
mvn -f backend/pom.xml test
python -m pip install -r requirements-dev.txt
python scripts/test_api.py --url http://localhost:8080
cd frontend
npm run test:e2e
```

API 和浏览器测试需要已启动的教学实例。API 测试使用专门标记的预约并在完成后取消，保留审计记录，不会清空数据库。浏览器测试默认使用本机 Edge；可以通过 `APP_URL` 指定被测地址。

完整设备流转集成测试使用独立测试库：先创建与授权测试数据库，然后设置 `LAB_TEST_DB_URL`，并加载 `.env` 中的数据库和教学账号密码，再运行 Maven。测试通过测试专用时钟验证领用时间窗口与“前一位未归还”限制，不改变生产代码的时钟。

本次验收的实际结果、版本及验证边界见 [测试与验收](docs/VALIDATION.md)。

## 课程与设计材料

- [第 9 章知识点对应](docs/CHAPTER9.md)
- [架构、数据库与业务规则](docs/ARCHITECTURE.md)
- [接口说明](docs/API.md)
- [课堂演示与答辩路线](docs/DEMO.md)

## 项目结构

```text
frontend/           React + TypeScript 界面及浏览器测试
backend/            Spring Boot、Servlet、JDBC、事务与单元/集成测试
docker/             数据库初始化、容器构建、JSP 与 HTTPS 配置
examples/jsp/       真实 JSP + JDBC 服务端查询示例
scripts/            配置生成、构建、启动与黑盒测试
docs/               设计、教学对应、演示说明与真实页面截图
compose*.yaml       完整部署、已有数据库、预构建 JAR、HTTPS 配置
```

技术参考：[Spring Boot 系统要求](https://docs.spring.io/spring-boot/3.5/system-requirements.html)、[openGauss JDBC](https://docs.opengauss.org/en/docs/6.0.0-RC1/docs/GettingStarted/java.html)、[openGauss 容器安装](https://docs.opengauss.org/en/docs/latest/installation_guide/installation_on_a_single_node_container.html)。教材依据为用户提供的第 6 版英文教材第 9 章，印刷页 375—418。
