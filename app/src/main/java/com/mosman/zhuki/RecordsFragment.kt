package com.mosman.zhuki

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class RecordAdapter(context: Context, records: List<RecordEntity>) :
    ArrayAdapter<RecordEntity>(context, 0, records) {

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView
            ?: LayoutInflater.from(context).inflate(R.layout.row_record, parent, false)
        val r = getItem(position)!!
        view.findViewById<TextView>(R.id.textRecordName).text = r.playerName
        view.findViewById<TextView>(R.id.textRecordScore).text = "${r.score} очк."
        view.findViewById<TextView>(R.id.textRecordInfo).text =
            "Сложность: ${r.difficulty} • ${DateFormat.getDateInstance().format(Date(r.dateMillis))}"
        return view
    }
}

class RecordsFragment : Fragment(R.layout.fragment_records) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val list = view.findViewById<ListView>(R.id.listRecords)
        val dao = AppDatabase.get(requireContext()).dao()

        viewLifecycleOwner.lifecycleScope.launch {
            dao.allRecords().collect { records ->
                list.adapter = RecordAdapter(requireContext(), records)
            }
        }
    }
}