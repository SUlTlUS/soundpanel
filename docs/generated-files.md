# 生成文件与清理

所有命令从仓库根目录运行。Python 工具的相对输出路径以仓库根目录为准，从其他目录启动也不会散写文件。

| 内容 | 位置 | 生命周期 |
| --- | --- | --- |
| Gradle 构建输出 | 各项目、模块的 `build/` | 可重新构建 |
| 工具中间文件、反编译结果 | `.tmp/<任务>/` | Python 中间文件退出时清理；反编译结果手动清理 |
| 录屏、截图、设备诊断、发布包和验证记录 | `evidence/<任务>/<会话>/` | 保留，人工确认后归档或删除 |
| 临时日志级别的恢复状态 | 诊断输出目录内 `temporary-log-level.json` | 完成 `restore` 后转为 `restored-log-level.json`，不能当临时垃圾删除 |

`.tmp/`、构建输出、Python 缓存及工具 `.class` 不进入版本控制。`evidence/` 沿用现有忽略规则，已跟踪的 `earphone-contract.md` 保留。不要把仅有一份的设备输入、证据或发布包放进 `.tmp/`。

## 清理

```powershell
# 预览
pwsh -File tools/clean-generated.ps1 -WhatIf
# 清理可再生输出、Python/编译缓存和浏览器自动化临时记录
pwsh -File tools/clean-generated.ps1
# 确认没有构建或工具在运行时，也可清理项目 Gradle 缓存
pwsh -File tools/clean-generated.ps1 -IncludeGradleCaches
```

脚本仅处理列出的生成目录、`tools/*.class` 和根目录误生成的 `nul`，检查路径范围、符号链接和 Git 跟踪文件；不清理 `evidence/`、签名文件、SDK 配置、外部 APK 输入或用户级 Gradle 缓存。清理前请停止正在使用这些生成目录的构建和工具。

## 工具输出

```powershell
# 保留原有设备专用手势；默认生成独立会话目录及唯一的手机端录屏文件
python tools/record-corners.py --serial <设备序列号>
# 可指定输出目录；已有 corner-stable.mp4 时拒绝覆盖
python tools/record-corners.py --serial <设备序列号> --output evidence/corner-check/session-01

python tools/multi-app-volume-diagnostics.py <设备序列号> capture --output evidence/multi-app-volume-toggle/session-01
python tools/multi-app-volume-diagnostics.py <设备序列号> debug --output evidence/multi-app-volume-toggle/session-01
python tools/multi-app-volume-diagnostics.py <设备序列号> restore --output evidence/multi-app-volume-toggle/session-01
```

诊断工具保留旧的默认状态目录 `evidence/multi-app-volume-toggle/runtime-20261017`，便于恢复已有诊断会话；新会话建议显式传入 `--output`，`debug` 与 `restore` 必须使用同一目录。手机断连时远端删除可能失败，但本地中间文件仍会清理，恢复状态会保留。录屏输出先下载到 `.tmp/`，成功后才转为正式证据。

Java 工具从仓库根目录启动。编译时使用 `javac -d .tmp/java ...` 将类文件集中放置，不在 `tools/` 旁生成；反编译工具默认写入 `.tmp/decompile/<完整类名>.java`，可通过 JVM 参数 `-Doutput=evidence/<任务>/decompiled` 显式保留。APK 输入仍使用 `-Dapk=<输入路径>`，省略时沿用 `evidence/SystemUI.apk`。

Shell 命令输出重定向也应进入 `.tmp/<任务>/` 或对应证据目录。PowerShell 丢弃输出使用 `$null` 或 `Out-Null`，避免 `> nul` 生成同名文件。
