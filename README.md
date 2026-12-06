# 泥坛（LumaGA）

<p align="center">
  <img src="docs/logo.png" width="128" alt="泥坛 logo">
</p>

MIUIX 风格的 NGA（bbs.nga.cn）第三方客户端。界面走 HyperOS 的设计语言：液态玻璃悬浮 Dock、Miuix 真组件、大标题顶栏，浏览、回帖、收藏、短消息一应俱全。

当前版本：**v1.8.16**

## 截图

主页 | 列表页 | 帖子页 | 帖子页
--- | --- | --- | ---
![主页](docs/screenshots/mnga_home.jpg) | ![列表页](docs/screenshots/lumaga_list.jpg) | ![帖子页](docs/screenshots/lumaga_post.jpg) | ![帖子页](docs/screenshots/lumaga_post_2.jpg)

## 功能

- **悬浮玻璃 Dock 底栏**：主页 / 版面 / 收藏 / 我的四栏（「版面」页可自定义常逛版面、「主页」入口可指向任意版面）。玻璃材质三档可切换——毛玻璃 / 磨砂玻璃 / 液态玻璃，并有透明度、折射、模糊、饱和度、色散等参数微调；选中药丸拖动带透镜形变
- **Miuix 真组件 + SharedNav 导航**：全局 Miuix-KMP 组件（含菜单与弹窗），导航为卡片式转场 + 可跟随手指的预测式返回
- **顶栏渐进模糊**：内容滚到顶栏之下时，顶栏区域自上而下渐进模糊，滚动页与静态页形态一致
- **阅读进度记忆**：帖子读到哪一层会被记住，重开自动恢复到上次的楼层；收藏帖子同理
- **浏览与互动**：版块列表、帖子列表（默认 / 最新回复 / 最新发布 / 热门 / 推荐排序，下拉刷新，滑动收藏）、帖子详情（楼中楼评论、点赞点踩、引用回复、只看作者、跳楼定位、图片查看）
- **发帖与编辑器**：圆形玻璃回复按钮点开全编辑器回帖；支持发新帖、匿名发帖
- **收藏**：版块收藏（可跨设备同步）、话题收藏、多收藏夹
- **搜索与深链**：版块 / 话题 / 用户全局搜索；`mnga://` 深链直达（如 `mnga://forum/f/722`、`mnga://search?key=关键词`），剪贴板里的链接会在回到前台时自动识别跳转
- **消息与账号**：短消息、通知列表与未读角标、浏览历史、每日签到；内置 WebView 登录，可多账号切换
- **个性化**：深浅色主题、主题色、字号独立设置、图片缩放、屏蔽用户与关键词
- **扩展 BBCode 渲染**：补齐 `[style]` / `[randomblock]` / `[fixsize]` / `[comment]` 等标签的渲染，小说评分帖可正常阅读
- **Plus 功能解锁**：多账号、多收藏夹、只看作者、跳楼、阅读进度恢复、屏蔽、匿名等 Plus 功能可直接解锁使用

## 下载与安装

到本仓库 [Releases](https://github.com/Yuxiximyxx/LumaGA/releases) 下载最新版 `LumaGA_<版本号>.apk` 安装即可，首次打开用 NGA 账号登录。

**签名说明**：本应用使用自有签名，与其他渠道的同名应用签名不同，不能互相覆盖安装；如已装其他版本，请先卸载再装。同一仓库历次 Release 之间可直接覆盖升级。

## 构建

```bash
./gradlew assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。需要 JDK 17 与 Android SDK（compileSdk 36）。

`liblogic.so` 已预编译并检入 `logic/src/main/jniLibs/`，纯 Gradle 构建不需要 NDK 或 Rust 工具链。改动 `rust/` 下源码后，重新生成并提交原生库：

```bash
rust/build-jni-libs.sh      # 重编 liblogic.so（arm64-v8a / x86_64 / x86）
rust/gen-kotlin-protos.sh   # 仅当 rust/protos/ 变更时
```

两个脚本都需要 `protoc`，第一个还需要 `cargo-ndk` 与 Android NDK。

## 技术栈

- Kotlin + Jetpack Compose，UI 组件以 Miuix-KMP 为主
- 导航：SharedNav；玻璃效果：Kyant Backdrop 采样 + Haze 渐进模糊
- 核心逻辑层为 Rust，经 JNI 以 `liblogic.so` 接入（`logic/` 模块封装，`rust/` 为其源码）

---

Copyright © 2026 Yuxiximyxx
