package com.jonn.trackd

import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.jonn.trackd.data.TrackdRepository
import com.jonn.trackd.data.CoverStore
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class TrackdApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
    }
}

/** Tiny manual dependency graph: one IO thread, one main handler, one repository. */
class AppGraph(context: Context) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    val io: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "trackd-io").apply { isDaemon = true }
    }
    val repository = TrackdRepository(appContext)
    val coverStore = CoverStore(appContext)

    fun <T> runAsync(work: () -> T, onError: (Throwable) -> Unit = {}, onMain: (T) -> Unit) {
        io.execute {
            try {
                val value = work()
                main.post { onMain(value) }
            } catch (t: Throwable) {
                main.post { onError(t) }
            }
        }
    }

    fun postMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }
}

val Context.graph: AppGraph
    get() = (applicationContext as TrackdApp).graph
