# Network Data Source

## 1. Scope

Pixel Meter adds Android's mobile traffic totals to the byte counts of distinct Wi-Fi and Ethernet interfaces. It filters out VPN tunnels and, on Android 15 and later, local hotspot interfaces to avoid counting the same traffic twice.

## 2. Network Detection

`SpeedDataSource` registers a `ConnectivityManager.NetworkCallback` for `TRANSPORT_WIFI` and `TRANSPORT_ETHERNET`. It caches the `NetworkCapabilities` and `LinkProperties` supplied by `onCapabilitiesChanged` and `onLinkPropertiesChanged`. Synchronous lookups during callbacks can return stale or null results.

A network qualifies for per-interface reads when all of these conditions hold.

1. Both callbacks have supplied data and `LinkProperties.interfaceName` is nonempty.
2. The network advertises Wi-Fi or Ethernet and neither `TRANSPORT_VPN` nor `TRANSPORT_CELLULAR`.
3. On Android 15 (API 35) and later, a network with [`NET_CAPABILITY_LOCAL_NETWORK`](https://developer.android.com/reference/android/net/NetworkCapabilities#NET_CAPABILITY_LOCAL_NETWORK) also has `NET_CAPABILITY_WIFI_P2P`. This skips hotspot downstreams while retaining eligible Wi-Fi Direct networks.

Each callback reevaluates eligibility and removes stale entries. `onLost` clears both the interface entry and the cached callback data for that network.

## 3. VPN Filtering

VPN interface names vary by device and implementation. Filtering by `TRANSPORT_VPN` avoids an unreliable blacklist of names such as `tun0`. Android classifies mobile traffic. When a network advertises both VPN and cellular transports, AOSP [gives VPN priority](https://android.googlesource.com/platform/packages/modules/Connectivity/+/refs/heads/main/staticlibs/framework/com/android/net/module/util/NetworkCapabilitiesUtils.java) when selecting the transport for network statistics.

## 4. Traffic Counters

Each sample reads [`TrafficStats.getMobileRxBytes()`](https://developer.android.com/reference/android/net/TrafficStats#getMobileRxBytes()) and `TrafficStats.getMobileTxBytes()` once, even without a cellular callback. Android's [mobile interface set](https://android.googlesource.com/platform/packages/modules/Connectivity/+/refs/heads/main/service-t/src/com/android/server/net/NetworkStatsService.java) can include a separate tethering upstream (DUN) or a stacked 464XLAT interface that the primary cellular interface name alone would miss. Adding cellular interface counters separately would duplicate traffic.

For each distinct Wi-Fi or Ethernet interface name in the cache, the data source reads both counters.

```kotlin
TrafficStats.getRxBytes(interfaceName)
TrafficStats.getTxBytes(interfaceName)
```

Each `TrafficStats.UNSUPPORTED` result contributes zero independently, preserving the other direction and all other counters. The data source returns separate RX and TX totals to the Repository. Sampling requires no additional `ConnectivityManager` queries.

## 5. Speed Calculation

`NetworkRepository` calculates bytes per second from consecutive successful samples with a positive elapsed time.

```text
downloadSpeed = max((currentRx - previousRx) × 1000 / elapsedMs, 0)
uploadSpeed   = max((currentTx - previousTx) × 1000 / elapsedMs, 0)
```

Sampling durations and loop timing use `SystemClock.elapsedRealtime()`, a monotonic clock unaffected by wall-clock corrections.

The first sample establishes a baseline. Negative deltas caused by counter resets, network changes, or interface recreation are clamped to zero.

## 6. Concurrency and Threads

- The callback stores interface names and callback data in `ConcurrentHashMap` instances.
- Per-interface reads run concurrently with mobile counter reads on `Dispatchers.IO`. The data source sums the results by direction after the reads complete.
- The Repository calculates speeds on `Dispatchers.Default`.

## 7. Pixel Validation

- Test Wi-Fi, cellular, and Ethernet individually, then with multiple networks active. Disconnect and reconnect each available network.
- Repeat the same download with the VPN disabled and enabled. Check that enabling the VPN does not nearly double the reported speed.
- Keep the Pixel screen on. Download on the phone first, then download continuously on a hotspot client alone. Divide the client's downloaded bytes by the elapsed seconds and compare the result with the phone's average download speed in bytes per second over the same interval. Include separate DUN and 464XLAT configurations where available.

## 8. Known Limitations

AOSP [polls eBPF tethering statistics periodically](https://android.googlesource.com/platform/packages/modules/Connectivity/+/refs/heads/main/Tethering/src/com/android/networkstack/tethering/BpfCoordinator.java). Offloaded traffic may appear in batches, so readings can stay flat briefly and then jump. Shortening the sampling interval cannot recover traffic Android omits from its mobile counters.

A network switch or interface recreation can change which counters contribute to adjacent samples. Pixel Meter tracks a single aggregate baseline per direction across interfaces, so a change can produce a one-sample speed spike.
