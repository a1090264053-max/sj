# 掌上触控板 · PocketPad Android

[下载 v0.2 APK](https://raw.githubusercontent.com/a1090264053-max/sj/pocketpad-android/download/Pad.apk) ｜ [SHA-256 校验值](download/SHA256SUMS)

用安卓手机通过蓝牙控制 iPad 或 Mac。测试版已签名，尚未完成真机配对测试。需要 Android 9 或以上且系统支持蓝牙 HID 外设模式。手机模拟标准键鼠，三指操作通过快捷键实现，原生多点触控手势可能有差异。

## 首次连接

1. 在安卓手机安装 APK，打开蓝牙并允许附近设备权限。
2. 点「配对」，允许临时可见。在 iPad 或 Mac 蓝牙设置中选择手机，核对配对码。
3. 若未自动连接，点「设备」选择已配对的主机。使用时保持应用在前台。
4. 下次启动会尝试重连。连接时点「设备」可断开并清除自动连接记录。仅与自己的设备配对。

## 操作

单指移动、轻点左击、按住 450 毫秒拖动。双指轻点右击，上下滑动滚动。三指横滑切换应用。「设置」可调整速度、反向滚动和点击触感。虚拟键盘按美式布局发送按键，中英切换依赖对端输入法设置。应用不申请联网权限。

## Linux 构建
在同一目录准备 Android SDK Platform 35 的 android-35/、Build Tools 35.0.0 的 android-15/、Eclipse ECJ 3.38.0 的 ecj.jar、Java 21、zip。使用独立测试密钥，正式发布请另建安全签名流程。
```
mkdir -p ../output
keytool -genkeypair -alias pad -keystore test.p12 -storepass android -keyalg RSA -validity 3650 -dname CN=PadTest
bash build.sh
```
构建产物位于 `../output/Pad.apk`。自行生成的测试签名无法覆盖安装仓库内的版本。
