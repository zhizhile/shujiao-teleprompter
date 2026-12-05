# 薯角提词器

把稿子放到镜头旁，边看边拍。适用于 Android 10 及以上手机。

**[第一次用？点这里看手机安装指南](docs/install.md)**　·　[直接下载最新版 APK](https://github.com/zhizhile/shujiao-teleprompter/releases/latest/download/shujiao-teleprompter.apk)

## 功能与界面

<p>
  <a href="docs/screenshots/01-recording-modes.webp"><img src="docs/screenshots/01-recording-modes.webp" width="390" alt="支持两种拍摄方式，可在 App 内录制或搭配手机自带相机。"></a>
  <a href="docs/screenshots/02-live-preview.webp"><img src="docs/screenshots/02-live-preview.webp" width="390" alt="支持实时预览稿窗，可以在备稿时调整字号、速度、透明度和宽高。"></a>
</p>

<p>
  <a href="docs/screenshots/03-system-camera.webp"><img src="docs/screenshots/03-system-camera.webp" width="390" alt="支持用手机自带相机拍摄，按住移动可拖动稿窗，也可拉动右下角调整大小。"></a>
  <a href="docs/screenshots/04-scroll-speed.webp"><img src="docs/screenshots/04-scroll-speed.webp" width="390" alt="录制中可调节提词速度，调速不会中断系统相机的录像。"></a>
</p>

<p>
  <a href="docs/screenshots/05-in-app-recording.webp"><img src="docs/screenshots/05-in-app-recording.webp" width="390" alt="支持在 App 内直接录制，可以切换镜头、选择画质或双指变焦。"></a>
</p>

界面来自 Android App 的模拟器截图，取景人物为 AI 生成示意。点击图片可以查看大图。

## 使用教程

<details>
<summary>展开漫画教程</summary>

<img src="docs/comic/start.webp" width="440" alt="开拍前，薯角对着手机忘了下一句。把台词放到镜头旁，可以在提词器里直接拍，也可以搭配自己的相机。">

### 在 App 内录制

在「我的口播稿」贴上台词，或先用示例。点 **「直接拍口播」**，允许使用相机和麦克风。

<img src="docs/comic/record.webp" width="440" alt="薯角在三脚架前试拍。选好镜头和画质，点「开始录制」，稿子会自动滚动。说完点「结束并保存」，视频就在相册里。">

- **调画面**　开拍前可以换前后镜头，优先使用 1080p，支持的镜头也可选 4K。在取景画面上用双指张开可以放大。
- **忘了词**　点「暂停提词」，找到位置再点「继续提词」。录像会继续，台词只显示在你的屏幕上。

### 用手机自带相机拍摄

点 **「开启悬浮提词」**，按提示允许悬浮窗，返回后点「打开系统相机」。用相机的录像键开拍，再点稿窗上的「滚动」。

<img src="docs/comic/overlay.webp" width="440" alt="薯角把稿窗拖到系统相机的镜头旁。按住「移动」拖动，拉右下角改大小；滚得太快时点「调速」，向左拖滑块，再点「完成」。">

稿窗挡住相机按钮时，点「收起」，再点「薯」字小球就能展开。拍完用相机的录像键结束，点「关闭」收起稿窗。

</details>

**把教程发给朋友**　[打开适合手机阅读的安装页](https://zhizhile.github.io/shujiao-teleprompter/install/)。里面的下载按钮始终指向最新版；装过旧版，再次下载并选择「更新」即可保留稿件和设置。

## 网页版与项目资料

[打开网页版](https://zhizhile.github.io/shujiao-teleprompter/) · [网页版四格教程和常见问题](docs/web.md) · [Android 源码](android/) · [历史版本和安装包](https://github.com/zhizhile/shujiao-teleprompter/releases)

<details>
<summary>展开 Android 版本记录与维护说明</summary>

| 版本 | 用法 | 下载 |
| --- | --- | --- |
| 1.5.1 | 精简备稿页，实时预览随稿窗高度收放 | [1.5.1 发布页](https://github.com/zhizhile/shujiao-teleprompter/releases/tag/v1.5.1) |
| 1.5 | 直接拍口播或搭配系统相机，支持选画质、切镜头和变焦 | [1.5 发布页](https://github.com/zhizhile/shujiao-teleprompter/releases/tag/v1.5) |
| 1.4 | 在悬浮稿窗里直接调滚速 | [1.4 发布页](https://github.com/zhizhile/shujiao-teleprompter/releases/tag/v1.4) |
| 1.3 | 在相机界面直接拖动稿窗、拉右下角改变宽高 | [1.3 发布页](https://github.com/zhizhile/shujiao-teleprompter/releases/tag/v1.3) |
| 1.2 | 在设置页实时预览字号、滚速、底板和窗口宽度 | [1.2 发布页](https://github.com/zhizhile/shujiao-teleprompter/releases/tag/v1.2) |
| 1.1 | 悬浮稿窗，可拖动、收成小球，在系统相机拍摄 | [1.1 发布页](https://github.com/zhizhile/shujiao-teleprompter/releases/tag/v1.1) |
| 1.0 | 早期 Android 版，在提词器内使用前置镜头录像 | [1.0 发布页](https://github.com/zhizhile/shujiao-teleprompter/releases/tag/v1.0) |

顶部下载入口始终指向最新正式 Release。每个版本的发布页保留当时的 APK、源码快照和更新说明。Android 源码见 [android](android/)，后续发版步骤见[维护说明](docs/releasing.md)。

</details>

界面使用小赖字体，见[字体许可及署名](font-license.txt)。
