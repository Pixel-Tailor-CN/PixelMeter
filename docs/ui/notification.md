# Notifications and Live Update

## 1. Basic Foreground Service Notification

Android requires a notification object while the monitoring Foreground Service runs. When dynamic speed is disabled, `NotificationHelper` provides a minimal basic notification instead of removing it. This requirement does not mean the user must grant `POST_NOTIFICATIONS`: on Android 13+, an authorized Overlay can run with notification permission denied, with the service notification hidden from the notification drawer and the system Active apps / Task Manager indication retained. Notification speed and Live Update cannot be displayed while notification permission is denied.

The notification channel uses a stable `CHANNEL_ID`; its name and description come from localized resources. Channel availability, sound, and importance remain controlled by system settings.

## 2. Dynamic Bitmap Icon

Standard notification mode uses `IconCompat.createWithBitmap()`:

1. The Status bar icon setting selects Total, Upload, or Download.
2. `SpeedFormatter` automatically selects the value and unit from the global Rate unit; Speed Unit and Minimum Display Unit do not constrain the tiny icon.
3. Canvas draws the selected value and unit with two Paint objects.
4. Users can adjust value and unit text-size ratios.

The **Hide /s suffix** setting under General affects the bitmap icon and the Overlay. It also applies to the bitmap icon used in Dynamic low-traffic mode.

Notification drawer content is configured independently: Upload and download, Upload only, or Download only. Drawer text keeps custom prefixes and order.

## 3. Low-Traffic Mode

The threshold applies only to the status bar. While the selected speed (Total, Upload, or Download) is below `key_notification_threshold`, Pixel Meter suppresses Live Update in both modes.

- Static mode shows the static app icon (`ic_speed`) in the status bar.
- Dynamic mode shows the selected speed as a bitmap icon.

In both modes, the notification drawer continues to show real-time speed using the configured display mode, prefixes, order, and units.

A threshold of zero disables low-traffic handling.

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

`NotificationHelper` creates a fingerprint containing visible state plus Rate unit and icon mode. The Service calls `NotificationManager.notify()` only when the fingerprint changes, preventing redundant refreshes and status-bar icon reordering.

## 7. Device Validation

Validate Android 12/12L startup, Android 13+ permission grant and denial, Android 16+ Live Update, light and dark status-bar readability, custom colors across ROMs, and refresh stability with multiple ongoing notifications.
