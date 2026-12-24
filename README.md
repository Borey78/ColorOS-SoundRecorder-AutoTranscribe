# 录音自动转写 1.7.4（versionCode 32）

给 ColorOS 录音机使用的 LSPosed 模块。模块复用录音机和 AI 语音摘记原服务处理转写与摘要，不提供独立 AI，也不修改原应用的账号、协议、网络或服务配额。

- 仓库地址：`https://github.com/Borey78/ColorOS-SoundRecorder-AutoTranscribe`
- 最新 Release：见 [GitHub Releases](https://github.com/Borey78/ColorOS-SoundRecorder-AutoTranscribe/releases)

## v1.6.0 – v1.7.4 核心更新

- **KernelSU 后台保活修复（Watchdog）**：优先使用非 root 广播（带 `FLAG_INCLUDE_STOPPED_PACKAGES` 与 `BroadcastOptions.setShareIdentityEnabled(true)`）及轻量 ContentProvider 唤醒录音机，再多路径探测 `su` 兜底；无 root 授权时不再因找不到 `su` 抛异常崩溃。已在目标设备强杀录音机后实测无 root 冷启动拉起成功。
- **`code=1008` 失败隔离与导出**：原服务连续返回 `1008`（拒绝转写）按指数退避并在达到 3 次后自动移入隔离终态，避免无限空转耗电；同步导出隔离计数与清单到 `bridge.xml` 及 `/data/user/0/com.coloros.soundrecorder/files/quarantine_1008.json`（供电脑端兜底转写），并在第二页提供一键「重置 1008 隔离队列」。
- **精简双页界面（`队列` / `设置与关于`）**：
  - 第一页只保留状态栏、一键「立即扫描 / 重启录音机」、统计仪表盘、搜索与录音列表；砍掉多余说明小字。
  - 第二页收纳核心开关、维护操作（重启录音机、重置 1008 隔离）、同步/Watchdog 诊断信息、版本信息及 GitHub 仓库入口。
- **统计与进度增强**：
  - 新增仅统计转写的细进度条与百分比（自动剔除无法转写/转写失败/1008 隔离项，不计入 AI 摘要；全部可转写录音完成后变绿显示 `100% · 已完成`）。
  - 底部并发负载带颜色区分（`● 转写 N/3` 运行亮绿、`● 摘要 N/1` 运行亮蓝、`隔离 N` 非零标红）。
  - `已转写` / `已摘要` 数字旁新增 `+N` 增量角标，跨切屏持久化记录无人值守新增条数，点击角标可手动重置基线。
- **外层错误码与文件定位**：
  - 失败条目直接在状态徽章展示错误码（如 `● 摘要失败 100001`、`● 已隔离 1008`），详细原因与原应用跳转入口收敛在「结果详情」二级弹窗。
  - 「文件位置」支持一键跳转 ColorOS 文件管理器 / DocumentsUI 定位原录音目录，同时保留原录音与录音机私有目录转写 `.txt` 路径复制。
- **跨进程通信加固**：回传快照的有序广播补齐 `FLAG_RECEIVER_FOREGROUND | FLAG_INCLUDE_STOPPED_PACKAGES` 与自动重试；冷启动空列表时自动触发一次刷新拉齐。

## 处理规则

- 首次安装时自动处理默认关闭，开启后才会扫描并排队待处理录音。
- 管理页以录音机本地数据库为准，不生成独立录音/摘要副本；摘要保存在录音机数据库，无独立文件路径。
- 并发上限：转写最多同时 3 条；AI 摘要最多同时 1 条。
- 错误码归类：
  - `100013`：文本不足 100 字，原服务正常跳过，不重试。
  - `100001` / `100021`：AI 摘要原服务拒绝/不可重试终态，不自动反复提交。
  - `100010`：网络错误，按退避策略重试。
  - `1008`：转写被原服务拒绝，连续 3 次失败后自动隔离并写入 `quarantine_1008.json`。

## 安装与启用

1. 从 [Releases](https://github.com/Borey78/ColorOS-SoundRecorder-AutoTranscribe/releases) 下载已签名 APK 安装。
2. 在 LSPosed 启用模块并勾选两个作用域：
   - `com.coloros.soundrecorder`（录音）
   - `com.coloros.accessibilityassistant`（AI 语音摘记／无障碍助手）
3. 点模块主页右侧 **「↻ 重启录音机」** 按钮（或手动重启上述两个进程）即可生效；建议在系统电池设置里允许本模块完全后台行为，并在 KernelSU 中按需授予 root 权限以启用一键重启与兜底冷启动。

## 兼容与验证环境

- 设备：OPPO PMA110 / Android 17 / KernelSU + LSPosed
- 宿主：ColorOS 录音机 `17.7.10` + AI 语音摘记／无障碍助手 `17.1.24`
- 历史验收记录：[outputs/verification-v1.5.0.md](outputs/verification-v1.5.0.md)、[outputs/verification-v1.4.0.md](outputs/verification-v1.4.0.md)
