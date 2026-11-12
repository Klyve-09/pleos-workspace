package dev.klyves.pleos.gildongi.context.journey

interface RecentJourneyStore {
    suspend fun read(): RecentJourney?
    suspend fun write(record: RecentJourney)
}
