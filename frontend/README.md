# 前端工程

你在浏览器里看到的页面，以及点击、输入后的反应，都属于前端的工作。本目录是前端工程，项目流程和 Git 规范先读[根 README](../README.md)。

## 实际使用的技术与版本

| 项 | 选择 |
|---|---|
| 框架 | Vue 3.5.44（`<script setup>` 单文件组件） |
| 路由 | vue-router 4.6.5（`src/router/index.js`） |
| HTTP | axios 1.21.1（统一封装在 `src/api/request.js`） |
| 构建 | Vite 8.3.6 + @vitejs/plugin-vue 6.0.10（`vite.config.js`） |
| 语言 | JavaScript，不用 TypeScript，因此没有单独的类型检查命令 |
| 运行时 | 本机实测 Node v22.22.2、npm 10.9.7 |

选 Vue 3 + Vite 的理由：后端是 Spring Boot，前端只需要发 `fetch`/axios 请求和按角色切页面，不需要类型系统或 UI 组件库。vue-router 用来把成员 / 老师 / 财务 / 管理员分成四个地址。

## 先选一套能够解释的方案

推荐 Vue 3 + Vite，不强制使用。Vue 用来组织页面组件和交互，Vite 提供开发与构建工具。Node.js 在这里运行工程工具；包管理器用来安装和管理依赖。JavaScript 和 TypeScript 都可以，本工程用的是 JavaScript。路由用于处理页面地址和页面切换，状态管理按需添加，本工程没有引入。

## 先亲自把页面打开

工程初始化已由学员亲自完成，保留了本目录原有的 `README.md`、`AGENTS.md`、`.gitignore`，工程文件直接位于本目录。按仓库固定规则，agent 没有代跑脚手架、没有生成一键脚本。

**首次启动、首次构建、首次在浏览器里观察请求，仍由学员亲自完成**，不作为其他学习任务的前置条件。当前还有两件事需要学员本人动手：

1. 新建本目录的 `index.html`（Vite 的入口，脚手架生成时缺失了）。内容见下方「入口文件」。
2. 在 `frontend/` 目录执行 `npm install` 安装依赖。

第一次启动后，打开实际页面，确认浏览器中显示了什么；再打开开发者工具，在控制台查看错误，在网络面板观察一次实际请求。接入后端后，核对请求地址、返回状态和内容，不只看页面有没有变化。开发启动用于本地调试，构建会生成用于发布的产物，两者是不同的操作。

## 命令（都在 `frontend/` 目录执行）

```bash
npm install          # 安装依赖，生成 node_modules/
npm run dev          # 开发启动，默认 http://localhost:5173
npm run build        # 构建，产物在 dist/
npm run preview      # 本地预览构建产物
```

没有配置 lint / test 脚本；`package.json` 里只有上面四条。

## 后端地址怎样配置

后端是仓库里的 Spring Boot 应用，地址 `http://localhost:8080/api`（`context-path` 为 `/api`）。启动后端时先在终端设置环境变量 `DB_PASSWORD`（值只留在本地，不写进仓库；`application-dev.yaml` 通过 `${DB_PASSWORD:}` 读取），然后：

```bash
cd backend/campus-erp-server
java -Dfile.encoding=UTF-8 -jar target/spring-boot-0.0.1-SNAPSHOT.jar
```

前端不直接写后端地址：`src/api/request.js` 的 `baseURL` 是 `/api`，由 `vite.config.js` 的 `server.proxy` 转发到 `http://localhost:8080`。这样浏览器只跟 Vite 同源通信，不需要后端开 CORS。换后端端口时改 `vite.config.js` 里的 `target` 即可，`baseURL` 不用动。

## 入口文件

`index.html` 由学员亲自新建并保存为 `frontend/index.html`，内容如下（`#app` 是 Vue 挂载点，`/src/main.js` 是入口脚本）：

```html
<!doctype html>
<html lang="zh-CN">
  <head>
    <meta charset="UTF-8" />
    <link rel="icon" type="image/svg+xml" href="/favicon.svg" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
    <title>校园经费系统</title>
  </head>
  <body>
    <div id="app"></div>
    <script type="module" src="/src/main.js"></script>
  </body>
</html>
```

## 页面与接口的对应关系

