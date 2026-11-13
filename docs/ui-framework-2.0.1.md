# LiquidGlass UI 2.0.1 接入

日期：2026-11-04；应用版本：1.2.5（versionCode 87）。

## 依赖来源

依据本地框架 `C:/IDE/Android/liquidglass_sketch/README.md` 与 `docs/component-library.md`，接入正式坐标 `dev.liquidglass:liquidglass-ui:2.0.1`。框架源码参考提交为 `00765fe1807cf96068dc5ff91d969b5c7a8f91bc`；本次未修改框架工作区。

默认 Maven 仓库为 `C:/IDE/Android/liquidglass_sketch/dist/maven`，可以通过 `-PliquidglassRepo=<仓库绝对路径>` 覆盖。`exclusiveContent` 将 `dev.liquidglass` 限定到该仓库；UI、navigation、core 均由发布元数据解析为 2.0.1，不混入源码模块。迁移环境时需要整个 Maven 目录，单独顶层 AAR 不包含传递依赖。

## 接入变化

- 保留 `Ios27PageTheme` 的列表颜色、字体和页面布局，在其内使用 `GlassTheme(standard = GlassStandard.Ios27)` 提供公开控件的主题。
- 开关与滑块使用受控状态接口，滑块松手保存及还原逻辑保留。行内控件继续采样独立的纯色 `CanvasBackdrop`。
- 底栏采用 `GlassTabBar` 的 Standard 预设，62dp 高度、16dp 独立按钮间距，最大宽度 360dp；三个页面独立保留滚动状态。独立按钮通过 `searchItem` 和 `onSearchClick` 绑定“重启作用域”。旧的手写酷安材质参数与 94dp 项宽不再覆盖公开组件。
- `SettingsModalLayer` 只适配业务几何与背景，调用公开 `GlassModal` / `GlassModalSurface`，使用框架 BottomSheet 动画。取消宿主的重复滑动/淡入淡出计时及返回键处理，框架负责关闭动画结束前保留内容。
- 弹层外部遮罩仍透明；颜色选择器保留中文文案、正方形网格、ARGB 回传、预设编辑及持久化。关闭液态玻璃时使用框架不透明纯色表面；日志选择、开关、滑块和导航继续走 ColorOS 原组件分支。
- 页面录制层、顶部渐进模糊、浮动底栏与弹层继续保持兄弟采样层级。面板上的完成按钮只采样框架导出的弹层材质，不录制交互内容。
- 颜色面板源码检查同步到框架的新 `visible` 接口及模态适配器；底角工具同步移除 Android 13 以下不可达分支。
- ColorOS 原生底栏的图标读取改用 `LocalResources`，满足新版 Compose 的配置感知检查；日志面板复用框架底角工具。

本次只更改应用 UI 接入与版本，未修改 SystemUI / system_server Hook 或 SystemUI 切换器。

## 验证

执行命令：

```powershell
node tools/check-framework-color-picker.mjs
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleRelease --offline --console=plain
```

构建与静态检查不能证明实际玻璃效果或手势手感。安装、浅深色切换、底栏点按/拖动、重启按钮、颜色与日志弹层的打开/关闭及 ColorOS 原组件模式需另外在设备上验收。

三份 AAR 的 SHA-256 与各自发布校验文件一致；所使用的 `GlassComponents`、`GlassModal`、`GlassModalSurface`、`GlassTabBar`、`GlassTheme` 源码与发布的 sources.jar 一致。Release 依赖解析确认三层均为 2.0.1。

本次结果：75 项 JVM 测试通过（无失败或跳过），Lint 为 0 错误、54 警告、6 提示，签名 Release 构建成功。警告仍包含内部 API、Material 2 / 3 混用及样式建议，未通过关闭 Lint 隐藏。APK v2 签名验证通过，压缩后的 Xposed 入口与 DEX 定义一致，作用域及 API 102 元数据保留；libxposed API 实现未打包。框架公开组件出现在 R8 映射中，颜色工具栏原稿资源与源文件一致。

交付包：`evidence/ui-framework-2.0.1-20261104/Soundbar-1.2.5-release.apk`（16,984,125 字节）。SHA-256：`13ad9d9e7210d1306cb0a665f5f1c19b1b86b35b175cdaa7d58c6fecfdbcf8b9`。同目录 `verification.json` 保存签名、测试与包检查结果。本次未安装或操作手机。
