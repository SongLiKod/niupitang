# 牛皮糖（niupitang）

> 黏上了，就甩不掉——不亲手确认完成，它就一直提醒你。

「牛皮糖」是一款 Android 原生顽固型提醒 App：到点不只响一声，而是持续弹、反复催，必要时直接把你送进目标 App 的对应页面；只有你亲手点了「完成」，它才会闭嘴。

- 需求文档：[`docs/牛皮糖-需求文档.md`](docs/牛皮糖-需求文档.md)
- 技术方案：[`docs/牛皮糖-技术方案.md`](docs/牛皮糖-技术方案.md)

## 功能概览

- **顽固提醒**：精确闹钟（`AlarmManager.setAlarmClock`）+ 前台服务 + WorkManager 兜底；通知不可划掉，只能「完成 / 稍后 / 放弃」。
- **后台守护**：可开关的低优先级前台服务，普通划掉后台后仍尽量保活并每 15 分钟重排；开机/应用更新后自动恢复。系统设置里的「强行停止」会清空闹钟，这一点任何 App 都无法绕过。
- **催办升级**：糖霜 → 粘手 → 拉丝 → 糊住四档强度，按间隔递增、每日次数上限、静默时段、预提醒。
- **专属提示音**：可用系统默认闹钟音、系统铃声，或 17 条内置中性语音提醒（起床、上班、下班、开会、出门、休息、喝水、吃药、运动、专注、睡觉、催办等）。内置语音的文案已去掉「好不好呀」这类肉麻表达，改由系统 TTS 在本地生成中性短句音频；首次启动会在后台准备，未准备好时先回落到系统默认闹钟音。每条任务可以单独覆盖声音，未设置时跟随全局；任务完成时用中性系统语音播报「任务已完成：任务名」，并可在设置里关闭。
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

### 版本号

App 版本号统一由根目录 [`version.properties`](version.properties) 管理：

```properties
VERSION_CODE=1
VERSION_NAME=1.0.0
```

修改版本时只需改这个文件。APK 的 `versionCode` / `versionName`、设置页与关于页显示、共享代码中的 `AppVersion` 常量都会自动同步；CI 发布时也会校验 tag 必须为 `v{VERSION_NAME}`。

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

## 免责声明

本软件为个人兴趣爱好开发产物，仅供个人学习、娱乐、非商业性质免费使用。本人对本软件享有全部合法知识产权，**未经作者本人书面许可，任何单位及个人不得对本软件进行二次开发、修改、复刻、衍生创作，不得将本软件及相关资源用于商业盈利、引流变现、付费售卖等一切牟利行为**，严禁任何违规商用、二次开发及非法传播行为。本软件无任何商业用途及商业服务属性，使用者在使用本软件的过程中，需自觉遵守当地法律法规及网络使用规范。因违规使用、私自篡改软件内容、非法商用、不当操作软件所造成的一切直接或间接损失、法律责任、纠纷风险等，均由使用者本人自行承担，软件作者不承担任何连带法律责任与相关后果。凡下载、安装、使用本软件，即代表本人已完整阅读、理解并自愿接受本声明全部条款。
