package id.kandangku.pro.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/* Tanggal disimpan sebagai teks ISO (yyyy-MM-dd); Rupiah sebagai Long. */

@Entity(tableName = "cattle", indices = [Index(value = ["code"], unique = true)])
data class Cattle(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String, val name: String = "", val photoUri: String = "", val breed: String = "",
    val sex: String = "Betina", val birthDate: String = "", val birthDateEstimated: Boolean = false,
    val colorMarks: String = "", val origin: String = "", val purchaseDate: String = "",
    val purchasePrice: Long? = null, val status: String = "Aktif", val archived: Boolean = false,
    val notes: String = "",
)

@Entity(
    tableName = "weight_records",
    foreignKeys = [ForeignKey(entity = Cattle::class, parentColumns = ["id"], childColumns = ["cattleId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("cattleId"), Index("date")],
)
data class WeightRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cattleId: Long, val date: String, val weightKg: Double,
    val heightCm: Double? = null, val lengthCm: Double? = null,
    val bodyCondition: String = "", val notes: String = "",
)

@Entity(
    tableName = "heat_records",
    foreignKeys = [ForeignKey(entity = Cattle::class, parentColumns = ["id"], childColumns = ["cattleId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("cattleId"), Index("date")],
)
data class HeatRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cattleId: Long, val date: String, val signs: String,
    val observation: String = "", val nextEstimate: String = "",
)

@Entity(
    tableName = "breeding_records",
    foreignKeys = [ForeignKey(entity = Cattle::class, parentColumns = ["id"], childColumns = ["cattleId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("cattleId"), Index("date")],
)
data class BreedingRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cattleId: Long, val date: String, val method: String,
    val bullOrSemen: String = "", val officer: String = "", val result: String = "", val notes: String = "",
)

@Entity(
    tableName = "pregnancy_records",
    foreignKeys = [ForeignKey(entity = Cattle::class, parentColumns = ["id"], childColumns = ["cattleId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("cattleId"), Index("referenceDate")],
)
data class PregnancyRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cattleId: Long, val referenceDate: String, val examDate: String = "",
    val result: String, val estimatedDueDate: String = "", val notes: String = "",
)

@Entity(
    tableName = "birth_records",
    foreignKeys = [ForeignKey(entity = Cattle::class, parentColumns = ["id"], childColumns = ["motherCattleId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("motherCattleId"), Index("date")],
)
data class BirthRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val motherCattleId: Long, val date: String, val calfCode: String = "", val calfSex: String = "",
    val birthWeightKg: Double? = null, val motherCondition: String = "", val calfCondition: String = "",
    val assistance: String = "", val notes: String = "",
)

@Entity(
    tableName = "health_records",
    foreignKeys = [ForeignKey(entity = Cattle::class, parentColumns = ["id"], childColumns = ["cattleId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("cattleId"), Index("date")],
)
data class HealthRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cattleId: Long, val date: String, val complaint: String, val assessment: String = "",
    val action: String = "", val medicine: String = "", val doseInstruction: String = "",
    val followUpDate: String = "", val officer: String = "", val notes: String = "",
)

@Entity(
    tableName = "vaccinations",
    foreignKeys = [ForeignKey(entity = Cattle::class, parentColumns = ["id"], childColumns = ["cattleId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("cattleId"), Index("date")],
)
data class Vaccination(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cattleId: Long, val date: String, val kind: String = "Vaksin", val vaccineName: String,
    val nextDate: String = "", val notes: String = "",
)

@Entity(tableName = "feed_types", indices = [Index(value = ["name"], unique = true)])
data class FeedType(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String, val unit: String, val category: String,
)

@Entity(
    tableName = "feed_logs",
    foreignKeys = [
        ForeignKey(entity = FeedType::class, parentColumns = ["id"], childColumns = ["feedTypeId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = Cattle::class, parentColumns = ["id"], childColumns = ["cattleId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("feedTypeId"), Index("cattleId"), Index("date")],
)
data class FeedLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, val feedTypeId: Long, val quantity: Double, val unit: String,
    val cattleId: Long? = null, val notes: String = "",
)

@Entity(
    tableName = "feed_inventory",
    foreignKeys = [ForeignKey(entity = FeedType::class, parentColumns = ["id"], childColumns = ["feedTypeId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["feedTypeId"], unique = true)],
)
data class FeedStock(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val feedTypeId: Long, val quantity: Double, val unit: String, val updatedAt: String,
)

@Entity(
    tableName = "financial_transactions",
    foreignKeys = [ForeignKey(entity = Cattle::class, parentColumns = ["id"], childColumns = ["cattleId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("cattleId"), Index("date")],
)
data class Txn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, val type: String, val category: String, val amountRupiah: Long,
    val paymentMethod: String = "", val description: String = "", val cattleId: Long? = null,
)

@Entity(
    tableName = "reminders",
    foreignKeys = [ForeignKey(entity = Cattle::class, parentColumns = ["id"], childColumns = ["cattleId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("cattleId"), Index("dueDate")],
)
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String, val dueDate: String, val cattleId: Long? = null, val type: String,
    val repeatDays: Int = 0, val isEnabled: Boolean = true, val notes: String = "",
)

@Entity(tableName = "farm_profile")
data class FarmProfile(
    @PrimaryKey val id: Long = 1,
    val farmName: String, val ownerName: String = "", val address: String = "",
    val phone: String = "", val createdAt: String,
)
