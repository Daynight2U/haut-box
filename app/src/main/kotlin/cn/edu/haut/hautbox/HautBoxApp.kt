package cn.edu.haut.hautbox

import android.app.Application
import cn.edu.haut.hautbox.data.store.HautRepository

class HautBoxApp : Application() {
    val repository: HautRepository by lazy { HautRepository(this) }

    override fun onCreate() {
        super.onCreate()
        repository.initialize()
    }
}
