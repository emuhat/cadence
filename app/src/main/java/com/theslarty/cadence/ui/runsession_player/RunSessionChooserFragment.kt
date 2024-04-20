package com.theslarty.cadence.ui.runsession_player

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentTransaction
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.h6ah4i.android.widget.advrecyclerview.draggable.DraggableItemAdapter
import com.h6ah4i.android.widget.advrecyclerview.draggable.ItemDraggableRange
import com.h6ah4i.android.widget.advrecyclerview.draggable.RecyclerViewDragDropManager
import com.h6ah4i.android.widget.advrecyclerview.utils.AbstractDraggableItemViewHolder
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.id.RunSessionID
import com.theslarty.cadence.types.session.RunSessionNameAndID
import com.theslarty.cadence.ui.runsession_editor.RunSessionEditActivity

class RunSessionChooserFragment() : Fragment() {
    private lateinit var _adapter: SessionListAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        super.onCreateView(inflater, container, savedInstanceState)
        val view = inflater.inflate(R.layout.fragment_session_starter, container, false)

        view.findViewById<FloatingActionButton>(R.id.add_fab).setOnClickListener({
            createOrEditSession(null)
        })

        val recyclerView: RecyclerView = view.findViewById(R.id.recycler_view)

        // Setup D&D feature and RecyclerView
        val dragMgr = RecyclerViewDragDropManager()

        dragMgr.setInitiateOnMove(false)
        dragMgr.setInitiateOnLongPress(true)

        recyclerView.layoutManager = LinearLayoutManager(activity)

        _adapter = SessionListAdapter()
        _adapter.setOnClickListener {
            createOrEditSession(it)
        }

        recyclerView.adapter = dragMgr.createWrappedAdapter(_adapter)
        dragMgr.attachRecyclerView(recyclerView)

        return view
    }

    private fun createOrEditSession(editID: RunSessionID?) {
        if (!DataManager.shared.db.getAllSongsources().isEmpty()) {
            val myIntent = Intent(activity, RunSessionEditActivity::class.java)
            if (editID != null) {
                myIntent.putExtra(RunSessionEditActivity.RUN_SESSION_ID, editID.value)
            }
            startActivityForResult(myIntent, 0)
        } else {
            Toast.makeText(activity, "Need some songsources!!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refresh() {
        _adapter.getSome()
        _adapter.notifyDataSetChanged()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (resultCode == Activity.RESULT_OK) {

            if (data != null && data.hasExtra(RunSessionEditActivity.RUN_SESSION_ID)) {
                val sessionID = data.getIntExtra(RunSessionEditActivity.RUN_SESSION_ID, -1)
                assert(sessionID != -1)
                startSession(RunSessionID(sessionID))
            }
        }
        refresh()
    }

    private fun startSession(runSessionID: RunSessionID) {
        val ft: FragmentTransaction = requireFragmentManager().beginTransaction()
        ft.replace(this.id, RunSessionPlayerFragment.newInstance(runSessionID))
        ft.commit()
    }

    internal class SessionViewHolder(itemView: View) : AbstractDraggableItemViewHolder(itemView) {
        var songName: TextView
        var songArtist: TextView
        var container: LinearLayout

        init {
            songName = itemView.findViewById(R.id.song_name)
            songArtist = itemView.findViewById(R.id.song_artist)
            container = itemView.findViewById(R.id.the_container)
        }
    }

    internal class SessionListAdapter() : RecyclerView.Adapter<SessionViewHolder>(),
        DraggableItemAdapter<SessionViewHolder> {
        var _items: MutableList<RunSessionNameAndID>
        private var _onClickListener: ((RunSessionID) -> Unit)? = null

        fun setOnClickListener(onClickListener: (RunSessionID) -> Unit) {
            _onClickListener = onClickListener
        }

        init {
            setHasStableIds(true) // this is required for D&D feature.
            _items = DataManager.shared.db.getRunSessionList()
        }

        fun getSome() {
            _items = DataManager.shared.db.getRunSessionList()
        }

        override fun getItemId(position: Int): Long {
            return _items[position].id.value.toLong() // need to return stable (= not change even after reordered) value
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SessionViewHolder {
            val v: View = LayoutInflater.from(parent.context)
                .inflate(R.layout.session_list_item, parent, false)
            return SessionViewHolder(v)
        }

        override fun onBindViewHolder(holder: SessionViewHolder, position: Int) {
            val item = _items[position]
            holder.songName.text = item.name
            holder.songArtist.text = "asdfadsf"

            holder.container.setOnClickListener(View.OnClickListener {
                if (_onClickListener != null) {
                    _onClickListener?.let { it(item.id) }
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
            holder: SessionViewHolder,
            position: Int,
            x: Int,
            y: Int,
        ): Boolean {
            return false
        }

        override fun onGetItemDraggableRange(
            holder: SessionViewHolder,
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

