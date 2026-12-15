package com.voiceplan.app

import android.app.Application
import androidx.room.Room
import com.voiceplan.app.data.InboxRepository
import com.voiceplan.app.data.RoomInboxRepository
import com.voiceplan.app.data.local.AppDatabase
import com.voiceplan.app.domain.NoOpenLinksCounter
import com.voiceplan.app.domain.RecordingLinkCounter

class VoicePlanApp : Application() {
    private val database: AppDatabase by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "voiceplan.db")
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .build()
    }

    val inboxRepository: InboxRepository by lazy {
        RoomInboxRepository(database.inboxDao())
    }

    val recordingLinkCounter: RecordingLinkCounter by lazy {
        NoOpenLinksCounter()
    }
}
