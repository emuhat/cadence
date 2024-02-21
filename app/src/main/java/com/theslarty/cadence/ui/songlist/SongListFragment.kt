package com.theslarty.cadence.ui.songlist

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
import com.h6ah4i.android.widget.advrecyclerview.draggable.DraggableItemAdapter
import com.h6ah4i.android.widget.advrecyclerview.draggable.ItemDraggableRange
import com.h6ah4i.android.widget.advrecyclerview.draggable.RecyclerViewDragDropManager
import com.h6ah4i.android.widget.advrecyclerview.utils.AbstractDraggableItemViewHolder
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.song.SongFilter
import com.theslarty.cadence.types.id.SongID
import com.theslarty.cadence.types.song.Status
import com.theslarty.cadence.ui.song_editor.SongEditActivity

class SongListFragment() : Fragment() {

    private lateinit var _adapter: SongListAdapter
    private var _songFilter = SongFilter.ALL
    private lateinit var _summaryText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        super.onCreateView(inflater, container, savedInstanceState)

        _songFilter = requireArguments().getSerializable("song_filter") as SongFilter

        val view = inflater.inflate(R.layout.fragment_song_list, container, false)

        val recyclerView: RecyclerView = view.findViewById(R.id.recycler_view)
        _summaryText = view.findViewById(R.id.songlist_summary_text)

        // Setup D&D feature and RecyclerView
        val dragMgr = RecyclerViewDragDropManager()

        dragMgr.setInitiateOnMove(false)
        dragMgr.setInitiateOnLongPress(true)

        recyclerView.layoutManager = LinearLayoutManager(activity)

        _adapter = SongListAdapter(_songFilter)

        var context = this
        _adapter.setOnClickListener {
            val myIntent = Intent(activity, SongEditActivity::class.java)
            myIntent.putExtra("songid", it.value) //Optional parameters
            context!!.startActivityForResult(myIntent, 0)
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

    private fun updateSummaryText()
    {
        val nItems = _adapter.getItemCount()
        _summaryText.text = "$nItems songs"
    }

    override fun onStart() {
        super.onStart()
    }

    internal class SongViewHolder(itemView: View) : AbstractDraggableItemViewHolder(itemView) {
        var songName: TextView
        var songArtist: TextView
        var container: LinearLayout
        var tag: TextView

        init {
            songName = itemView.findViewById(R.id.song_name)
            songArtist = itemView.findViewById(R.id.song_artist)
            container = itemView.findViewById(R.id.the_container)
            tag = itemView.findViewById(R.id.tag)
        }
    }

    internal class SongListAdapter(songFilter: SongFilter) : RecyclerView.Adapter<SongViewHolder>(),
        DraggableItemAdapter<SongViewHolder> {
        var _items: MutableList<SongID>
        private var _onClickListener: ((SongID) -> Unit)? = null
        private var _songFilter = songFilter

        fun setOnClickListener(onClickListener: (SongID) -> Unit) {
            _onClickListener = onClickListener
        }

        fun getSome() {
            _items = DataManager.shared.db.getSongs(_songFilter)
        }

        init {
            setHasStableIds(true) // this is required for D&D feature.
            _items = DataManager.shared.db.getSongs(_songFilter)
        }

        override fun getItemId(position: Int): Long {
            return _items[position].value.toLong() // need to return stable (= not change even after reordered) value
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SongViewHolder {
            val v: View =
                LayoutInflater.from(parent.context).inflate(R.layout.song_list_item, parent, false)
            return SongViewHolder(v)
        }

        override fun onBindViewHolder(holder: SongViewHolder, position: Int) {
            val db = DataManager.shared.db
            val id = _items[position]
            val info = db.getSongDisplayInfoForSongID(id)
            val status = info.status
            holder.songName.text = info.title
            holder.songArtist.text = info.artist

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
                    _onClickListener?.let { it(id) }
                }
            })
        }

        override fun getItemCount(): Int {
            return _items.size
        }

        override fun onMoveItem(fromPosition: Int, toPosition: Int) {
            val movedItem = _items.removeAt(fromPosition)
            _items.add(toPosition, movedItem)
        }

        override fun onCheckCanStartDrag(
            holder: SongViewHolder,
            position: Int,
            x: Int,
            y: Int,
        ): Boolean {
            return false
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

