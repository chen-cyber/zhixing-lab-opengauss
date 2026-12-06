# HTTP API

所有业务接口位于 `/api`，JSON 使用 UTF-8。认证采用服务端 Session，不使用浏览器保存的数据库口令或 JWT。除 CSRF、登录和健康检查外，需要登录。

## 登录与 CSRF

1. `GET /api/auth/csrf`，保留响应 Cookie，取得 JSON 的 `token`。
2. `POST /api/auth/login`，JSON 为 `{"username":"student","password":"..."}`，同时设置 `X-XSRF-TOKEN`。
3. 登录后再次获取 CSRF 令牌。后续修改数据继续携带 Cookie 与此请求头。
4. `POST /api/auth/logout` 注销并清除 Session，仍需 CSRF。

认证失败返回 401；无权限或 CSRF 校验失败返回 403；登录频率超限返回 429。错误响应含 `message`，业务错误另含请求追踪 ID，不返回 SQL 或堆栈。

## 接口列表

| 方法与路径 | 说明 | 权限 |
| --- | --- | --- |
| GET `/auth/me` | 当前账号、角色、院系 | 已登录 |
| GET `/resources?kind=LAB&q=...&category=...` | 资源目录；kind 为 LAB / EQUIPMENT | 已登录 |
| GET `/resources/{id}/schedule?date=2026-12-10` | 当日已占用时段；不返回其他人的身份与用途 | 已登录 |
| POST `/resources` | 创建资源 | 管理员 |
| PUT `/resources/{id}` | 修改资源，已有有效预约时限制维护与缩减容量 | 管理员 |
| GET `/dashboard` | 真实统计、近七日趋势、个人待进行预约 | 已登录 |
| GET `/reservations?scope=mine&status=PENDING&page=1&pageSize=10` | 分页预约；pageSize 1—100 | 已登录 |
| GET `/reservations?scope=all` | 全部预约 | 管理员 |
| GET `/reservations?scope=pending` | 待审批预约 | 管理员 |
| POST `/reservations` | 创建预约，返回 201 与完整预约 | 已登录 |
| POST `/reservations/{id}/action` | 审批、取消、领用、归还 | 按角色与归属校验 |
| GET `/reservations/export?scope=mine` | CSV 导出；all 仅管理员 | 已登录 |
| GET `/audit?page=1` | 审计记录，每页 15 项 | 管理员 |
| GET `/teaching/status` | 当前数据库版本、驱动、连接池状态 | 已登录 |

另有 `/teaching/servlet` 原生服务端页面、`/actuator/health/readiness` 就绪检查。后者只有在初始化完成且数据库可连接后才返回 UP。

## 创建预约

```json
{
  "resourceId": 1,
  "startAt": "2026-12-10T09:00:00",
  "endAt": "2026-12-10T11:00:00",
  "purpose": "数据库系统课程实验",
  "participants": 4,
  "idempotencyKey": "每次新申请生成一个 UUID，重试沿用原值"
}
```

示例日期仅说明格式，实际日期必须位于服务端当前时间之后且不超过 30 天。时间统一按北京时间解释。设备的 participants 应为 1。用户身份来自登录 Session，不接受请求体伪造。

重叠申请返回 409。相同账号与幂等键且内容相同，返回原预约 ID，不再插入；同键不同内容返回 409。

## 操作预约

```json
{"action":"APPROVE","note":"同意课程实验使用"}
```

支持 `APPROVE`、`REJECT`、`CANCEL`、`BORROW`、`RETURN`。驳回必须填写原因。非法状态迁移返回 409，未知操作返回 400。

资源参数与预约参数由后端再次校验。客户端的禁用按钮和表单约束只改善体验，不能替代服务端校验。
