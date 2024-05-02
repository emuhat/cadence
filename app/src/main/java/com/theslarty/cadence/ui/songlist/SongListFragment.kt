package com.theslarty.cadence.ui.songlist

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.h6ah4i.android.widget.advrecyclerview.draggable.DraggableItemAdapter
import com.h6ah4i.android.widget.advrecyclerview.draggable.ItemDraggableRange
import com.h6ah4i.android.widget.advrecyclerview.draggable.RecyclerViewDragDropManager
import com.h6ah4i.android.widget.advrecyclerview.utils.AbstractDraggableItemViewHolder
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.media.SessionPlayer
import com.theslarty.cadence.media.session.SessionHelpers
import com.theslarty.cadence.types.id.PlaylistID
import com.theslarty.cadence.types.id.SongID
import com.theslarty.cadence.types.id.SongIDAndDuration
import com.theslarty.cadence.types.song.SongDisplayInfo
import com.theslarty.cadence.types.song.SongFilter
import com.theslarty.cadence.types.song.Status
import com.theslarty.cadence.ui.song_editor.SongEditActivity

class SongListFragment() : Fragment() {

    private lateinit var _adapter: SongListAdapter
    private lateinit var _summaryText: TextView

    companion object {
        val SONG_FILTER = "song_filter"
        val PLAYLIST_ID = "playlist_id"
        val ADD_MORE_SONGS_MODE = "add_more_songs_mode"
        val EDIT_PLAYLIST_MODE = "edit_playlist_mode"

        val MINUTES_PER_MILE = 10.0f + (18.0f / 60.0f)      // minutes per mile
        val TRANSITION_FUDGE_FACTOR_SECS = 0.5f
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        super.onCreateView(inflater, container, savedInstanceState)

        val typedValue = TypedValue()
        requireActivity().theme.resolveAttribute(android.R.attr.textColorPrimary, typedValue, true)
        val textColor = typedValue.data

        val args = requireArguments()

        var songFilter: SongFilter? = null
        if (args.getSerializable(SONG_FILTER) != null) {
            songFilter = args.getSerializable(SONG_FILTER) as SongFilter
        }

        var playlistID: PlaylistID? = null
        if (args.getSerializable(PLAYLIST_ID) != null) {
            playlistID = PlaylistID(args.getSerializable(PLAYLIST_ID) as Int)
        }

        var addMoreSongsMode = false
        if (args.getSerializable(ADD_MORE_SONGS_MODE) != null) {
            addMoreSongsMode = args.getSerializable(ADD_MORE_SONGS_MODE) as Boolean
        }

        var editPlaylistMode = false
        if (args.getSerializable(EDIT_PLAYLIST_MODE) != null) {
            editPlaylistMode = args.getSerializable(EDIT_PLAYLIST_MODE) as Boolean
        }

        val view = inflater.inflate(R.layout.fragment_song_list, container, false)

        val recyclerView: RecyclerView = view.findViewById(R.id.recycler_view)
        _summaryText = view.findViewById(R.id.songlist_summary_text)

        // Setup D&D feature and RecyclerView
        val dragMgr = RecyclerViewDragDropManager()

        dragMgr.setInitiateOnMove(false)
        dragMgr.setInitiateOnLongPress(true)

        recyclerView.layoutManager = LinearLayoutManager(activity)

        _adapter = SongListAdapter(textColor, songFilter, playlistID, addMoreSongsMode, editPlaylistMode)

        var context = this
        _adapter.setOnClickListener {
            val myIntent = Intent(activity, SongEditActivity::class.java)
            myIntent.putExtra("songid", it.value)
            context!!.startActivityForResult(myIntent, 0)
        }

        _adapter.setRefreshListener {
            refresh()
        }

        recyclerView.adapter = dragMgr.createWrappedAdapter(_adapter)
        dragMgr.attachRecyclerView(recyclerView)

        return view
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    fun refresh() {
        _adapter.getSome()
        _adapter.notifyDataSetChanged()
        updateSummaryText()
    }

    private fun updateSummaryText() {
        val nItems = _adapter.getItemCount()
        _summaryText.text = "$nItems songs"
    }

    override fun onStart() {
        super.onStart()
    }

    internal class SongViewHolder(itemView: View) : AbstractDraggableItemViewHolder(itemView) {
        var songName: TextView
        var songArtist: TextView
        var addToPlaylistButton: Button
        var deleteButton: Button
        var playButton: Button
        var container: LinearLayout
        var tag: TextView

        init {
            songName = itemView.findViewById(R.id.song_name)
            songArtist = itemView.findViewById(R.id.song_artist)
            container = itemView.findViewById(R.id.the_container)
            addToPlaylistButton = itemView.findViewById(R.id.add_to_playlist)
            deleteButton = itemView.findViewById(R.id.delete)
            playButton = itemView.findViewById(R.id.play_button)
            tag = itemView.findViewById(R.id.tag)
        }
    }

    internal class SongListAdapter(
        val textColor: Int,
        val songFilter: SongFilter?,
        val playlistID: PlaylistID?,
        val addMoreSongsMode: Boolean,
        val editPlaylistMode: Boolean,
    ) : RecyclerView.Adapter<SongViewHolder>(), DraggableItemAdapter<SongViewHolder> {

        internal class IDContainer(val songID: SongID, val summedDuration: Float) {
        }

        var _items: MutableList<IDContainer> = mutableListOf()
        var _durationSum = 0.0f

        private var _onClickListener: ((SongID) -> Unit)? = null
        private var _refreshThinger: (() -> Unit)? = null

        companion object {
            private val _greenColor = Color.parseColor("#50A747")
            private val _blackColor = Color.parseColor("#444444")
        }

        fun setOnClickListener(onClickListener: (SongID) -> Unit) {
            _onClickListener = onClickListener
        }

        fun setRefreshListener(refreshListener: () -> Unit) {
            _refreshThinger = refreshListener
        }

        fun getSome() {
            if (songFilter != null) {
                calcItems(DataManager.shared.db.getSongs(songFilter))
            } else if (playlistID != null) {
                calcItems(DataManager.shared.db.getSongsForPlaylist(playlistID))
            }
        }

        private fun calcItems(items: MutableList<SongIDAndDuration>) {
            _items = mutableListOf<IDContainer>()
            _durationSum = 0.0f
            for (item in items) {
                _items.add(IDContainer(item.songID, _durationSum))
                _durationSum += (item.scaledDuration + TRANSITION_FUDGE_FACTOR_SECS)
            }
        }

        init {
            setHasStableIds(true) // this is required for D&D feature.
            getSome()
        }

        override fun getItemId(position: Int): Long {
            return _items[position].songID.value.toLong() // need to return stable (= not change even after reordered) value
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SongViewHolder {
            val v: View =
                LayoutInflater.from(parent.context).inflate(R.layout.song_list_item, parent, false)
            return SongViewHolder(v)
        }

        private fun makePlaylistString(id: IDContainer, info: SongDisplayInfo): String {
            val milesPerMinute = 1.0f / MINUTES_PER_MILE
            val milesPerSecond = milesPerMinute / 60.0f


            var secs = id.summedDuration
            val hours = (secs / 3600.0f).toInt()
            secs -= (hours * 3600).toFloat()
            val minutes = (secs / 60.0f).toInt()
            secs -= (minutes * 60).toFloat()

            val cumeMiles = id.summedDuration * milesPerSecond

            return String.format("%d:%02d:%02d - %.2f miles -- %s", hours, minutes, secs.toInt(), cumeMiles, info.artist)
        }

        override fun onBindViewHolder(holder: SongViewHolder, position: Int) {
            val db = DataManager.shared.db
            val id = _items[position]
            val songID = id.songID
            val info =
                db.getSongDisplayInfoForSongID(songID, if (addMoreSongsMode) playlistID else null)
            val status = info.status
            holder.songName.text = info.title
            holder.songArtist.text = if (editPlaylistMode) makePlaylistString(id, info) else info.artist

            if (info.songInPlaylist) {
                holder.songName.setTextColor(_greenColor)
            } else {
                holder.songName.setTextColor(_blackColor)
            }

            if (addMoreSongsMode && playlistID != null) {
                holder.tag.visibility = android.view.View.GONE

                holder.addToPlaylistButton.setOnClickListener {
                    db.addSongToEndOfPlaylist(songID, playlistID)
                    holder.songName.setTextColor(_greenColor)
                }
                holder.addToPlaylistButton.visibility = android.view.View.VISIBLE
            }

            if (editPlaylistMode && playlistID != null) {
                holder.tag.visibility = android.view.View.GONE

                holder.playButton.setOnClickListener {
                    var player = DataManager.shared.sessionPlayer

                    if (player.curState == SessionPlayer.State.PLAYING) {
                        player.stopPlaying()
                        return@setOnClickListener
                    }

                    player.playSession(SessionHelpers.singleSongSessionWithOptions(songID))
                }
                holder.playButton.visibility = android.view.View.VISIBLE

                holder.deleteButton.setOnClickListener {
                    db.removeItemFromPlaylistAtIndex(playlistID, position)

                    // refresh everything
                    refreshAll()
                }
                holder.deleteButton.visibility = android.view.View.VISIBLE
            }

            when (status) {
                Status.TODO -> {
                    holder.tag.text = "T"
                    holder.tag.setBackgroundResource(R.drawable.rounded_corner_green)
                }

                Status.ACTIVE -> {
                    holder.tag.text = "A"
                    holder.tag.setBackgroundResource(R.drawable.rounded_corner_blue)
                }

                Status.IGNORED -> {
                    holder.tag.text = "I"
                    holder.tag.setBackgroundResource(R.drawable.rounded_corner_gray)
                }
            }

            holder.container.setOnClickListener(View.OnClickListener {
                if (_onClickListener != null) {
                    _onClickListener?.let { it(songID) }
                }
            })
        }

        private fun refreshAll() {
            if (_refreshThinger != null) {
                _refreshThinger?.let { it() }
            }
        }

        override fun getItemCount(): Int {
            return _items.size
        }

        override fun onMoveItem(fromPosition: Int, toPosition: Int) {
            if (playlistID == null) {
                return
            }
            val songID = _items[fromPosition].songID
//            Log.d("LIZARD", "MOVe?? $fromPosition $toPosition")
            DataManager.shared.db.moveSongInPlaylist(playlistID, songID, fromPosition, toPosition)
            refreshAll()
        }

        override fun onCheckCanStartDrag(
            holder: SongViewHolder,
            position: Int,
            x: Int,
            y: Int,
        ): Boolean {
            return (playlistID != null)     // stuff is movable if we have a playlist to edit
        }

        override fun onGetItemDraggableRange(
            holder: SongViewHolder,
            position: Int,
        ): ItemDraggableRange? {
            return null
        }

        override fun onCheckCanDrop(draggingPosition: Int, dropPosition: Int): Boolean {
            return true
        }

        override fun onItemDragStarted(position: Int) {}
        override fun onItemDragFinished(fromPosition: Int, toPosition: Int, result: Boolean) {}
    }

}

