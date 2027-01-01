# Notifications and Live Update

## 1. Basic Foreground Service Notification

Android requires a notification object while the monitoring Foreground Service runs. When dynamic speed is disabled, `NotificationHelper` provides a minimal basic notification instead of removing it. This requirement does not mean the user must grant `POST_NOTIFICATIONS`: on Android 13+, an authorized Overlay can run with notification permission denied, with the service notification hidden from the notification drawer and the system Active apps / Task Manager indication retained. Notification speed and Live Update cannot be displayed while notification permission is denied.

The base notification, normal speed display, and Live Update use the existing `net_monitor_silent` channel with default importance. The optional low-traffic silent channel, `net_monitor_low_traffic_silent`, uses low importance. Both channels share the original group, have localized names and descriptions, and start with sound and badges disabled. Android and the user control the channel settings.

## 2. Dynamic Bitmap Icon

Standard notification mode uses `IconCompat.createWithBitmap()`:

1. The Status bar icon setting selects Total, Upload, or Download.
2. `SpeedFormatter` automatically selects the value and unit from the global Rate unit; Speed Unit and Minimum Display Unit do not constrain the tiny icon.
3. Canvas draws the selected value and unit with two Paint objects.
4. Users can adjust value and unit text-size ratios.

The **Hide /s suffix** setting under General affects the bitmap icon and the Overlay. It also applies to the bitmap icon used in Dynamic low-traffic mode.

Notification drawer content is configured independently: Upload and download, Upload only, or Download only. Drawer text keeps custom prefixes and order.

## 3. Low-Traffic Mode

The threshold uses the speed selected for the status bar icon (Total, Upload, or Download). A threshold of zero disables low-traffic handling.

**Wait for 3 low-speed samples** is on by default. The third consecutive sample strictly below the threshold activates low-traffic mode. Turning the switch off makes a single low sample sufficient. In either case, the first sample at or above the threshold immediately restores the normal icon or Live Update.

The initial placeholder and replayed speed do not count as new samples. Changing the icon speed selection or threshold starts a new count. Turning the switch on while low-traffic mode is already active keeps it active. Disabling notification speed or losing notification permission clears the count and exits low-traffic mode.

After two minutes with the screen off, monitoring pauses and the drawer shows zero speed. With notification speed enabled and a positive threshold, the service enters or stays in low-traffic mode. Waking the screen preserves that state through the replayed zero until a real sample reaches or exceeds the threshold.

**Action Below Threshold** offers three choices. Each suppresses Live Update while keeping real-time drawer text with the configured display mode, prefixes, order, and units.

- **Show Static Icon** uses `ic_speed` on the original channel.
- **Show Dynamic Speed** uses the selected speed as a bitmap icon on the original channel.
- **Hide Icon (Silent Channel)** uses `ic_speed` on the low-importance channel. The notification may move between the regular or Live Update section and the Silent section of the drawer.

For the third option, open **System notification settings**. On Pixel devices running Android 17 (SDK 37), select **Notifications → Status bar → Notification icons → Priority only**. On earlier versions, enable **Notifications → Hide silent notifications in status bar**.

This Android setting affects all silent notifications on the device. Without it, the static icon may remain visible. The shortcut opens global notification settings where available, then falls back to app notification settings and finally the main Settings screen.

## 4. Live Update

Android 16+ can enable Live Update:

- Use the static `ic_speed` small icon.
- Show compact automatically scaled Total, Upload, or Download text through `setShortCriticalText()`.
- Request Promoted Ongoing presentation with `setRequestPromotedOngoing(true)`.
- Require ordinary notification permission and system support; the manifest declares `POST_PROMOTED_NOTIFICATIONS`.

The separate **Hide /s in Live Update** switch appears when Live Update is enabled on Android 16 or later. It affects only the compact status text and is off by default, independently of the General switch. Neither switch affects the notification drawer, the main screen, or threshold text.

Android decides whether the notification is ultimately promoted.

## 5. Formatting

`SpeedFormatter` is the single source for speed formatting across the main screen, notifications, Live Update, Overlay, and threshold summaries.

The global Rate unit selects Bytes or Bits. Byte units use the existing binary scale with corrected 1024 Auto boundaries; bit units use decimal SI (`b/s`, `kb/s`, `Mb/s`, `Gb/s`). Fixed units show zero, one, or two decimal places based on value range. A minimum display unit can render smaller traffic as zero. All decimal output uses `.`.

## 6. Update Deduplication

`NotificationHelper` includes the channel ID and render mode in the fingerprint alongside the visible content, Rate unit, and icon mode. The Service calls `NotificationManager.notify()` with the same ID (`1001`) when the fingerprint changes. A channel transition therefore updates the notification even if its text is unchanged. Sampling never stops or restarts the Foreground Service to switch channels.

## 7. Device Validation

Validate Android 12/12L startup, Android 13+ permission grant and denial, Android 16+ Live Update, light and dark status-bar readability, custom colors across ROMs, and refresh stability with multiple ongoing notifications.

On a Pixel, check the third low sample, immediate recovery at the threshold, and single-sample entry with the switch off. Try the silent channel with the Android setting both on and off. Verify that only one notification remains and that its drawer text keeps updating.
