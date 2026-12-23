package dev.dhev.nines.data.sync

import dev.dhev.nines.data.local.ChangeDao
import dev.dhev.nines.data.local.entity.ChangeEntity
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

/** What became of the changes, told to whoever wrote them through the habits file. */
data class ChangesReport(
    val fileProblem: ChangesFileProblem? = null,
    val waiting: List<String> = emptyList(),
    val handled: List<ChangeEntity> = emptyList(),
)

/** Lists the changes still in the changes file and those handled in the last 30 days. */
class ChangeReports(
    private val changes: ChangeDao,
    private val store: ChangesFileStore,
    private val clock: Clock,
) {
    /** Null when Nines has never read a changes file. */
    suspend fun report(): ChangesReport? {
        val link = store.current()
        val handled = changes.recent(since())
        return if (link == null && handled.isEmpty()) null else ChangesReport(link?.problem, link?.waiting.orEmpty(), handled)
    }

    fun observeHandled(): Flow<List<ChangeEntity>> = changes.observeRecent(since())

    /** Remembers changes another phone handled, so this one doesn't apply them again. */
    suspend fun restore(report: ChangesReport) = changes.insertMissing(report.handled)

    /** Counted from midnight, so the habits file changes at most once a day because of it. */
    private fun since(): Instant = LocalDate.now(clock).minusDays(DAYS_LISTED).atStartOfDay(clock.zone).toInstant()

    private companion object {
        const val DAYS_LISTED = 30L
    }
}
