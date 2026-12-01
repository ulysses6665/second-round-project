# 后端工程

页面发出请求后，后端负责接收和处理，再把结果返回给前端。后端工程放在这里，固定使用 Spring Boot。当前尚未初始化，项目流程和 Git 规范见[根 README](../README.md)。

刚学 Java 或 SQL 时，可以先保存能独立运行的类、建表和查询练习，写明运行方式。学到框架后再整理到 Spring Boot 工程，不必先完成全部前端或 PR 练习。

## 先弄清要准备哪些工具

JDK 是 Java 开发工具包。后端工程需要兼容的 JDK 和构建工具，不能只凭教程中的版本号安装。先确定要使用的 Spring Boot 版本，再查看该版本的官方要求，亲自准备环境并记录实际版本。

构建工具负责管理依赖，执行编译、测试等操作。可以选择 Maven 或 Gradle，先了解基本用途再决定。项目所需的其他依赖和附加服务，按实际任务选择，不要求把教程提到的工具全部装上。

不清楚某个工具为什么需要，可以请 agent 解释，也可以让它帮你分析安装错误。基础工具安装和系统配置仍由你亲自操作。

## 自己创建工程，再检查是否可用

可以使用 Spring Initializr 生成工程。你需要自己选择选项并执行生成，不要求把生成器提供的初始文件全部手写一遍，也不能让 agent 替你初始化。

把生成的工程放到本目录，保留必要的 `README.md`、`AGENTS.md` 和忽略规则，工程文件直接位于这里。

创建后先确认能够构建，再启动服务。按照实际日志检查启动结果，不把“执行了命令”当作“已经启动”。环境没有准备好时，先处理环境问题，再继续验证。

## 接口要实际调用

接口是后端接受请求、返回结果的入口。服务启动成功后，还需要发出请求，检查状态和返回数据。接入前端时，要确认页面实际请求了这个服务。

已有测试要运行。编译成功、服务启动和接口行为符合预期，分别说明不同结果，不能互相代替。记录验证时写出实际做了什么；没有执行的检查说明原因，计划执行的命令不能算测试结果。

## 哪些文件要提交

提交源代码、构建配置和必要的项目文件。如果工程使用 Maven 或 Gradle 的 Wrapper，把所需脚本和配置一起提交。Wrapper 用于按项目约定获取并运行构建工具，不能只留下一份调用说明。

编译输出、本地缓存和运行日志不提交。真实密码、令牌及私钥留在本地。需要向别人说明配置时，提供占位示例，并解释每项配置的用途。示例里也不能夹带实际凭据。

## 工程建立后补全这份说明

写明实际语言、JDK、Spring Boot 和构建工具版本。提供依赖获取、启动、检查与构建方式，并说明命令在哪个目录执行。

把必要配置及其取得方式写清楚。使用额外服务时，说明启动后端前要怎样准备。随后给出可复现的请求示例，写明预期结果和实际验证情况。

仍未完成的行为单独说明。别人按照文档操作时，应能判断自己遇到的是环境问题、构建失败，还是接口结果不符合预期。

## 官方入口

