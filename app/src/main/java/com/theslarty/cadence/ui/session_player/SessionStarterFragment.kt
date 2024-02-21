package com.theslarty.cadence.ui.session_player

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentTransaction
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.h6ah4i.android.widget.advrecyclerview.draggable.DraggableItemAdapter
import com.h6ah4i.android.widget.advrecyclerview.draggable.ItemDraggableRange
import com.h6ah4i.android.widget.advrecyclerview.draggable.RecyclerViewDragDropManager
import com.h6ah4i.android.widget.advrecyclerview.utils.AbstractDraggableItemViewHolder
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.id.SongID
import com.theslarty.cadence.types.song.SongFilter
import com.theslarty.cadence.ui.session_editor.SessionEditActivity

class SessionStarterFragment() : Fragment() {

    companion object {
        val DEFAULT_LOG_STATE = false
    }

    private lateinit var _adapter: SessionListAdapter
    private var _songFilter = SongFilter.ALL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        super.onCreateView(inflater, container, savedInstanceState)
        val view = inflater.inflate(R.layout.fragment_session_starter, container, false)

        // On session start... replace this fragment with a player fragment
        view.findViewById<Button>(R.id.start_session_button)
            .setOnClickListener(View.OnClickListener {
                maybeStartSession()
            })

        view.findViewById<Button>(R.id.add_session_button).setOnClickListener(View.OnClickListener {
            val myIntent = Intent(activity, SessionEditActivity::class.java)
//                myIntent.putExtra("songid", _testCases.from!!.value)
//                context.startActivityForResult(myIntent, 0)
            context?.startActivity(myIntent)
        })


        val recyclerView: RecyclerView = view.findViewById(R.id.recycler_view)

        // Setup D&D feature and RecyclerView
        val dragMgr = RecyclerViewDragDropManager()

        dragMgr.setInitiateOnMove(false)
        dragMgr.setInitiateOnLongPress(true)

        recyclerView.layoutManager = LinearLayoutManager(activity)

        _adapter = SessionListAdapter()
        _adapter.setOnClickListener {
//            val myIntent = Intent(activity, SongEditActivity::class.java)
//            myIntent.putExtra("songid", it.value) //Optional parameters
//            context!!.startActivityForResult(myIntent, 0)
            maybeStartSession()
        }

        recyclerView.adapter = dragMgr.createWrappedAdapter(_adapter)
        dragMgr.attachRecyclerView(recyclerView)

        return view
    }

    private fun maybeStartSession() {
        val checkBoxView = View.inflate(context, R.layout.alert_start_session_layout, null)
        val checkBox = checkBoxView.findViewById<View>(R.id.checkbox) as CheckBox
        checkBox.isChecked = DEFAULT_LOG_STATE
        checkBox.text = "Log play history"

        val builder = AlertDialog.Builder(context)
        builder.setTitle("Start Session")
        builder.setMessage("Start My Cool Session?").setView(checkBoxView).setCancelable(true)
            .setPositiveButton("Start") { dialog, id ->
                startSession()
            }.setNegativeButton(
                "Cancel"
            ) { dialog, id -> dialog.cancel() }.show()
    }

    private fun startSession() {
        val ft: FragmentTransaction = requireFragmentManager().beginTransaction()
        ft.replace(this.id, SessionPlayerFragment())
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
        var _items: MutableList<SongID>
        private var _onClickListener: ((SongID) -> Unit)? = null

        fun setOnClickListener(onClickListener: (SongID) -> Unit) {
            _onClickListener = onClickListener
        }

        init {
            setHasStableIds(true) // this is required for D&D feature.
            _items = DataManager.shared.db.getSongs(SongFilter.ACTIVE)
        }

        override fun getItemId(position: Int): Long {
            return _items[position].value.toLong() // need to return stable (= not change even after reordered) value
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SessionViewHolder {
            val v: View = LayoutInflater.from(parent.context)
                .inflate(R.layout.session_list_item, parent, false)
            return SessionViewHolder(v)
        }

        override fun onBindViewHolder(holder: SessionViewHolder, position: Int) {
            val db = DataManager.shared.db
            val id = _items[position]
            val info = db.getSongDisplayInfoForSongID(id)
            holder.songName.text = info.title
            holder.songArtist.text = info.artist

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
            holder: SessionViewHolder,
            position: Int,
            x: Int,
            y: Int,
        ): Boolean {
            return true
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

