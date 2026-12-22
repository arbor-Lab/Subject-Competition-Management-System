# SCMS Frontend Polish & CSS/Class Governance Specification

> **目标**：在不更换现有技术栈（**Vue 3.4 + TypeScript + Vite 5 + Tailwind CSS 3.4 + Element Plus 2.13 + Pinia + Vue I18n**）的前提下，系统性清除全局样式冲突、暗黑模式破损、表格/卡片/弹窗显示异常与移动端导航缺失，将 SCMS 打磨为成熟、稳健、好用的高校学科竞赛管理平台。
> 必须严格遵守 [KAG-Pro/docs/DESIGN_SYSTEM_SPEC.md](../../KAG-Pro/docs/DESIGN_SYSTEM_SPEC.md) 的基础设计宪法。

---

## 1. 现状静态审计发现的 6 类高优显示问题（代码实测定位）

基于对 `frontend/src/style.css`（18.1 KB）、`frontend/src/App.vue`（35.8 KB）、`frontend/tailwind.config.js` 与 47 个 `.vue` 文件的全面扫描，以下 6 类问题直接导致页面显示异常：

### 问题 1：Dark Mode 下的 `color-mix(..., white) !important` 泛白破损（高危）
- **定位**：`src/style.css` L105–130、L154–158、L211–215；`src/App.vue` L797；`src/views/chat/ChatView.vue` L2227（硬编码 `#e0e7ff !important`）。
- **现象**：`.dark .dark\:bg-primary-900\/30`、`.el-button--primary.is-plain`、`.el-tag--primary`、`.border-primary-100/200` 在暗黑模式下混入了 `white`，导致深色背景上出现刺眼的亮白底块，文字对比度严重受损。
- **修复方案**：移除对 Tailwind 工具类（`.text-primary-*` / `.bg-primary-*` / `.border-primary-*`）的全局 `!important` 劫持；改为在 `tailwind.config.js` 与 `:root` / `.dark` 中用 `rgb(var(--ui-primary-rgb) / <alpha-value>)` 与语义背景变量自然实现双模式混色（暗色混入 `var(--ui-surface-strong)` 而非 `white`）。

### 问题 2：Element Plus 主题变量未桥接，35+ 处 `!important` 补丁治标不治本（高危）
- **定位**：`src/style.css` L94–245，缺少对 `--el-bg-color`、`--el-fill-color-blank`、`--el-text-color-primary`、`--el-border-color`、`--el-table-bg-color`、`--el-table-header-bg-color`、`--el-color-primary` 的系统桥接。
- **现象**：切换 Dark Mode 时，`<el-table>`、`<el-input>`、`<el-select>`、`<el-descriptions>`、`<el-card>` 出现白底黑字与暗底灰字混杂；部分页面又在局部 `<style>` 中再加 `!important`（如 `UserManagement.vue`、`ChatView.vue`），引发层叠雪崩。
- **修复方案**：新建 `src/styles/element-bridge.css`，在 `:root` 和 `.dark` 中完整映射 Element Plus 官方 CSS 变量（参考 Element Plus Dark Vars 标准），将 `style.css` 中的 `!important` 数量削减 80% 以上。

### 问题 3：语义徽章、指标图标、骨架屏与通知列表在 Dark Mode 不可读（高危）
- **定位**：
  - `src/style.css` L505–575：`.status-badge--soft.*`、`.status-badge--outline.*`、`.metric-tile__icon--*` 全部硬编码亮色模式深字（`#4338ca`、`#047857`、`#c2410c`、`#b91c1c`、`#475569`），暗色模式下几乎看不清。
  - `src/style.css` L655–665：`.loading-skeleton-card` 硬编码白色渐变。
  - `src/App.vue` L512–523：通知下拉框单条通知使用 `text-neutral-800`、`text-neutral-600`、`hover:bg-neutral-50`、`border-neutral-50`，完全缺失 `dark:` 适配。
- **修复方案**：为 `status-badge`、`metric-tile__icon`、`loading-skeleton-card` 定义语义化 Light/Dark 双模式 Token，并补齐通知面板暗色样式。