| 页面 | 主要请求 |
|---|---|
| 登录（选操作人） | `GET /api/members` |
| 注册（新增成员） | `POST /api/members?projectId=&name=&role=&studentId=` |
| 成员 `/member` | `GET /api/projects`、`GET /api/applications`、`GET /api/members`；`POST /api/applications?...`、`POST /api/applications/new-project?...`、`POST /api/applications/{id}/cancel?...` |
| 老师 `/teacher` | 只筛 `PENDING_L1`；`POST /api/applications/{id}/approve?amount=&operatorId=`、`.../reject?reason=&operatorId=` |
| 财务 `/finance` | 只筛 `PENDING_L2` / `APPROVED` / `SETTLED`；`.../l2approve`、`.../l2reject`、`.../settle?amount=&operatorId=` |
| 管理员 `/admin` | `GET /api/projects`、`GET /api/members`；新建项目走 `POST /api/applications/new-project`，新增成员走 `POST /api/members` |

后端字段与页面字段的对照集中在 `src/api/adapt.js`。后端金额是整数元，页面也按元显示。后端业务错误返回 `{ "ok": false, "message": "中文提示" }`，`request.js` 的响应拦截器把它挂到 `error.message`，页面直接弹给人看。

**关于「登录」**：后端没有账号密码和鉴权体系，登录页只是让学员选「现在扮演哪个成员」。选中的人存在浏览器 `localStorage`（`src/auth.js`），页面把他的 `memberId` 作为 `operatorId` 随审批/结算请求发给后端，由后端校验「不能自己批自己」「必须是指定审批人」。这不是真正的登录，不能当成安全机制。

后端没有草稿、编辑申请、删除申请、按状态查询、按项目查成员这些能力，页面里对应的按钮已去掉；状态过滤在前端做。「新建项目」必须和首张申请单在同一事务里提交，所以弹窗要求同时填用途和金额。

## 怎样验证页面确实发出了请求

1. 按上面说明启动后端，确认 `http://localhost:8080/api/projects` 能在浏览器打开并返回 JSON。
2. `npm run dev` 后打开 `http://localhost:5173`，按 F12 打开开发者工具，切到「网络 / Network」。
3. 刷新页面，应看到 `/api/members`（登录页）或 `/api/projects`、`/api/applications`、`/api/members` 三条（角色页）请求，状态都是 200。
4. 点一次「申请经费」提交，观察网络面板里 `POST /api/applications` 的请求参数，以及返回体里的 `message`；再回到成员页看三个罐子的数字变化。
5. 控制台（Console）不应有红色报错。若出现 `Network Error` 或 404，先查后端是否启动、`vite.config.js` 的 proxy 是否指向 8080。

页面变化在 PR 中附实际截图。**本轮 agent 尚未亲自启动前端、未执行构建、也未在浏览器里观察过实际请求**（首次启动、构建与浏览器请求按规则由学员完成），因此上述浏览器行为目前是「待学员验证」，不能用示例截图代替运行结果。agent 侧已完成的检查：所有 `.js` 与 `.vue` 的 `<script setup>` 通过 `node --check` 语法检查；后端接口用 curl 核对过地址与返回字段。

## 哪些文件要提交

提交源代码、依赖清单 `package.json` 和锁文件 `package-lock.json`，以及 `vite.config.js`、`index.html`、`.gitignore` 等必要配置。依赖安装目录 `node_modules/` 和构建产物 `dist/` 不提交（已在 `.gitignore`）。本工程用 npm，不要混用 yarn / pnpm 的锁文件。

需要环境变量时，提供示例文件并说明用途，真实值留在本地。前端运行在使用者的浏览器里，可被浏览器读取的配置不能保密；后端密码、令牌和私钥不能放在前端。

## 本目录其它文件

`demo.html`、`演示.html` 是早期静态演示页的本地快照副本（未跟踪），不是本工程的一部分；真正的静态演示页在 `backend/campus-erp-server/src/main/resources/static/demo.html`，由后端直接提供。

## 官方入口

- [Vue 入门与工程创建](https://cn.vuejs.org/guide/quick-start.html)
- [Vue 的 TypeScript 说明](https://cn.vuejs.org/guide/typescript/overview.html)
- [Vite 官方说明](https://vite.dev/guide/)
