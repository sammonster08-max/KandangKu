package id.kandangku.pro.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration

/** Transaksi tanpa nilai balik; menghindari ambigu overload Runnable/Callable. */
fun RoomDatabase.tx(block: () -> Unit) = runInTransaction(Runnable { block() })

interface BaseDao<T> {
    @Insert fun insert(item: T): Long
    @Update fun update(item: T)
    @Delete fun delete(item: T)
}

@Dao interface CattleDao : BaseDao<Cattle> { @Query("SELECT * FROM cattle ORDER BY code") fun all(): List<Cattle> }
@Dao interface WeightDao : BaseDao<WeightRecord> { @Query("SELECT * FROM weight_records ORDER BY date DESC, id DESC") fun all(): List<WeightRecord> }
@Dao interface HeatDao : BaseDao<HeatRecord> { @Query("SELECT * FROM heat_records ORDER BY date DESC, id DESC") fun all(): List<HeatRecord> }
@Dao interface BreedingDao : BaseDao<BreedingRecord> { @Query("SELECT * FROM breeding_records ORDER BY date DESC, id DESC") fun all(): List<BreedingRecord> }
@Dao interface PregnancyDao : BaseDao<PregnancyRecord> { @Query("SELECT * FROM pregnancy_records ORDER BY referenceDate DESC, id DESC") fun all(): List<PregnancyRecord> }
@Dao interface BirthDao : BaseDao<BirthRecord> { @Query("SELECT * FROM birth_records ORDER BY date DESC, id DESC") fun all(): List<BirthRecord> }
@Dao interface HealthDao : BaseDao<HealthRecord> { @Query("SELECT * FROM health_records ORDER BY date DESC, id DESC") fun all(): List<HealthRecord> }
@Dao interface VaccinationDao : BaseDao<Vaccination> { @Query("SELECT * FROM vaccinations ORDER BY date DESC, id DESC") fun all(): List<Vaccination> }
@Dao interface FeedTypeDao : BaseDao<FeedType> { @Query("SELECT * FROM feed_types ORDER BY name") fun all(): List<FeedType> }
@Dao interface FeedLogDao : BaseDao<FeedLog> { @Query("SELECT * FROM feed_logs ORDER BY date DESC, id DESC") fun all(): List<FeedLog> }
@Dao interface FeedStockDao : BaseDao<FeedStock> { @Query("SELECT * FROM feed_inventory") fun all(): List<FeedStock> }
@Dao interface TxnDao : BaseDao<Txn> { @Query("SELECT * FROM financial_transactions ORDER BY date DESC, id DESC") fun all(): List<Txn> }
@Dao interface ReminderDao : BaseDao<Reminder> { @Query("SELECT * FROM reminders ORDER BY dueDate") fun all(): List<Reminder> }
@Dao interface ProfileDao {
    @Query("SELECT * FROM farm_profile WHERE id = 1") fun get(): FarmProfile?
    @Upsert fun save(profile: FarmProfile)
}

@Database(
    entities = [Cattle::class, WeightRecord::class, HeatRecord::class, BreedingRecord::class,
        PregnancyRecord::class, BirthRecord::class, HealthRecord::class, Vaccination::class,
        FeedType::class, FeedLog::class, FeedStock::class, Txn::class, Reminder::class, FarmProfile::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cattle(): CattleDao
    abstract fun weights(): WeightDao
    abstract fun heats(): HeatDao
    abstract fun breedings(): BreedingDao
    abstract fun pregnancies(): PregnancyDao
    abstract fun births(): BirthDao
    abstract fun healths(): HealthDao
    abstract fun vaccinations(): VaccinationDao
    abstract fun feedTypes(): FeedTypeDao
    abstract fun feedLogs(): FeedLogDao
    abstract fun feedStocks(): FeedStockDao
    abstract fun txns(): TxnDao
    abstract fun reminders(): ReminderDao
    abstract fun profile(): ProfileDao

    companion object {
        /** Urutan induk -> anak; dipakai backup/restore. */
        val TABLES = listOf("farm_profile", "cattle", "feed_types", "weight_records", "heat_records",
            "breeding_records", "pregnancy_records", "birth_records", "health_records", "vaccinations",
            "feed_logs", "feed_inventory", "financial_transactions", "reminders")

        /** Skema v1. Setiap perubahan skema berikutnya wajib menambah Migration di sini. */
        private val MIGRATIONS = emptyArray<Migration>()

        @Volatile private var instance: AppDatabase? = null
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "kandangku.db")
                .addMigrations(*MIGRATIONS)
                .build().also { instance = it }
        }
    }
}
