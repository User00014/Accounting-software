# 记账软件原型

这是一个面向个人日常记账场景的小型原型，当前采用单个 Spring Boot 应用承载接口和页面：

- 页面：原生 HTML + CSS + JavaScript，由 Spring Boot 静态托管
- 后端：Java 21 + Spring Boot 3 + Spring Data JPA
- 数据库：H2 文件型 SQL 数据库

首次启动时会在 `backend/data/` 下自动创建本地 H2 数据库文件；仓库只保留目录占位文件，不上传个人数据库内容。

## 当前已实现

- 仅账户名登录 / 注册
- 用户基础信息读取
- 默认账户与默认分类初始化
- 收入 / 支出账目新增、编辑、删除、查询
- 首页月度汇总
- 按日收支趋势图
- 最近 6 个月收支趋势
- 工作日支出分布
- 本月支出分类分布
- 大额支出与近期账目快照
- 账户资产分布与月度观察结论

## 数据库设计

当前原型先落了 5 张核心表，后续要扩展预算、账单提醒、统计标签时也方便继续加：

1. `app_user`
   - 用户账号信息
   - 当前前台流程只使用账户名登录
   - 表里保留显示名称和兼容字段，便于后续平滑扩展
2. `wallet_account`
   - 资金账户
   - 可扩展为现金、银行卡、电子钱包等
3. `account_category`
   - 收支分类
   - 区分收入 / 支出，并带颜色和简短图标标识
4. `ledger_entry`
   - 账目明细
   - 记录金额、类型、账户、分类、日期、备注
5. `auth_token`
   - 本地登录态
   - 当前原型使用简单 token 方案，便于先打通登录流程

## 目录结构

```text
backend/   Spring Boot 后端与静态页面
```

## 本地运行

如果你不想手动输入命令，可以直接双击根目录下的批处理文件：

- `start-app.bat`
  - 打开菜单后可选择启动或停止

说明：

- 现在前端已经直接并入 Spring Boot 静态资源目录
- 启动时只需要 `Java + Maven`
- 不再依赖 Python 本地静态服务

### 1. 启动后端

在 `backend` 目录执行：

```powershell
mvn spring-boot:run
```

启动后页面地址：

```text
http://localhost:8080/
```

启动后接口默认地址：

```text
http://localhost:8080/api
```

H2 控制台地址：

```text
http://localhost:8080/h2-console
```

JDBC URL：

```text
jdbc:h2:file:./data/bookkeeper-db
```

AI 总结支持两种密钥来源：

- 服务端环境变量 `DEEPSEEK_API_KEY`
- 页面里的 DeepSeek API Key 输入框（仅保存在当前浏览器本地）

## 后续很适合继续补的内容

- 自定义分类、账户管理
- 月预算与超支提醒
- 账单导出
- 更细的统计维度
- 多端同步或联网验证

这版重点是把数据库、后端接口和前端页面的第一层原型先搭稳。
