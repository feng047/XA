package me.teble.xposed.autodaily.hook.function.impl

import android.os.Looper
import cn.hutool.core.lang.reflect.MethodHandleUtil
import com.tencent.mobileqq.pb.MessageMicro
import com.tencent.qphone.base.remote.FromServiceMsg
import com.tencent.qphone.base.remote.ToServiceMsg
import me.teble.xposed.autodaily.hook.base.ProcUtil
import me.teble.xposed.autodaily.hook.base.hostPackageName
import me.teble.xposed.autodaily.hook.base.load
import me.teble.xposed.autodaily.hook.inject.ServletPool
import me.teble.xposed.autodaily.hook.inject.servlets.LevelTaskServlet
import me.teble.xposed.autodaily.hook.oidb.cmd.VipSignInProto
import me.teble.xposed.autodaily.hook.oidb.cmd.LevelTaskProto
import me.teble.xposed.autodaily.hook.utils.OidbUtil
import me.teble.xposed.autodaily.hook.utils.QApplicationUtil
import me.teble.xposed.autodaily.utils.LogUtil
import tencent.im.oidb.oidb_sso.OIDBSSOPkg
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.concurrent.TimeoutException

/** rc8 level-task routes using the authenticated host account and actual server replies. */
object LevelTaskManager {
    private const val TIMEOUT = 10_000L
    private fun log(stage: String) = LogUtil.i("[XA vip signin: $stage]")

    @Synchronized
    fun syncSignIn1117(): Boolean {
        try {
            check(hostPackageName == "com.tencent.mobileqq" && ProcUtil.isMain)
            check(Looper.myLooper() != Looper.getMainLooper())
            val runtime = QApplicationUtil.appRuntime
            val account = QApplicationUtil.currentUin
            check(account > 0)
            val transport = Transport()
            val query = VipSignInProto.Query().apply { scene.set(1) }
            val status = VipSignInProto.Status()
            val outcome = VipSignInFlow.run(query = {
                log("query")
                transport.request(0x9e99, query.toByteArray(), status)
                check(status.status.has()) { "Missing membership status" }
                status.status.get()
            }, sign = {
                check(QApplicationUtil.appRuntime === runtime && QApplicationUtil.currentUin == account)
                log("sign")
                val req = VipSignInProto.Sign().apply { scene.set(1); action.set(0) }
                val result = VipSignInProto.Result()
                transport.request(0x9e9a, req.toByteArray(), result)
                check(result.result.has()) { "Missing sign-in result" }
                result.result.get()
            })
            check(QApplicationUtil.appRuntime === runtime && QApplicationUtil.currentUin == account)
            return when (outcome) {
                VipSignInFlow.Outcome.SIGNED -> { log("signed"); true }
                VipSignInFlow.Outcome.ALREADY_SIGNED -> { log("already_signed"); true }
                VipSignInFlow.Outcome.INTERRUPTED -> { log("interrupted"); false }
                VipSignInFlow.Outcome.UNKNOWN -> { log("unknown_status"); false }
            }
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            log("interrupted")
            return false
        } catch (e: TimeoutException) {
            log("timeout")
            return false
        } catch (e: Exception) {
            log("failed")
            return false
        } catch (e: LinkageError) {
            log("incompatible")
            return false
        }
    }

    @Synchronized
    fun syncCompleteVideo0720(): Boolean = runLevelTask("video") { transport ->
        val req = LevelTaskProto.VideoRequest().apply { taskType.set(1) }
        transport.request(0x9379, req.toByteArray(), LevelTaskProto.EmptyReply(), emptyReplyAllowed = true)
    }

    @Synchronized
    fun syncCompleteVideo0730(): Boolean = runLevelTask("short_drama") { transport ->
        transport.request(0x9d3c, byteArrayOf(), LevelTaskProto.EmptyReply(), emptyReplyAllowed = true)
    }

    @Synchronized
    fun syncCompleteRead0916(): Boolean = runLevelTask("novel") { transport ->
        val req = LevelTaskProto.ReadRequest().apply { version.set(0); type.set(0); json.set("{}") }
        val response = LevelTaskProto.ReadReply()
        val msg = ToServiceMsg("mobileqq.service", "${QApplicationUtil.currentUin}",
            "MQUpdateSvc_com_qq_vip.web.OidbSvcTrpcJsapiTcp.0x9de7_0").apply {
            putWupBuffer(req.toByteArray())
            timeout = TIMEOUT
        }
        val reply = transport.exchange(msg)
        check(reply.wupBuffer.isNotEmpty()) { "Empty reading reply" }
        response.mergeFrom(reply.wupBuffer)
        check(response.ret.has() && response.ret.get() == 0) { "Reading request not confirmed" }
    }

