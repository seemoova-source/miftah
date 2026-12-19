package moe.shizuku.manager.miftah

import android.os.ParcelFileDescriptor
import moe.shizuku.server.IShizukuService
import rikka.shizuku.Shizuku

object MiftahShell {

    data class Result(val exit: Int, val out: String)

    fun run(cmd: String): Result {
        if (!Shizuku.pingBinder()) return Result(-1, "خدمة المِفتاح مش شغالة — فعّلها الأول")
        return try {
            val service = IShizukuService.Stub.asInterface(Shizuku.getBinder())
            val proc = service.newProcess(arrayOf("sh", "-c", cmd), null, null)
            val out = ParcelFileDescriptor.AutoCloseInputStream(proc.inputStream)
                .use { it.readBytes().toString(Charsets.UTF_8) }
            val err = ParcelFileDescriptor.AutoCloseInputStream(proc.errorStream)
                .use { it.readBytes().toString(Charsets.UTF_8) }
            val code = try { proc.waitFor() } catch (t: Throwable) { -1 }
            val text = if (err.isBlank()) out else out + "\n" + err
            Result(code, text.trim())
        } catch (t: Throwable) {
            Result(-1, t.message ?: t.toString())
        }
    }

    fun text(cmd: String): String = run(cmd).out

    fun isOne(cmd: String): Boolean = run(cmd).out.trim().let { it == "1" || it == "1.0" || it == "true" }
}
