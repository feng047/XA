package me.teble.xposed.autodaily.hook.inject.servlets

import android.content.Intent
import com.tencent.qphone.base.remote.FromServiceMsg
import com.tencent.qphone.base.remote.ToServiceMsg
import me.teble.xposed.autodaily.hook.inject.BaseServlet
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** A bounded, per-request mailbox; late replies are discarded rather than retained. */
class LevelTaskServlet : BaseServlet() {
    private class Pending {
        val latch = CountDownLatch(1)
        @Volatile var response: FromServiceMsg? = null
    }
    private val pending = ConcurrentHashMap<Int, Pending>()
    fun await(seq: Int, timeout: Long, send: () -> Unit): FromServiceMsg? {
        val slot = Pending()
        check(pending.putIfAbsent(seq, slot) == null)
        try {
            send()
            return if (slot.latch.await(timeout, TimeUnit.MILLISECONDS)) slot.response else null
        } finally {
            pending.remove(seq, slot)
        }
    }
    override fun onReceive(intent: Intent, fromServiceMsg: FromServiceMsg) {
        val request = intent.getParcelableExtra<ToServiceMsg>(ToServiceMsg::class.java.simpleName) ?: return
        val slot = pending[request.appSeq] ?: return
        synchronized(slot) {
            if (slot.response == null) {
                slot.response = fromServiceMsg
                slot.latch.countDown()
            }
        }
    }
}
