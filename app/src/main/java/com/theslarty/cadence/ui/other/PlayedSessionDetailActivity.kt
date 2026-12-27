package com.theslarty.cadence.ui.other

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.id.PlayedSessionID
import com.theslarty.cadence.types.playlog.PlayedSongDetail
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PlayedSessionDetailActivity : AppCompatActivity() {

    companion object {
        const val PLAYED_SESSION_ID = "playedSessionID"
        const val PLAYED_SESSION_TIMESTAMP = "playedSessionTimestampMs"
    }

    private var _playedSessionID: PlayedSessionID? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_played_session_detail)

        val idValue = intent.getIntExtra(PLAYED_SESSION_ID, -1)
        val timestampMs = intent.getLongExtra(PLAYED_SESSION_TIMESTAMP, 0L)
        if (idValue == -1) {
            finish()
            return
        }

        val playedSessionID = PlayedSessionID(idValue)
        _playedSessionID = playedSessionID
        val songs = DataManager.shared.db.getSongsForPlayedSession(playedSessionID)

        val titleFmt = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
        supportActionBar?.title = titleFmt.format(Date(timestampMs))

        val header = findViewById<TextView>(R.id.header_subtitle)
        val startFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val songsStr = if (songs.size == 1) "1 song" else "${songs.size} songs"
        header.text = "Started ${startFmt.format(Date(timestampMs))} · $songsStr"

        val list = findViewById<RecyclerView>(R.id.played_songs_list)
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = Adapter(songs)
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.played_session_detail_menu, menu)
        return super.onCreateOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.delete -> maybeDelete()
        }
        return super.onOptionsItemSelected(item)
    }

    private fun maybeDelete() {
        val id = _playedSessionID ?: return
        AlertDialog.Builder(this)
            .setTitle("Delete")
            .setMessage("Delete this logged session?")
            .setPositiveButton("Delete") { _, _ ->
                DataManager.shared.db.deletePlayedSession(id)
                finish()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private class Adapter(private val items: List<PlayedSongDetail>) :
        RecyclerView.Adapter<Adapter.VH>() {
        private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.played_song_list_item, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.time.text = timeFmt.format(Date(item.timestampMs))
            holder.title.text = item.title ?: "(unknown song)"
            val artistText = item.artist ?: ""
            holder.artist.text = when {
                item.skipped && artistText.isEmpty() -> "skipped"
                item.skipped -> "$artistText · skipped"
                else -> artistText
            }
        }

        override fun getItemCount(): Int = items.size

        class VH(view: View) : RecyclerView.ViewHolder(view) {
            val time: TextView = view.findViewById(R.id.song_time)
            val title: TextView = view.findViewById(R.id.song_title)
            val artist: TextView = view.findViewById(R.id.song_artist)
        }
    }
}