- [Spring Boot 官方文档](https://docs.spring.io/spring-boot/index.html)
- [Spring Initializr 工程生成器](https://start.spring.io/)

## 当前工程（2026-12-01 补充）

### 版本与目录

| 项目 | 实际值 |
|---|---|
| 工程目录 | `backend/campus-erp-server/`（以下命令都在此目录执行） |
| 构建工具 | Maven Wrapper 3.10.2（`./mvnw`） |
| Spring Boot | 4.2.0（`pom.xml` 的 parent） |
| `java.version` | 17（本机 JDK 为 27.0.1） |
| 数据库 | MySQL 8.0.45，库名 `campus_erp`，端口 3306 |

已有依赖：`spring-boot-starter-web`、`spring-boot-starter-jdbc`、`mysql-connector-j`（runtime）、`spring-boot-starter-test`（test）。本轮实现**没有新增依赖、没有改 `pom.xml`**：事务来自 `starter-jdbc` 传递引入的 `spring-tx`，`JdbcTemplate` 由 Spring Boot 自动配置。

### 准备数据库

按顺序执行 `backend/sql/` 下的脚本：

1. `01_schema.sql` —— 建 `member` / `project` / `project_member` / `application` 四张表。
2. `02_seed.sql` —— 初始数据：项目 1「传感器采购」`1000/1000/0/0`，以及成员。
3. `03_reset.sql` —— **每次演示前**重跑，把项目 1 重置为 `1000/0/0` 并清空申请单。

口令不写进仓库：`application-dev.yaml` 使用 `password: ${DB_PASSWORD:}`。启动前在本机设置环境变量 `DB_PASSWORD`（值为本机 MySQL 口令，仅放本地，示例一律用占位符）。

### 启动服务

```bash
cd backend/campus-erp-server
DB_PASSWORD=<本地口令> ./mvnw spring-boot:run
```

`application.yaml` 指定 `profiles.active: dev`，`application-dev.yaml` 里 `server.servlet.context-path: /api`，所以所有接口地址都带 `/api` 前缀，端口 8080。

### 三个演示

**① 控制台正常流程（JDBC 事务）**

```bash
cd backend/java-basics
javac -cp "lib/*" -d out src/oop/*.java
java -cp "out;lib/*" oop.MainDb
```

预期依次打印：`1000/0/0` → `400/600/0`（提交冻结 600）→ `500/500/0`（只批 500，退回 100）→ `540/0/460`（结算实花 460，退回 40），每步 `校验=通过`。

**② 回滚演示**

```bash
java -cp "out;lib/*" oop.MainDb rollback
```

第一条改钱已执行，第二条故意写不存在的列名触发失败，`rollback()` 后打印的金额仍是 `1000/0/0` —— 跟没点过一样。

**③ 启动服务后取 JSON**

```bash
curl http://localhost:8080/api/projects/1
```

预期返回 `{"id":1,"name":"传感器采购","total":1000,"available":1000,"frozen":0,"used":0}`。字段名 `frozen` 来自 getter `getFrozen()`；若写成 `getForzen()`，JSON 会印成 `forzen`，前端按 `frozen` 取就取不到。

### 审批接口（严格版）

| 方法 | 地址 | 参数 |
|---|---|---|
| POST | `/api/applications` | `projectId=1&memberId=1&purpose=传感器采购&amount=600` |
| GET | `/api/applications` | 列出全部申请单 |
| GET | `/api/applications/{id}` | 查一张申请单 |
| POST | `/api/applications/{id}/approve` | `amount=500` |
| POST | `/api/applications/{id}/reject` | `reason=预算不足` |
| POST | `/api/applications/{id}/cancel` | `reason=计划变更` |

严格版规则：申请必须处于 `PENDING_L1`；批准金额必须在 `1 ~ 申请金额` 之间；「改项目金额」和「改申请状态」两条 UPDATE 放在同一个 `@Transactional` 方法里，任一条没按预期命中或抛异常就整体回滚。实现见 `service/ApplicationService.java` 与 `controller/ApplicationController.java`。

**为什么用 `JdbcTemplate` 而不是 `dataSource.getConnection()`**：`JdbcTemplate` 经 `DataSourceUtils` 取回事务绑定到当前线程的那一条连接，两条 UPDATE 才是同一笔事务；自己拿连接会另开一条自动提交的连接，注解形同虚设。

**验证回滚**：新建一张 600 的申请（此时 `400/600/0`），再调用 `reject` 并传一个超过 255 字符的 `reason`。MySQL 8 的 `STRICT_TRANS_TABLES` 会让第二条 UPDATE 失败，第一条改的钱随之回滚 —— 金额仍是 `400/600/0`，状态仍是 `PENDING_L1`。

### 页面演示

浏览器打开 `http://localhost:8080/api/demo.html`（静态页放在 `src/main/resources/static/`）。页面用原生 `fetch` 展示三个罐子和申请单表格，提供新建申请、批准、拒绝、取消、刷新按钮。每次操作后自动刷新，能看到数字当场变化。

### 尚未完成

- 结算（settle）接口与前端流程；多级审批与权限校验。
- 前端 `frontend/` 目录目前仍只有说明文件，未做工程化页面（本轮页面为后端静态演示页）。
- 接口未做登录鉴权，仅用于本地演示。
