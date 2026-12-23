package dev.dhev.nines.data.sync

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import dev.dhev.nines.data.local.NinesDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import java.util.concurrent.TimeUnit

/** Saves the habits file soon after a Habit, Entry or Schedule changes, wherever the change came from. */
@OptIn(FlowPreview::class)
fun startHabitsFileSaves(database: NinesDatabase, store: HabitsFileStore, sync: HabitsFileSync, background: BackgroundSaves, scope: CoroutineScope) {
    scope.launch {
        if (store.current() != null) background.start()
        database.invalidationTracker.createFlow("habits", "entries", "schedule_versions", emitInitialState = false)
            .debounce(DEBOUNCE_MS)
            .collect { sync.save() }
    }
}

/** Catches what the running app missed, applies new changes, and keeps each day's Score current. */
class HabitsFileJob : JobService() {
    private val changes: ChangesFileChecks by inject()
    private val scope = CoroutineScope(Dispatchers.Default)
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        running = scope.launch {
            changes.check()
            changes.lookAgain()
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        return true
    }
}

class ScheduledSaves(private val context: Context) : BackgroundSaves {
    private val scheduler: JobScheduler get() = context.getSystemService(JobScheduler::class.java)

    override fun start() {
        if (scheduler.getPendingJob(JOB_ID) != null) return
        scheduler.schedule(
            JobInfo.Builder(JOB_ID, ComponentName(context, HabitsFileJob::class.java))
                .setPeriodic(TimeUnit.HOURS.toMillis(1))
                .setPersisted(true)
                .build(),
        )
    }

    override fun stop() = scheduler.cancel(JOB_ID)

    private companion object {
        // WorkManager shares this app's job ids and counts up from 0.
        const val JOB_ID = 1_900_000_000
    }
}

private const val DEBOUNCE_MS = 1_000L