### 问题 4：`.el-tag` 全局覆盖导致表格与多标签区域溢出/裁切（中高危）
- **定位**：`src/style.css` L219–232（强制 `overflow: visible !important; text-overflow: clip !important; line-height: 1 !important;`）。
- **现象**：在 `UserManagement.vue`、`ExpertTagManagement.vue`、`RecruitmentSquare.vue` 等含多技能标签的表格单元格中，长标签无法正常省略截断，或行高过紧导致中文字体上下贴边。
- **修复方案**：恢复安全的 `line-height: 1.25` 与可控的 `max-width` 省略策略（默认允许正常裁切，图标通过 `inline-flex items-center gap-1` 自然对齐，无需暴力 `overflow: visible !important`）。

### 问题 5：内容层过度毛玻璃 + 导航栏死输入框 + 移动端路由不可达（中危）
- **定位**：
  - `src/style.css` L430：`.page-section` 给所有正文大卡片加上 `backdrop-filter: blur(18px)`（违背 Apple HIG 材质克制原则且拖累长列表滚动性能）。
  - `src/App.vue` L464–471：顶栏搜索框无 `v-model`、无事件绑定，属于无效占位控件。
  - `src/App.vue` L564–578：移动端底部导航写死 `filteredNavItems.slice(0, 5)`，导致管理员/教师/专家的核心页面（数据看板、用户管理、申诉管理、仲裁、专家评审、个人中心）在 `< 768px` 下完全无法进入。
- **修复方案**：
  - 移除 `.page-section` 内容层 `backdrop-filter`，仅保留在浮层 Popover / Drawer / 顶栏；
  - 顶栏搜索框接入真实全局竞赛快捷搜索（回车跳转 `/` 并带 `?keyword=...` 参数），或在非检索页收起为快捷搜索触发器；
  - 移动端底部保留 4 个最高频入口 + 第 5 个「更多」按钮，点击拉起完整角色导航抽屉（`el-drawer`），确保全部角色路由 100% 可达。

### 问题 6：宽表格、超大单文件视图与弹窗窄屏溢出（中危）
- **定位**：
  - 高密度表格页：`UserManagement.vue`（9 列）、`AppealManagement.vue`（8 列）、`ExpertTagManagement.vue`（固定 `height="680"` 在小屏笔记本上裁切）、`WorkReview.vue`、`CompetitionDetail.vue`（71 KB）、`RecruitmentSquare.vue`（可展开推荐表格）。
  - `ChatView.vue`（100 KB）在窄屏下侧边联系人列表与消息区容易挤压。
  - 全局字体栈仅写 `'Inter'` 缺少中文字体优化；媒体查询散落 `900px` / `767px` 未对齐 Tailwind 断点。
- **修复方案**：
  - 为所有 `<el-table>` 统一封装响应式表格容器（横向平滑滚动 + 表头不换行 + 操作列合理宽度，避免 `height="680"` 写死导致小屏双重滚动条）；
  - 统一所有 `<el-dialog>` 的响应式宽度约束（`width: min(92vw, <desktop-px>)`）与内部最大滚动高度（`max-height: 75vh; overflow-y: auto`）；
  - 中英字体栈补齐 `PingFang SC / Microsoft YaHei`，KPI 与评分列开启 `tabular-nums`。

---

## 2. 轻量重构原则（低风险、不改后端契约）

1. **零后端 API 改动**：不修改 `src/api/*.ts` 请求结构与 Spring Boot 后端接口。
2. **零业务逻辑重写**：不破坏现有 `data-testid` 属性（保护已有 E2E/单测定位器）与 `vue-i18n` 中英双语键。
3. **分 2 个聚焦 PR 推进**：
   - **PR-1（样式基础设施与壳层治理）**：拆分 `src/style.css` 为 `tokens.css` + `element-bridge.css` + `components.css`，修复问题 1–5（暗黑模式、Element Plus 变量桥接、`el-tag`、内容层去模糊、顶栏搜索与移动端完整导航抽屉）。
   - **PR-2（高频核心页面显示巡检与精修）**：按优先级逐一修复并优化 `HomeView` / `CompetitionList` / `CompetitionDetail` / `RecruitmentSquare`（突出技能互补推荐卡片）/ `TeamManagement` / `UserManagement` / `ExpertTagManagement` / `AppealManagement` / `ChatView` 的表格、弹窗与窄屏布局，跑通 `npm run build`（含 `vue-tsc --noEmit`）并在三断点完成视觉核查。
