package dev.dhev.nines

import android.app.Application
import dev.dhev.nines.data.sync.startHabitsFileSaves
import dev.dhev.nines.di.appModule
import dev.dhev.nines.reminders.HabitReminders
import dev.dhev.nines.widget.startWidgetRefresh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.module.Module

open class NinesApplication : Application() {
    /** Extra Koin modules for a build variant. Debug adds demo-data tooling. */
    protected open fun variantModules(): List<Module> = emptyList()

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@NinesApplication)
            modules(listOf(appModule) + variantModules())
        }
        startWidgetRefresh(this, GlobalContext.get().get(), GlobalContext.get().get(), CoroutineScope(Dispatchers.Default))
        with(GlobalContext.get()) {
            startHabitsFileSaves(get(), get(), get(), get(), CoroutineScope(Dispatchers.Default))
        }
        CoroutineScope(Dispatchers.IO).launch {
            GlobalContext.get().get<HabitReminders>().rescheduleAll()
        }
    }
}
