package com.theslarty.cadence.ui.other

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.playlog.PlayedSessionSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SessionLogFragment : Fragment() {

    private lateinit var _list: RecyclerView
    private lateinit var _empty: TextView
    private val _adapter = Adapter(::openDetail)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val root = inflater.inflate(R.layout.fragment_session_log, container, false)
        _list = root.findViewById(R.id.session_log_list)
        _empty = root.findViewById(R.id.session_log_empty)
        _list.layoutManager = LinearLayoutManager(context)
        _list.adapter = _adapter
        return root
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun reload() {
        val items = DataManager.shared.db.getRecentPlayedSessionSummaries()
        _adapter.setItems(items)
        _empty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun openDetail(summary: PlayedSessionSummary) {
        val intent = Intent(requireContext(), PlayedSessionDetailActivity::class.java)
        intent.putExtra(PlayedSessionDetailActivity.PLAYED_SESSION_ID, summary.id.value)
        intent.putExtra(PlayedSessionDetailActivity.PLAYED_SESSION_TIMESTAMP, summary.timestampMs)
        startActivity(intent)
    }

    private class Adapter(private val onClick: (PlayedSessionSummary) -> Unit) :
        RecyclerView.Adapter<Adapter.VH>() {
        private var _items: List<PlayedSessionSummary> = emptyList()
        private val _dateFmt = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
        private val _timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

        fun setItems(items: List<PlayedSessionSummary>) {
            _items = items
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.session_log_list_item, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = _items[position]
            val date = Date(item.timestampMs)
            holder.title.text = _dateFmt.format(date)

            val songsStr = if (item.songCount == 1) "1 song" else "${item.songCount} songs"
            val parts = mutableListOf(_timeFmt.format(date), songsStr)
            if (item.durationMs > 0) parts.add(formatDuration(item.durationMs))
            holder.subtitle.text = parts.joinToString(" · ")

            holder.itemView.setOnClickListener { onClick(item) }
        }

        override fun getItemCount(): Int = _items.size

        private fun formatDuration(ms: Long): String {
            val totalSec = ms / 1000
            val hours = totalSec / 3600
            val mins = (totalSec % 3600) / 60
            return if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
        }

        class VH(view: View) : RecyclerView.ViewHolder(view) {
            val title: TextView = view.findViewById(R.id.row_title)
            val subtitle: TextView = view.findViewById(R.id.row_subtitle)
        }
    }
}
