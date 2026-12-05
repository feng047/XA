# XA Zygisk 3.0.37-z0.1（实验源码）

这是 XAutoDaily v3.0.37 的独立 Zygisk 适配源码，不是可刷入 ZIP，也不是 QAuxiliary 的改名版本。

## 来源
- XA 业务源码及全部依赖来自用户提供的 XA-full.zip。
- ART 引擎、DexMaker 桥接、JNI 注册、Zygisk API 等来自用户提供的 GPL-3.0 TCQT 4.0.2 源码。保留 TCQT GPL/第三方许可证；原始 XA LICENSE 和依赖许可证亦保留。未引入 TCQT 的业务功能或 PLT Hook。
- HookCompat、ZygiskEntry、独立加载、作用域、WebUI 和构建配置为本次适配。原版 Xposed 入口被移除；原版 APK 签名验证源码保持原样。构建使用项目原有 debug 变体，不是官方发行签名。

## 首版范围与未验证项
仅 ARM64 Android 9+；实际可用 Android/ART 版本以设备测试为准。只允许 QQ、TIM 的主进程和 :tool，其他进程和 system_server 不注入。
通过 preAppSpecialize 的 getModuleDir 读取固定 APK，postAppSpecialize 写入宿主私有只读缓存，加载 PathClassLoader。通过 ART Hook 在 Instrumentation.callApplicationOnCreate 前接入原 XA 初始化。原有 MMKV、DexKit、任务逻辑及 QQ 设置入口源码保留。采用 TCQT 的 ART 引擎，不实现完整 Xposed 资源 Hook API，也不是 LSPosed 模块。
WebUI 仅控制 QQ/TIM 注入范围；不显示真实注入状态，不访问账号或任务记录。不提供 root companion、热安装、32 位、国际版或极速版支持。
可能遇到 Zygisk API、getModuleDir/SELinux、Android ART/反射、QQ 加载器、资源注入、原有签名与远程服务兼容问题。本地未完成 Android 构建、未验证所有 Kotlin/DexMaker 调用、未真机测试。

## 云构建
新建独立私人 GitHub 仓库 XA，解压本包到空目录（ZIP 根目录即项目根）。不要覆盖旧 QA 仓库。请确认目录内有 gradlew、app、stub、mmkv、dexkit、openssl 和 .github/workflows/xa-zygisk.yml。

```sh
# Termux，首次上传
cd ~
mkdir XA-cloud-repo
cd XA-cloud-repo
unzip -q /sdcard/Download/XA-Zygisk-cloud.zip
git init -b main
git add -f .
git commit -m 'XA 3.0.37 standalone Zygisk preview'
gh repo create XA --private --source=. --remote=origin --push
gh workflow run xa-zygisk.yml --ref main
```

如果 XA 仓库或目录已存在，请先确认内容，不要直接覆盖。构建使用 Java 17 安装 SDK，再用 Java 11 构建 AGP 7.2.2 / Gradle 7.5.1 / SDK 33 / NDK 27.0.12077973 / CMake 3.22.1。依赖 SDK、Maven 等外部网络服务可用。

```sh
gh run watch
# 成功后下载（若多次运行，指定成功的 run ID）
gh run download -n XA-Zygisk-experimental -D /sdcard/Download/XA-Zygisk
```

得到的 dist/XA-Zygisk-experimental.zip 才是候选可刷入包。请先检查构建产物，不要直接刷源码包。首次测试时停用原版 XA 的 LSPosed 作用域，备份 XA 配置并准备从 KernelSU 禁用模块恢复。
失败时：
```sh
RUN_ID=$(gh run list --workflow xa-zygisk.yml --status failure --limit 1 --json databaseId --jq '.[0].databaseId')
gh run view "$RUN_ID" --log-failed > /sdcard/Download/XA-error.txt
```

本地可复现的检查：`bash -n zygisk/build.sh`、`sh -n zygisk/module/customize.sh`、`node --check zygisk/module/webroot/app.js`、`g++ -std=c++20 zygisk/tests/scope_test.cpp -o /tmp/xa-scope && /tmp/xa-scope`。完整 Android 验证必须由实际云编译与真机完成。
