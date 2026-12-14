package com.rinaldi.wrathful.data.repository

import com.rinaldi.wrathful.data.db.WrathfulDatabase
import com.rinaldi.wrathful.data.db.entity.GoalEntity
import com.rinaldi.wrathful.data.db.entity.GoalEntryEntity
import com.rinaldi.wrathful.domain.GoalMath
import com.rinaldi.wrathful.domain.GoalProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class GoalItem(val goal: GoalEntity, val entries: List<GoalEntryEntity>, val progress: GoalProgress)

data class GoalInput(val id: String?, val name: String, val target: Long, val targetDate: LocalDate?, val startingAmount: Long?)

@Singleton
class GoalRepository @Inject constructor(db: WrathfulDatabase, private val clock: Clock) {
    private val dao = db.goalDao()

    val goals: Flow<List<GoalItem>> = combine(dao.observeGoals(), dao.observeEntries()) { goals, entries ->
        val today = LocalDate.now(clock)
        val byGoal = entries.groupBy { it.goalId }
        goals.map { g ->
            val own = byGoal[g.id].orEmpty()
            GoalItem(g, own, GoalMath.progress(g.targetAmount, own.map { it.enteredOn to it.amount }, today, g.targetDate))
        }
    }

    suspend fun get(id: String): GoalEntity? = dao.get(id)

    /** [GoalInput.startingAmount] hanya dipakai saat membuat goal baru: dicatat sebagai setoran pertama. */
    suspend fun save(input: GoalInput): String {
        val existing = input.id?.let { dao.get(it) }
        val id = existing?.id ?: newId()
        val now = clock.instant()
        dao.upsert(
            GoalEntity(
                id = id,
                name = input.name.trim(),
                targetAmount = input.target,
                source = existing?.source,
                targetDate = input.targetDate,
                revision = (existing?.revision ?: -1) + 1,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            ),
        )
        if (existing == null && input.startingAmount != null && input.startingAmount > 0) {
            addEntry(id, input.startingAmount, LocalDate.now(clock))
        }
        return id
    }

    suspend fun addEntry(goalId: String, amount: Long, date: LocalDate) {
        require(amount != 0L)
        dao.upsertEntry(GoalEntryEntity(newId(), goalId, amount, date, updatedAt = clock.instant()))
    }

    suspend fun deleteEntry(id: String) = dao.softDeleteEntry(id, clock.instant())

    suspend fun delete(id: String) {
        val now = clock.instant()
        dao.softDeleteEntriesOf(id, now)
        dao.softDelete(id, now)
    }
}
