# 牛皮糖（niupitang）

> 黏上了，就甩不掉——不亲手确认完成，它就一直提醒你。

「牛皮糖」是一款 Android 原生顽固型提醒 App：到点不只响一声，而是持续弹、反复催，必要时直接把你送进目标 App 的对应页面；只有你亲手点了「完成」，它才会闭嘴。

- 需求文档：[`docs/牛皮糖-需求文档.md`](docs/牛皮糖-需求文档.md)
- 技术方案：[`docs/牛皮糖-技术方案.md`](docs/牛皮糖-技术方案.md)

## 功能概览

- **顽固提醒**：精确闹钟（`AlarmManager.setAlarmClock`）+ 前台服务 + WorkManager 兜底；通知不可划掉，只能「完成 / 稍后 / 放弃」。
- **后台守护**：可开关的低优先级前台服务，普通划掉后台后仍尽量保活并每 15 分钟重排；开机/应用更新后自动恢复。系统设置里的「强行停止」会清空闹钟，这一点任何 App 都无法绕过。
- **催办升级**：糖霜 → 粘手 → 拉丝 → 糊住四档强度，按间隔递增、每日次数上限、静默时段、预提醒。
- **长按完成**：可配置按住时长，防止误触；不自动完成，只有用户亲手确认才终止。
- **重复规则**：每天 / 工作日 / 每周 / 每月 / 自定义间隔，支持法定节假日、日期范围、总次数上限。
- **目标 App 直达**：内置常见 App 深链配置，支持占位符替换与自定义 URI，失败自动回退到应用商店 / 网页。
- **数据与统计**：完成日志、热力图、统计页、JSON 导入导出。
- **系统集成**：桌面小组件、快捷设置磁贴、开机与时间变更重排、全屏提醒、权限自检。
- **权限与隐私**：全部数据本地存储，无账号、无云端；定位仅作为 P2 可选实验能力。

## 范围说明

首版按 PRD v1.0 范围交付：F-01 ~ F-15 已实现。F-16「事件/应用触发」在 PRD 中排在 v1.5，当前版本未包含；F-17 云同步不在首期范围。

## 技术栈

Kotlin 2.2 · Jetpack Compose (Material3) · Hilt · Room · DataStore · WorkManager · kotlinx.serialization
Clean Architecture + MVI，多模块 Gradle（`build-logic` 约定插件）。

| 模块 | 职责 |
| --- | --- |
| `core/{design,common,datastore}` | 设计系统、通用工具/日志/节假日、设置存储 |
| `data/{database,repository,applink}` | Room、仓库实现与备份、深链配置 |
| `domain/{model,engine,usecase}` | 领域模型、规则/强度/静默引擎、用例 |
| `feature/{today,tasks,log,settings,alarm}` | 各页面与 ViewModel |
| `service/{alarmcore,launcher,location}` | 闹钟/提醒服务、拉起协调、模拟定位 |
| `widget` | 桌面小组件与快捷磁贴 |
| `app` | 应用壳、导航、启动引导、DI |

## 构建

环境：JDK 17、Android SDK 35。

```bash
# 调试包
./gradlew :app:assembleDebug

# 单元测试
./gradlew :domain:engine:test :domain:usecase:test

# 静态检查
./gradlew lintDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

`local.properties` 中的 `sdk.dir` 需指向本机 Android SDK。

## 目录结构

```
app/                 应用入口、导航、Onboarding、DI
build-logic/         Gradle 约定插件
core/                设计系统、通用能力、设置
data/                Room、仓库、深链配置
domain/              模型、规则引擎、用例
feature/             业务页面
service/             闹钟、提醒、拉起、定位
widget/              小组件与磁贴
docs/                PRD 与技术方案
```
