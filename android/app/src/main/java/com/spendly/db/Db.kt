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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.spendly.reason.CategoryDef
import com.spendly.reason.CategoryMatcher
import java.util.concurrent.Executors

object Status {
  const val NEEDS_REASON = "needs_reason"
  const val COMPLETE = "complete"
  const val NEEDS_REVIEW = "needs_review"
  const val OWN_TRANSFER = "own_transfer"
  const val DUPLICATE = "duplicate"
  /** ATM withdrawal: money moved to your pocket, not spent yet. */
  const val CASH = "cash_withdrawal"
}

object AlertResult {
  const val SAVED = "saved"
  const val SAME_REFERENCE = "same_reference"
  const val NEEDS_REVIEW = "needs_review"
  const val IGNORED = "ignored"
  /** Money coming in: never an expense. */
  const val RECEIVED = "received"
  /** A needs-review alert the user said is not a payment. */
  const val DISMISSED = "dismissed"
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
  /** When to ask "kis liye?". Null once asked. Kept here so a prompt survives the service being stopped. */
  val promptAt: Long? = null,
  /** The app the alert came from; tells an SMS copy from the app notification. Null for older rows. */
  val sourcePackage: String? = null,
)

@Entity(tableName = "categories")
data class Category(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  /** Comma separated. */
  val keywords: String,
) {
  fun toDef() = CategoryDef(id, name, keywords.split(",").map { it.trim() }.filter { it.isNotEmpty() })
}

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
  val reason: String?,
  val category: String?,
)

@Dao
interface SpendlyDao {
  @Insert fun insertExpense(e: Expense): Long

  @Insert fun insertAlert(a: Alert): Long

  @Query("SELECT id FROM expenses WHERE reference = :ref LIMIT 1")
  fun expenseIdByReference(ref: String): Long?

  @Query("DELETE FROM alerts WHERE receivedAt < :before")
  fun deleteAlertsBefore(before: Long)

  @Query("DELETE FROM alerts")
  fun deleteAllAlerts()

  @Query(
    "SELECT a.id, a.appPackage, a.text, a.receivedAt, a.result, a.expenseId, e.amountPaisa, e.payee, e.bank, " +
      "e.reason, c.name AS category FROM alerts a LEFT JOIN expenses e ON e.id = a.expenseId " +
      "LEFT JOIN categories c ON c.id = e.categoryId ORDER BY a.receivedAt DESC LIMIT 200",
  )
  fun recentAlerts(): List<AlertWithExpense>

  @Query("SELECT * FROM expenses ORDER BY paidAt DESC LIMIT 200")
  fun recentExpenses(): List<Expense>

  @Query("SELECT * FROM expenses WHERE id = :id")
  fun expense(id: Long): Expense?

  @Query("SELECT * FROM expenses WHERE promptAt IS NOT NULL AND promptAt <= :now")
  fun duePrompts(now: Long): List<Expense>

  @Query("SELECT MIN(promptAt) FROM expenses WHERE promptAt IS NOT NULL")
  fun nextPromptAt(): Long?

  @Query("UPDATE expenses SET promptAt = NULL WHERE id = :id")
  fun clearPrompt(id: Long)

  @Query("SELECT * FROM categories ORDER BY id")
  fun categories(): List<Category>

  @Query("UPDATE expenses SET status = :status WHERE id = :id")
  fun setStatus(id: Long, status: String)

  @Query("SELECT COUNT(*) FROM expenses WHERE status = 'needs_reason'")
  fun unlabelledCount(): Int

  @Query("SELECT * FROM expenses WHERE paidAt >= :from AND paidAt < :to ORDER BY paidAt DESC")
  fun expensesBetween(from: Long, to: Long): List<Expense>

  // A reason never clears a flag: duplicates, flagged and cash stay as they are until resolved.
  @Query(
    "UPDATE expenses SET reason = :reason, categoryId = :categoryId, promptAt = NULL, " +
      "status = CASE WHEN status IN ('duplicate', 'needs_review', 'own_transfer', 'cash_withdrawal') THEN status ELSE :status END " +
      "WHERE id = :id",
  )
  fun setLabel(id: Long, reason: String?, categoryId: Long?, status: String)

  @Query("SELECT * FROM alerts WHERE result = 'needs_review' ORDER BY receivedAt DESC")
  fun needsReview(): List<Alert>

  @Query("SELECT * FROM alerts WHERE id = :id")
  fun alert(id: Long): Alert?

  @Query("UPDATE alerts SET result = :result, expenseId = :expenseId WHERE id = :id")
  fun setAlertResult(id: Long, result: String, expenseId: Long?)
}

@Database(entities = [Expense::class, Alert::class, Category::class], version = 3, exportSchema = false)
abstract class SpendlyDb : RoomDatabase() {
  abstract fun dao(): SpendlyDao

  companion object {
    @Volatile private var instance: SpendlyDb? = null

    /** The one writer. All database work runs here, off the main thread. */
    val io = Executors.newSingleThreadExecutor()

    fun get(ctx: Context): SpendlyDb =
      instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(ctx.applicationContext, SpendlyDb::class.java, "spendly.db")
          .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
          .addCallback(object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) = seedCategories(db)
            // Keywords live in code (nothing is learned), so new ones reach installed apps.
            override fun onOpen(db: SupportSQLiteDatabase) = CategoryMatcher.STARTING.forEach { (name, keywords) ->
              db.execSQL("UPDATE categories SET keywords = ? WHERE name = ?", arrayOf(keywords.joinToString(","), name))
            }
          })
          .build()
          .also { instance = it }
      }
  }
}

private fun seedCategories(db: SupportSQLiteDatabase) {
  CategoryMatcher.STARTING.forEach { (name, keywords) ->
    db.execSQL("INSERT INTO categories (name, keywords) VALUES (?, ?)", arrayOf(name, keywords.joinToString(",")))
  }
}

/** Step 3: categories and pending prompts. Keeps expenses saved by step 2. */
private val MIGRATION_1_2 = object : Migration(1, 2) {
  override fun migrate(db: SupportSQLiteDatabase) {
    db.execSQL("ALTER TABLE expenses ADD COLUMN promptAt INTEGER")
    db.execSQL(
      "CREATE TABLE IF NOT EXISTS categories (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, keywords TEXT NOT NULL)",
    )
    seedCategories(db)
  }
}

/** Step 6: the source app of each expense, for telling an SMS copy from the app notification. */
private val MIGRATION_2_3 = object : Migration(2, 3) {
  override fun migrate(db: SupportSQLiteDatabase) {
    db.execSQL("ALTER TABLE expenses ADD COLUMN sourcePackage TEXT")
  }
}
