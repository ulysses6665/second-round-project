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
3. `03_reset.sql` —— **每次演示前**重跑，彻底复位：删光 4 张表的数据、把四张表的自增计数器全部归 1，再按 `02_seed.sql` 重建 3 名成员、项目 #1「传感器采购」`1000/1000/0/0` 及 3 条成员-项目关联。跑完编号从 1 顺排（下一张申请单是 #1，新项目是 #2）；开头有 `SET NAMES utf8mb4`，幂等，可重复执行。**会删掉演示期间新建的项目、成员、申请单**。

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

### 审批接口（严格版 · 含成员管理 / 两级审批 / 结算）

| 方法 | 地址 | 参数 |
|---|---|---|
| GET | `/api/projects` | 列出全部项目及三个罐子（页面据此显示有效编号、自动挑一个存在的项目） |
| GET | `/api/projects/{id}` | 查一个项目；不存在返回空响应体 |
| GET | `/api/members` | 列出全部成员（编号、姓名、角色、学号） |
| POST | `/api/members` | `projectId=1&name=小张&role=TEACHER&studentId=T0002`（新增成员并加入指定项目，角色限 `MEMBER`/`TEACHER`/`FINANCE`；`projectId` 缺省 1，项目不存在给 400 中文提示、不写数据） |
| POST | `/api/applications` | `projectId=1&memberId=1&purpose=传感器采购&amount=600`（`projectId` 可换成任意现存项目编号）；可选 `l1ApproverId` / `l2ApproverId` 自己指定审批人 |
| POST | `/api/applications/new-project` | `projectName=新项目&projectTotal=1000&memberId=1&purpose=传感器采购&amount=600`：自动建一个新项目（编号由 `AUTO_INCREMENT` 分配）并立刻在其上提交申请单，返回 `newProjectId`。三条 SQL 同一事务，任一步失败整体回滚 |
| GET | `/api/applications` | 列出全部申请单（含 `approvalRoute`、`l1ApproverId`、`l2ApproverId`、`settledAmount`）；带 `?projectId=1` 则只列该项目的 |
| GET | `/api/applications/{id}` | 查一张申请单 |
| POST | `/api/applications/{id}/approve` | `amount=500&operatorId=2`（一级批准，可减额） |
| POST | `/api/applications/{id}/l2approve` | `operatorId=3`（二级确认，不改经费） |
| POST | `/api/applications/{id}/l2reject` | `reason=预算超支&operatorId=3`（二级拒绝） |
| POST | `/api/applications/{id}/settle` | `amount=460&operatorId=3`（结算，登记实际花费） |
| POST | `/api/applications/{id}/reject` | `reason=预算不足&operatorId=2`（一级拒绝） |
| POST | `/api/applications/{id}/cancel` | `reason=计划变更&operatorId=1`（申请人本人取消） |

`operatorId` 是本地演示用的「操作人」，不接登录体系；Service 用它挡住「自己批自己」「两级同一人」「非指定审批人」。默认值对应 `02_seed.sql`：1 小林（成员/申请人）、2 王老师（老师/一级）、3 李财务（财务/二级）。演示页的成员与操作人下拉都从 `GET /api/members` 动态生成，不再写死；「手动操作人」可故意选错来验证拦截。

**提交申请时自动建项目（编号自增分配）**：演示页「新建一张申请单」里把「项目来源」选成「自动新建一个项目」，填项目名与总预算，点提交即可。后端 `ApplicationService.submitOnNewProject()` 是一个 `@Transactional` 方法，按 `INSERT project` → `INSERT application` → `UPDATE project（冻结金额）` 执行：`project_id` 是 `AUTO_INCREMENT`，用 `LAST_INSERT_ID()` 取回新编号，不用手填序列；新建时钱全放进 `available`、`frozen`/`used` 置 0，仍满足守恒；总预算小于申请金额时 `doSubmit` 抛异常，整笔事务回滚，**项目和申请单都不会留下**。原来的 `submit()` 与它共用私有 `doSubmit()`，避免同类自调用绕过 AOP 代理导致 `@Transactional` 失效。页面拿到返回的 `newProjectId` 后自动把项目编号切过去。

