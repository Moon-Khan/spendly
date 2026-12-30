package com.spendly.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import java.util.concurrent.Executors

object Status {
  const val NEEDS_REASON = "needs_reason"
  const val COMPLETE = "complete"
  const val NEEDS_REVIEW = "needs_review"
  const val OWN_TRANSFER = "own_transfer"
  const val DUPLICATE = "duplicate"
}

object AlertResult {
  const val SAVED = "saved"
  const val SAME_REFERENCE = "same_reference"
  const val NEEDS_REVIEW = "needs_review"
  const val IGNORED = "ignored"
}

@Entity(tableName = "expenses")
data class Expense(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val amountPaisa: Long,
  val mySharePaisa: Long,
  val people: Int = 1,
  val payee: String,
  val bank: String,
  val paidAt: Long,
  val reference: String?,
  val reason: String? = null,
  val categoryId: Long? = null,
  val status: String = Status.NEEDS_REASON,
  /** "alert" or "cash". */
  val source: String = "alert",
)

@Entity(tableName = "alerts")
data class Alert(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val appPackage: String,
  /** Account numbers masked. Deleted after 30 days. */
  val text: String,
  val receivedAt: Long,
  val result: String,
  val expenseId: Long? = null,
)

/** Alert row joined with the expense it produced, for the debug list. */
data class AlertWithExpense(
  val id: Long,
  val appPackage: String,
  val text: String,
  val receivedAt: Long,
  val result: String,
  val expenseId: Long?,
  val amountPaisa: Long?,
  val payee: String?,
  val bank: String?,
)

@Dao
interface SpendlyDao {
  @Insert fun insertExpense(e: Expense): Long

  @Insert fun insertAlert(a: Alert): Long

  @Query("SELECT id FROM expenses WHERE reference = :ref LIMIT 1")
  fun expenseIdByReference(ref: String): Long?

  @Query("SELECT COUNT(*) FROM alerts WHERE appPackage = :pkg AND text = :text AND receivedAt > :since")
  fun countSameAlert(pkg: String, text: String, since: Long): Int

  @Query("DELETE FROM alerts WHERE receivedAt < :before")
  fun deleteAlertsBefore(before: Long)

  @Query("DELETE FROM alerts")
  fun deleteAllAlerts()

  @Query(
    "SELECT a.id, a.appPackage, a.text, a.receivedAt, a.result, a.expenseId, e.amountPaisa, e.payee, e.bank " +
      "FROM alerts a LEFT JOIN expenses e ON e.id = a.expenseId ORDER BY a.receivedAt DESC LIMIT 200",
  )
  fun recentAlerts(): List<AlertWithExpense>

  @Query("SELECT * FROM expenses ORDER BY paidAt DESC LIMIT 200")
  fun recentExpenses(): List<Expense>
}

@Database(entities = [Expense::class, Alert::class], version = 1, exportSchema = false)
abstract class SpendlyDb : RoomDatabase() {
  abstract fun dao(): SpendlyDao

  companion object {
    @Volatile private var instance: SpendlyDb? = null

    /** The one writer. All database work runs here, off the main thread. */
    val io = Executors.newSingleThreadExecutor()

    fun get(ctx: Context): SpendlyDb =
      instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(ctx.applicationContext, SpendlyDb::class.java, "spendly.db")
          .build()
          .also { instance = it }
      }
  }
}
