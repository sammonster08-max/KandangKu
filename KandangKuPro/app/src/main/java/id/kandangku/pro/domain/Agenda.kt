package id.kandangku.pro.domain

import id.kandangku.pro.data.Snapshot
import java.time.LocalDate

data class AgendaItem(val date: String, val type: String, val title: String, val cattleId: Long?)

object Agenda {
    /** Sapi betina aktif yang pemeriksaan terakhirnya bunting dan belum melahirkan. */
    fun pregnant(s: Snapshot) = s.cattle.filter { it.status == "Aktif" && !it.archived }.mapNotNull { c ->
        val last = s.pregnancies.filter { it.cattleId == c.id }
            .maxWithOrNull(compareBy({ it.examDate.ifBlank { it.referenceDate } }, { it.id }))
        if (last != null && last.result == "Bunting" &&
            s.births.none { it.motherCattleId == c.id && it.date >= last.referenceDate }) last else null
    }

    /** Agenda diturunkan dari catatan, sehingga ikut berubah saat catatan diedit atau dihapus. */
    fun build(s: Snapshot, today: LocalDate = LocalDate.now()): List<AgendaItem> {
        val active = s.cattle.filter { it.status == "Aktif" && !it.archived }.map { it.id }.toSet()
        val items = mutableListOf<AgendaItem>()
        fun add(date: String, type: String, label: String, cattleId: Long?) {
            if (date.isNotBlank() && (cattleId == null || cattleId in active))
                items += AgendaItem(date, type, "$label: ${s.cattleName(cattleId)}", cattleId)
        }
        s.heats.distinctBy { it.cattleId }.forEach { h ->
            if (s.breedings.none { it.cattleId == h.cattleId && it.date >= h.date })
                add(h.nextEstimate, "Birahi", "Perkiraan birahi", h.cattleId)
        }
        s.breedings.distinctBy { it.cattleId }.forEach { b ->
            val checked = s.pregnancies.any { it.cattleId == b.cattleId && it.referenceDate >= b.date } ||
                s.births.any { it.motherCattleId == b.cattleId && it.date >= b.date }
            if (!checked) add(Rules.addDays(b.date, 60), "Periksa bunting", "Saran periksa bunting", b.cattleId)
        }
        pregnant(s).forEach { add(it.estimatedDueDate, "Kelahiran", "Perkiraan kelahiran", it.cattleId) }
        s.healths.forEach { add(it.followUpDate, "Kontrol", "Kontrol kesehatan", it.cattleId) }
        s.vaccinations.distinctBy { Triple(it.cattleId, it.kind, it.vaccineName.lowercase()) }
            .forEach { add(it.nextDate, it.kind, "${it.kind} ${it.vaccineName}", it.cattleId) }
        s.reminders.filter { it.isEnabled }.forEach { r ->
            var date = Rules.parseDate(r.dueDate) ?: return@forEach
            // Pengingat berulang: tampilkan kejadian berikutnya.
            if (r.repeatDays > 0) while (date.isBefore(today)) date = date.plusDays(r.repeatDays.toLong())
            add(date.toString(), r.type, r.title, r.cattleId)
        }
        return items.sortedBy { it.date }
    }
}
