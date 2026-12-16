# 录音自动转写 1.5.0 设备验证

- 日期：2026-12-16
- 设备：OPPO PMA110（ColorOS 16 / Android 17）
- 录音机：com.coloros.soundrecorder 17.7.10（17007010）
- AI 语音摘记：com.coloros.accessibilityassistant 17.1.24（1701024）
- 模块：io.github.borey.recorderautotranscribe 1.5.0（versionCode 25）
- 框架：LSPosed 2.2.2

## 验证项

1. LSPosed 日志加载成功：
   - `RecorderAutoTranscribe: recorder 17.7.10 hooks active`
   - `RecorderAutoTranscribe: AI summary service 17.1.24 hook active`
   - `RecorderAutoTranscribe: background summary worker initialized`
2. 周期任务：`periodic job registration succeeded`；后续 `system job started id=1129599538`。
3. 扫描快照：`scan snapshot saved total=280`；桥接状态 `scanState=success`。
4. 真实转写提交：`submit transcription id=10331 accepted=true` 等多条；桥接状态 `transcribed=131`。
5. AI 摘要完整链路：
   - `submit summary id=10374`
   - `summary id=10374 state=start` → `state=render_finished`
   - `summary saved id=10374`
   - 同样确认 `summary saved id=10368/10369/10376`；桥接状态 `summarized=8`。
6. 兼容性修正：新版录音机 `summary.kit.e` / `summary.kit.d`、摘要 API `summary.api.b#m`（新增强制参数）、`summary.request.m`、`FileAsrStatusController.onConvertStatusChange` 新签名与 `ConvertThreadManageApi.startOrResumeConvert` 新参数；AI 语音摘记 17.1.24 的 `SummaryKitSdkHandler` 回调类型由 `ck.k` 更新为 `xn.k`。

## 说明

- 测试过程中模块 Provider 使用 `cmd package unstop --user 0 io.github.borey.recorderautotranscribe` 解除安装后的 stopped 状态；后台守护脚本同时保证模块进程不被 Hans 冻结。
- 摘要服务仍受 ColorOS 原服务配额与账号协议约束，本模块不提供独立 AI。
