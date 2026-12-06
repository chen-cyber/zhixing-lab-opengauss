# 系统设计

## 目标与角色

解决实验室和设备分散登记、时段冲突及借还难以追溯的问题。学生、教师可预约并管理自己的申请，管理员负责审批和资源维护。设备逐台编号，避免把库存数量与独立设备的使用状态混在一起。

## 架构

```mermaid
flowchart LR
  Browser[浏览器 React / TypeScript] -->|HTTP JSON + Session Cookie| Security[Spring Security]
  Security --> Controller[Controller / Servlet]
  Controller --> Service[Service 业务规则与事务]
  Service --> JDBC[JDBC + HikariCP]
  JDBC --> Database[(openGauss)]
  Service --> Cache[资源目录缓存 60 秒]
```

表示层不接触数据库口令。后端通过 Spring 管理的连接池和事务访问数据库；同一业务事务中的预约写入和审计写入共同提交或回滚。

## 数据模型

```mermaid
erDiagram
  APP_USER ||--o{ RESERVATION : submits
  RESOURCE ||--o{ RESERVATION : reserved_for
  APP_USER ||--o{ AUDIT_LOG : performs
  APP_USER {
    bigint id PK
    varchar username UK
    varchar password_hash
    varchar role
    varchar display_name
  }
  RESOURCE {
    bigint id PK
    varchar code UK
    varchar kind
    integer capacity
    varchar status
  }
  RESERVATION {
    bigint id PK
    bigint resource_id FK
    bigint user_id FK
    timestamp start_at
    timestamp end_at
    varchar status
    varchar idempotency_key
  }
  AUDIT_LOG {
    bigint id PK
    bigint actor_id FK
    varchar action
    bigint entity_id
    timestamp created_at
  }
```

完整 DDL 位于 `backend/src/main/resources/schema.sql`。主键、外键、资源编号唯一性、状态枚举、时间先后和人数约束由数据库实施。预约幂等键采用 `(user_id, idempotency_key)` 唯一约束。时段和状态、用户和时间均有复合查询索引。

## 冲突与并发

时间区间使用左闭右开 `[start, end)`。两个区间发生冲突的条件是 `existing.start < new.end AND existing.end > new.start`，因此 09:00—10:00 与 10:00—11:00 可相邻预约。

创建预约、审批、取消及借还操作统一先锁定资源行。预约事务持有 `SELECT ... FOR UPDATE` 行锁后重新检查冲突，确保不同用户并发申请时，只有一个请求能成功。这里需要锁定“资源”而不仅是已有预约：尚无预约时，也必须有一条共同记录可锁。

待审批、已批准和使用中的预约参与时段冲突判断。取消、驳回和已归还状态释放时段。重复幂等键只在请求内容一致时返回原记录，内容不一致返回 409。

## 状态流转

```mermaid
stateDiagram-v2
  [*] --> PENDING: 学生或教师提交
  [*] --> APPROVED: 管理员创建
  PENDING --> APPROVED: 管理员批准
  PENDING --> REJECTED: 管理员驳回并说明原因
  PENDING --> CANCELLED: 申请人或管理员取消
  APPROVED --> CANCELLED: 在结束前取消
  APPROVED --> BORROWED: 设备在允许窗口内领用
  BORROWED --> RETURNED: 确认设备归还
```

实验室不走设备借还流程。已批准且时段结束的实验室预约在界面显示“已结束”，数据库保留审批事实。设备领用允许从开始前 30 分钟到结束前；即使预约时间不同，只要该设备还有未归还的借用记录，也禁止再次领用。

## 安全与性能

- 口令使用 BCrypt，登录后更换 Session ID，Session Cookie 为 HttpOnly、SameSite=Lax，30 分钟超时。
- 修改数据需要 CSRF 令牌；管理员权限和预约归属在服务端检查。
- SQL 使用 JDBC 参数绑定；动态排序由代码固定，不接收任意 SQL。
- React 默认转义文本；Servlet / JSP 对 HTML 输出单独转义；CSV 导出处理公式前缀。
- 登录按来源地址限制每分钟 15 次尝试；接口错误不暴露 SQL 或服务器堆栈。
- HikariCP 最多 10 个连接，目录缓存最多一个条目，60 秒失效，管理员维护后失效。
- 应用容器使用非 root 用户、只读根文件系统、临时目录、移除 Linux capabilities 和内存上限；数据库仅在内部网络接受指定应用容器访问。

当前定位为单实例教学系统。Session 与目录缓存保存在应用进程内，扩展为多副本前需引入共享 Session 或固定会话路由及跨实例缓存失效机制。
