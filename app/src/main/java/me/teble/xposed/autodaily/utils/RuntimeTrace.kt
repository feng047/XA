package me.teble.xposed.autodaily.utils

import me.teble.xposed.autodaily.zygisk.ZygiskEntry
import java.util.concurrent.atomic.AtomicInteger

/** XA-owned execution spans only. No host hooks, arguments, response bodies or account identifiers. */
enum class TraceStage(val wire: String) {
    TASK_FUNCTION("task_function"), TASK_HTTP("task_http"), PREPARE("prepare"),
    FUNCTION_CALL("function_call"), HTTP_CALL("http_call"), CALLBACK("callback")
}
enum class TraceResult(val wire: String) {
    RETURNED("returned"), FAILED("failed"), EXCEPTION("exception")
}

internal class TraceRecorder(
    private val enabled: () -> Boolean,
    private val sink: (String) -> Unit,
    private val nanoTime: () -> Long = System::nanoTime,
    private val limit: Int = 500
) {
    private val sequence = AtomicInteger(0)
    private val current = ThreadLocal<Int>()

    private fun emit(line: String) { runCatching { sink(line) } }

    fun <T> measure(stage: TraceStage, result: (T) -> TraceResult, block: () -> T): T {
        if (!runCatching { enabled() }.getOrDefault(false) || sequence.get() >= limit) return block()
        val id = sequence.incrementAndGet()
        if (id > limit) return block()
        val parent = current.get()
        current.set(id)
        val started = nanoTime()
        val prefix = "[XA trace: id=$id parent=${parent ?: 0} stage=${stage.wire}"
        emit("$prefix phase=start]")
        var outcome = TraceResult.EXCEPTION
        try {
            val value = block()
            outcome = runCatching { result(value) }.getOrDefault(TraceResult.EXCEPTION)
            return value
        } finally {
            val ms = ((nanoTime() - started).coerceAtLeast(0L) / 1_000_000L).coerceAtMost(999_999_999L)
            if (parent == null) current.remove() else current.set(parent)
            emit("$prefix phase=end result=${outcome.wire} ms=$ms]")
        }
    }
}

object RuntimeTrace {
    private val recorder = TraceRecorder(ZygiskEntry::runtimeTraceEnabled, LogUtil::trace)
    fun <T> measure(stage: TraceStage, result: (T) -> TraceResult, block: () -> T): T =
        recorder.measure(stage, result, block)
}
