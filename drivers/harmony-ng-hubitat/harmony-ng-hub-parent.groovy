/**
 * Harmony-NG Hub Parent for Hubitat Elevation
 *
 * Creates a Generic Component Switch for each Harmony-NG activity. The child
 * device IDs follow Dan Ogorchock's Logitech Harmony Hub Parent convention
 * (<parent device ID>-<activity ID>) so existing activity children can be
 * retained when changing an existing parent device to this driver.
 *
 * Based in part on Dan G Ogorchock's Logitech Harmony Hub Parent driver:
 * https://github.com/ogiewon/Hubitat/tree/master/Drivers/logitech-harmony-hub-parent.src
 * Copyright 2018-2022 Dan G Ogorchock
 * SPDX-License-Identifier: Apache-2.0
 *
 * Modified in 2026 for Harmony-NG: replaced the Logitech XMPP transport with
 * the Harmony-NG HTTP API, adapted activity discovery and status polling, and
 * updated activity child naming. See the accompanying LICENSE and NOTICE.
 */

metadata {
    definition(name: "Harmony-NG Hub Parent", namespace: "shadowjig", author: "shadowjig") {
        capability "Actuator"
        capability "Initialize"
        capability "Presence Sensor"
        capability "Refresh"
        capability "Switch"

        attribute "currentActivity", "string"
        attribute "currentActivityId", "string"
        attribute "activityState", "string"

        command "startActivity", [[name: "Activity ID", type: "STRING", description: "Harmony-NG activity ID"]]
        command "stopActivity"
        command "getCurrentActivity"
    }

    preferences {
        input name: "hubIp", type: "text", title: "Harmony-NG Hub LAN IP or hostname", required: true
        input name: "hubPort", type: "text", title: "Harmony-NG HTTP port", defaultValue: "8089", required: true
        input name: "accessToken", type: "password", title: "Personal access token (leave blank if authentication is off)", required: false
        input name: "defaultActivity", type: "enum", title: "Activity started by turning on the parent switch", options: activityOptions(), required: false
        input name: "pollSeconds", type: "enum", title: "Status check interval", options: ["30": "30 seconds", "60": "1 minute", "120": "2 minutes", "300": "5 minutes"], defaultValue: "30"
        input name: "debugLogging", type: "bool", title: "Enable debug logging", defaultValue: false
    }
}

void installed() {
    sendEvent(name: "presence", value: "not present")
    sendEvent(name: "switch", value: "off")
    updated()
}

void deviceTypeUpdated() {
    updated()
}

void initialize() {
    updated()
}

void updated() {
    unschedule()
    if (!hubIp?.toString()?.trim()) {
        log.warn "${device.displayName}: enter the Harmony-NG Hub LAN IP and save preferences"
        return
    }
    try {
        parsedHubPort()
    } catch (IllegalArgumentException e) {
        log.warn "${device.displayName}: ${e.message}"
        return
    }
    refresh()
    schedulePoll()
}

void uninstalled() {
    unschedule()
}

private void schedulePoll() {
    int seconds = (pollSeconds ?: "30").toString().toInteger()
    runIn(seconds, "poll")
}

void poll() {
    try {
        refreshStatus()
    } finally {
        schedulePoll()
    }
}

void refresh() {
    Map data = readJson("/api/activities")
    if (data == null) return
    if (!(data.activities instanceof List)) {
        log.warn "${device.displayName}: /api/activities did not return an activities list"
        markUnavailable()
        return
    }

    Map names = [:]
    data.activities.each { activity ->
        String id = activity?.id?.toString()
        if (id && id != "-1") {
            names[id] = activity?.name?.toString() ?: "Activity ${id}"
            createActivityChild(id, names[id])
        }
    }
    state.activityNames = names

    // The list endpoint includes the same state as /api/current_activity.
    if (data.containsKey("currentId") && data.containsKey("state")) {
        applyStatus(data.currentId?.toString(), data.state, data.queued)
    } else {
        refreshStatus()
    }
}

void getCurrentActivity() {
    refreshStatus()
}

boolean refreshStatus() {
    Map data = readJson("/api/current_activity")
    if (data == null) return false
    if (!data.containsKey("activity") && !data.containsKey("currentId")) {
        log.warn "${device.displayName}: /api/current_activity did not return an activity ID"
        markUnavailable()
        return false
    }
    return applyStatus((data.activity ?: data.currentId)?.toString(), data.state, data.queued)
}

private boolean applyStatus(String activityId, Object rawState, Object queued) {
    String id = activityId ?: "-1"
    int status
    try {
        status = rawState.toString().toInteger()
    } catch (Exception ignored) {
        log.warn "${device.displayName}: unknown activity state from Harmony-NG"
        markUnavailable()
        return false
    }
    if (status < 0 || status > 3) {
        log.warn "${device.displayName}: unsupported activity state ${status}"
        markUnavailable()
        return false
    }
    String statusName = ["idle", "starting", "running", "stopping"].getAt(status)

    boolean active = (id != "-1" && (status == 1 || status == 2))
    String name = active ? ((state.activityNames ?: [:])[id] ?: "Activity ${id}") : "Off"
    publishIfChanged(device, "presence", "present")
    publishIfChanged(device, "currentActivityId", active ? id : "-1")
    publishIfChanged(device, "currentActivity", name)
    publishIfChanged(device, "activityState", statusName)
    publishIfChanged(device, "switch", active ? "on" : "off")

    childDevices.each { child ->
        String childId = childActivityId(child)
        if (childId != null) {
            String value = childId == "-1" ? (active ? "off" : "on") : ((active && childId == id) ? "on" : "off")
            publishIfChanged(child, "switch", value)
        }
    }

    if (debugLogging) log.debug "${device.displayName}: activity=${id}, state=${statusName}, queued=${queued}"
    if (status == 1 || status == 3 || (queued != null && queued.toString() != "-1")) {
        runIn(5, "refreshStatus")
    }
    return true
}

