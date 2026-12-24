# 连接排查 · Troubleshooting

| 现象 | 建议 |
| --- | --- |
| 找不到 Mac 窗口 | 点击菜单栏的双矩形图标。如有其他显示器，先检查所有桌面。 |
| 相机识别二维码后提示失败 | 刷新二维码，确认选中 Mac 的 Wi-Fi 地址。检查 Mac 所有屏幕上有无名为 Host 的传入连接提示。核对应用来源，在系统设置中仅为该应用授权。无需关闭防火墙。 |
| 两端能 ping 通但扫码超时 | 检查 TCP 18661、UDP 18662，以及无线网络是否隔离设备。系统可能在另一块显示器上等待授权。 |
| 无法采集或反复重连 | 检查屏幕录制权限，完全退出 Mac 应用后再打开。检查平板是否支持 2560 × 1600 H.264 硬解码。 |
| 可以观看但不能点击 | 确认 Mac 已允许辅助功能并勾选触控，平板触控开关也要打开。虚拟屏幕不能作为主屏或镜像。 |
| 掉帧 | 优先试局域网和流畅档。记录两端系统版本、网络类型和动态画面显示帧率。静止时停止发送大量重复帧是预期行为。 |
| 重装后无法重连 | 在平板 ☰ 菜单重新扫码。丢失平板时先在 Mac 撤销全部配对。 |

For a stalled connection, check the Mac's **Host** incoming connection dialog on every display, especially a previous virtual screen. Confirm local network access and a reachable private IPv4 on both devices. Refresh the code and retry within two minutes. If the camera cannot focus, increase window visibility and keep the entire code in view. For blank video, check screen capture access and relaunch. For touch, enable Accessibility and both touch controls. Keep firewalls enabled. Never include an active QR or credentials in issue attachments.
