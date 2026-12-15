package com.rinaldi.wrathful.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.rinaldi.wrathful.data.db.dao.AssetDao
import com.rinaldi.wrathful.data.db.dao.AutomationDao
import com.rinaldi.wrathful.data.db.dao.CategoryDao
import com.rinaldi.wrathful.data.db.entity.CategoryEntity
import com.rinaldi.wrathful.data.db.entity.AutomationSourceEntity
import com.rinaldi.wrathful.data.db.entity.MerchantCategoryEntity
import com.rinaldi.wrathful.data.db.entity.PendingTransactionEntity
import com.rinaldi.wrathful.data.db.dao.BillDao
import com.rinaldi.wrathful.data.db.dao.BudgetDao
import com.rinaldi.wrathful.data.db.dao.CardDao
import com.rinaldi.wrathful.data.db.dao.DebtDao
import com.rinaldi.wrathful.data.db.dao.GoalDao
import com.rinaldi.wrathful.data.db.dao.LoanDao
import com.rinaldi.wrathful.data.db.dao.MetaDao
import com.rinaldi.wrathful.data.db.dao.SpendingDao
import com.rinaldi.wrathful.data.db.entity.AssetEntity
import com.rinaldi.wrathful.data.db.entity.BillEntity
import com.rinaldi.wrathful.data.db.entity.BorrowingEntity
import com.rinaldi.wrathful.data.db.entity.BorrowingEventEntity
import com.rinaldi.wrathful.data.db.entity.BudgetEntity
import com.rinaldi.wrathful.data.db.entity.GoalEntity
import com.rinaldi.wrathful.data.db.entity.GoalEntryEntity
import com.rinaldi.wrathful.data.db.entity.InstallmentEntity
import com.rinaldi.wrathful.data.db.entity.MortgageEntity
import com.rinaldi.wrathful.data.db.entity.MortgagePeriodEntity
import com.rinaldi.wrathful.data.db.entity.MortgagePrepaymentEntity
import com.rinaldi.wrathful.data.db.entity.ReceivableEntity
import com.rinaldi.wrathful.data.db.entity.ReceivableEventEntity
import com.rinaldi.wrathful.data.db.entity.CardTransactionEntity
import com.rinaldi.wrathful.data.db.entity.CreditLineEntity
import com.rinaldi.wrathful.data.db.entity.NetWorthSnapshotEntity
import com.rinaldi.wrathful.data.db.entity.SharedLimitGroupEntity
import com.rinaldi.wrathful.data.db.entity.SpendingEntryEntity

/**
 * Versi 5 (lihat [Migrations]). Skema diekspor ke app/schemas/ — setiap perubahan skema WAJIB menaikkan versi
 * dan menambah Migration (tidak memakai fallbackToDestructiveMigration: ini data keuangan).
 */
@Database(
    entities = [
        SharedLimitGroupEntity::class,
        CreditLineEntity::class,
        CardTransactionEntity::class,
        SpendingEntryEntity::class,
        BillEntity::class,
        BudgetEntity::class,
        AssetEntity::class,
        NetWorthSnapshotEntity::class,
        GoalEntity::class,
        GoalEntryEntity::class,
        InstallmentEntity::class,
        MortgageEntity::class,
        MortgagePeriodEntity::class,
        MortgagePrepaymentEntity::class,
        ReceivableEntity::class,
        ReceivableEventEntity::class,
        BorrowingEntity::class,
        BorrowingEventEntity::class,
        PendingTransactionEntity::class,
        AutomationSourceEntity::class,
        MerchantCategoryEntity::class,
        CategoryEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class WrathfulDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao
    abstract fun spendingDao(): SpendingDao
    abstract fun billDao(): BillDao
    abstract fun budgetDao(): BudgetDao
    abstract fun assetDao(): AssetDao
    abstract fun metaDao(): MetaDao
    abstract fun goalDao(): GoalDao
    abstract fun loanDao(): LoanDao
    abstract fun debtDao(): DebtDao
    abstract fun automationDao(): AutomationDao
    abstract fun categoryDao(): CategoryDao

    companion object {
        const val NAME = "wrathful.db"
    }
}
