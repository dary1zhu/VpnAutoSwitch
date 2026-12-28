package com.vpnautoswitch.module.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * VeryKuai VK加速器（com.youyou.verykuai）专用的启停控制器。
 *
 * - 启动：直接 startForegroundService 携带 EXPAND_START 动作，由 VKVpnExpand 注入的
 *   VkAutoStartBridge 重放最近一次手动连接参数，不写入 always_on_vpn_app。
 * - 断开：优先 startService 携带原生 STOP 动作（绕开主进程广播冻结），
 *   失败时回退到 AccStopBoostReceiver 的 STOP_BOOST 广播并附带白名单调用方包名。
 */
internal object VeryKuaiController {

    const val VK_PKG = "com.youyou.verykuai"
    private const val VK_SERVICE = "com.youyou.verykuai.vpn.VkVpnService"
    private const val VK_STOP_RECEIVER = "com.youyou.verykuai.vpn.AccStopBoostReceiver"

    const val ACTION_EXPAND_START = "com.youyou.verykuai.vpn.EXPAND_START"
    const val ACTION_VK_STOP = "com.youyou.verykuai.vpn.STOP"
    private const val ACTION_STOP_BOOST = "com.youyou.verykuai.action.STOP_BOOST"

    private const val EXTRA_CALLER_PKG = "vkacc_caller_package"
    private const val TRUSTED_CALLER = "com.zui.game.service"

    /** VkConnectRunnable.B() 会先后两次 join(3000L)，给足干净退出的轮询窗口 */
    const val STOP_GRACE_MS = 5_500L

    fun isVeryKuai(packageName: String?): Boolean = packageName == VK_PKG

    fun buildStartIntent(): Intent =
        Intent(ACTION_EXPAND_START).setComponent(ComponentName(VK_PKG, VK_SERVICE))

    /** 仅在确认隧道运行中时调用，不要改用 startForegroundService 发 STOP */
    fun stopService(ctx: Context): Boolean {
        val intent = Intent(ACTION_VK_STOP).setComponent(ComponentName(VK_PKG, VK_SERVICE))
        return try {
            val started = ctx.startService(intent)
            if (started != null) {
                ModuleLog.append(ctx, "vk stop: sent ACTION_VK_STOP to VkVpnService")
                true
            } else {
                ModuleLog.append(ctx, "vk stop: ACTION_VK_STOP rejected (null)")
                false
            }
        } catch (t: Throwable) {
            ModuleLog.append(ctx, "vk stop: ACTION_VK_STOP failed: $t")
            false
        }
    }

    fun stop(ctx: Context): Boolean {
        if (stopService(ctx)) return true
        val broadcastIntent = Intent(ACTION_STOP_BOOST)
            .setComponent(ComponentName(VK_PKG, VK_STOP_RECEIVER))
            .putExtra(EXTRA_CALLER_PKG, TRUSTED_CALLER)
        return try {
            ctx.sendBroadcast(broadcastIntent)
            ModuleLog.append(ctx, "vk stop: sent STOP_BOOST fallback broadcast")
            true
        } catch (t: Throwable) {
            ModuleLog.append(ctx, "vk stop: STOP_BOOST fallback failed: $t")
            false
        }
    }
}