private void publishIfChanged(Object target, String attribute, String value) {
    if (target.currentValue(attribute)?.toString() != value) {
        target.sendEvent(name: attribute, value: value)
    }
}

private void createActivityChild(String id, String name) {
    String dni = "${device.id}-${id}"
    String childName = "${device.displayName}-${name}"
    Object child = getChildDevice(dni)
    try {
        if (child != null) {
            if (child.name != childName) child.setName(childName)
            if (child.label != name) child.setLabel(name)
            return
        }
        addChildDevice("hubitat", "Generic Component Switch", dni,
            [label: name, name: childName, isComponent: false])
        log.info "${device.displayName}: created activity switch '${name}' (${id})"
    } catch (Exception e) {
        log.warn "${device.displayName}: could not create or rename activity switch '${name}': ${e.message}"
    }
}

private Map activityOptions() {
    return (state?.activityNames instanceof Map) ? state.activityNames : [:]
}

private String childActivityId(Object child) {
    String prefix = "${device.id}-"
    String dni = child?.deviceNetworkId?.toString()
    return dni?.startsWith(prefix) ? dni.substring(prefix.length()) : null
}

void on() {
    if (!defaultActivity?.toString()) {
        log.warn "${device.displayName}: select a default activity to use the parent On command"
        return
    }
    startActivity(defaultActivity.toString())
}

void off() {
    stopActivity()
}

void startActivity(String activityId) {
    String id = activityId?.trim()
    if (!id) {
        log.warn "${device.displayName}: activity ID is required"
        return
    }
    if (id == "-1") {
        stopActivity()
        return
    }
    sendActivityCommand("/api/activity-start", [id: id])
}

void stopActivity() {
    sendActivityCommand("/api/activity-stop", [:])
}

void componentOn(Object child) {
    String id = childActivityId(child)
    if (id == "-1") stopActivity()
    else if (id != null) startActivity(id)
}

void componentOff(Object child) {
    String id = childActivityId(child)
    if (id == null || id == "-1") return
    // Turning off an inactive child must never stop a different activity.
    // Check the Hub now: the cached state may lag a change made on the remote.
    if (refreshStatus() && device.currentValue("currentActivityId")?.toString() == id) {
        stopActivity()
    } else {
        publishIfChanged(child, "switch", "off")
    }
}

void componentRefresh(Object child) {
    refresh()
}

private void sendActivityCommand(String path, Map body) {
    if (!hubIp?.toString()?.trim()) {
        log.warn "${device.displayName}: configure the Harmony-NG Hub LAN IP first"
        return
    }
    try {
        httpPostJson([uri: baseUrl() + path, headers: authHeaders(), body: body, timeout: 10]) { response ->
            if (response.data?.success != true) {
                throw new IllegalStateException("Harmony-NG did not accept the activity command (HTTP ${response.status})")
            }
            if (debugLogging) log.debug "${device.displayName}: ${path} accepted (${response.data?.state})"
        }
        runIn(2, "refreshStatus")
    } catch (Exception e) {
        log.warn "${device.displayName}: ${path} failed: ${e.message}"
    }
}

private Map readJson(String path) {
    if (!hubIp?.toString()?.trim()) return null
    try {
        Map result = null
        httpGet([uri: baseUrl() + path, headers: authHeaders(), contentType: "application/json", timeout: 10]) { response ->
            result = response.data as Map
        }
        if (!(result instanceof Map)) throw new IllegalStateException("Unexpected JSON response")
        publishIfChanged(device, "presence", "present")
        return result
    } catch (Exception e) {
        log.warn "${device.displayName}: ${path} failed: ${e.message}"
        markUnavailable()
        return null
    }
}

private Map authHeaders() {
    String token = accessToken?.toString()?.trim()
    return token ? [Authorization: "Bearer ${token}"] : [:]
}

private String baseUrl() {
    return "http://${hubIp.toString().trim()}:${parsedHubPort()}"
}

private int parsedHubPort() {
    String value = hubPort?.toString()?.trim() ?: "8089"
    // Existing number preferences may have been displayed as e.g. "8,089".
    if (!value.matches(/[0-9]{1,5}|[0-9]{1,3}(,[0-9]{3})+/)) {
        throw new IllegalArgumentException("Harmony-NG HTTP port must be a number from 1 to 65535")
    }
    int port = value.replace(",", "").toInteger()
    if (port < 1 || port > 65535) {
        throw new IllegalArgumentException("Harmony-NG HTTP port must be a number from 1 to 65535")
    }
    return port
}

private void markUnavailable() {
    publishIfChanged(device, "presence", "not present")
}