**成员管理**（`controller/MemberController.java` + `service/MemberService.java`）：`POST /api/members` 新增成员，姓名必填、角色归一化大写且只允许三种，学号可选但受 `UNIQUE` 约束（重复给 400）。**插入前先校验 `projectId` 对应的项目存在**，不存在就给 400 中文提示、不写任何数据（避免外键抛一长串 SQL 错误）；随后插入 `member` 与 `project_member(project_id, member_id)` 两条 SQL 在同一个 `@Transactional` 里，任一步失败整体回滚。两级审批依赖 `TEACHER` / `FINANCE` 找人，所以不开放自定义角色名。

严格版规则：申请必须处于对应状态；「改项目金额」和「改申请状态」两条 UPDATE 放在同一个 `@Transactional` 方法里，任一条没按预期命中或抛异常就整体回滚；每步结束还核对 `可用 + 冻结 + 已用 = 总预算` 且三列非负。实现见 `service/ApplicationService.java` 与 `controller/ApplicationController.java`。

#### 两级审批（按 `docs/05_进阶需求.md` E1）

- **路径在提交时定死**：按**原始申请金额**判断，`> 500` 走 `TWO_LEVEL`，`≤ 500` 走 `ONE_LEVEL`，写进 `application.approval_route`。所以「申请 600、老师只批 400」仍然要二级；规则启用后已提交的单子保留原路径。
- **审批人也提交时选定并落库**：一级是老师（`TEACHER`），二级是财务（`FINANCE`），都不能是申请人本人，两级不能同一人。可以在 `POST /api/applications` 里用 `l1ApproverId` / `l2ApproverId` **自己指定**（演示页有对应下拉）；Service 会校验「成员存在、角色匹配、非本人、两级不同人」，不合法就报错。不指定则自动按角色挑编号最小的那个。找不到合法审批路径时**提交失败、不冻结**（把申请人选成 2 王老师且只剩他一个老师即可复现）。
- **一级批准**：可减额，多占的钱当场退回可用；`ONE_LEVEL` 直接到 `APPROVED`，`TWO_LEVEL` 进入 `PENDING_L2`。
- **二级只确认或拒绝，不动金额**：`l2approve` 只改状态到 `APPROVED`（经费不变）；`l2reject` 释放剩余冻结（此时只剩批准金额）并改 `REJECTED`。
- **取消**：待一级退申请额，待二级 / 已批准退批准额；已结算不能取消。只有申请人本人可操作。

#### 结算（按 `docs/02_基础业务需求.md`）

只有 `APPROVED` 才能结算，实际花费必须在 `0 ~ 批准金额` 之间（**结算零元允许**，表示最终没支出）。一次结清，不做分批；已结算不能再次结算、取消或改金额。金额动作：冻结全清（减批准额）、已用加实花、没花完的退回可用。

标准例子：申请 600 → 一级批 500 → 二级确认 → 结算实花 460，账本依次为
`1000/0/0` → `400/600/0` → `500/500/0` → `500/500/0`（二级不动钱）→ `540/0/460`。

#### 数据库准备

`application` 表新增 3 列（`approval_route`、`l1_approver_id`、`l2_approver_id`），定义在 `backend/sql/01_schema.sql`。**旧库不用重建**：`backend/sql/03_reset.sql` 开头有一段幂等升级，用 `information_schema` 判断、缺列才 `ALTER TABLE`，跑一次 reset 就自动补上；脚本可重复执行。脚本还会清空 4 张表、把各表 `AUTO_INCREMENT` 归 1（**归 1 必须在删空之后**，否则 MySQL 会把它抬回 `MAX+1`，等于白改），再按 seed 重建 3 名成员、项目 #1 与 3 条关联，因此每次复位编号都从 1 顺排。开头 `SET NAMES utf8mb4` 保证中文在任意客户端下都能正确写入。

