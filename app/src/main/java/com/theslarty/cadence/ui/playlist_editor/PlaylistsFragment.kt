package com.theslarty.cadence.ui.runsession_player

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.h6ah4i.android.widget.advrecyclerview.draggable.DraggableItemAdapter
import com.h6ah4i.android.widget.advrecyclerview.draggable.ItemDraggableRange
import com.h6ah4i.android.widget.advrecyclerview.draggable.RecyclerViewDragDropManager
import com.h6ah4i.android.widget.advrecyclerview.utils.AbstractDraggableItemViewHolder
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.category.Playlist
import com.theslarty.cadence.types.id.PlaylistID
import com.theslarty.cadence.ui.runsession_editor.PlaylistEditActivity

class PlaylistsFragment() : Fragment() {

    private lateinit var _adapter: SessionListAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        super.onCreateView(inflater, container, savedInstanceState)
        val view = inflater.inflate(R.layout.fragment_playlists, container, false)

        val context = this
        val fab = view.findViewById<FloatingActionButton>(R.id.add_fab)
        fab.setOnClickListener(View.OnClickListener {
            val myIntent = Intent(activity, PlaylistEditActivity::class.java)
            context.startActivityForResult(myIntent, 0)
        })

        val recyclerView: RecyclerView = view.findViewById(R.id.recycler_view)

        // Setup D&D feature and RecyclerView
        val dragMgr = RecyclerViewDragDropManager()

        dragMgr.setInitiateOnMove(false)
        dragMgr.setInitiateOnLongPress(true)

        recyclerView.layoutManager = LinearLayoutManager(activity)

        _adapter = SessionListAdapter(requireContext())
        _adapter.setOnClickListener {
            val myIntent = Intent(activity, PlaylistEditActivity::class.java)
            myIntent.putExtra(PlaylistEditActivity.PLAYLIST_ID, it.value)
            context.startActivityForResult(myIntent, 0)
        }

        recyclerView.adapter = dragMgr.createWrappedAdapter(_adapter)
        dragMgr.attachRecyclerView(recyclerView)

        return view
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        refresh()
    }

    private fun refresh() {
        _adapter.getSome()
        _adapter.notifyDataSetChanged()
    }

    internal class PlaylistViewHolder(itemView: View) : AbstractDraggableItemViewHolder(itemView) {
        var songName: TextView
        var container: LinearLayout

        init {
            songName = itemView.findViewById(R.id.song_name)
            container = itemView.findViewById(R.id.the_container)
        }
    }

    internal class SessionListAdapter(private var _context: Context) :
        RecyclerView.Adapter<PlaylistViewHolder>(), DraggableItemAdapter<PlaylistViewHolder> {
        var _playlists: List<Playlist>
        private var _onClickListener: ((PlaylistID) -> Unit)? = null

        fun setOnClickListener(onClickListener: (PlaylistID) -> Unit) {
            _onClickListener = onClickListener
        }

        init {
            setHasStableIds(true) // this is required for D&D feature.
            _playlists = DataManager.shared.db.getAllPlaylists()
        }

        fun getSome() {
            _playlists = DataManager.shared.db.getAllPlaylists()
        }

        override fun getItemId(position: Int): Long {
            return _playlists[position].id.value.toLong() // need to return stable (= not change even after reordered) value
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PlaylistViewHolder {
            val v: View = LayoutInflater.from(parent.context)
                .inflate(R.layout.playlist_item, parent, false)
            return PlaylistViewHolder(v)
        }

        override fun onBindViewHolder(holder: PlaylistViewHolder, position: Int) {
            val id = _playlists[position].id
            holder.songName.text = _playlists[position].name

            holder.container.setOnClickListener({
                if (_onClickListener != null) {
                    _onClickListener?.let { it(id) }
                }
            })
        }

        override fun getItemCount(): Int {
            return _playlists.size
        }

        override fun onMoveItem(fromPosition: Int, toPosition: Int) {
//            val movedItem = _playlists.removeAt(fromPosition)
//            _playlists.add(toPosition, movedItem)
        }

        override fun onCheckCanStartDrag(
            holder: PlaylistViewHolder,
            position: Int,
            x: Int,
            y: Int,
        ): Boolean {
            return false
        }

        override fun onGetItemDraggableRange(
            holder: PlaylistViewHolder,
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

