package com.voiceplan.app

import android.app.Application
import androidx.room.Room
import com.voiceplan.app.data.InboxRepository
import com.voiceplan.app.data.ListRepository
import com.voiceplan.app.data.ProposalRepository
import com.voiceplan.app.data.RecordingLinkCounterImpl
import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.data.RoomInboxRepository
import com.voiceplan.app.data.RoomListRepository
import com.voiceplan.app.data.RoomProposalRepository
import com.voiceplan.app.data.RoomReminderRepository
import com.voiceplan.app.data.local.AppDatabase
import com.voiceplan.app.domain.AlarmScheduler
import com.voiceplan.app.domain.NoopAlarmScheduler
import com.voiceplan.app.domain.RecordingLinkCounter

class VoicePlanApp : Application() {
    private val database: AppDatabase by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "voiceplan.db")
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5
            )
            .build()
    }

    val inboxRepository: InboxRepository by lazy {
        RoomInboxRepository(database.inboxDao())
    }

    val listRepository: ListRepository by lazy {
        RoomListRepository(database.listDao())
    }

    val reminderRepository: ReminderRepository by lazy {
        RoomReminderRepository(database.reminderDao())
    }

    val proposalRepository: ProposalRepository by lazy {
        RoomProposalRepository(database.proposalDao())
    }

    val alarmScheduler: AlarmScheduler by lazy {
        NoopAlarmScheduler()
    }

    val recordingLinkCounter: RecordingLinkCounter by lazy {
        RecordingLinkCounterImpl(listRepository, proposalRepository)
    }
}