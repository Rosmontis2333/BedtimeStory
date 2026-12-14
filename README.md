# 枕边物语

面向骁龙 8 Elite 的个人睡前阅读器。当前是实验版，目标机型为 iQOO Neo 11。Java 原生界面和前台播放服务通过 JNI 调用 Bellbird 的 Rust 引擎。使用 Android 11 或更新版本，建议预留至少 6 GB 空间。

## 使用

1. 进入「声音」，导入本人有权使用的干净普通话录音。在「截取参考片段」中从前十分钟选择 2 到 8 秒连贯语音并试听。未指定构建样本时必须先导入录音。
2. 在「今夜」播放内置短篇，首次运行会解包模型并生成音色。状态栏显示引擎是否报告 NPU 激活。试听参考原音仅用于核对素材。
3. 在「书架」导入 TXT 或无加密 EPUB。目录可按标题筛选，同号条目按原顺序分别保留。异常编号和未编号条目供人工核对。
4. 暂停后可跳转指定句子、切换书籍或录音。睡眠定时在开始播放时生效，最后一分钟淡出。「昨晚听到哪里了」按最近 61 个有朗读记录的分钟估计位置。
5. 选择提前生成可从当前位置离线准备音频。缓存为 24 kHz 单声道 PCM，每小时约 173 MB。设置页可清理。缓存时长和语速改变后需重新检查缓存命中。

「声音 → 检测模型」使用当前音色在本地合成测试句并检查音频长度及非静音采样，不播放、不调用联网服务。应用进程重启后模型按需加载，播放原音或缓存不会触发加载。

书架中点击「从书架删除」并确认，会移除导入副本、阅读进度、书签、历史及情绪标注。原始文件和共享音频缓存仍保留。目录和句子列表支持搜索、拖动滑条定位。

在设置中可填写兼容 Chat Completions 的 HTTPS 基础地址或完整接口地址及模型名。切换地址会清除旧密钥并关闭联网分析。同地址留空密钥可保留原密钥。

默认不发送文本。选择保存密钥并手动开启联网分析后，自动模式会把每组最多 32 句原文及 5 句上文、3 句下文发送给配置的服务。请求会消耗用户 API 额度。模型只提供语气、语速和停顿，朗读原文来自本地。分析失败使用离线规则。密钥由 Android Keystore 的 AES-GCM 密钥加密。关闭分析不删除本地标注。卸载会删除应用数据。

## 本地构建

需要 Bash、JDK 17 或更高版本、Python 3.11+、Android SDK Platform 35 和 Build Tools 35.0.0、zip、unzip、shasum。指定 `ANDROID_HOME`。在项目目录准备以下上游发布文件，构建脚本会验证 SHA-256。

```sh
gh release download v0.2.1 -R keanji-x/bellbird -p 'bellbird-v0.2.1-qcom-arm64.apk'
gh release download model-v1 -R keanji-x/bellbird -p 'bellbird-model-v1-sd8elite-v79.apk'
export SIGN_STORE=/absolute/path/to/local.p12
export PASS_FILE=/absolute/path/to/password-file
export SAMPLE=/absolute/path/to/optional-reference.wav
export REFERENCES=/absolute/path/to/optional-voice-folder
bash build.sh
```

`SIGN_STORE` 应为单密钥签名库，`PASS_FILE` 首行为密码。两者应保存在项目外。可不设置 `SAMPLE`，此时通过手机导入音频。产物为 `out/BedtimeStory.apk`，仅供本地测试。请保留签名库以便后续覆盖升级。

```sh
mkdir -p out/check
javac -d out/check src/Chapters.java test/ChapterCheck.java
java -cp out/check me.rosmontis.bedtime.ChapterCheck
```

可追加本地回归样本路径，对特定 743 节 TXT 检查标题数量、顺序、重复编号和异常章号。测试文件不随项目提供。

## 依赖与限制

引擎来自 [Bellbird v0.2.1](https://github.com/keanji-x/bellbird/releases/tag/v0.2.1)，[v79 模型包](https://github.com/keanji-x/bellbird/releases/tag/model-v1) 包含 VoxCPM2 推理资产。可选的普通话参考素材来源为 [PRTS 迷迭香语音记录](https://prts.wiki/w/迷迭香/语音记录)。源码仓库不含上游二进制、录音、小说和签名凭据。各组件和素材的权利归各自权利人，公开分发前需独立确认授权。

目前没有通用 CPU 回退。非 v79 设备可测试书架和分章，不能据此判断实际合成表现。自动充电调度和完整音频编辑仍待开发。

## 角色设置

导入多条录音后，重新选择希望作为主音色的那一条。点「绑定」把同一角色的其他片段分配给相应语气。分配关系按主音色分别保存。可用「合成试听」固定短文对比不同语气，或用「试读」试听对应例句。两种试听都不修改听书进度，也不请求 DeepSeek。更改片段会使相应的音频缓存失效。

本地构建可选 `REFERENCES` 目录，文件 `ros1.wav` 到 `ros8.wav` 依次对应含笑、怀念、紧张、轻声、坚定、羞涩、伤感、好奇。每段建议 2 到 8 秒。仅内置主音色会使用这些默认关联，其他角色没有绑定的情绪会回到自己的主音色。关闭动态参考后，语速、停顿和风格指令仍然生效。把起伏设到 0% 可让全书保持温柔。

自动模式默认起伏为 35%，离线按词语、标点和相邻对白判断。固定模式可指定一种语气读完整本书，固定模式与 0% 模式都不会调用 API。语气设定是给模型的提示，实际表现需在 v79 设备上试听。

「选择角色立绘」将本地图片缩小后存入应用私有目录，关联当前主音色。首页居中裁剪并暗化图片。可以调整亮度或恢复星夜背景。

通过 `python3 test/check_package.py out/BedtimeStory.apk "$MODEL" "$SAMPLE"` 检查原模型和打包后的模型、图文件、JNI 导出符号、样本一致性。`MODEL` 为 v79 模型包路径，无样本构建可省略最后一个参数。

## 情绪回归测试

```sh
platform="$ANDROID_HOME/platforms/android-35/android.jar"
mkdir -p out/check
javac -cp "$platform" -d out/check src/Books.java src/Emotion.java test/EmotionCheck.java
java -cp "out/check:$platform" me.rosmontis.bedtime.EmotionCheck
```

在全新 Android 15 ranchu 模拟器上安装带九段素材的主包，首次启动前执行 `bash test/android/build.sh`，再安装 `out/check.apk` 并执行 `adb -e shell am instrument -w me.rosmontis.bedtime.check/.Checks`。该测试只在空白模拟器环境运行，用合成的低音量正弦波验证缓存播放，不验证 NPU 发声。不要把测试包安装到常用设备。