    private fun runLevelTask(kind: String, execute: (Transport) -> Unit): Boolean {
        fun stage(value: String) = LogUtil.i("[XA level task: $kind $value]")
        return try {
            check(hostPackageName == "com.tencent.mobileqq" && ProcUtil.isMain)
            check(Looper.myLooper() != Looper.getMainLooper())
            val runtime = QApplicationUtil.appRuntime
            val account = QApplicationUtil.currentUin
            check(account > 0)
            stage("request")
            execute(Transport())
            check(QApplicationUtil.appRuntime === runtime && QApplicationUtil.currentUin == account)
            stage("accepted")
            true
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            stage("interrupted")
            false
        } catch (e: TimeoutException) {
            stage("timeout")
            false
        } catch (e: Exception) {
            stage("failed")
            false
        } catch (e: LinkageError) {
            stage("incompatible")
            false
        }
    }

    private class Transport {
        private val serviceClass = checkNotNull(load("com.tencent.mobileqq.service.MobileQQServiceBase"))
        private val app = QApplicationUtil.appInterface
        private val servlet = ServletPool.getServlet(LevelTaskServlet::class.java)
        private val methods = serviceClass.declaredMethods.filter { Modifier.isPublic(it.modifiers) && it.returnType == Void.TYPE }
        private val send: Method = methods.single { m ->
            val p = m.parameterTypes
            (p.size == 2 || p.size == 3) && p.first() == ToServiceMsg::class.java && p.last() == Class::class.java && (p.size == 2 || !p[1].isPrimitive)
        }
        private val decode: Method = methods.single { m ->
            val p = m.parameterTypes
            p.size == 4 && p[0] == Boolean::class.javaPrimitiveType && p[1] == ToServiceMsg::class.java && p[2] == FromServiceMsg::class.java && !p[3].isPrimitive
        }
        private val service: Any = run {
            val getter = app.javaClass.methods.firstOrNull { it.name == "getMobileQQService" && it.parameterTypes.isEmpty() && serviceClass.isAssignableFrom(it.returnType) }
            val value = getter?.invoke(app) ?: app.javaClass.declaredFields.firstOrNull { serviceClass.isAssignableFrom(it.type) }?.let { it.isAccessible = true; it.get(app) }
            checkNotNull(value)
        }
        fun exchange(req: ToServiceMsg): FromServiceMsg {
            req.appSeq = servlet.generateSeq()
            req.extraData.putBoolean("req_pb_protocol_flag", true)
            req.attributes["req_pb_protocol_flag"] = true
            val reply = servlet.await(req.appSeq, TIMEOUT) {
                if (send.parameterTypes.size == 2) MethodHandleUtil.invokeSpecial<Unit>(service, send, req, LevelTaskServlet::class.java)
                else MethodHandleUtil.invokeSpecial<Unit>(service, send, req, null, LevelTaskServlet::class.java)
            } ?: throw TimeoutException("Level task reply timed out")
            MethodHandleUtil.invokeSpecial<Unit>(service, decode, reply.isSuccess, req, reply, null)
            check(reply.isSuccess) { "Level task transport failed" }
            return reply
        }

        fun request(command: Int, body: ByteArray, response: MessageMicro<*>, emptyReplyAllowed: Boolean = false) {
            val req = OidbUtil.makeOIDBPkg("OidbSvcTrpcTcp.0x${command.toString(16)}_0", command, 0, body, TIMEOUT)
            val reply = exchange(req)
            check(reply.wupBuffer.isNotEmpty()) { "Empty OIDB reply" }
            val envelope = OIDBSSOPkg().mergeFrom(reply.wupBuffer)
            check(envelope.uint32_result.get() == 0) { "Level service rejected request" }
            check(!envelope.uint32_command.has() || envelope.uint32_command.get() == command) { "Mismatched command" }
            // rc8 uses empty response schemas for video/drama. Accept an empty
            // body only with an explicit result or matching command (default success).
            if (emptyReplyAllowed) {
                check(envelope.uint32_result.has() || envelope.uint32_command.has()) { "Missing OIDB status" }
                if (envelope.bytes_bodybuffer.has()) response.mergeFrom(envelope.bytes_bodybuffer.get().toByteArray())
            } else {
                check(envelope.bytes_bodybuffer.has()) { "Missing OIDB body" }
                val payload = envelope.bytes_bodybuffer.get().toByteArray()
                check(payload.isNotEmpty())
                response.mergeFrom(payload)
            }
        }
    }
}
