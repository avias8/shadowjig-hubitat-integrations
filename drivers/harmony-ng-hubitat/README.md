# Harmony-NG driver for Hubitat

With Logitech outages recently (~winter 2026) I switched my Harmony Remote and Hub to use this 3rd part firmware: https://github.com/Harmony-NG/harmony-ng
As such a Hubitat integration was missing, so I created this integration.  

This Hubitat parent driver connects to a Harmony-NG Hub (github link above) activities and creates a **Generic Component Switch** child for each activity. Turn a child on to start the activity. Turn the active child off, or turn the parent off, to power everything off. Turning an inactive child off will not stop the currently running activity. **Refresh** also updates the names and labels of existing activity children, including children whose labels were changed manually in Hubitat, without replacing their devices.

The driver polls the Hub for status (30 seconds by default), so changes made with the handheld remote or Harmony-NG web UI also appear in Hubitat. It uses the Harmony-NG Hub's HTTP API on port 8089; it does not connect to the handheld remote's USB Ethernet address or to the stock Logitech WebSocket service.

## Install with Hubitat Package Manager
In HPM, Search for Harmony-NG from shadowjig in Hubitat Package Manager and install it.

## Configure the driver

1. Under **Devices**, add a new **Virtual Device** with type **Harmony-NG Hub Parent**.
2. Open the preferences for the new device, enter the IP address of the Harmony-NG hub, the number (defaults to 8089), and, if authentication is enabled, a personal access token. A token with `user` role is sufficient for activity control.
3. Save preferences.
4. Select a **default activity** and save preferences again if you want the parent device's On command to start an activity. Child switches work without a default activity.
5. Click **Refresh** and check that the activity child switches appear. Turn one on, then confirm the Harmony-NG Hub starts the activity. Use the child devices in Rule Machine, Button Controller, or Hubitat Dashboard.

## Manual installation

1. In Hubitat, open **Drivers Code** and choose **New Driver**. Paste the
   contents of `harmony-ng-hub-parent.groovy`, then save.
2. Follow **Configure the driver** above.

You can also call the parent device's `startActivity` custom command with an activity ID, or its `stopActivity` command.

## Existing Logitech Harmony parent device

The driver uses the same `<parent device ID>-<activity ID>` child identifiers as Dan Ogorchock's Logitech Harmony parent driver. If you change an existing parent device's type to **Harmony-NG Hub Parent**, its existing activity child devices can remain associated with the parent. Update the Hub IP, token and default activity, then click Refresh. The old **PowerOff** child (if present) still powers off when turned on. Back up the Hubitat hub before changing the type of an existing device; creating a fresh parent is simpler when preserving existing automation device references is unnecessary.

The driver does not delete activity children when an activity disappears from Harmony-NG. This preserves Rule Machine and dashboard references; remove stale children manually if needed. It does not implement the stock driver's volume, channel, button or IR command controls.

## Troubleshooting

- If no children appear, check **Logs** for the parent. Verify that Hubitat can reach `http://<HARMONY_NG_HUB_IP>:8089/api/activities` on your LAN.
- A `401 Unauthorized` response means you need a valid Harmony-NG personal access token in the device preferences. The token is sent in a bearer header.
- The **presence** attribute shows `not present` when a status request fails. The last known activity switches are retained while the Hub is unreachable.

## License and attribution

This driver is based in part on
[Dan Ogorchock's Logitech Harmony Hub Parent](https://github.com/ogiewon/Hubitat/tree/master/Drivers/logitech-harmony-hub-parent.src)
(Copyright 2018-2022 Dan G Ogorchock), licensed under Apache License 2.0.
The Harmony-NG adaptation in 2026 replaced the Logitech XMPP connection with
Harmony-NG's HTTP API and adapted activity discovery, status polling, and
child naming. The Harmony-NG endpoints are documented in
[Harmony-NG's API reference](https://github.com/iranl/harmony-ng/blob/main/docs/API.md).

Distribute `harmony-ng-hub-parent.groovy` with `LICENSE` and `NOTICE`. Keep
the source header and the notices identifying the original and the changes
when distributing modified versions.

## Publishing updates

The files in this directory are the HPM package. Keep their paths on the `main` branch stable, particularly the raw driver and manifest URLs. The
repository catalog is at the repository root in `repository.json`. For each release, update `version`, `dateReleased`, and `releaseNotes` in `packageManifest.json`, then test HPM's **Update** and **Repair** actions.
Keep the driver's HPM UUID stable across releases. The `LICENSE`, `NOTICE`,
and copyright header should accompany the driver in every distribution.
