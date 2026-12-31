【优化】
· 低流量模式的网速通知阈值现在仅控制状态栏显示，下拉通知始终显示实时网速。

【修复】
· 改用系统汇总的移动流量计数器并在 Android 15+ 跳过热点下游接口，改善热点（含独立 DUN/464XLAT）漏计问题并避免重复统计。
· 修复悬浮窗初始化重入竞态并增强网速采样循环的异常恢复，减少弱网切换时悬浮窗数值卡住的情况。

【Improved】
· The low-traffic notification threshold now applies only to the status bar; the notification drawer always shows real-time speed.

【Fixed】
· Use Android's aggregated mobile traffic counters and skip Android 15+ local hotspot downstream interfaces to cover DUN/464XLAT traffic without double-counting.
· Harden floating-window startup against re-entrancy and recover from transient sampling errors to reduce stuck overlay readings.
