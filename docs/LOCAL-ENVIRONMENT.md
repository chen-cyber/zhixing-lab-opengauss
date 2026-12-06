# 此次本机运行环境

本页记录交付时已运行的环境。换机器部署使用 README 的标准或离线 Docker 命令，无需依赖这些路径。

## Windows 正式运行包

- 访问：http://127.0.0.1:8080
- 数据库：课程虚拟机 `192.168.100.31:26000` 的独立 `lab_reserve` 库，账号 `lab_app`。
- 本机私有配置保存在项目根目录 `.env`，没有放入源码压缩包。
- Java 工具位于相邻的 `chapter9-tools`。`scripts/start.ps1` 能在 PATH 没有 Java 时寻找这里的 JDK。
- 开发用 Vite 预览会关闭；正式页面由 JAR 内置的 Tomcat 提供。

## 已验收的 Docker 实例

- 运行在课程 openEuler 虚拟机 `192.168.100.31`，与原有 openGauss 数据目录分开。
- Compose 项目：`zhixing-lab-final`，工作目录 `/opt/lab-reserve/compose`。
- Docker 专用 socket：`unix:///run/lab-reserve-docker.sock`；守护进程服务名 `lab-reserve-docker`。
- 工具：`/opt/lab-reserve/docker/docker`、`/opt/lab-reserve/docker-compose`。
- 私有 Compose 配置：`/opt/lab-reserve/compose.env`，权限 600，没有放入交付压缩包。
- Web 仅绑定虚拟机的 `127.0.0.1:18082`，数据库仅在项目内部网络可达。

需要从 Windows 查看这个 Docker 实例时，可在自己的终端建立本机转发：

```powershell
ssh -N -L 18082:127.0.0.1:18082 root@192.168.100.31
```

按 SSH 提示认证后，打开 http://127.0.0.1:18082。转发仅在该 SSH 会话存在时有效；账号密码没有写入项目脚本。

在虚拟机检查项目：

```bash
export DOCKER_HOST=unix:///run/lab-reserve-docker.sock
cd /opt/lab-reserve/compose
/opt/lab-reserve/docker-compose --project-name zhixing-lab-final --env-file /opt/lab-reserve/compose.env -f compose.yaml -f compose.prebuilt.yaml ps
```

虚拟机重启后，若专用 Docker 守护进程未运行，可由管理员执行 `systemctl start lab-reserve-docker`。此前实验 28—33 的模型和报告文件没有被本项目覆盖。
