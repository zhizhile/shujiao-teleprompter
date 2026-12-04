# Android 版本发布

Android 源码在 `android/`。归档的发布版本使用 JDK 17、Android SDK Platform 35 和 Build Tools 35.0.0。签名密钥由发布者在仓库外保管。

1. 在本仓库提交本轮源码、素材和用户文档。更新 `android/AndroidManifest.xml` 的 `versionName`，并递增 `versionCode`。
2. 用本轮源码生成 APK，使用与上一正式版相同的应用签名密钥签名。用 Android Build Tools 的 `apksigner verify --verbose --print-certs` 检查 APK，核对包名、版本号和证书，测试旧版覆盖更新及悬浮提词流程。将实测范围写进发布说明。
3. 推送本次提交，并为确切的发布提交创建唯一标签，如 `v1.2`。在 GitHub Releases 选择该标签，新建发布草稿。
4. 上传签好的 APK，每次都使用附件名称 **shujiao-teleprompter.apk**。在发布说明里写明用户可见的变化、兼容性和附件的 SHA-256。
5. 附件就绪后发布。正式版设为 **Latest release**，预览版标记为 **Pre-release**。旧标签与旧附件作为对应版本的快照保留。
6. 退出登录后验证 README 顶部的「下载最新版」链接，确认下载文件的 SHA-256 与本次附件一致。在 README 的版本记录中补充本次发布页。

应用包名为 `studio.shujiao.cue`。1.0 和 1.1 正式版的签名证书 SHA-256 为 `c061817a55da4b49e9765d0c965fb5621ec2b09c79b6135759157b0cf2a762bc`。