**为什么用 `JdbcTemplate` 而不是 `dataSource.getConnection()`**：`JdbcTemplate` 经 `DataSourceUtils` 取回事务绑定到当前线程的那一条连接，两条 UPDATE 才是同一笔事务；自己拿连接会另开一条自动提交的连接，注解形同虚设。

**验证回滚**：新建一张 600 的申请（此时 `400/600/0`），再调用 `reject` 并传一个超过 255 字符的 `reason`。MySQL 8 的 `STRICT_TRANS_TABLES` 会让第二条 UPDATE 失败，第一条改的钱随之回滚 —— 金额仍是 `400/600/0`，状态仍是 `PENDING_L1`。

### 页面演示

浏览器打开 `http://localhost:8080/api/demo.html`（静态页放在 `src/main/resources/static/`）。页面顶部有**「选择项目」下拉**（列出所有项目的编号、名称、总预算，选哪个就切到哪个）和一个可手填的**项目编号输入框**：三个罐子、申请单、新建申请、添加成员都会跟着用当前编号。每次刷新先调 `GET /api/projects` 重建下拉：**当前编号不存在（例如项目 1 被删）就自动切到第一个有效项目**；**库里一个项目都没有时**，页面不再报「项目编号 1 不存在」，而是把「项目来源」自动切到「自动新建一个项目」，直接点「提交申请（冻结）」就会在同一次提交里造出新项目（编号由 `AUTO_INCREMENT` 分配）并建申请单，全程不用手动选、不用填编号。页面用原生 `fetch`，任何一步加载失败都会把表格里的「加载中…」换成明确提示，不会假装一直在转圈。除三个罐子和申请单表格外，还有一张**成员管理**卡片：填姓名、选角色（成员 / 老师 / 财务）、可填学号，点「添加成员」即可；申请人、一级 / 二级审批人、手动操作人四个下拉都从 `GET /api/members` 动态生成，不再写死 1/2/3。「项目来源」平时可选「用上面选中的项目」或「自动新建一个项目（编号自增分配）」；也可以自己挑一级（老师）和二级（财务）审批人，留「自动」则由后端按角色挑。新项目总预算需 ≥ 申请金额，否则页面会先给中文提示。申请单列表现在按 `projectId` 过滤，切换项目不会串台。申请单表格按状态自动出现「一级批准 / 二级确认 / 二级拒绝 / 结算 / 拒绝 / 取消」按钮，并显示审批路径、两级审批人姓名、批准额与结算额。每次操作后自动刷新。想从头来一遍就重跑 `backend/sql/03_reset.sql` 再刷新页面（会清掉演示期间的项目/成员/申请单，重建项目 #1 与 3 名成员，四张表的自增编号全部从 1 顺排）。

#### 想删掉项目 1 而不报错

代码不再认死编号 1，但数据库外键仍在：删项目前要先删掉指着它的子行。在 SQL 客户端按这个顺序执行：

```sql
DELETE FROM application    WHERE project_id = 1;
DELETE FROM project_member WHERE project_id = 1;
DELETE FROM project        WHERE project_id = 1;
```

删完**刷新页面即可**：下拉里只剩现存项目，页面自动切到第一个有效编号，不用手动改。若把所有项目都删光，页面会显示「库里还没有项目」，并把「项目来源」自动切到「自动新建一个项目」——**直接点提交申请就会自动发一个新编号**，不用任何额外操作。注意：重跑 `03_reset.sql` 会清掉所有项目并重新建回项目 #1，同时把四张表的自增计数器归 1（这次复位脚本的语义已改成「彻底清库重建」）。

### 尚未完成

- 前端 `frontend/` 目录目前仍只有说明文件，未做工程化页面（本轮页面为后端静态演示页）。
- 接口未做登录鉴权：`operatorId` 由请求带入、仅做业务校验，不能当成真实身份；`docs/02` 要求「操作人来自登录信息」尚未实现。
- 成员管理只提供新增与列表，未提供删除 / 改名；重跑 `03_reset.sql` 可清回初始 3 人。
- `docs/05` E2（操作记录、幂等键、并发）与 E3（多明细分类预算）未实现。
