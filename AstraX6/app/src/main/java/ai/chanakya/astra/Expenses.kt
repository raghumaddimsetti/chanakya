package ai.chanakya.astra

import android.app.*
import android.text.InputType
import android.widget.*
import java.time.*
import org.json.*

class Expenses(private val host: Activity) {
    private var dialog: AlertDialog? = null
    private val entries = mutableListOf<Spend>()
    private var month = YearMonth.now()

    fun close() {
        dialog?.dismiss()
        dialog = null
        entries.clear()
    }

    fun open(draft: Action.Expense? = null) {
        close()
        month = YearMonth.now()
        try {
            val data = JSONArray(Vault.get(host, "expenses") ?: "[]")
            repeat(data.length()) { i ->
                val row = data.getJSONArray(i)
                entries.add(
                    Spend(LocalDate.parse(row.getString(0)), row.getString(1), row.getLong(2))
                )
            }
            if (draft != null && entries.size < 2000) {
                val day = LocalDate.now()
                show(
                    AlertDialog.Builder(host)
                        .setTitle("Confirm expense")
                        .setMessage(draft.preview)
                        .setNegativeButton("Cancel") { _, _ -> close() }
                        .setPositiveButton("Save") { _, _ ->
                            save(entries + Spend(day, draft.category, draft.paise))
                        }
                )
            } else {
                if (draft != null) message("Expense storage full.")
                summary()
            }
        } catch (e: Exception) {
            close()
            message("Could not read expenses. No changes made.")
        }
    }

    private fun message(s: String) = Toast.makeText(host, s, Toast.LENGTH_LONG).show()

    private fun show(builder: AlertDialog.Builder) {
        dialog?.dismiss()
        dialog = builder.setOnCancelListener { close() }.show()
    }

    private fun save(next: List<Spend>) {
        val data = JSONArray()
        next.forEach { data.put(JSONArray().put(it.day.toString()).put(it.category).put(it.paise)) }
        try {
            Vault.put(host, "expenses", data.toString())
            entries.clear()
            entries.addAll(next)
        } catch (e: Exception) {
            message("Unable to save changes")
        }
        summary()
    }

    private fun summary() {
        val totals = Ledger.totals(entries, month)
        val title = month.format(java.time.format.DateTimeFormatter.ofPattern("MMM yyyy"))
        val rows = entries.indices.reversed().filter { YearMonth.from(entries[it].day) == month }
        val detail =
            totals.entries
                .sortedByDescending { it.value }
                .joinToString("\n") { it.key + "    " + Ledger.money(it.value) }
        val list = ListView(host)
        val header =
            TextView(host).apply {
                text =
                    if (rows.isEmpty()) "No expenses recorded."
                    else detail + "\n\nTap an entry to delete."
                textSize = 17f
                setPadding(36, 24, 36, 24)
            }
        list.addHeaderView(header, null, false)
        list.adapter =
            ArrayAdapter(
                host,
                android.R.layout.simple_list_item_1,
                rows.map {
                    val e = entries[it]
                    "${e.day.dayOfMonth}   ${e.category}     ${Ledger.money(e.paise)}"
                },
            )
        list.setOnItemClickListener { _, _, i, _ ->
            val index = rows.getOrNull(i - 1) ?: return@setOnItemClickListener
            val e = entries[index]
            show(
                AlertDialog.Builder(host)
                    .setTitle("Delete entry?")
                    .setMessage("${e.day} • ${e.category} • ${Ledger.money(e.paise)}")
                    .setNegativeButton("Back") { _, _ -> summary() }
                    .setPositiveButton("Delete") { _, _ ->
                        save(entries.filterIndexed { j, _ -> j != index })
                    }
            )
        }
        show(
            AlertDialog.Builder(host)
                .setTitle("$title  •  " + Ledger.money(totals.values.sum()))
                .setView(list)
                .setNeutralButton("Month") { _, _ -> chooseMonth() }
                .setNegativeButton("Close") { _, _ -> close() }
                .setPositiveButton("+ Today") { _, _ -> add() }
        )
    }

    private fun chooseMonth() {
        val months =
            (entries.map { YearMonth.from(it.day) } + YearMonth.now()).distinct().sortedDescending()
        show(
            AlertDialog.Builder(host).setTitle("Select month").setItems(
                months.map { it.toString() }.toTypedArray()
            ) { _, i ->
                month = months[i]
                summary()
            }
        )
    }

    private fun add() {
        if (entries.size >= 2000) {
            message("Storage full. Delete an entry first.")
            summary()
            return
        }
        show(
            AlertDialog.Builder(host).setTitle("Today's expense").setItems(
                Ledger.categories.toTypedArray()
            ) { _, i ->
                val amount =
                    EditText(host).apply {
                        hint = "₹ 450.00"
                        inputType =
                            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                    }
                show(
                    AlertDialog.Builder(host)
                        .setTitle(Ledger.categories[i])
                        .setView(amount)
                        .setNegativeButton("Back") { _, _ -> summary() }
                        .setPositiveButton("Save", null)
                )
                dialog?.getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener {
                    val paise = Ledger.parse(amount.text.toString())
                    if (paise == null)
                        amount.error = "Enter a positive amount with up to two decimals"
                    else {
                        val day = LocalDate.now()
                        month = YearMonth.from(day)
                        save(entries + Spend(day, Ledger.categories[i], paise))
                    }
                }
            }
        )
    }
}
