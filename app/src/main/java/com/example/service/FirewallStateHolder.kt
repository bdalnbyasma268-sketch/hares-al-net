package com.example.service

import com.example.data.network.DailyUsageSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class FirewallMode {
    NONE,
    BLOCK_ALL_EXCEPT_WA,
    BLOCK_ONLY_WA,
    BLOCK_ALL_INCLUDING_WA
}

object FirewallStateHolder {

    private val _firewallMode = MutableStateFlow(FirewallMode.NONE)
    val firewallMode: StateFlow<FirewallMode> = _firewallMode.asStateFlow()

    private val _isFirewallRunning = MutableStateFlow(false)
    val isFirewallRunning: StateFlow<Boolean> = _isFirewallRunning.asStateFlow()

    private val _isMonitorRunning = MutableStateFlow(false)
    val isMonitorRunning: StateFlow<Boolean> = _isMonitorRunning.asStateFlow()

    private val _liveUsage = MutableStateFlow(DailyUsageSnapshot())
    val liveUsage: StateFlow<DailyUsageSnapshot> = _liveUsage.asStateFlow()

    fun setFirewallState(running: Boolean, mode: FirewallMode) {
        _isFirewallRunning.value = running
        _firewallMode.value = if (running) mode else FirewallMode.NONE
    }

    fun setMonitorRunning(running: Boolean) {
        _isMonitorRunning.value = running
    }

    fun updateLiveUsage(snapshot: DailyUsageSnapshot) {
        _liveUsage.value = snapshot
    }
}
