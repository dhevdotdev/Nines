package dev.dhev.nines.di

import androidx.room.Room
import dev.dhev.nines.data.AppearancePreferencesStore
import dev.dhev.nines.data.DemoData
import dev.dhev.nines.data.HabitRepository
import dev.dhev.nines.data.OnboardingCompletionStore
import dev.dhev.nines.data.PhoneClock
import dev.dhev.nines.data.ReminderPreferencesStore
import dev.dhev.nines.data.ReminderRepository
import dev.dhev.nines.data.appearancePreferencesStore
import dev.dhev.nines.data.backup.BackupRepository
import dev.dhev.nines.data.local.NinesDatabase
import dev.dhev.nines.data.local.ninesMigrations
import dev.dhev.nines.data.onboardingCompletionStore
import dev.dhev.nines.data.reminderPreferencesStore
import dev.dhev.nines.data.sync.BackgroundSaves
import dev.dhev.nines.data.sync.Documents
import dev.dhev.nines.data.sync.HabitsFileStore
import dev.dhev.nines.data.sync.HabitsFileSync
import dev.dhev.nines.data.sync.PickedDocuments
import dev.dhev.nines.data.sync.ScheduledSaves
import dev.dhev.nines.data.sync.habitsFileStore
import dev.dhev.nines.reminders.HabitReminders
import dev.dhev.nines.reminders.ReminderNotificationCoordinator
import dev.dhev.nines.reminders.ReminderScheduler
import dev.dhev.nines.ui.habits.HabitDetailViewModel
import dev.dhev.nines.ui.habits.HabitsViewModel
import dev.dhev.nines.ui.settings.AppearanceViewModel
import dev.dhev.nines.ui.settings.ArchivedHabitsViewModel
import dev.dhev.nines.ui.settings.DataBackupViewModel
import dev.dhev.nines.ui.settings.SyncViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.androidx.viewmodel.dsl.viewModelOf
import org.koin.dsl.module
import java.time.Clock

@Suppress("DEPRECATION") // viewModelOf: Koin's flagged replacement package has no such function in 4.2.2 yet
val appModule =
    module {
        single<AppearancePreferencesStore> { androidContext().appearancePreferencesStore() }
        single<OnboardingCompletionStore> { androidContext().onboardingCompletionStore() }
        single<ReminderPreferencesStore> { androidContext().reminderPreferencesStore() }
        single {
            Room
                .databaseBuilder(androidContext(), NinesDatabase::class.java, "nines.db")
                .addMigrations(*ninesMigrations)
                // Only an older build installed over a newer database may reset it; upgrades never do.
                .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                .build()
        }
        single { get<NinesDatabase>().habitDao() }
        single { get<NinesDatabase>().scheduleVersionDao() }
        single { get<NinesDatabase>().entryDao() }
        single { get<NinesDatabase>().reminderDao() }
        single<Clock> { PhoneClock }
        single { HabitRepository(get(), get(), get(), get()) }
        single { ReminderRepository(get()) }
        single { BackupRepository(get(), get(), get(), get(), get()) }
        single<HabitsFileStore> { androidContext().habitsFileStore() }
        single<Documents> { PickedDocuments(androidContext()) }
        single<BackgroundSaves> { ScheduledSaves(androidContext()) }
        single { HabitsFileSync(get(), get(), get(), get(), get()) }
        single<DemoData> { DemoData.None }
        single { ReminderScheduler(androidContext(), get()) }
        single { ReminderNotificationCoordinator(androidContext(), get(), get(), get(), get(), get()) }

        single {
            HabitReminders(
                configuration = get(),
                habits = get(),
                alarms = get<ReminderScheduler>(),
                notifications = get<ReminderNotificationCoordinator>(),
                clock = get(),
            )
        }

        viewModel { HabitsViewModel(get(), get(), get(), get()) }
        viewModel { params -> HabitDetailViewModel(params.get(), get(), get()) }
        viewModel { ArchivedHabitsViewModel(get(), get()) }
        viewModelOf(::AppearanceViewModel)
        viewModel { SyncViewModel(get(), get(), get()) }
        viewModel { DataBackupViewModel(get(), androidContext().contentResolver) }
    }
