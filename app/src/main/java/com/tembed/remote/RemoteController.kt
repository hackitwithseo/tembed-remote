package com.tembed.remote

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

enum class ConnStatus { SCANNING, ONLINE, OFFLINE, ERROR }

/** Holds the connection and the last state snapshot for the UI. */
class RemoteController(context: Context) {

    private val client = DeviceClient(context)

    var state by mutableStateOf<DeviceState?>(null)
        private set
    var status by mutableStateOf(ConnStatus.SCANNING)
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var host by mutableStateOf("")
        private set

    suspend fun connect() {
        status = ConnStatus.SCANNING
        error = null
        when (val r = client.discover()) {
            is ApiResult.Ok -> {
                host = r.value.first
                state = r.value.second
                status = ConnStatus.ONLINE
            }
            is ApiResult.Err -> {
                status = ConnStatus.ERROR
                error = r.message
            }
        }
    }

    suspend fun connectTo(ip: String) {
        val target = ip.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
        if (target.isBlank()) return
        busy = true
        status = ConnStatus.SCANNING
        error = null
        when (val r = client.fetchState(target)) {
            is ApiResult.Ok -> {
                host = target
                client.saveHost(target)
                state = r.value
                status = ConnStatus.ONLINE
            }
            is ApiResult.Err -> {
                status = ConnStatus.ERROR
                error = "Nothing answered at $target."
            }
        }
        busy = false
    }

    /** Follow the device when its hotspot address changed. */
    private fun adopt(ip: String) {
        if (ip.isBlank() || ip == "-" || ip == host) return
        host = ip
        client.saveHost(ip)
    }

    suspend fun refresh() {
        if (host.isBlank()) return
        when (val r = client.fetchState(host)) {
            is ApiResult.Ok -> {
                adopt(r.value.apIp)
                state = r.value
                status = ConnStatus.ONLINE
            }
            is ApiResult.Err -> {
                // The saved address went stale: beacon for the device again.
                status = ConnStatus.SCANNING
                when (val d = client.discover()) {
                    is ApiResult.Ok -> {
                        host = d.value.first
                        state = d.value.second
                        status = ConnStatus.ONLINE
                    }
                    is ApiResult.Err -> status = ConnStatus.OFFLINE
                }
            }
        }
    }

    fun clearMessage() {
        message = null
    }

    fun showMessage(text: String) {
        message = text
    }

    suspend fun set(fields: Map<String, String>, waitMs: Long = 2600) {
        busy = true
        when (val r = client.set(host, fields)) {
            is ApiResult.Ok -> {
                message = "Saved"
                delay(waitMs)
                refresh()
            }
            is ApiResult.Err -> message = r.message
        }
        busy = false
    }

    suspend fun changeIp() {
        busy = true
        when (val r = client.changeIp(host)) {
            is ApiResult.Ok -> {
                message = "Changing IP - new MAC and lease"
                delay(4500)
                refresh()
            }
            is ApiResult.Err -> message = r.message
        }
        busy = false
    }

    suspend fun setMobile(on: Boolean) {
        busy = true
        when (val r = client.setMobile(host, on)) {
            is ApiResult.Ok -> {
                message = if (on) "Mobile control on" else "Mobile control off"
                refresh()
            }
            is ApiResult.Err -> message = r.message
        }
        busy = false
    }
}
